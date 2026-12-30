package ir.freemovie.tv.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeSliderTest {
    @Test
    fun wrapSlideIndexHandlesBoundsAndEmpty() {
        assertEquals(0, wrapSlideIndex(0, 0))
        assertEquals(0, wrapSlideIndex(3, 0))
        assertEquals(0, wrapSlideIndex(0, 5))
        assertEquals(4, wrapSlideIndex(-1, 5))
        assertEquals(0, wrapSlideIndex(5, 5))
        assertEquals(2, wrapSlideIndex(7, 5))
        assertEquals(3, wrapSlideIndex(-2, 5))
    }
}
