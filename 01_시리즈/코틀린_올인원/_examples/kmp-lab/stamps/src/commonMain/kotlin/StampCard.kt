package com.example.stamps

// region card
public class StampCard(public val goal: Int) {
    public var count: Int = 0
        private set

    public fun stamp(): String {
        count += 1
        return if (count % goal == 0) "$platformName: 한 잔 무료예요" else "$platformName: ${goal - count % goal}번 남았어요"
    }
}

internal expect val platformName: String
// endregion
