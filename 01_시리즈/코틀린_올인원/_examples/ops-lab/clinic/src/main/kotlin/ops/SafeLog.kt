package ops

// region secret
@JvmInline
value class Secret(val value: String) {
    override fun toString() = "***"
}

data class Payment(val orderId: Long, val card: Secret, val price: Int)
// endregion
