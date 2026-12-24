package lab.menu

// region copied
const val SHOP = "콩다방"

inline fun withLog(action: () -> Unit) {
    print("[기록] ")
    action()
}
// endregion
