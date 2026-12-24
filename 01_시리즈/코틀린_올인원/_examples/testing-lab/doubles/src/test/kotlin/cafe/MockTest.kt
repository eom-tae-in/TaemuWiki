package cafe

import io.mockk.MockKException
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import java.net.SocketTimeoutException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MockTest {
    // region mock-test
    @Test
    fun sendIsCalledForEachGuest() {
        val mailbox = mockk<Mailbox>()
        every { mailbox.send(any()) } returns Unit

        Notice(mailbox).closedToday(listOf("다온", "가람"))

        verify { mailbox.send(Letter("다온", "오늘은 쉬어요")) }
        verify { mailbox.send(Letter("가람", "오늘은 쉬어요")) }
    }
    // endregion

    // region broken
    @Test
    fun breaksAfterRefactoring() {
        val mailbox = mockk<Mailbox>()
        every { mailbox.send(any()) } returns Unit

        val error = assertFailsWith<MockKException> { BatchedNotice(mailbox).closedToday(listOf("다온")) }

        assertContains(error.message!!, "no answer found for Mailbox")
    }
    // endregion

    @Test
    fun relaxedMockStillFailsToVerify() {
        val mailbox = mockk<Mailbox>(relaxed = true)
        BatchedNotice(mailbox).closedToday(listOf("다온"))
        val error = assertFailsWith<AssertionError> { verify { mailbox.send(Letter("다온", "오늘은 쉬어요")) } }
        assertContains(error.message!!, "was not called")
    }

    // region failure
    @Test
    fun asksForCashWhenCardIsSilent() = runTest {
        val card = mockk<CardCompany>()
        coEvery { card.pay(any()) } throws SocketTimeoutException()

        assertEquals("카드사가 답이 없어요. 현금으로 받아 주세요", Till(card).checkout(4_500))
    }
    // endregion
}
