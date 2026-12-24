package phone

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.Lifecycle.Event
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

// 노트: 59-01. Activity 자리에 서는 화면. 수명 주기와 ViewModel 보관함은 진짜 라이브러리의 것이다.
open class Screen : LifecycleOwner, ViewModelStoreOwner {
    private val registry = LifecycleRegistry.createUnsafe(this)
    override val lifecycle: Lifecycle get() = registry
    final override lateinit var viewModelStore: ViewModelStore
        private set

    open fun onCreate(saved: Map<String, String>?) = Unit
    open fun onSave(): Map<String, String> = emptyMap()

    internal fun attach(store: ViewModelStore) { viewModelStore = store }
    internal fun send(vararg events: Event) = events.forEach(registry::handleLifecycleEvent)
}

// 안드로이드 시스템이 화면에 하는 일을 흉내 낸다.
class Phone<S : Screen>(private val newScreen: () -> S) {
    private var store = ViewModelStore()
    private var saved: Map<String, String>? = null
    lateinit var screen: S
        private set

    fun open() {
        screen = newScreen()
        screen.attach(store)
        screen.onCreate(saved)
        screen.send(Event.ON_CREATE, Event.ON_START, Event.ON_RESUME)
    }

    fun leave() {
        screen.send(Event.ON_PAUSE, Event.ON_STOP)
        saved = screen.onSave()
    }

    fun comeBack() = screen.send(Event.ON_START, Event.ON_RESUME)

    // region endings
    fun rotate() {
        leave()
        screen.send(Event.ON_DESTROY)
        open()                      // store와 saved를 새 화면에 건넨다
    }

    fun back() {
        leave()
        screen.send(Event.ON_DESTROY)
        store.clear()
        saved = null
    }

    fun killProcess() {
        store = ViewModelStore()    // 콜백 없이 메모리만 사라진다
    }
    // endregion
}
