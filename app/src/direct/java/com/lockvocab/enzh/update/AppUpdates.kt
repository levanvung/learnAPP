package com.lockvocab.enzh.update

import android.app.*
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.*
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.lockvocab.enzh.BuildConfig
import com.lockvocab.enzh.R
import com.lockvocab.enzh.ui.MainActivity
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.Future

internal object AppUpdates {
    private const val JOB = 4021
    const val OPEN_UPDATES = "open_updates"
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    fun prefs(c: Context) = c.getSharedPreferences("app_updates", Context.MODE_PRIVATE)
    fun enabled(c: Context) = !BuildConfig.DEBUG && prefs(c).getBoolean("enabled", false)
    fun pending(c: Context) = prefs(c).getInt("available", 0).takeIf { it > BuildConfig.VERSION_CODE }

    fun schedule(c: Context, enable: Boolean): Boolean {
        val scheduler = c.getSystemService(JobScheduler::class.java)
        if (!enable || BuildConfig.DEBUG) {
            prefs(c).edit().putBoolean("enabled", false).apply()
            scheduler.cancel(JOB)
            return false
        }
        val job = JobInfo.Builder(JOB, ComponentName(c, UpdateJob::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED)
            .setPersisted(true).setPeriodic(6 * 60 * 60 * 1000L).build()
        val active = scheduler.schedule(job) == JobScheduler.RESULT_SUCCESS
        prefs(c).edit().putBoolean("enabled", active).apply()
        return active
    }

    private fun notifyAvailable(c: Context, code: Int) {
        val manager = c.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return
        val channel = "app_updates"
        manager.createNotificationChannel(NotificationChannel(channel, "Cập nhật ứng dụng", NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(c, MainActivity::class.java).putExtra(OPEN_UPDATES, true)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val open = PendingIntent.getActivity(c, JOB, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val message = NotificationCompat.Builder(c, channel)
            .setSmallIcon(R.drawable.ic_vocab_notif)
            .setContentTitle("Đã có LockVocab 4.0.$code")
            .setContentText("Chạm để xác nhận cập nhật.")
            .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true).build()
        try { manager.notify(JOB, message) } catch (_: SecurityException) { /* See Settings in the app. */ }
    }

    private fun automatic(c: Context, apk: File, version: Int) {
        val installer = c.packageManager.packageInstaller
        val options = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(c.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(options)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("base.apk", 0, apk.length()).use { stream ->
                    apk.inputStream().use { it.copyTo(stream) }
                    session.fsync(stream)
                }
                if (!enabled(c) || Thread.currentThread().isInterrupted) throw InterruptedException()
                val callback = Intent(c, InstallResult::class.java).putExtra("code", version).putExtra("ownSession", id)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                session.commit(PendingIntent.getBroadcast(c, id, callback, flags).intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }

    fun needsConfirmation(c: Context, version: Int) {
        prefs(c).edit().putInt("confirm", version).apply()
        notifyAvailable(c, version)
    }

    fun run(c: Context, background: Boolean, install: Boolean = false,
            done: (String, Intent?) -> Unit): Future<*> {
        val app = c.applicationContext
        return worker.submit {
            fun finish(message: String, action: Intent? = null) {
                main.post { done(message, action) }
            }
            try {
                if (background && !enabled(app)) return@submit finish("")
                val release = checkLatest(if (BuildConfig.DEBUG) 0 else BuildConfig.VERSION_CODE)
                val prefs = prefs(app)
                val old = pending(app)
                prefs.edit().putInt("available", release?.code ?: 0).apply()
                if (release == null) return@submit finish("Bạn đang dùng bản mới nhất.")
                val available = "Đã có bản ${release.version}."
                if (BuildConfig.DEBUG) return@submit finish("$available Cài bản chính thức từ GitHub để bật tự cập nhật.")
                if (!background && !install) return@submit finish(available)
                if (background && (!enabled(app) || Thread.currentThread().isInterrupted)) return@submit finish("")
                if (background && (Build.VERSION.SDK_INT < 31 || !app.packageManager.canRequestPackageInstalls() ||
                        prefs.getInt("confirm", 0) == release.code)) {
                    if (old != release.code) notifyAvailable(app, release.code)
                    return@submit finish(available)
                }
                val apk = download(app, release)
                try {
                    if (background) {
                        try { automatic(app, apk, release.code) }
                        catch (_: InterruptedException) { return@submit finish("") }
                        catch (_: Exception) { needsConfirmation(app, release.code) }
                        finish(available)
                    } else {
                        val folder = File(app.cacheDir, "verified").apply { mkdirs() }
                        val output = File(folder, "LockVocab-${release.code}.apk")
                        check(apk.renameTo(output))
                        folder.listFiles()?.filter { it != output }?.forEach { it.delete() }
                        val uri = FileProvider.getUriForFile(app, "${app.packageName}.updates", output)
                        val action = Intent(Intent.ACTION_VIEW)
                            .setDataAndType(uri, "application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        finish("Đã kiểm tra chữ ký. Xác nhận cài đặt trong Android.", action)
                    }
                } finally { apk.delete() }
            } catch (_: java.io.FileNotFoundException) {
                finish("Chưa tìm thấy bản phát hành trên GitHub.")
            } catch (_: java.io.IOException) {
                finish("Chưa kết nối được GitHub. Hãy thử lại sau.")
            } catch (_: Exception) {
                finish("Không xác minh được bản cập nhật. Đã dừng cài đặt.")
            }
        }
    }
}

class UpdateJob : JobService() {
    private var task: Future<*>? = null
    override fun onStartJob(params: JobParameters): Boolean {
        if (!AppUpdates.enabled(this)) return false
        task = AppUpdates.run(this, background = true) { _, _ ->
            if (task != null) jobFinished(params, false)
            task = null
        }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean {
        task?.cancel(true)
        task = null
        return AppUpdates.enabled(this)
    }
}

class InstallResult : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val code = intent.getIntExtra("code", -1)
        if (code <= BuildConfig.VERSION_CODE) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_SUCCESS) return
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            // Do not start an activity from the background. Use a fresh verified install on tap.
            val session = intent.getIntExtra("ownSession", -1)
            runCatching { context.packageManager.packageInstaller.abandonSession(session) }
        }
        if (AppUpdates.enabled(context) && AppUpdates.prefs(context).getInt("confirm", 0) != code)
            AppUpdates.needsConfirmation(context, code)
    }
}
