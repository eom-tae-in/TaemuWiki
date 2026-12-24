package study.ch13

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers
import org.mockito.Mockito
import org.mockito.kotlin.*

class KotlinMockTest {
    // #region lock
    interface Lock { fun open(id: String): String }          // null을 받지도 주지도 않아요

    @Test fun `Java용 any는 null을 돌려준다`() {
        val lock = Mockito.mock(Lock::class.java)
        whenever(lock.open(ArgumentMatchers.any())).thenReturn("열림")
        assertEquals("열림", lock.open("D1"))
    }

    @Test fun `mockito-kotlin의 any는 쓸 수 있다`() {
        val lock = mock<Lock> { on { open(any()) } doReturn "열림" }
        assertEquals("열림", lock.open("D1"))
    }

    @Test fun `준비를 잊은 대역은 null을 돌려준다`() {
        val lock = mock<Lock>()
        assertEquals("열림", lock.open("D1").trim())
    }
    // #endregion

    /** 틀린 any()가 남긴 흔적이 다음 테스트를 깨뜨리지 않게 치워요. */
    @AfterEach fun clean() { runCatching { Mockito.validateMockitoUsage() } }
}
