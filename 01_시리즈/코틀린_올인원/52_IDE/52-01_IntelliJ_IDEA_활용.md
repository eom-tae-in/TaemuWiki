---
id: "52-01"
title: IntelliJ IDEA 활용
part: "[[52-00_IDE_지도]]"
type: concept
level: 2
scope: platform
platforms: [jvm, common]
stability: stable
prereq:
  - "[[08-02_JDK와_IDE_준비]]"
  - "[[51-02_정적_분석과_린터]]"
related:
  - "[[40-02_JVM_바이트코드_읽기]]"
  - "[[40-06_자바_프로젝트의_코틀린_전환]]"
  - "[[47-02_K2_컴파일러와_마이그레이션]]"
  - "[[50-01_디버거_기초]]"
  - "[[56-01_코틀린_관용구]]"
aliases: [IDE 리팩터링, refactoring 도구, 인텐션, intention action, 빠른 수정, quick-fix, 바이트코드 창, Show Kotlin Bytecode, 컴파일러 참조 색인, CRI]
examples:
  - _examples/core/src/commonMain/kotlin/core/tooling/QuickFixes.kt
sources:
  - kotlin-docs:kotlin-ide
  - kotlin-docs:whatsnew25
  - idea-docs:refactoring
  - idea-docs:intention-actions
  - idea-docs:code-inspection
  - idea-docs:structural-search
  - jetbrains-blog:idea-2026-2-fixes
  - jetbrains-blog:k1-mode-deprecation
  - repo:idea-kotlin-plugin
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/tooling]
---

# 52-01. IntelliJ IDEA 활용 — 글자가 아니라 뜻을 고치는 편집기예요

> **한 줄 요약**: IDE는 코드를 글자가 아니라 **이어진 이름들**로 읽어요. 그래서 이름을 바꾸고, 코드를 옮기고, 버릇을 고치는 일을 안전하게 대신해요.

![[52-01_meaning.svg]]

- 이름을 바꾸고 옮기는 일은 손이 아니라 **리팩터링 메뉴**로 해요.
- 전구가 뜨면 열어 봐요. 고칠 방법까지 들어 있어요.
- 자동으로 고친 것도 내 코드예요. 고친 뒤 테스트를 돌려요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[08-02_JDK와_IDE_준비|IDE를 설치하고]] 첫 프로그램을 돌렸어요. [[51-02_정적_분석과_린터|IDE 검사]]가 그물의 한 겹이라는 것도 봤어요.
> **이 노트**는 매일 쓰는 네 가지, 곧 이름 바꾸기, 빠른 수정, 찾기, 바이트코드 보기를 익혀요.
> **다음**은 다른 편집기를 쓰는 사람을 위한 [[52-02_Android_Studio와_VS_Code|Android Studio와 VS Code]]예요.
>
> 이 노트의 목표
> 1. 글자 바꾸기와 이름 바꾸기 리팩터링의 차이를 말할 수 있어요.
> 2. 빠른 수정을 믿어도 될 때와 확인이 필요한 때를 가를 수 있어요.
> 3. IDE와 빌드의 말이 다를 때 무엇을 볼지 알아요.
>
> 읽는 시간 약 16분 · 회독 레벨 2

## 1. 왜 필요할까

카페 앱에서 메뉴의 `name`을 `title`로 바꾸기로 했어요. 찾아 바꾸기로 `name`을 모두 `title`로 고쳤더니 손님의 이름, 파일의 이름, 주석까지 바뀌었어요. 하나씩 되돌리다가 저녁이 됐어요.

사람은 `menu.name`과 `guest.name`이 다르다는 것을 알아요. 글자만 보는 찾기는 몰라요. **아는 도구**에 맡겨야 하는 일이에요.

## 2. 직관

학교에 "지우"가 둘 있어요. 한 명이 이름을 "지유"로 바꿨어요. 서류에서 "지우"라는 글자를 모두 고치면 다른 지우까지 바뀌어요. 학생 번호를 따라가면 그 학생의 서류만 고쳐요. IDE는 이름마다 이런 번호표를 붙여 둬요.

> [!tip] 🧩 비유가 깨지는 지점
> 학교는 서류를 다 갖고 있어요. IDE는 **지금 연 프로젝트**의 코드만 봐요. 내 라이브러리를 쓰는 다른 저장소의 코드는 안 바뀌어요.

## 3. 정확한 정의

| 이름 | 무엇인가요 | 언제 보이나요 |
|---|---|---|
| **리팩터링** | 하는 일은 그대로 두고 모양을 바꾸기 | 메뉴나 단축키로 불러요 |
| **검사** | 문제가 될 만한 곳을 찾기 | 밑줄이나 흐린 글자 |
| **인텐션** | 문제는 아니지만 다르게 쓸 수 있는 제안 | 노란 전구 |

검사가 찾은 것을 고쳐 주는 동작은 **빠른 수정**이라고 해요. 오류를 고치는 빠른 수정은 빨간 전구로 보여요.

> [!note] 🕰️ IntelliJ IDEA 2026.2부터 — [K1 모드가 없어졌어요](https://blog.jetbrains.com/idea/2026/07/whats-fixed-intellij-idea-2026-2/)
> 코드를 분석하는 엔진은 컴파일러와 같은 K2예요. 2025.1부터 기본이었고, 옛 K1 모드로 돌아가는 설정은 2026.2에서 사라졌어요. "K2 모드를 켜세요"라는 글은 이제 할 일이 없는 글이에요.

## 4. 가장 작은 예제

**코드: `name`이 네 번 나와요. 메뉴의 것은 몇 개일까요?**

```kotlin title="QuickFixes.kt" snippet="_examples/core/src/commonMain/kotlin/core/tooling/QuickFixes.kt#names"
data class Guest(val name: String)
data class Menu(val name: String, val price: Int)

fun receipt(guest: Guest, menu: Menu): String =
    "${guest.name} 님, ${menu.name} ${menu.price}원"
```

`Menu`의 `name`에 커서를 두고 이름 바꾸기를 불러요. macOS는 `⇧F6`, 윈도와 리눅스는 `Shift+F6`이에요.

**결과: 선언과 쓰는 곳, 두 줄만 바뀌어요.**

```kotlin fragment
data class Menu(val title: String, val price: Int)
"${guest.name} 님, ${menu.title} ${menu.price}원"
```

문자열 안의 `${menu.name}`도 따라왔어요. 글자처럼 보여도 코드니까요.

## 5. 실행 과정 따라가기

이번에는 검사가 찾은 것을 고쳐 봐요.

**코드: 답은 맞지만 군더더기가 셋 있어요.**

```kotlin title="고치기 전" snippet="_examples/core/src/commonMain/kotlin/core/tooling/QuickFixes.kt#draft"
fun lateCount(daysLate: List<Int>): Int {
    var limit = 7
    return daysLate.filter { it > limit }.count()
}

fun firstGuest(names: List<String>): String {
    val first = names.firstOrNull()
    if (first == null) return "없음"
    return first
}
```

![[52-01_engine.svg]]

밑줄 친 곳에 커서를 두고 `⌥⏎`(윈도와 리눅스는 `Alt+Enter`)를 눌러요. 고친 뒤의 모습을 먼저 보여 주고, 골라야 바꿔요.

**코드: 세 번 누른 뒤예요.**

```kotlin title="고친 뒤" snippet="_examples/core/src/commonMain/kotlin/core/tooling/QuickFixes.kt#fixed"
fun lateCount(daysLate: List<Int>): Int {
    val limit = 7
    return daysLate.count { it > limit }
}

fun firstGuest(names: List<String>): String {
    val first = names.firstOrNull() ?: return "없음"
    return first
}
```

| 검사의 이름 | 한 일 |
|---|---|
| Local 'var' is never modified… | 안 바뀌는 `var`를 `val`로 |
| Call chain on collection type can be simplified | `filter`와 `count`를 하나로 |
| If-Null return/break/… foldable to '?:' | `null`이면 끝내는 `if`를 `?:`로 |

두 코드가 같은 답을 내는지는 `QuickFixesTest`로 확인했어요. 빈 목록까지요.

## 6. 내부에서는

### 검사는 300개쯤이고 거의 다 켜져 있어요

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [IntelliJ IDEA 2026.3의 코틀린 플러그인 소스](https://github.com/JetBrains/intellij-community/tree/263/plugins/kotlin)
> 플러그인의 등록 파일을 세어 보니 코틀린 검사가 298개였어요. 세기를 켜진 것만 보면 약한 경고 121개, 경고 112개, 정보 47개예요. 정보는 밑줄 없이 `⌥⏎`를 눌러야 보여요.

이 가운데 컴파일러가 말해 주지 않는 것들이 특히 값져요.

| 검사 | 왜 위험한가요 |
|---|---|
| Suppressed 'CancellationException' | [[62-06_runCatching이_취소를_삼키는_문제\|취소를 삼켜요]] |
| 'runBlocking' inside suspend function | 스레드를 붙잡아요 |
| Suspicious mutable collection in 'MutableStateFlow' | 바꿔도 알림이 안 가요 |
| Array property in data or value class | 내용이 같아도 다르다고 해요 |

### 찾기는 빌드가 도와줘요

> [!note] 🕰️ Kotlin 2.5.0부터 — [컴파일러 참조 색인](https://kotlinlang.org/docs/whatsnew25.html)
> Gradle과 Maven 플러그인이 빌드할 때 "어느 파일이 무엇을 쓰는지"를 적어 둬요. IDEA는 그 기록을 보고 볼 필요가 없는 파일을 건너뛰어요. 찾은 결과는 같고 빨라지기만 해요.

사용처 찾기는 macOS에서 `⌥F7`, 윈도와 리눅스에서 `Alt+F7`이에요. 이 색인은 JVM 컴파일에서만 만들고, CI에서는 기본으로 만들지 않아요. 큰 저장소에서 찾기가 느리면 한 번 빌드해 봐요.

### 바이트코드 창은 연 파일 하나를 따로 번역해요

![[52-01_bytecode.svg]]

`⇧`를 두 번 눌러 `Show Kotlin Bytecode`를 찾으면 옆에 창이 열려요. 인라인, 최적화, 단언, JVM 버전을 창에서 골라요. **Decompile**을 누르면 같은 내용을 자바로 보여 줘요. 읽는 법은 [[40-02_JVM_바이트코드_읽기|바이트코드 읽기]]에 있어요.

이 창은 빌드 스크립트의 옵션이 아니라 창의 선택을 따라요. 성능이나 호환성을 따질 때는 빌드한 `.class`를 `javap`로 열어요.

## 7. 다른 개념과의 관계

- **[[51-02_정적_분석과_린터|린터]]**: IDE 검사는 내 화면에만 떠요. 모두가 지킬 규칙은 린터와 CI로 옮겨요.
- **[[47-02_K2_컴파일러와_마이그레이션|K2 컴파일러]]**: 엔진은 같아도 **버전**은 다를 수 있어요. IDE에는 IDE와 함께 나온 엔진이, 빌드에는 스크립트에 적은 컴파일러가 돌아요.
- **[[40-06_자바_프로젝트의_코틀린_전환|자바를 코틀린으로]]**: `Convert Java to Kotlin`은 파일을 통째로 옮겨요. 결과는 초안이라 사람이 다듬어요.
- **[[50-01_디버거_기초|디버거]]**: 같은 창에서 멈추고 값을 봐요.

## 8. 실전 판단 기준과 대안

**자주 쓰는 리팩터링부터 손에 익혀요.** (2026년 12월 24일, 기본 단축키)

| 하고 싶은 일 | 이름 | macOS | 윈도·리눅스 |
|---|---|---|---|
| 이름을 바꿔요 | Rename | `⇧F6` | `Shift+F6` |
| 몇 줄을 함수로 빼요 | Extract Function | `⌥⌘M` | `Ctrl+Alt+M` |
| 식에 이름을 붙여요 | Introduce Variable | `⌥⌘V` | `Ctrl+Alt+V` |
| 매개변수를 더해요 | Change Signature | `⌘F6` | `Ctrl+F6` |
| 한 번 쓴 것을 합쳐요 | Inline | `⌥⌘N` | `Ctrl+Alt+N` |
| 무엇이 되는지 봐요 | Refactor This | `⌃T` | `Ctrl+Alt+Shift+T` |

외울 것이 많다면 마지막 줄과 `⌥⏎` 두 개면 돼요. 나머지는 거기서 고를 수 있어요.

모양이 정해진 코드를 한꺼번에 찾을 때는 **구조로 찾기**(Edit, Find, Search Structurally)를 써요. 코틀린도 지원해요. 저장소 여럿을 고칠 일이라면 IDE보다 스크립트나 [[53-05_API_단계적_폐기|`@Deprecated`의 `ReplaceWith`]]가 나아요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 빠른 수정이 일하는 순서를 바꿔요
> 긴 컬렉션 연쇄에서 IDE는 시퀀스로 바꾸라고 권해요. 기본값은 다섯 번 이상 이어질 때예요. 답은 같지만 람다가 불리는 **차례**가 달라져요.

두 단계로 줄여서 살펴봐요.

**코드: 거를 때와 붙일 때 기록을 남겨요.**

```kotlin title="고치기 전" snippet="_examples/core/src/commonMain/kotlin/core/tooling/QuickFixes.kt#eager"
fun labels(prices: List<Int>, log: (String) -> Unit): List<String> = prices
    .filter { log("거르기 $it"); it >= 4000 }
    .map { log("붙이기 $it"); "${it}원" }
```

여기에 빠른 수정처럼 `.asSequence()`와 `.toList()`를 넣고 4500, 3000, 6000을 넘겼어요.

![[52-01_order.svg]]

**결과: 남은 기록이에요.**

```text
고치기 전   거르기 4500 · 거르기 3000 · 거르기 6000 · 붙이기 4500 · 붙이기 6000
고친 뒤     거르기 4500 · 붙이기 4500 · 거르기 3000 · 거르기 6000 · 붙이기 6000
```

람다가 값을 계산만 한다면 아무 상관이 없어요. 바깥을 건드리는 람다라면 먼저 그것부터 걷어 내요. 시퀀스가 늘 빠른 것도 아니에요([[18-10_시퀀스와_컬렉션_선택_기준|고르는 기준]]).

- **"이름 바꾸기는 언제나 안전하다"**: `@Serializable` 클래스의 프로퍼티 이름은 JSON의 키이기도 해요. 이름을 바꾸면 저장해 둔 파일을 못 읽어요. `@SerialName`으로 옛 키를 남겨요([[36-03_직렬화_세부_설정|직렬화 세부 설정]]).
- **"빨간 줄이 있으니 빌드도 안 된다"**: 기준은 빌드예요. 빌드가 되는데 빨간 줄이 남으면 Gradle 프로젝트를 다시 불러오고 IDE를 올려요.
- **"전구가 떴으니 고쳐야 한다"**: 노란 전구는 제안이에요. `if`가 더 잘 읽히면 그대로 둬요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 프로젝트를 처음 열면 색인을 만드느라 느려요. 끝날 때까지는 찾기와 리팩터링이 덜 정확할 수 있어요.
- **안전성**: 공개한 라이브러리의 이름을 바꾸면 쓰는 쪽의 코드가 깨져요. 매개변수의 이름도 [[12-02_기본_인자와_이름_있는_인자|이름 붙인 인자]]로 쓰이니 마찬가지예요. 이때는 [[53-05_API_단계적_폐기|단계를 밟아]] 바꿔요.
- **유지보수**: 리팩터링만 담은 커밋을 따로 만들어요. 동작을 바꾼 줄이 이름만 바뀐 수백 줄에 묻히지 않아요.

> [!note]- 🔎 이 노트에서 확인한 방법
> 단축키와 메뉴 이름은 공식 도움말과 2026.3의 소스에서 읽었어요. 코드의 답과 순서는 2.5.0으로 돌려 봤어요. IDE의 화면을 직접 눌러 보며 확인한 것은 아니에요.

## 11. 확인 문제

1. `Guest`의 `name`에서 이름 바꾸기를 하면 4절의 코드는 몇 곳이 바뀔까요?
2. 빠른 수정으로 `.filter { }.count()`를 `.count { }`로 바꿨어요. 답이 달라질 수 있는 람다를 하나 떠올려 보세요.
3. 바이트코드 창에서 본 것과 배포한 파일의 바이트코드가 달라요. 무엇부터 의심할까요?
4. 공개 함수 `order(count: Int)`의 `count`를 `quantity`로 바꿔도 될까요?

> [!example]- 🧩 정답과 해설
> 1. 두 곳이에요. `Guest`의 선언과 `receipt`의 `guest.name`이에요.
> 2. 계산만 하는 람다라면 없어요. 이 경우는 순서도 같아요. 두 코드 모두 거르는 람다를 앞에서부터 한 번씩 불러요. 그래서 이 수정은 마음 놓고 받아도 돼요.
> 3. 창의 선택이에요. 창은 창에서 고른 JVM 버전과 최적화로 번역해요. 빌드 스크립트의 `jvmTarget`이나 옵션과 다를 수 있어요.
> 4. 내 프로젝트 안에서는 IDE가 다 고쳐 줘요. 밖에서 `order(count = 3)`으로 부르던 코드는 깨져요. 공개한 뒤라면 바꾸지 않거나 단계를 밟아요.

## 12. 핵심 정리

IDE는 이름이 가리키는 것을 따라가므로 이름 바꾸기와 옮기기는 리팩터링 메뉴에 맡겨요. 검사와 빠른 수정은 관용구를 익히는 가장 빠른 길이에요. 다만 순서가 바뀌거나 밖에서 쓰는 이름이 걸리면 사람이 판단해요. 화면과 빌드의 말이 다르면 빌드가 기준이에요.

## 이 개념이 쓰이는 코틀린 노트

- [[52-03_IDE의_스크립팅과_노트북_지원]] — IDE 안에서 바로 돌려 보기
- [[56-02_자바식_코드를_코틀린답게]] — 빠른 수정으로 시작하는 다듬기
- [[57-03_코틀린_버전_업그레이드]] — IDE와 컴파일러의 버전을 함께 올리기
