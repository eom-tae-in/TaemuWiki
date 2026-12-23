// 노트: 21-04_DSL_설계와_실제_사례
package core.dsl

// region use
val api: Routes = routes {
    get("/health") { "ok" }
    route("/books") {
        get { "책 목록" }
        post { "책 등록" }
        get("/{id}") { "책 ${path("id")}" }
    }
}
// endregion

// region scope
@DslMarker
annotation class RoutesDsl

@RoutesDsl
class RouteScope internal constructor(private val prefix: String, private val table: RouteTable) {
    fun get(path: String = "", handler: RequestScope.() -> String) = table.add("GET", prefix, path, handler)

    fun post(path: String = "", handler: RequestScope.() -> String) = table.add("POST", prefix, path, handler)

    fun route(path: String, block: RouteScope.() -> Unit) = RouteScope(prefix + path, table).block()
}
// endregion

// region table
internal class RouteTable {
    val handlers = linkedMapOf<String, RequestScope.() -> String>()

    fun add(method: String, prefix: String, path: String, handler: RequestScope.() -> String) {
        require(path.isEmpty() || path.startsWith("/")) { "경로는 /로 시작해요: \"$path\"" }
        val key = "$method $prefix$path"
        require(key !in handlers) { "같은 경로가 두 번 있어요: $key" }
        handlers[key] = handler
    }
}
// endregion

// region request
@RoutesDsl
class RequestScope internal constructor(private val values: Map<String, String>) {
    fun path(name: String): String = requireNotNull(values[name]) {
        "경로에 {$name}이 없어요. 있는 이름: ${values.keys}"
    }
}
// endregion

// region result
class Routes internal constructor(private val table: Map<String, RequestScope.() -> String>) {
    fun handle(method: String, path: String): String? {
        for ((key, handler) in table) {
            val values = match(key, "$method $path") ?: continue
            return RequestScope(values).handler()
        }
        return null
    }
}

fun routes(block: RouteScope.() -> Unit): Routes {
    val table = RouteTable()
    RouteScope("", table).block()
    require(table.handlers.isNotEmpty()) { "경로가 하나도 없어요" }
    return Routes(table.handlers.toMap())
}
// endregion

private fun match(pattern: String, actual: String): Map<String, String>? {
    val expected = pattern.split("/")
    val given = actual.split("/")
    if (expected.size != given.size) return null
    val values = mutableMapOf<String, String>()
    for ((want, have) in expected.zip(given)) {
        if (want.startsWith("{")) values[want.trim('{', '}')] = have else if (want != have) return null
    }
    return values
}
