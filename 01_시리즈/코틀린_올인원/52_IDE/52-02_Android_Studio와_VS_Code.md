---
id: "52-02"
title: Android Studio와 VS Code
part: "[[52-00_IDE_지도]]"
type: concept
level: 2
scope: platform
platforms: [jvm, android, common]
stability: alpha
prereq:
  - "[[08-02_JDK와_IDE_준비]]"
  - "[[52-01_IntelliJ_IDEA_활용]]"
related:
  - "[[07-05_안정성_단계와_opt-in]]"
  - "[[07-06_코틀린_플랫폼_개요]]"
  - "[[45-01_멀티플랫폼_프로젝트_구성]]"
  - "[[18-12_문자열_처리와_정규식]]"
aliases: [VS Code 코틀린, Visual Studio Code, 언어 서버, LSP, Language Server Protocol, kotlin-lsp, Kotlin by JetBrains, Java and Kotlin by IntelliJ IDEA, Cursor 코틀린, Neovim 코틀린]
examples:
  - _examples/core/src/commonMain/kotlin/core/tooling/LanguageServer.kt
sources:
  - kotlin-docs:kotlin-ide
  - kotlin-docs:kotlin-lsp
  - kmp-docs:recommended-ides
  - android-docs:studio-intro
  - android-docs:studio-releases
  - repo:kotlin-lsp
  - repo:kotlin-lsp-releases
  - repo:fwcd-kotlin-language-server
  - jetbrains-blog:vscode-alpha
  - jetbrains-blog:idea-goes-lsp
  - jetbrains-blog:idea-lsp-1-0
  - jetbrains-blog:kmp-swift-ide-end
  - idea-docs:java-kotlin-vscode
  - lsp-spec:3-17
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/tooling]
---

# 52-02. Android Studio와 VS Code — 편집기는 화면이고, 코틀린을 아는 것은 뒤의 서버예요

> **한 줄 요약**: 편집기는 글을 보여 주고, 코틀린의 뜻은 뒤에서 도는 **언어 서버**가 풀어요. 그래서 편집기보다 그 뒤의 것이 **어떤 상태인지**를 보고 골라요.

![[52-02_server.svg]]

- 안드로이드 앱은 Android Studio, 나머지는 IntelliJ IDEA가 기본이에요.
- VS Code의 공식 확장은 **둘**이에요. 하나는 무료인 알파, 하나는 유료인 정식이에요.
- 도구의 상태는 빨리 바뀌어요. 고르기 전에 날짜를 봐요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[52-01_IntelliJ_IDEA_활용|IntelliJ IDEA]]가 뜻을 아는 편집기라는 것을 봤어요.
> **이 노트**는 다른 화면에서도 같은 도움을 받는 원리와, 2026년 12월의 선택지를 정리해요.
> **다음**은 IDE 안에서 바로 돌려 보는 [[52-03_IDE의_스크립팅과_노트북_지원|스크래치와 노트북]]이에요.
>
> 이 노트의 목표
> 1. 편집기와 언어 서버가 나눠 맡은 일을 말할 수 있어요.
> 2. 이름이 비슷한 두 VS Code 확장을 구별할 수 있어요.
> 3. 내 상황에 맞는 도구를 까닭과 함께 고를 수 있어요.
>
> 읽는 시간 약 14분 · 회독 레벨 2

## 1. 왜 필요할까

팀원이 VS Code에서 코틀린을 쓰려고 확장을 검색했어요. "Kotlin"이 들어간 것이 여럿 나와요. 가장 위의 것을 깔았더니 새 문법에 빨간 줄이 생겨요. 다른 것을 깔았더니 30일 뒤에 구독하라고 해요.

무엇이 다른지 알려면 확장이 무슨 일을 하는지부터 봐야 해요.

## 2. 직관

외국 식당에서 통역을 부르는 것과 같아요. 손님은 메뉴판을 가리키고, 통역은 뜻을 알려 주고, 손님이 그대로 주문해요. 통역은 식당의 의자나 조명을 몰라요. 손님은 외국어를 몰라요.

> [!tip] 🧩 비유가 깨지는 지점
> 통역은 물어볼 때만 말해요. 언어 서버는 글자를 칠 때마다 먼저 말을 걸어요. 빨간 줄이 저절로 생기는 까닭이에요.

## 3. 정확한 정의

- **언어 서버**: 한 언어를 아는 프로그램이에요. 화면 없이 뒤에서 돌며 자동 완성, 오류, 이름 바꾸기를 계산해요.
- **LSP(Language Server Protocol)**: 편집기와 언어 서버가 주고받는 글의 형식을 정한 약속이에요.

LSP를 아는 편집기라면 어느 언어 서버와도 이야기할 수 있어요. 코틀린의 공식 언어 서버는 IntelliJ IDEA의 코틀린 플러그인을 바탕으로 만들어요.

| 도구 | 코틀린을 아는 부분 | 상태 (2026년 12월 24일) |
|---|---|---|
| IntelliJ IDEA | 안에 들어 있어요 | 공식 |
| Android Studio | 안에 들어 있어요 | 공식. IDEA를 바탕으로 해요 |
| VS Code와 그 친척 | 확장이 언어 서버를 데려와요 | 공식 확장 둘 |
| 그 밖의 편집기 | 언어 서버를 직접 이어요 | 서버는 공식, 잇는 부분은 저마다 |

## 4. 가장 작은 예제

편집기와 서버가 주고받는 것은 결국 글이에요. 약속은 간단해요. **길이를 적고, 빈 줄을 두고, JSON을 보내요.**

**코드: JSON을 LSP의 편지 봉투에 담아요.**

```kotlin title="LanguageServer.kt" snippet="_examples/core/src/commonMain/kotlin/core/tooling/LanguageServer.kt#frame"
fun frame(json: String): ByteArray {
    val body = json.encodeToByteArray()
    return "Content-Length: ${body.size}\r\n\r\n".encodeToByteArray() + body
}
```

**코드: 이름을 "맛"으로 바꿔 달라는 요청이에요. 자리와 번호는 뺐어요.**

```json
{"method":"textDocument/rename","params":{"newName":"맛"}}
```

**결과: 이렇게 나가요.**

```text
Content-Length: 59

{"method":"textDocument/rename","params":{"newName":"맛"}}
```

JSON은 57글자예요. 그런데 59라고 적혔어요. "맛"은 글자로는 하나지만 UTF-8로는 세 바이트이기 때문이에요. 약속은 **바이트 수**를 적으라고 해요. 글자 수를 적으면 받는 쪽은 마지막 `}}`를 못 읽어요.

## 5. 실행 과정 따라가기

이름 바꾸기를 끝까지 따라가 봐요.

![[52-02_rename.svg]]

서버의 답은 완성된 파일이 아니에요. "몇째 줄, 몇째 칸부터 몇째 칸까지를 이 글로"라는 **고칠 자리의 목록**이에요.

**코드: 편집기가 목록대로 글을 고쳐요.**

```kotlin title="LanguageServer.kt" snippet="_examples/core/src/commonMain/kotlin/core/tooling/LanguageServer.kt#edit"
data class TextEdit(
    val line: Int, val start: Int, val end: Int,
    val newText: String,
)

fun applyEdits(source: String, edits: List<TextEdit>): String {
    val lines = source.lines().toMutableList()
    for (edit in edits.sortedByDescending { it.start }) {
        val line = lines[edit.line]
        lines[edit.line] = line.replaceRange(edit.start, edit.end, edit.newText)
    }
    return lines.joinToString("\n")
}
```

왜 뒤에서부터(`sortedByDescending`) 고칠까요? 자리는 **고치기 전의 글**을 기준으로 적혀 있어요. 앞에서부터 고치면 뒤의 자리가 밀려요.

**결과: `menu.name + menu.price`의 `menu` 둘을 `drink`로 바꿨어요.**

```text
뒤에서부터   drink.name + drink.price
앞에서부터   drink.name +drinku.price
```

## 6. 내부에서는

> [!quote] 📜 명세 — [Language Server Protocol 3.17](https://microsoft.github.io/language-server-protocol/specifications/lsp/3.17/specification/)
> 줄과 칸은 0부터 세요. 칸은 기본으로 UTF-16의 단위로 세는데, 코틀린의 `String.length`와 같은 방식이에요. 그래서 🍰 하나를 두 칸으로 봐요. 3.17부터는 편집기와 서버가 UTF-8로 세자고 정할 수도 있어요.

이 약속 덕분에 서버 하나를 여러 편집기가 나눠 써요. 사람만 쓰는 것도 아니에요. 코딩 에이전트가 언어 서버를 직접 불러 이름을 찾기도 해요. 디버거에는 DAP라는 짝꿍 약속이 따로 있어요.

IntelliJ IDEA와 Android Studio는 이런 약속을 거치지 않고 같은 프로그램 안에서 바로 물어봐요. 그래서 할 수 있는 일이 더 많아요. 공식 문서도 가장 좋은 개발 경험은 이 둘이라고 적어요.

## 7. 다른 개념과의 관계

- **[[07-05_안정성_단계와_opt-in|안정성 단계]]**: 알파는 "써도 되지만 바뀔 수 있다"예요. 편집기는 결과물에 남지 않으니 라이브러리의 알파보다 부담이 작아요.
- **[[08-02_JDK와_IDE_준비|IDE와 컴파일러]]**: 확장이 빨간 줄을 그어도 기준은 빌드예요.
- **[[18-12_문자열_처리와_정규식|문자열 처리]]**: 글자 수와 바이트 수의 차이가 여기서도 버그가 돼요.
- **[[60-08_Compose_미리보기와_Hot_Reload|화면 미리 보기]]**: 두 IDE에서 쓸 수 있는 기능이에요.

## 8. 실전 판단 기준과 대안

![[52-02_choose.svg]]

**Android Studio**는 IntelliJ IDEA에 에뮬레이터, 화면 도구, 안드로이드 전용 검사를 더한 IDE예요. 지금 안정판은 Rabbit 3(2026.2.3)이에요. 멀티플랫폼도 두 IDE가 모두 지원해요. 새 기능이 같은 날 나오지는 않을 수 있어요.

> [!info] 🖥️ 플랫폼: Native(iOS) — [스위프트 지원 종료 안내](https://blog.jetbrains.com/kotlin/2026/10/discontinuing-swift-language-ide-support-in-the-kotlin-multiplatform-plugin/)
> Kotlin Multiplatform 플러그인은 IntelliJ IDEA 2026.3과 Android Studio Rabbit 2부터 스위프트 편집을 돕지 않아요. iOS 앱을 돌리고 코틀린 쪽을 디버깅하는 일은 그대로 돼요. 스위프트 코드는 Xcode에서 써요.

**VS Code**라면 둘 가운데 하나를 골라요.

![[52-02_two.svg]]

| | Kotlin by JetBrains | Java and Kotlin by IntelliJ IDEA |
|---|---|---|
| 마켓플레이스 ID | `JetBrains.kotlin-server` | `JetBrains.intellij-server` |
| 빌드 도구 | Gradle, Maven | Gradle, Maven, Bazel |
| 자바 코드 | 코틀린 프로젝트가 대상 | 자바와 섞인 프로젝트까지 |
| 그 밖에 | 저장소는 Apache 2.0, 서버의 일부는 비공개 | 스프링 분석, 테스트 커버리지 |

> [!warning] 🧪 Alpha · Kotlin by JetBrains 0.0.245 — [Kotlin Language Server](https://kotlinlang.org/docs/kotlin-lsp.html)
> 공식 문서는 멀티플랫폼 지원이 개발 중이라고 하고, [저장소의 변경 기록](https://github.com/Kotlin/kotlin-lsp/blob/main/RELEASES.md)에는 KMP Gradle 프로젝트를 불러오는 기능이 이미 들어갔어요. 문서가 뒤따라오는 중이니, 멀티플랫폼이라면 직접 열어 보고 정해요. 안드로이드 Gradle 플러그인 지원은 실험적이에요.

Neovim처럼 다른 편집기를 쓴다면 `kotlin-lsp`라는 명령을 설치해 편집기의 LSP 설정에 이어요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 확장을 둘 다 켜요
> 같은 언어를 돕는 확장이 둘이면 제안과 빨간 줄이 두 번씩 나오거나 서로 다른 말을 해요. "Java and Kotlin"을 쓸 때는 Red Hat과 Oracle의 자바 확장도 끄라고 JetBrains가 권해요. 하나를 고르고 나머지는 꺼요.

- **"오래된 확장이니 믿을 만하다"**: `fwcd`라는 이름의 확장은 오래전부터 검색에 나오던 커뮤니티 것이에요. [저장소의 안내](https://github.com/fwcd/kotlin-language-server)에는 공식 언어 서버가 나왔으니 사용 중단으로 봐도 된다고 적혀 있어요.
- **"정식판이니 최신 코틀린을 안다"**: "Java and Kotlin"의 [도움말](https://www.jetbrains.com/help/intellij-vscode/About-instance.html)에는 12월 17일에도 코틀린 2.4까지 적혀 있어요. 2.5를 쓴다면 체험 기간에 먼저 확인해요.
- **"VS Code에서는 코틀린을 실행할 수 없다"**: 이제 두 확장 모두 실행, 디버깅, 테스트를 지원해요.
- **"옛 확장을 업데이트하면 된다"**: 무료 확장은 ID가 `jetbrains.kotlin`에서 `jetbrains.kotlin-server`로 바뀌었어요. 옛것이 남아 있으면 새것이 제대로 켜지지 않아요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 언어 서버도 프로젝트를 색인해요. 가벼운 편집기를 골라도 뒤에서 도는 JVM은 가볍지 않아요.
- **안전성**: 확장은 내 파일을 읽고 프로그램을 실행해요. 이름이 같아도 만든 곳이 다를 수 있으니 ID를 확인해요. 모르는 저장소를 열 때는 신뢰 여부를 묻는 창에서 멈춰 생각해요.
- **유지보수**: 팀원마다 편집기가 달라도 결과는 같아야 해요. 모양은 [[51-03_코드_포매팅|포매터]]가, 검사는 [[51-05_CI_파이프라인_구성|CI]]가 정하게 해요.

> [!note]- 🔎 이 노트에서 확인한 방법
> 봉투와 고칠 자리의 예제는 2.5.0으로 돌려 봤어요. 도구의 상태와 값은 공식 문서, 발표 글, 저장소에서 읽었어요. 확장을 설치해 써 본 것은 아니에요.

## 11. 확인 문제

1. LSP를 아는 새 편집기가 나왔어요. 코틀린 지원을 처음부터 만들어야 할까요?
2. `{"text":"라테"}`를 보내요. `Content-Length`에는 얼마를 적을까요?
3. 자바와 코틀린이 섞인 회사 프로젝트를 VS Code에서 열려고 해요. 무엇을 보고 고를까요?
4. 서버가 준 고칠 자리 둘이 서로 다른 줄에 있어요. 순서가 중요할까요?

> [!example]- 🧩 정답과 해설
> 1. 아니에요. 공식 언어 서버를 이으면 돼요. LSP가 있는 까닭이에요.
> 2. 17이에요. 글자는 13개인데 "라"와 "테"가 저마다 세 바이트라 4가 더해져요.
> 3. 섞인 프로젝트를 돕는 것은 "Java and Kotlin"이에요. 값(구독)과 지원하는 코틀린 버전을 확인해요. 이미 IntelliJ IDEA를 쓸 수 있다면 그쪽이 기능이 더 많아요.
> 4. 줄이 다르면 서로 밀지 않아요. 같은 줄이거나, 줄 수를 바꾸는 고침이 섞이면 뒤에서부터 해요.

## 12. 핵심 정리

편집기와 코틀린 지식은 LSP라는 약속으로 나뉘어 있어요. 안드로이드는 Android Studio, 나머지는 IntelliJ IDEA가 기본이고, VS Code에는 무료 알파와 유료 정식 확장이 있어요. 상태와 값은 자주 바뀌니 날짜를 보고, 어떤 편집기를 쓰든 기준은 빌드와 CI로 맞춰요.

## 이 개념이 쓰이는 코틀린 노트

- [[45-03_iOS_앱_연동]] — Xcode와 함께 일하기
- [[51-05_CI_파이프라인_구성]] — 편집기가 달라도 같은 결과
- [[60-01_Compose_Multiplatform_개요와_안정성]] — 화면을 만드는 도구
