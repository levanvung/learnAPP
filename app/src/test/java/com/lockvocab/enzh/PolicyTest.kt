package com.lockvocab.enzh

import com.lockvocab.enzh.ui.Swipe
import com.lockvocab.enzh.ui.classifySwipe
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
}
