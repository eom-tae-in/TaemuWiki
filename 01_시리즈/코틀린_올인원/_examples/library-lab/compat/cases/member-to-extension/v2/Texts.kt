class AgoFormat(val limit: Int)

fun AgoFormat.describe(): String = "${limit}분까지 방금 전"
