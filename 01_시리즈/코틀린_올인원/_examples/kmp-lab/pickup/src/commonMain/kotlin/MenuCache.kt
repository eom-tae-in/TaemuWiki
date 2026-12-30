// region cache
interface MenuCache {
    fun read(): String?
    fun write(text: String)
}

class MemoryMenuCache : MenuCache {
    private var text: String? = null
    override fun read(): String? = text
    override fun write(text: String) { this.text = text }
}
// endregion
