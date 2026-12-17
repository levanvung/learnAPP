package com.lockvocab.enzh.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.google.gson.JsonParser
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

internal const val REPO = "levanvung/learnAPP"
internal const val RELEASES = "https://github.com/$REPO/releases"
private const val MAX_APK = 96 * 1024 * 1024L

internal data class Release(val code: Int, val bytes: Long, val digest: String) {
    val version get() = "4.0.$code"
    val url get() = "$RELEASES/download/v$version/LockVocab-$version.apk"
}

internal fun parseRelease(json: String, installed: Int): Release? {
    val root = JsonParser.parseString(json).asJsonObject
    require(!root.get("draft").asBoolean && !root.get("prerelease").asBoolean)
    val tag = root.get("tag_name").asString
    val code = Regex("""v4\.0\.([1-9][0-9]{0,8})""").matchEntire(tag)?.groupValues?.get(1)?.toInt()
        ?: error("Unexpected version tag")
    if (code <= installed) return null
    val asset = root.getAsJsonArray("assets").map { it.asJsonObject }
        .single { it.get("name").asString == "LockVocab-4.0.$code.apk" }
    val hash = asset.get("digest").asString
    require(hash.matches(Regex("sha256:[0-9a-f]{64}")))
    val release = Release(code, asset.get("size").asLong, hash.substringAfter(':'))
    require(release.bytes in 1..MAX_APK && release.url == asset.get("browser_download_url").asString)
    return release
}

private fun <T> fetch(address: String, use: (InputStream) -> T): T {
    var url = URL(address)
    repeat(5) {
        require(url.protocol == "https" && url.port in setOf(-1, 443) && url.userInfo == null)
        require(url.host in setOf("api.github.com", "github.com", "release-assets.githubusercontent.com",
            "objects.githubusercontent.com"))
        val conn = url.openConnection() as HttpsURLConnection
        try {
            conn.connectTimeout = 12000
            conn.readTimeout = 25000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", "LockVocab-Android")
            conn.setRequestProperty("Accept-Encoding", "identity")
            when (conn.responseCode) {
                200 -> return conn.inputStream.buffered().use(use)
                301, 302, 303, 307, 308 -> url = URL(url, conn.getHeaderField("Location") ?: error("Location"))
                404 -> throw java.io.FileNotFoundException()
                else -> throw IOException("HTTP ${conn.responseCode}")
            }
        } finally { conn.disconnect() }
    }
    throw IOException("Redirect limit")
}

internal fun checkLatest(installed: Int) =
    fetch("https://api.github.com/repos/$REPO/releases/latest") { input ->
        val data = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val read = input.read(buf)
            if (read < 0) break
            require(data.size() + read <= 1024 * 1024)
            data.write(buf, 0, read)
        }
        parseRelease(data.toString("UTF-8"), installed)
    }

internal fun copyVerified(input: InputStream, output: java.io.OutputStream, release: Release) {
    val hash = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(65536)
    var total = 0L
    while (true) {
        if (Thread.currentThread().isInterrupted) throw InterruptedException()
        val n = input.read(buffer)
        if (n < 0) break
        total += n
        require(total <= release.bytes)
        hash.update(buffer, 0, n)
        output.write(buffer, 0, n)
    }
    require(total == release.bytes && hash.digest().joinToString("") { "%02x".format(it) } == release.digest)
}

@Suppress("DEPRECATION")
internal fun verifyPackage(context: Context, file: File, code: Int) {
    val pm = context.packageManager
    val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    val current = pm.getPackageInfo(context.packageName, flags)
    val candidate = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: error("Invalid APK")
    fun PackageInfo.signers() = if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners.orEmpty().toSet()
        else signatures.orEmpty().toSet()
    fun PackageInfo.version() = if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()
    require(candidate.packageName == current.packageName && candidate.version() == code.toLong())
    require(candidate.version() > current.version() && current.signers().isNotEmpty() && candidate.signers() == current.signers())
}

internal fun download(context: Context, release: Release): File {
    val file = File.createTempFile("update-", ".apk", context.cacheDir)
    try {
        fetch(release.url) { input -> file.outputStream().use { copyVerified(input, it, release) } }
        verifyPackage(context, file, release.code)
        return file
    } catch (e: Exception) {
        file.delete()
        throw e
    }
}
