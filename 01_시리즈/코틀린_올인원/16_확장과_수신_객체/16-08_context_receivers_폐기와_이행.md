---
id: "16-08"
title: context receivers 폐기와 이행
part: "[[16-00_확장과_수신_객체_지도]]"
type: concept
level: 3
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[16-07_컨텍스트_매개변수]]"
related:
  - "[[07-04_코틀린이_진화하는_방식]]"
  - "[[57-03_코틀린_버전_업그레이드]]"
aliases: [context receivers, 컨텍스트 수신 객체, context receiver 이행]
examples:
  - _examples/core/src/commonMain/kotlin/core/extensions/ContextParameters.kt
  - _examples/core/src/compileErrors/kotlin/core/extensions/ContextParameterRules.kt
sources:
  - kotlin-docs:whatsnew1620
  - kotlin-docs:whatsnew2020
  - kotlin-docs:whatsnew22
  - kotlin-docs:whatsnew2320
  - kotlin-docs:context-parameters
  - keep:context-parameters
  - jetbrains-blog:context-parameters-2025
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/extensions]
---

# 16-08. context receivers 폐기와 이행 — 이름 없는 문맥이 사라진 까닭

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[16-07_컨텍스트_매개변수|컨텍스트 매개변수]]의 지금 모양을 배웠어요.
> **이 노트**는 그 앞에 있다가 사라진 실험 기능 **context receivers**의 이야기예요. 옛 코드나 글에서 만났을 때 고치는 방법을 다뤄요.
> **다음**은 확장을 언제 만들지 정하는 [[16-09_확장_함수_API_설계|확장 함수 API 설계]]예요.
>
> 이 노트의 목표
> 1. `context(Logger)`와 `context(logger: Logger)`가 다른 기능이라는 것을 알아봐요.
> 2. 옛 코드를 새 문법으로 바꿀 수 있어요.
> 3. 실험 기능을 쓸 때 치르는 값을 예로 말할 수 있어요.
>
> 읽는 시간 약 12분 · 회독 레벨 3

> [!note]- 🕰️ 지금은 없는 기능이에요 (1.6.20부터 2.3.20 전까지) — [2.3.20의 변경](https://kotlinlang.org/docs/whatsnew2320.html)
> context receivers는 1.6.20에 시제품으로 들어왔고 2.3.20부터 지원하지 않아요. 새 코드를 쓰는 사람은 이 노트를 건너뛰어도 괜찮아요.

## 1. 왜 필요할까

2022년에서 2024년 사이의 글에서 이런 코드를 만나요.

```kotlin fragment
context(LoggingContext)          // 이름이 없어요
fun startBusinessOperation() { log.info("시작") }
```

2.5.0에서는 컴파일되지 않아요.

```kotlin title="ContextParameterRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/extensions/ContextParameterRules.kt#receivers-syntax"
context(Logger) // ❌ 컴파일 오류(CONTEXT_PARAMETER_WITHOUT_NAME)
fun old(menu: String) = println(menu)
```

오류는 이름만 붙이라고 하지만, 이름을 붙이면 본문의 `log.info`도 고쳐야 해요. 왜 그런지 알아야 제대로 고쳐요.

## 2. 직관

옛 방식은 회의실에 들어가면 화이트보드가 **내 몸에 붙는** 것이었어요. 손을 뻗을 필요 없이 바로 쓸 수 있지만, 둘 셋이 붙으면 어느 손이 어느 것인지 헷갈려요. 새 방식은 화이트보드가 **벽에 걸려** 있고 이름표가 있어요. 쓸 때 이름을 불러야 해요.

## 3. 정확한 정의

| | context receivers (사라짐) | 컨텍스트 매개변수 (지금) |
|---|---|---|
| 선언 | `context(Logger)` | `context(logger: Logger)` |
| 본문에서 | `add("…")` 바로 부름 | `logger.add("…")` 이름으로 부름 |
| 값 자체를 꺼내기 | `this@Logger` | `logger` 또는 `contextOf<Logger>()` |
| 클래스에 붙이기 | 됐어요 | 안 돼요 |
| 컴파일 옵션 | `-Xcontext-receivers` | 2.4.0부터 필요 없음 |

> [!quote] 📜 명세 — [KEEP · 이전 제안에서 바뀐 점](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0367-context-parameters.md)
> 이름 있는 컨텍스트 매개변수를 도입하고 context receivers를 없앴어요. `this@Type` 문법 대신 `contextOf<A>()`를 두었고, 생성자의 문맥과 클래스의 문맥도 뺐어요.

> [!tip] 🧩 비유가 깨지는 지점
> 문맥을 **찾는 방법**은 크게 달라지지 않았어요. 둘 다 부르는 곳에서 타입으로 찾아요. 달라진 것은 **안에서 보이는 모양**이에요.

## 4. 가장 작은 예제

옛 코드를 옮긴 모습이에요.

```kotlin title="ContextParameters.kt" snippet="_examples/core/src/commonMain/kotlin/core/extensions/ContextParameters.kt#migrated"
context(logger: Logger)
fun startBusiness() {
    logger.add("영업 시작")
}

class Cashier(private val logger: Logger) {
    fun open() = context(logger) { startBusiness() }
}
```

이름을 붙이고, 본문에서 그 이름을 거쳤어요. 부르는 쪽은 `with(logger) { startBusiness() }`였다면 그대로 둬도 돌아가요. 암시적 수신 객체도 문맥으로 쳐 주거든요. 새로 쓴다면 `context(logger) { }`가 "수신 객체로 삼으려는 것이 아니다"라는 뜻을 잘 보여 줘요.

## 5. 실행 과정 따라가기

**어떻게 사라졌는지 시간 순서로 봐요.**

| 버전 | 있었던 일 |
|---|---|
| 1.6.20 | JVM 전용 시제품으로 등장. 옵션을 켜면 운영에 쓸 수 없는 시험판 결과물이 나왔어요 ([문서](https://kotlinlang.org/docs/whatsnew1620.html)) |
| 2.0.20 | 이 방향으로 가지 않기로 발표. 쓰면 경고가 나와요 ([문서](https://kotlinlang.org/docs/whatsnew2020.html)) |
| 2.2.0 | 컨텍스트 매개변수 미리보기. 옛 문법을 알아보고 고치도록 도와줘요 ([문서](https://kotlinlang.org/docs/whatsnew22.html)) |
| 2.3.20 | context receivers 지원 종료 |
| 2.4.0 | 컨텍스트 매개변수가 안정 기능 |

**고치는 순서예요.**

1. 옛 옵션 `-Xcontext-receivers`를 지워요. 2.4.21에서 켜 두면 `Experimental context receivers are superseded by context parameters.`라는 오류가 나고, 2.5.0은 옵션이 없어졌다는 경고(`It has no effect.`)를 내고 무시해요.
2. 선언에 이름을 붙여요. `context(Logger)`를 `context(logger: Logger)`로요.
3. 본문에서 문맥의 멤버를 부르던 곳에 이름을 붙여요. `add(…)`를 `logger.add(…)`로요.
4. `this@Logger`는 `logger`로 바꿔요.
5. 클래스에 붙은 `context(…)`는 손으로 다시 설계해요. 다음 절이에요.

고칠 곳이 많으면 IntelliJ IDEA의 빠른 수정이 2~4를 도와줘요. JetBrains는 [이행 안내 글](https://blog.jetbrains.com/kotlin/2025/04/update-on-context-parameters/)에서 이 방법을 설명했어요. 옛 문법을 알아보는 2.2에서 먼저 옮긴 다음 버전을 올리면 편해요.

## 6. 내부에서는

클래스에 붙은 문맥은 짝이 되는 새 문법이 없어요. KEEP은 두 길을 보여 줘요. 언제 정해지는 값인지로 골라요.

| 옛 뜻 | 바꿀 모양 |
|---|---|
| 객체가 사는 동안 하나 | 생성자 매개변수. `class Cashier(private val logger: Logger)` |
| 부를 때마다 다를 수 있음 | 멤버 함수에 `context(logger: Logger)` |

위의 `Cashier`가 첫째 길이에요. 생성자로 받고, 필요한 곳에서 `context(logger) { }`로 문맥에 놓았어요.

## 7. 다른 개념과의 관계

- **[[07-05_안정성_단계와_opt-in|안정성 단계]]**: 실험 기능은 언제든 바뀌거나 사라질 수 있다는 말의 실제 사례예요.
- **[[07-04_코틀린이_진화하는_방식|KEEP]]**: 왜 바꿨는지가 제안 문서에 남아 있어요.

## 8. 실전 판단 기준과 대안

| 상황 | 선택 |
|---|---|
| 문맥 하나, 이름이 안 겹침 | 컨텍스트 매개변수로 옮기기 |
| 문맥의 멤버를 수십 번 부르는 DSL | 확장 함수(`fun Logger.…`)나 수신 객체 지정 람다 |
| 두 곳에서만 부르는 함수 | 보통 매개변수로 풀기 |
| 아직 2.0~2.1에 묶여 있음 | 보통 매개변수나 확장으로 풀기. 두 버전 모두에서 돌아가요 |

## 9. 흔한 오해와 실패 사례

**오해 1 — "이름만 바뀐 같은 기능이다."** 본문의 뜻이 달라요. 이름을 붙이는 순간 멤버가 바로 보이지 않아요.

> [!warning] ⚠️ 함정
> **이름만 붙이고 컴파일된다고 안심하면 안 돼요.** 본문의 `log(…)`가 이름을 안 붙였는데도 컴파일된다면, 문맥의 것이 아니라 **바깥의 같은 이름 함수**로 이어졌을 수 있어요. 예를 들어 최상위 `log` 함수가 있으면 조용히 그쪽이 불려요. 고친 함수마다 멤버 앞에 이름이 있는지 봐요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 문맥이 첫 인자로 건네지는 것은 같아서, 옮긴다고 느려질 것은 없어요.
- **안전성**: 공개 라이브러리라면 옮긴 뒤 바이너리 호환성 검사를 돌려 시그니처를 확인해요([[54-02_바이너리_호환성을_깨는_변경|54-02]]).
- **유지보수**: 실험 기능을 쓰기로 했다면, 쓰는 곳을 한 모듈에 모으고 "안 되면 무엇으로 바꿀지"를 적어 둬요. 이 기능은 1.6.20에 들어와 2.3.20에서 사라졌어요.

## 11. 확인 문제

1. `context(Clock) fun now() = millis()`를 새 문법으로 고쳐 보세요. `millis`는 `Clock`의 멤버예요.
2. `context(Db) class UserRepository { fun all() = query("…") }`는 어떻게 바꿀까요?
3. 옛 코드의 부르는 쪽 `with(clock) { now() }`는 고쳐야 할까요?

> [!example]- 🧩 정답과 해설
> 1. `context(clock: Clock) fun now() = clock.millis()`예요.
> 2. 저장소가 사는 동안 데이터베이스가 하나라면 `class UserRepository(private val db: Db) { fun all() = db.query("…") }`예요. 부를 때마다 다른 연결이 필요하면 `all`에 `context(db: Db)`를 붙여요.
> 3. 안 고쳐도 돌아가요. `with`가 만든 암시적 수신 객체도 문맥으로 찾아져요.

## 12. 핵심 정리

context receivers는 이름 없는 문맥이 본문의 수신 객체가 되는 실험 기능이었고, 2.3.20부터 지원하지 않아요. 지금의 컨텍스트 매개변수는 이름이 있고, 멤버를 그 이름으로 불러요. 옮길 때는 옵션을 지우고, 이름을 붙이고, 본문의 멤버 앞에 이름을 붙여요. 클래스에 붙은 문맥은 생성자나 멤버 함수의 문맥으로 다시 설계해요. 실험 기능은 이렇게 사라질 수 있으니 한곳에 모아 써요.

## 이 개념이 쓰이는 코틀린 노트

- [[57-03_코틀린_버전_업그레이드]] — 버전을 올릴 때의 점검
- [[53-05_API_단계적_폐기]] — 기능을 없애는 순서
