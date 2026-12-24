---
id: "07-05"
title: 안정성 단계와 opt-in
part: "[[07-00_코틀린_소개_지도]]"
type: concept
level: 1
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[07-04_코틀린이_진화하는_방식]]"
related:
  - "[[08-07_공식_문서_찾아_읽기]]"
  - "[[22-02_표준_어노테이션]]"
  - "[[38-07_공식_라이브러리_목록과_안정성]]"
  - "[[47-03_컴파일러_옵션과_진단_메시지]]"
aliases: [안정성 단계, stability level, 실험적, Experimental, Alpha, Beta, Stable, opt-in, 옵트인, RequiresOptIn, OptIn, 미리보기 기능, preview feature]
examples:
  - _examples/core/src/commonMain/kotlin/core/intro/OptInApi.kt
  - _examples/core/src/compileErrors/kotlin/core/intro/MissingOptIn.kt
sources:
  - kotlin-docs:components-stability
  - kotlin-docs:opt-in-requirements
  - kotlin-docs:language-features-and-proposals
  - kotlin-docs:evolution-principles
  - kotlin-docs:whatsnew25
  - kotlin-api:kotlin.RequiresOptIn
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/intro]
---

# 07-05. 안정성 단계와 opt-in — "써도 되나?"에 답하는 법

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[07-04_코틀린이_진화하는_방식|코틀린이 진화하는 방식]]에서 새 기능이 미리보기를 거쳐 안정이 되는 길을 봤어요.
> **이 노트**는 그 길 위에 있는 기능을 만났을 때 쓰는 노트예요. 단계마다 무엇을 약속하는지, 그리고 아직 바뀔 수 있는 것을 쓰겠다고 **동의하는 방법**(opt-in)을 다뤄요. 이 시리즈가 노트에 붙이는 안정성 표시도 여기서 설명해요.
> **다음**은 [[07-06_코틀린_플랫폼_개요|코틀린 플랫폼 개요]]에서 같은 코드가 여러 플랫폼에서 어떻게 도는지 봐요.
>
> 이 노트의 목표
> 1. Experimental, Alpha, Beta, Stable이 각각 무엇을 약속하는지 말할 수 있어요.
> 2. `This declaration needs opt-in` 같은 오류를 만났을 때 받아들일지, 전파할지, 쓰지 않을지 고를 수 있어요.
> 3. 언어 기능의 컴파일러 옵션과 API의 `@OptIn`이 다른 것임을 설명할 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 1

## 1. 왜 필요할까

블로그에서 멋진 함수를 발견해 붙여 넣었더니 빨간 줄이 그어져요. 메시지에는 "실험 중"이라는 말과 함께 `@OptIn`을 붙이라는 안내가 있어요. IDE가 버튼까지 보여 줘요. 누르면 오류가 사라져요.

그런데 방금 **무엇에 동의한 걸까요?**

모르고 누르면 몇 달 뒤 라이브러리를 올렸을 때 그 함수가 이름이 바뀌었거나 사라져 있을 수 있어요. 그렇다고 "실험"이라고 적힌 것을 모두 피하면, 거의 완성된 편리한 기능까지 놓쳐요. 필요한 것은 겁내는 것도 무시하는 것도 아니라, **얼마나 바뀔 수 있는지 읽고 정하는 것**이에요.

## 2. 직관

빵집의 진열대를 떠올려 봐요.

- **시식대**: 새로 만들어 본 빵이에요. 내일은 맛이 다르거나 없을 수도 있어요. 맛보는 것은 좋지만, 이 빵으로 결혼식 답례품을 주문하면 안 돼요.
- **신제품 칸**: 팔기로 거의 정했고 조리법도 다듬는 중이에요. 바뀌면 미리 알려 줘요.
- **정식 메뉴**: 내년에도 같은 이름, 같은 맛이에요. 단체 주문을 해도 돼요.

그리고 시식대 앞에는 **"시식용이에요. 알고 드시는 분만"** 이라고 적힌 동의서가 있어요. 서명해야 집을 수 있어요. 코틀린의 `@OptIn`이 그 서명이에요.

## 3. 정확한 정의

**안정성 단계(stability level)** 는 어떤 기능이나 구성 요소가 **얼마나 빨리 바뀔 수 있고, 쓰는 사람이 얼마나 위험을 떠안는지**를 나타내요.

> [!quote] 📜 명세 — [공식 문서 · 구성 요소의 안정성](https://kotlinlang.org/docs/components-stability.html)
> 단계는 Experimental, Alpha, Beta, Stable 넷이고, 앞의 셋을 묶어 "안정 이전(pre-stable)"이라고 불러요. 단계는 언제 안정이 될지나 그때까지 얼마나 바뀔지를 말해 주지 않아요. 지금 얼마나 빠르게 바뀌는지와 업데이트할 때의 위험만 말해요.

| 단계 | 공식 문서의 뜻을 풀면 | 바뀔 수 있나 | 빵집에서는 |
|---|---|---|---|
| **Experimental**(실험적) | 연습용 프로젝트에서만 써 보세요 | 언제든 바뀌거나 사라질 수 있어요 | 시식대 |
| **Alpha**(알파) | 제품으로 만들지 확인하고 있어요 | 깨지는 변경이 예상돼요 | 이름표가 붙은 시식대 |
| **Beta**(베타) | 써도 돼요. 옮기는 수고를 줄이려 애쓸게요 | 바뀔 수 있지만 미리 경고해요 | 신제품 칸 |
| **Stable**(안정) | 가장 보수적인 곳에서도 쓰세요 | 엄격한 하위 호환 규칙을 따라요 | 정식 메뉴 |

**단계는 부품마다 따로** 붙어요. 안정된 컴파일러 안에도 실험적인 기능이 있고, 안정된 라이브러리 안에도 실험적인 함수가 있어요. "코틀린은 안정적인가요?"보다 "**이 기능**은 안정인가요?"가 맞는 질문이에요.

**opt-in**은 "바뀔 수 있음을 알고 쓰겠다"고 코드에 적는 일이에요. 두 어노테이션이 짝을 이뤄요.

- `@RequiresOptIn`: 만드는 쪽이 써요. "이것을 쓰려면 동의가 필요하다"는 **표식 어노테이션**을 만들어요.
- `@OptIn`: 쓰는 쪽이 써요. 어떤 표식에 동의하는지 적어요.

> [!tip] 🧩 비유가 깨지는 지점
> 시식용 빵은 먹고 나면 끝이지만, 실험 기능은 코드에 **남아요.** 동의한 순간이 아니라 **나중에 버전을 올릴 때** 값을 치러요. 또 opt-in이 붙은 것이 다 실험 중인 것은 아니에요. 잘못 쓰기 쉬워서 주의하라고 붙인 표식도 있어요. 코루틴의 `GlobalScope`에 붙은 `@DelicateCoroutinesApi`가 그래요.

## 4. 가장 작은 예제

책 추천 함수를 만드는 라이브러리를 떠올려 봐요. 추천 방식이 아직 정해지지 않아서 표식을 하나 만들고 함수에 붙였어요.

```kotlin title="OptInApi.kt" snippet="_examples/core/src/commonMain/kotlin/core/intro/OptInApi.kt#marker"
@RequiresOptIn(message = "추천 기능은 실험 중이에요. 이름과 동작이 예고 없이 바뀔 수 있어요.")
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
annotation class ExperimentalRecommendation

@ExperimentalRecommendation
fun recommend(history: List<String>): String? =
    history.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key   // 가장 많이 본 것
```

- `@RequiresOptIn(message = …)`이 붙은 어노테이션 클래스가 **표식**이에요. 메시지는 동의 없이 쓰려는 사람에게 보여요.
- `recommend`에 표식을 붙였으니, 이제 이 함수는 동의해야 부를 수 있어요.

동의하지 않고 부르면 컴파일되지 않아요.

```kotlin title="MissingOptIn.kt" snippet="_examples/core/src/compileErrors/kotlin/core/intro/MissingOptIn.kt#missing-opt-in"
val a = recommend(listOf("만화")) // ❌ 컴파일 오류(OPT_IN_USAGE_ERROR)
val b = recommendOr(listOf("만화"), default = "소설") // ❌ 컴파일 오류(OPT_IN_USAGE_ERROR)
val c = homeMessage(listOf("만화"))      // 안에서 받아들였으므로 표시가 필요 없다
```

오류 메시지는 표식에 적은 그 문장이에요. `추천 기능은 실험 중이에요. 이름과 동작이 예고 없이 바뀔 수 있어요.` 마지막 줄이 되는 이유는 다음 절에서 봐요.

## 5. 실행 과정 따라가기

동의하는 방법은 두 가지이고, 뜻이 많이 달라요.

**받아들이기.** 내 함수 안에서만 쓰고 책임도 내가 져요.

```kotlin title="OptInApi.kt" snippet="_examples/core/src/commonMain/kotlin/core/intro/OptInApi.kt#opt-in"
/** 받아들이기: 여기서만 쓰고, 이 함수를 부르는 쪽에는 알리지 않는다. */
@OptIn(ExperimentalRecommendation::class)
fun homeMessage(history: List<String>): String =
    recommend(history)?.let { "$it 어때요?" } ?: "아직 추천할 것이 없어요"
```

**전파하기.** 내 함수에도 같은 표식을 붙여요. 내 함수를 쓰는 사람도 동의해야 해요.

```kotlin title="OptInApi.kt" snippet="_examples/core/src/commonMain/kotlin/core/intro/OptInApi.kt#propagate"
/** 전파하기: 이 함수를 쓰는 쪽도 실험 기능임을 알고 동의해야 한다. */
@ExperimentalRecommendation
fun recommendOr(history: List<String>, default: String): String =
    recommend(history) ?: default
```

부르는 쪽에서 무슨 일이 생기는지 따라가 봐요.

| 부르는 코드 | 그 함수에 붙은 것 | 컴파일러의 판단 |
|---|---|---|
| `recommend(…)` | 표식 | 동의가 없으니 오류 |
| `recommendOr(…)` | 표식(전파) | 동의가 없으니 오류 |
| `homeMessage(…)` | `@OptIn`(받아들임) | 통과. 안에서 실험 기능을 쓰는지 **알 수 없어요** |

표의 마지막 줄이 받아들이기의 장점이자 위험이에요. 쓰는 사람은 편하지만, 실험 기능에 기대고 있다는 사실이 숨어요. 그래서 **내 앱 안**에서는 받아들이고, **남이 쓰는 라이브러리**에서는 전파하는 것이 기본이에요.

## 6. 내부에서는

**검사는 컴파일할 때만 일어나요.** `@OptIn`은 프로그램의 동작을 바꾸지 않아요. 붙인다고 기능이 켜지거나 느려지지 않고, 붙이지 않으면 실행이 아니라 **컴파일**이 멈춰요. 그러니 오류를 없앴다고 실험 기능이 안정된 것도 아니에요.

**표식에는 규칙이 있어요**([공식 문서](https://kotlinlang.org/docs/opt-in-requirements.html)).

- 매개변수를 가질 수 없어요.
- 컴파일된 파일에 남아야 해요(`BINARY` 또는 `RUNTIME`). 다른 모듈이 라이브러리를 쓸 때도 검사해야 하니까요. 예제에 `@Retention(AnnotationRetention.BINARY)`가 있는 이유예요.
- 엄격함을 고를 수 있어요. 기본은 `ERROR`(동의 필수)이고, `WARNING`으로 하면 경고만 나와요.

**동의하는 범위**도 고를 수 있어요.

| 범위 | 적는 방법 | 어울리는 때 |
|---|---|---|
| 함수·클래스 하나 | `@OptIn(표식::class)` | 기본 선택. 어디서 쓰는지 보여요 |
| 파일 하나 | 파일 맨 위에 `@file:OptIn(표식::class)` | 한 파일에서 여러 번 쓸 때 |
| 모듈 전체 | Gradle의 `compilerOptions { optIn.add("표식의 전체 이름") }` | 그 라이브러리를 온 곳에서 쓸 때 |

**언어 기능은 방법이 달라요.** 새 문법에는 어노테이션을 붙일 자리가 없으니 **컴파일러 옵션**으로 켜요. 2.4.0에 실험 기능으로 들어온 컬렉션 리터럴을 2.5.0에서 옵션 없이 쓰면 이런 메시지가 나와요.

```text
e: …/Main.kt:2:32 The feature "collection literals" is experimental and should be enabled explicitly.
This can be done by supplying the compiler argument '-Xcollection-literals', but note that no stability guarantees are provided.
```

메시지가 켜는 방법과 위험(안정성을 보장하지 않음)을 함께 알려 줘요. `-Xcollection-literals`를 더하면 `val colors: List<String> = ["빨강", "파랑"]`이 컴파일되고 `[빨강, 파랑]`이 출력돼요. **`-X`로 시작하는 옵션**은 옵션 자체도 바뀔 수 있다는 표시예요.

반대로 이미 안정된 문법인데 안 된다면 **언어 버전**이 낮은 거예요. 이때는 `The feature … is only available since language version 2.5`처럼 나와요. 켜는 것이 아니라 버전을 올려야 해요([[07-04_코틀린이_진화하는_방식|앞 노트]] 6절).

## 7. 다른 개념과의 관계

- **[[07-04_코틀린이_진화하는_방식|코틀린이 진화하는 방식]]**: `@Deprecated`는 **떠나는** 것을, `@RequiresOptIn`은 **들어오는** 것을 표시해요. 방향이 반대인 짝이에요.
- **[[22-02_표준_어노테이션|표준 어노테이션]]**: 어노테이션으로서의 `@OptIn`과 `@SubclassOptInRequired`를 다뤄요.
- **[[38-07_공식_라이브러리_목록과_안정성|공식 라이브러리 목록과 안정성]]**: 공식 라이브러리마다 지금 어느 단계인지 정리해요. 라이브러리의 단계는 언어 버전과 따로 움직여요.
- **23번 파트**: 아직 실험 중인 언어 기능을 모아 뒀어요. [[23-01_컬렉션_리터럴|컬렉션 리터럴]]부터 시작해요.

**이 시리즈의 표시.** 노트에서 이런 상자를 만나면 이렇게 읽어요.

| 표시 | 뜻 | 읽는 법 |
|---|---|---|
| 📜 명세 | 어느 플랫폼에서나 언어가 보장해요 | 믿고 기대도 돼요 |
| 🖥️ 플랫폼 | 적힌 플랫폼에서만 그래요 | 다른 플랫폼에서는 확인해요 |
| ⚙️ 구현 세부 | 지금 버전이 그렇게 만들어졌어요 | 이해에만 쓰고 기대지 않아요 |
| 🧪 실험적 · 🅱️ 베타 | 아직 바뀔 수 있어요 | 적힌 버전과 지금 버전을 비교해요 |
| ⚠️ 폐기 · ⚰️ 제거 | 떠나고 있거나 떠났어요 | 옛 코드를 읽을 때만 필요해요 |

앞의 세 줄이 왜 나뉘는지는 [[07-06_코틀린_플랫폼_개요|코틀린 플랫폼 개요]]에서 다뤄요.

## 8. 실전 판단 기준과 대안

| 상황 | Experimental | Alpha | Beta | Stable |
|---|---|---|---|---|
| 혼자 하는 연습 | 마음껏 | 마음껏 | 마음껏 | 마음껏 |
| 회사 서비스의 핵심 | 쓰지 않아요 | 쓰지 않아요 | 감싸서 써요 | 써요 |
| 회사 서비스의 바꾸기 쉬운 곳 | 되도록 피해요 | 감싸서 써요 | 써요 | 써요 |
| 남이 쓰는 라이브러리의 공개 API | 쓰지 않아요 | 쓰지 않아요 | 표식을 전파해요 | 써요 |

**"감싸서 쓴다"** 는 실험 기능을 부르는 곳을 함수 하나로 모으는 거예요. 앞의 `homeMessage`처럼요. 나중에 이름이 바뀌면 그 함수 하나만 고치면 돼요. 앱 곳곳에서 직접 부르면 고칠 곳이 수십 군데가 돼요.

**동의하기 전에 물어볼 세 가지**

1. **안정된 방법이 이미 있나요?** 조금 길더라도 같은 일을 할 수 있으면 그것을 써요.
2. **바뀌면 몇 군데를 고쳐야 하나요?** 한 군데면 부담이 작아요.
3. **지금은 어느 단계인가요?** 글이 쓰인 뒤에 안정이 됐을 수 있어요. 공식 [언어 기능 목록](https://kotlinlang.org/docs/kotlin-language-features-and-proposals.html)과 [구성 요소의 안정성](https://kotlinlang.org/docs/components-stability.html)에서 확인해요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`@OptIn`을 붙이면 기능이 켜진다."** 켜는 것이 아니라 **동의하는** 것이에요. 함수는 처음부터 있었고, 컴파일러가 "알고 쓰는 거죠?"라고 물은 거예요.

**오해 2 — "Beta면 곧 Stable이 된다."** 단계는 시간표가 아니에요. 몇 년째 베타인 것도 있어요. 공식 표에서 JVM용 `kotlin-reflect`는 지금도 베타예요.

**오해 3 — "실험적이면 버그투성이다."** 단계는 **품질**이 아니라 **바뀔 가능성**을 말해요. 잘 돌아가지만 이름이 바뀔지 모르는 것도 실험적이에요.

**오해 4 — "한번 확인했으니 계속 그렇다."** 단계는 바뀌어요. Kotlin/Wasm은 2.4.21까지 베타였고 2.5.0부터 안정이에요. 그래서 이 시리즈는 단계를 적을 때 **버전을 함께** 적어요.

> [!warning] ⚠️ 함정
> **모듈 전체에 opt-in을 걸면 경고등을 떼어 낸 것과 같아요.** 오류가 귀찮아서 Gradle에 `optIn.add(…)`를 넣으면 그 표식이 붙은 것은 어디서 쓰든 조용해져요. 나중에 동료가 실험 함수를 새로 써도 아무도 몰라요. 여러 표식을 한꺼번에 넣는 것은 더 위험해요. 함수 단위로 시작하고, 넓힐 때는 표식을 하나씩, 이유와 함께 넣어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: opt-in은 컴파일할 때의 검사라 실행 속도에는 영향이 없어요. 실험 기능 자체의 성능은 별개이고 버전마다 달라질 수 있어요.
- **안전성**: 실험 기능으로 만든 **데이터**를 조심해요. 코드는 고치면 되지만, 실험적인 형식으로 저장한 파일은 형식이 바뀌면 못 읽게 될 수 있어요.
- **유지보수**: 코틀린이나 라이브러리를 올릴 때 `@OptIn`을 검색해 봐요. 안정이 된 기능의 `@OptIn`은 지울 수 있고, 남은 목록은 "다음에 깨질 수 있는 곳" 목록이 돼요. 라이브러리를 만든다면, 안정이 된 뒤에도 표식 클래스는 남겨 두고 `@Deprecated`를 붙여요. 바로 지우면 `@OptIn`에 그 이름을 적은 사람들의 코드가 깨져요.

## 11. 확인 문제

1. "이 라이브러리는 Beta라서 다음 버전에서 안정이 될 거예요"라는 말에서 틀린 부분은 무엇일까요?
2. 팀 여러 곳에서 쓰는 공용 모듈에 `recommend`를 부르는 함수를 만들어요. `@OptIn`과 표식 전파 중 무엇을 고를까요?
3. 다음 두 메시지를 만났을 때 해야 할 일은 각각 무엇일까요?
   - ⓐ `The feature "collection literals" is experimental and should be enabled explicitly.`
   - ⓑ `The feature "when guards" is only available since language version 2.2`
4. 2년 전 글이 "context parameters는 실험 기능이라 운영에 쓰지 마세요"라고 해요. 어떻게 확인할까요?

> [!example]- 🧩 정답과 해설
> 1. **언제 안정이 될지는 단계로 알 수 없어요.** Beta는 "써도 되고, 바뀌면 미리 경고하겠다"는 뜻이지 일정이 아니에요.
> 2. 공용 모듈은 남이 쓰는 라이브러리와 비슷하니 **전파**가 기본이에요. 쓰는 팀이 바뀔 수 있음을 알아야 하니까요. 다만 함수 안에서만 쓰고, 바뀌어도 겉모양을 그대로 유지할 자신이 있으면 받아들이고 문서에 적어도 돼요.
> 3. ⓐ 실험 기능이니 **쓸지 먼저 정해요.** 쓰기로 하면 `-Xcollection-literals`를 켜요. ⓑ 이미 안정된 기능인데 언어 버전이 낮으니 **언어 버전을 올려요.** 켜는 옵션을 찾을 일이 아니에요.
> 4. 공식 언어 기능 목록에서 지금 상태를 봐요. 컨텍스트 매개변수는 2.2.0에 미리보기로 들어와 **2.4.0에서 안정**이 됐어요. 우리 프로젝트가 2.4.0 이상이면 그 조언은 지난 이야기예요.

## 12. 핵심 정리

안정성 단계는 Experimental, Alpha, Beta, Stable이고, 품질이나 일정이 아니라 **얼마나 바뀔 수 있는지**를 말해요. 바뀔 수 있는 API는 표식 어노테이션(`@RequiresOptIn`)이 붙어 있고, 쓰려면 `@OptIn`으로 받아들이거나 내 함수에도 표식을 붙여 전파해요. 실험적인 **문법**은 어노테이션이 아니라 `-X…` 컴파일러 옵션으로 켜고, 안정된 문법이 안 된다면 언어 버전을 올려요. 내 앱에서는 부르는 곳을 한 함수로 모아 받아들이고, 남이 쓰는 코드에서는 전파해요. 단계는 버전마다 바뀌니, 글의 날짜를 보고 공식 표에서 지금 상태를 확인해요.

## 이 개념이 쓰이는 코틀린 노트

- [[16-07_컨텍스트_매개변수]] — 미리보기에서 안정이 된 언어 기능
- [[22-02_표준_어노테이션]] — `@OptIn`과 `@SubclassOptInRequired`
- [[23-01_컬렉션_리터럴]] — 컴파일러 옵션으로 켜는 실험 문법
- [[35-05_API_레퍼런스의_버전·플랫폼_표기]] — API 문서에서 단계 읽기
- [[38-07_공식_라이브러리_목록과_안정성]] — 라이브러리별 현재 단계
- [[99-09_기능_안정성_표]] — 기능마다 지금 단계
