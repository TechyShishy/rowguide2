package com.techyshishy.rowguide2.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorsTest {
    private val catalog = mapOf("DB0001" to "#23242d")::get

    @Test
    fun delicaCodesUseTheCatalogColor() = assertEquals(0xFF23242D.toInt(), argbOf("DB0001", catalog))

    @Test
    fun hexColorsCarryTheirAlphaLast() {
        assertEquals(0xFF112233.toInt(), argbOf("#112233", catalog))
        assertEquals(0x80112233.toInt(), argbOf("#11223380", catalog))
        assertEquals(0, argbOf("#00000000", catalog))
    }

    @Test
    fun anythingElseHasNoColor() {
        assertNull(argbOf("DB9999", catalog))
        assertNull(argbOf(null, catalog))
        assertNull(argbOf("#zz", catalog))
    }

    @Test
    fun aKeyThatIsItselfAColorDrawsWithoutAMapping() {
        assertEquals("#ff0000ff", colorFor("#ff0000ff", emptyMap()))
        assertEquals("DB0001", colorFor("#ff0000ff", mapOf("#ff0000ff" to "DB0001")))
        assertNull(colorFor("A", emptyMap()))
    }
}
