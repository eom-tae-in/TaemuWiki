// 노트: 36-03_직렬화_세부_설정 — 부를 때마다 Json을 새로 만들면 느리다
package ser.errors

import kotlinx.serialization.json.Json

// region every-time
fun tagsOf(text: String): List<String> =
    Json { ignoreUnknownKeys = true }.decodeFromString(text) // ⚠️ 컴파일 경고(JSON_FORMAT_REDUNDANT)
// endregion
