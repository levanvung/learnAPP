package com.lockvocab.enzh

import com.lockvocab.enzh.ui.Swipe
import com.lockvocab.enzh.ui.classifySwipe
import com.lockvocab.enzh.update.*
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class PolicyTest {
    private fun swipe(x: Int, y: Int, up: Boolean = true, down: Boolean = true, horizontal: Boolean = true) =
        classifySwipe(x.toFloat(), y.toFloat(), up, down, horizontal)

    @Test fun separateCardAndSystemGestures() {
        assertEquals(Swipe.UNLOCK, swipe(2, -90))
        assertEquals(Swipe.NOTIFICATIONS, swipe(-5, 73))
        assertEquals(Swipe.NEXT, swipe(-96, -14))
        assertEquals(Swipe.PREVIOUS, swipe(68, 8))
        assertEquals(Swipe.NONE, swipe(48, -53))
        assertEquals(Swipe.NONE, swipe(68, 74))
    }

    @Test fun scrollingDoesNotUnlock() {
        assertEquals(Swipe.NONE, swipe(1, -240, up = false))
        assertEquals(Swipe.NONE, swipe(1, 70, down = false))
        assertEquals(Swipe.NONE, swipe(80, 2, horizontal = false))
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
