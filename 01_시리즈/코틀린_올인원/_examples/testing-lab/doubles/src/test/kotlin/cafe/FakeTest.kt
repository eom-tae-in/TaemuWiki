package cafe

import kotlin.test.Test
import kotlin.test.assertEquals

// region fake
class FakeMailbox : Mailbox {
    private val letters = mutableListOf<Letter>()

    override fun send(letter: Letter) {
        letters += letter
    }

    fun lettersTo(guest: String): List<String> = letters.filter { it.to == guest }.map { it.text }
}
// endregion

class FakeTest {
    // region fake-test
    @Test
    fun everyGuestGetsOneLetter() {
        val mailbox = FakeMailbox()

        Notice(mailbox).closedToday(listOf("다온", "가람"))

        assertEquals(listOf("오늘은 쉬어요"), mailbox.lettersTo("다온"))
        assertEquals(listOf("오늘은 쉬어요"), mailbox.lettersTo("가람"))
    }
    // endregion

    @Test
    fun stillPassesAfterRefactoring() {
        val mailbox = FakeMailbox()

        BatchedNotice(mailbox).closedToday(listOf("다온", "가람"))

        assertEquals(listOf("오늘은 쉬어요"), mailbox.lettersTo("다온"))
    }
}
