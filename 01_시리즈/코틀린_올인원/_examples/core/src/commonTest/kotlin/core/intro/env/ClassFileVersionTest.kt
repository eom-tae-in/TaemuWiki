package core.intro.env

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClassFileVersionTest {
    private val java21Header = listOf(0xCA, 0xFE, 0xBA, 0xBE, 0x00, 0x00, 0x00, 0x41)

    @Test
    fun readsMajorVersion() {
        assertEquals(65, classFileMajor(java21Header))
        assertEquals(21, requiredJava(65))
        assertEquals(8, requiredJava(52))
        assertFailsWith<IllegalArgumentException> { classFileMajor(listOf(0x50, 0x4B, 0x03, 0x04)) }
    }

    @Test
    fun olderJavaCannotRunNewerClassFile() {
        assertFalse(canRun(major = 65, installedJava = 17))
        assertTrue(canRun(major = 65, installedJava = 21))
        assertTrue(canRun(major = 61, installedJava = 21))
    }
}
