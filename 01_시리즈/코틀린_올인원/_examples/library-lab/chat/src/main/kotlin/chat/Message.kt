package chat

import bangeum.toAgoText
import kotlin.time.Clock
import kotlin.time.Instant

// region message
class Message(val text: String, val sentAt: Instant)

fun line(message: Message, clock: Clock = Clock.System): String =
    "${message.text} · ${message.sentAt.toAgoText(clock = clock)}"
// endregion
