package com.lockvocab.enzh

import android.app.job.JobScheduler
import android.app.job.JobInfo
import com.lockvocab.enzh.update.*
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DirectUpdatesTest {
    @Test fun updatesAreOptInAndUseUnmeteredNetwork() {
        val app = RuntimeEnvironment.getApplication()
        val jobs = app.getSystemService(JobScheduler::class.java)
        assertFalse(AppUpdates.enabled(app))
        assertEquals(!BuildConfig.DEBUG, AppUpdates.schedule(app, true))
        if (!BuildConfig.DEBUG) {
            val job = jobs.allPendingJobs.single { it.service.className.endsWith("UpdateJob") }
            assertTrue(job.isPeriodic)
            assertTrue(job.isPersisted)
            assertEquals(JobInfo.NETWORK_TYPE_UNMETERED, job.networkType)
            assertEquals(21600000L, job.intervalMillis)
        }
        AppUpdates.schedule(app, false)
        assertFalse(AppUpdates.enabled(app))
        assertFalse(jobs.allPendingJobs.any { it.service.className.endsWith("UpdateJob") })
    }

    private val hash = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private val json = """{"draft":false,"prerelease":false,"tag_name":"v4.0.112",
        "assets":[{"name":"LockVocab-4.0.112.apk","size":3,"digest":"sha256:$hash",
        "browser_download_url":"https://github.com/levanvung/learnAPP/releases/download/v4.0.112/LockVocab-4.0.112.apk"}]}"""

    @Test fun versionAndOrigin() {
        val release = parseRelease(json, 111)
        assertEquals(Release(112, 3, hash), release)
        assertNull(parseRelease(json, 112))
        assertNull(parseRelease(json, 113))
        for (bad in listOf(json.replace("github.com","example.com"), json.replace("https:", "http:"),
            json.replace(hash, "bad"), json.replace("false", "true"), json.replace(":3,", ":1000000000,"))) {
            assertThrows(Exception::class.java) { parseRelease(bad, 5) }
        }
    }

    @Test fun integrityAndSize() {
        val release = requireNotNull(parseRelease(json, 5))
        val stream = ByteArrayOutputStream()
        copyVerified("abc".byteInputStream(),stream,release)
        assertEquals("abc",stream.toString())
        for (text in listOf("abd","abcx","ab")) {
            assertThrows(IllegalArgumentException::class.java) {
                copyVerified(text.byteInputStream(), ByteArrayOutputStream(), release)
            }
        }
    }
}
