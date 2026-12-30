// 노트: 10-07_타입_별칭(typealias)
package core.types.errors

// region alias-rules
fun localAlias() {
    typealias Names = List<String> // ❌ 컴파일 오류(UNSUPPORTED_FEATURE)
}

class Tree<Node> {
    typealias Path = List<Node> // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}

private class Hidden

typealias Exposed = Hidden // ❌ 컴파일 오류(EXPOSED_TYPEALIAS_EXPANDED_TYPE)
// endregion
