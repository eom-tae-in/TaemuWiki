---
id: "51-04"
title: KDoc과 Dokka
part: "[[51-00_코드_품질_지도]]"
type: concept
level: 2
scope: platform
platforms: [common]
stability: stable
prereq:
  - "[[05-04_오류_메시지와_API_문서_읽기]]"
  - "[[13-03_가시성_변경자와_모듈]]"
related:
  - "[[55-03_라이브러리_문서와_샘플]]"
  - "[[53-02_명시적_API_모드]]"
  - "[[49-01_테스트_기초]]"
aliases: [KDoc 쓰는 법, 문서 주석, documentation comment, Dokka, API 문서 만들기, dokkaGenerate, reportUndocumented]
examples:
  - _examples/quality-lab/handbook/src/main/kotlin/handbook/Discount.kt
  - _examples/quality-lab/handbook/src/test/kotlin/handbook/samples/Samples.kt
  - _examples/quality-lab/handbook/build.gradle.kts
sources:
  - kotlin-docs:kotlin-doc
  - kotlin-docs:coding-conventions
  - kotlin-docs:dokka-gradle
  - kotlin-docs:dokka-migration
  - kotlin-docs:dokka-module-docs
  - jetbrains-blog:kotlinconf26-keynote
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/tooling]
---

# 51-04. KDoc과 Dokka — 문서도 빌드가 확인하게 해요

> **한 줄 요약**: KDoc은 코드 바로 위에 적는 설명이고, Dokka는 그것을 읽기 좋은 HTML로 바꿔요. 끊어진 링크와 빠진 설명은 **빌드가 멈춰서** 알려 줄 수 있어요.

![[51-04_pipe.svg]]

- 첫 문단이 요약이에요. 목록에는 그 문단만 보여요.
- 예제는 `@sample`로 **돌아가는 함수**를 가리켜요. 그래야 낡지 않아요.
- 컴파일러는 KDoc의 잘못을 말해 주지 않아요. Dokka의 경고를 오류로 다뤄요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 남이 쓴 [[05-04_오류_메시지와_API_문서_읽기|API 문서를 읽는 법]]을 배웠어요.
> **이 노트**는 그런 문서를 직접 만들어요.
> **다음**은 이 확인까지 한데 묶는 [[51-05_CI_파이프라인_구성|CI]]예요.
>
> 이 노트의 목표
> 1. 다섯 조각으로 함수 하나를 설명할 수 있어요.
> 2. 문서의 예제를 테스트로 돌릴 수 있어요.
> 3. 적을 것과 적지 않을 것을 가를 수 있어요.
>
> 읽는 시간 약 14분 · 회독 레벨 2

## 1. 왜 필요할까

`discount(4500, 10)`은 10퍼센트를 깎을까요, 10원을 깎을까요? 0.1을 넣어야 할까요? 이름만 봐서는 몰라요. 소스를 열어 계산식을 읽어야 해요.

라이브러리라면 소스가 없을 수도 있어요. 한 줄만 적혀 있었다면 열 사람이 십 분씩 아꼈어요.

## 2. 직관

약 상자에 붙은 설명서와 같아요. 무엇에 쓰는지, 얼마나 먹는지, 언제 먹으면 안 되는지를 적어요. 만드는 법은 안 적어요.

> [!tip] 🧩 비유가 깨지는 지점
> 약의 성분은 안 바뀌지만 코드는 바뀌어요. 설명서를 함께 안 고치면 **틀린 설명**이 돼요. 없는 것보다 나빠요. 그래서 확인할 수 있는 것은 기계에 시켜요.

## 3. 정확한 정의

**KDoc**은 `/**`로 시작하는 주석이에요. 글은 마크다운으로, 꼬리표는 `@`로 적어요. 자바의 Javadoc과 닮았지만 링크를 거는 법이 더 짧아요.

![[51-04_parts.svg]]

**Dokka**는 KDoc을 읽어 문서를 만드는 공식 도구예요. 코틀린과 자바가 섞인 프로젝트도 읽어요.

## 4. 가장 작은 예제

**코드: 요약, 헷갈리는 단위, 예외, 예제를 적었어요.**

```kotlin title="Discount.kt" snippet="_examples/quality-lab/handbook/src/main/kotlin/handbook/Discount.kt#discount"
/**
 * 할인한 가격을 원 단위로 버려서 돌려줘요.
 *
 * [rate]는 퍼센트예요. 여럿이 나눠 낼 때는 [splitBill]을 써요.
 *
 * @throws IllegalArgumentException [rate]가 0부터 100 사이가 아닐 때
 * @sample handbook.samples.discountSample
 */
public fun discount(price: Int, rate: Int): Int {
    require(rate in 0..100) { "할인율은 0부터 100까지예요: $rate" }
    return price * (100 - rate) / 100
}
```

**코드: 예제는 테스트 소스에 있는 진짜 함수예요.**

```kotlin title="Samples.kt" snippet="_examples/quality-lab/handbook/src/test/kotlin/handbook/samples/Samples.kt#sample"
fun discountSample() {
    assertEquals(4_050, discount(price = 4_500, rate = 10))
}
```

**결과: 만들어진 `discount.html`의 글만 옮겼어요.**

```text
할인한 가격을 원 단위로 버려서 돌려줘요.
rate는 퍼센트예요. 여럿이 나눠 낼 때는 splitBill을 써요.

Throws    IllegalArgumentException  rate가 0부터 100 사이가 아닐 때
Samples   assertEquals(4_050, discount(price = 4_500, rate = 10))
```

`rate`와 `splitBill`은 눌러서 갈 수 있는 링크예요.

## 5. 실행 과정 따라가기

**코드: 플러그인 `org.jetbrains.dokka`를 붙이고 이렇게 적었어요.**

```kotlin title="handbook/build.gradle.kts" snippet="_examples/quality-lab/handbook/build.gradle.kts#dokka"
dokka {
    dokkaPublications.html { failOnWarning = true }
    dokkaSourceSets.main {
        includes.from("Module.md")
        samples.from("src/test/kotlin")
        reportUndocumented = true
    }
}
```

이제 문서를 만들어요.

```bash
./gradlew :handbook:dokkaGenerate
```

`build/dokka/html/index.html`이 생겨요. 다음은 일부러 망가뜨려요. `[splitBill]`을 없는 이름으로 바꿨어요.

**결과: 줄까지 알려 주고 멈춰요.**

```text
w: … Couldn't resolve link: [splitTheBill] in …/Discount.kt:7:31
> Failed with warningCount=1 and errorCount=0
```

경고 하나로 멈춘 것은 `failOnWarning` 덕분이에요. 다른 잘못도 하나씩 넣어 봤어요.

![[51-04_gate.svg]]

**결과: 설명이 없는 공개 함수 `tip`을 더했을 때예요.**

```text fragment
w: … Undocumented: handbook/tip/#kotlin.Int/ (jvm)
```

같은 파일을 컴파일만 하면 경고 하나 없이 통과했어요.

## 6. 내부에서는

Dokka는 컴파일러의 분석기로 코드를 읽어요. 그래서 `[이름]`을 **그 자리에서 쓸 수 있는 이름**과 같은 규칙으로 찾아요. import한 것은 짧게, 아니면 `[kotlin.time.Duration]`처럼 길게 적어요.

`@param percent`처럼 매개변수 이름을 틀려도 링크를 못 찾았다고 나와요. 꼬리표의 이름도 링크로 다루기 때문이에요.

> [!note] 🕰️ Dokka 2.1.0부터 — [플러그인 v2로 옮기기](https://kotlinlang.org/docs/dokka-migration.html)
> Gradle 플러그인의 새 방식(v2)이 기본이에요. 지금 문서는 옛 방식을 더는 지원하지 않는다고 해요. 인터넷의 `tasks.dokkaHtml { … }`은 옛 방식이에요. 지금은 맨 바깥의 `dokka { … }`에 적어요. 이 노트는 2.3.1로 돌렸어요.

> [!info] 🖥️ 플랫폼: JS — [2.5.0의 새 기능](https://kotlinlang.org/docs/whatsnew25.html)
> 2.5.0에는 `@JsExport`한 선언의 KDoc을 타입스크립트의 `.d.ts`에 옮겨 적는 옵션 `-Xexport-kdoc`이 생겼어요. 기본은 꺼짐이에요.

## 7. 다른 개념과의 관계

- **[[53-02_명시적_API_모드|명시적 API 모드]]**: 공개한 것이 무엇인지 분명해야 설명할 것도 분명해져요. 예제 모듈은 둘을 함께 켰어요.
- **[[55-03_라이브러리_문서와_샘플|라이브러리 문서]]**: 여러 모듈을 묶고 사이트로 내놓는 일은 그 노트에서 다뤄요.
- **[[22-02_표준_어노테이션|`@Deprecated`]]**: 물러나는 함수는 KDoc 꼬리표가 아니라 어노테이션으로 알려요. 그래야 컴파일러가 경고해요.

## 8. 실전 판단 기준과 대안

![[51-04_write.svg]]

공식 컨벤션은 `@param`과 `@return`을 되도록 쓰지 말고 **문장 속에 `[이름]`으로** 녹이라고 권해요. 설명이 길어 문장에 안 들어갈 때만 꼬리표로 빼요.

**코드: 이름을 되풀이할 뿐인 문서예요. 지우는 편이 나아요.**

```kotlin fragment
/** @param price 가격 @param rate 비율 @return 결과 */
fun discount(price: Int, rate: Int): Int = price * (100 - rate) / 100
```

앱 안에서만 쓰는 함수까지 다 적을 필요는 없어요. 다른 팀이 부르는 모듈과 공개 라이브러리에 `reportUndocumented`를 켜요.

모듈 전체의 소개는 `Module.md`에 적어요. 첫 줄은 `# Module handbook`, 패키지는 `# Package handbook`으로 시작해야 알아봐요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: `check`는 문서를 안 만들어요
> Dokka를 붙여도 `./gradlew check`에는 이어지지 않아요. `failOnWarning`을 켜 놓고도 끊어진 링크가 몇 달을 살아요. 예제 모듈처럼 한 줄로 이어요.

**코드: 문서가 틀리면 `check`도 실패해요.**

```kotlin fragment
tasks.check { dependsOn(tasks.dokkaGenerate) }
```

- **"주석에 예제 코드를 적으면 된다"**: 함수의 이름이 바뀌어도 주석 속 코드는 그대로예요. `@sample`은 컴파일되고, 테스트에서 부르면 답까지 맞춰 봐요.
- **"`index.html`을 열었는데 메뉴가 비었다"**: Dokka의 화면은 웹 서버에서 열어야 제대로 떠요. IntelliJ IDEA에서 브라우저로 열면 서버가 함께 떠요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 문서는 코드를 한 번 더 분석해요. 매번 만들지 말고 CI에서 돌려요.
- **안전성**: Dokka는 표준 라이브러리로 링크를 걸려고 주소 목록을 내려받아요. `failOnWarning`을 켠 채 인터넷이 막히면 문서 탓이 아닌데 실패할 수 있어요. 예제는 `offlineMode`를 켜 뒀어요.
- **유지보수**: Javadoc 모양은 별도 플러그인이고 아직 **알파**예요. 특별한 까닭이 없으면 HTML을 써요.

## 11. 확인 문제

1. KDoc에 `[Duration]`이라고 적었는데 링크가 안 걸려요. 무엇을 볼까요?
2. `/** 사용자를 저장한다. */ fun saveUser(user: User)`에 무엇을 더하면 쓸모가 생길까요?
3. 물러나는 함수에 `@deprecated 새 함수를 쓰세요`라고 적었어요. 무엇이 잘못일까요?
4. 문서의 예제가 실제와 다르다는 제보가 왔어요. 다시 안 그러려면 어떻게 할까요?

> [!example]- 🧩 정답과 해설
> 1. 그 파일에 import가 있는지 봐요. 없으면 `[kotlin.time.Duration]`으로 적어요.
> 2. 코드에 안 보이는 것이에요. 이미 있으면 덮어쓰는지, 언제 예외가 나는지, 저장이 끝난 뒤에 돌아오는지 같은 것이죠.
> 3. KDoc에는 그 꼬리표가 없어요. `@Deprecated("…", ReplaceWith("…"))` 어노테이션을 붙여야 부르는 쪽에 경고가 떠요.
> 4. 예제를 함수로 옮겨 `@sample`로 가리키고, 테스트에서 그 함수를 불러요.

## 12. 핵심 정리

KDoc은 첫 문단에 요약을, 그다음에 이름만으로 모를 단위와 경계를 적어요. 예제는 `@sample`로 진짜 함수를 가리켜요. Dokka의 경고를 오류로 다루고 `check`에 이으면 끊어진 링크와 빠진 설명이 합쳐지기 전에 걸려요. 내용이 맞는지는 여전히 사람이 읽어야 해요.

## 이 개념이 쓰이는 코틀린 노트

- [[55-03_라이브러리_문서와_샘플]] — 여러 모듈의 문서를 묶어 내놓기
- [[53-01_라이브러리_API_가이드라인]] — 공개 API에 적어야 할 것
- [[51-05_CI_파이프라인_구성]] — 문서 확인을 자동으로
