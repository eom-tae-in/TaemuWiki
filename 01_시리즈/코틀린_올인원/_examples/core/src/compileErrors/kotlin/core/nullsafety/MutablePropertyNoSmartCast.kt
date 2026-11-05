// 컴파일되지 않아야 하는 예제. "// ❌ 컴파일 오류(진단)" 표시가 붙은 줄에서만, 그 진단으로 실패해야 한다.
// 노트: 11-04_스마트_캐스트 §9
package core.nullsafety.errors

class Profile(var nickname: String?)

// region mutable-property
fun greeting(profile: Profile): String {
    if (profile.nickname != null) {
        // 검사와 사용 사이에 다른 코드가 nickname을 바꿀 수 있다
        return profile.nickname.uppercase() // ❌ 컴파일 오류(SMARTCAST_IMPOSSIBLE)
    }
    return "안녕하세요"
}
// endregion
