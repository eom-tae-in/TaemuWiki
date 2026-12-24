---
id: "40-99"
title: Kotlin JVM과 자바 상호운용 복습
part: "[[40-00_Kotlin_JVM과_자바_상호운용_지도]]"
type: review
level: 2
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[40-01_JVM_기초]]"
  - "[[40-04_코틀린에서_자바_호출하기]]"
  - "[[40-05_자바에서_코틀린_호출하기]]"
  - "[[40-07_JVM_메모리와_GC]]"
related:
  - "[[46-04_Kotlin_Gradle_플러그인(KGP)]]"
  - "[[99-03_자바-코틀린_대응표]]"
aliases: [코틀린 JVM 정리, 자바 상호운용 정리, 재고 장부]
examples:
  - _examples/java-interop/src/main/java/interop/review/OldStock.java
  - _examples/java-interop/src/main/kotlin/interop/review/Stock.kt
  - _examples/java-interop/src/main/java/interop/review/Counter.java
  - _examples/java-interop/src/test/kotlin/interop/StockTest.kt
sources:
  - kotlin-docs:java-interop
  - kotlin-docs:java-to-kotlin-interop
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/jvm]
---

# 40-99. Kotlin JVM과 자바 상호운용 복습

> **한 줄 요약**: 코틀린은 JVM이 읽는 **같은 파일**이 되니 자바와 서로 부를 수 있고, 조심할 곳은 코드의 안쪽이 아니라 둘이 만나는 **경계**예요.

![[40-99_map.svg]]

- 자바에서 온 값은 `null`일 수 있다고 보고, 들어오는 자리에서 정해요.
- 자바에 내보낼 것은 자바 코드로 한 번 불러 봐요.
- 느리다는 말을 들으면 고치기 전에 재요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 40 파트의 열 편으로 코틀린이 JVM에서 어떤 모습으로 사는지 봤어요.
> **이 노트**는 새로운 내용 없이, 옛 자바 코드를 코틀린으로 감싸고 그것을 다시 자바가 부르는 프로그램 하나에 모아 봐요.
> **다음**은 이 파일을 만드는 쪽, 컴파일러의 속을 보는 [[47-01_컴파일러_단계_개요|컴파일러 단계 개요]]예요.
>
> 이 노트의 목표
> 1. 자바와 만나는 경계에서 할 일을 순서대로 말할 수 있어요.
> 2. JVM에서 나는 오류의 이름만 보고 원인을 짚을 수 있어요.
> 3. 느린 프로그램을 받았을 때 첫 세 걸음을 정할 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 2

## 1. 한 문장씩 떠올리기

오른쪽을 가리고 먼저 말해 봐요.

| 노트 | 한 문장 |
|---|---|
| [[40-01_JVM_기초\|40-01 JVM 기초]] | 처음 쓸 때 읽고, 자주 쓰면 번역해요 |
| [[40-02_JVM_바이트코드_읽기\|40-02 바이트코드]] | 쟁반에 올리고 꺼내는 짧은 명령들이에요 |
| [[40-03_코틀린_구성_요소와_JVM_표현\|40-03 JVM 표현]] | 코틀린에만 있는 것은 클래스와 정적 메서드로 풀려요 |
| [[40-04_코틀린에서_자바_호출하기\|40-04 자바 부르기]] | 자바에서 온 타입은 `null`인지 알 수 없어요 |
| [[40-05_자바에서_코틀린_호출하기\|40-05 자바에서 부르기]] | `@Jvm…`으로 자바에 보이는 모양을 다듬어요 |
| [[40-06_자바_프로젝트의_코틀린_전환\|40-06 전환]] | 테스트로 붙잡아 두고 한 파일씩 옮겨요 |
| [[40-07_JVM_메모리와_GC\|40-07 메모리]] | 버린 것은 싸고 쥐고 있는 것이 비싸요 |
| [[40-08_JVM_성능_분석과_벤치마크\|40-08 성능]] | 기록으로 찾고, 벤치마크로 견줘요 |
| [[40-09_jvmTarget과_툴체인\|40-09 jvmTarget]] | 파일의 모양과 보이는 함수는 따로 정해져요 |
| [[40-10_JVM_백엔드_코드_생성(심화)\|40-10 코드 생성]] | 어떻게 할지를 실행할 때로 미뤄요 |

## 2. 서로 이어지는 규칙

**컴파일러가 아는 것은 경계까지예요.** `null` 여부, 던지는 예외, 읽기 전용인지 아닌지는 자바로 넘어가면 사라지거나 흐려져요. 그래서 경계에서 한 번 더 정해 줘요.

**숫자는 셋이에요.** 보이는 함수, 파일의 버전, 실행하는 JVM. 오류가 나면 셋 중 무엇이 어긋났는지부터 봐요.

**처음과 나중이 달라요.** 클래스 읽기, 번역, `invokedynamic`의 준비는 다 처음 한 번에 몰려요. 켠 직후의 숫자로 판단하지 않아요.

## 3. 퀴즈

**퀴즈 1 — 오류 이름 맞히기.** 어떤 일이 있었을까요?

1. `UnsupportedClassVersionError`
2. 특정 단추를 누를 때만 `NoSuchMethodError`
3. `StackOverflowError`
4. `ExceptionInInitializerError`

**퀴즈 2 — 자바에서 부르기.** 자바에서 어떻게 불러야 할까요? 더 편하게 하려면 무엇을 붙일까요?

```kotlin fragment
object Tax { fun of(price: Int, rate: Int = 10): Int = price * rate / 100 }
```

**퀴즈 3 — 고르기.** 어느 도구를 먼저 켤까요?

1. 메모리가 하루에 100MB씩 늘어요.
2. 주문 화면이 갑자기 3초 걸려요.
3. 정렬 함수를 두 가지로 짰는데 무엇이 나은지 모르겠어요.

**퀴즈 4 — 틀린 말 찾기.** 어느 것이 틀렸을까요?

1. "`jvmTarget`을 17로 낮추면 JDK 21의 함수를 못 쓰게 막아 줘요."
2. "`map`과 `filter`는 중간 목록을 만들어요."
3. "`const val`을 바꾸면 쓰는 쪽도 다시 컴파일해야 해요."

> [!example]- 🧩 정답과 해설
> 1. ① 실행하는 JVM보다 높은 버전으로 컴파일했어요. ② 새 JDK의 함수를 옛 JVM에서 불렀거나, 라이브러리의 모양이 바뀌었어요. ③ 끝나지 않는 재귀예요. ④ 최상위 `val`이나 `object`를 준비하다가 예외가 났어요. ([[40-09_jvmTarget과_툴체인|40-09]], [[40-01_JVM_기초|40-01]], [[40-10_JVM_백엔드_코드_생성(심화)|40-10]])
> 2. `Tax.INSTANCE.of(1000, 10)`이에요. `@JvmStatic`을 붙이면 `Tax.of(…)`, `@JvmOverloads`를 붙이면 둘째 인자를 뺄 수 있어요. ([[40-05_자바에서_코틀린_호출하기|40-05]])
> 3. ① `GC.class_histogram`을 두 번 세고 힙 덤프. ② JFR. 바깥 호출의 시간도 함께 봐요. ③ 벤치마크. ([[40-08_JVM_성능_분석과_벤치마크|40-08]])
> 4. 첫째 문장이에요. 막아 주는 것은 툴체인이나 `-Xjdk-release`예요. ([[40-09_jvmTarget과_툴체인|40-09]])

## 4. 한 프로그램으로 모아 보기

카페의 재고 장부예요. 오래된 자바 클래스는 그대로 두고 코틀린으로 감쌌어요. 새로 짠 자바 코드도 그것을 불러요.

![[40-99_borders.svg]]

**코드: 옛 자바 코드예요. 없는 메뉴를 찾으면 `null`이에요.**

```java title="OldStock.java" snippet="_examples/java-interop/src/main/java/interop/review/OldStock.java#old"
public class OldStock {
    private final Map<String, Integer> counts = new HashMap<>();

    public void put(String menu, int count) { counts.put(menu, count); }

    public Integer find(String menu) { return counts.get(menu); }

    public List<String> menus() { return List.copyOf(counts.keySet()); }
}
```

**코드: 코틀린이 감싼 클래스예요. 옛 클래스를 안에 숨겨요.**

```kotlin title="Stock.kt" snippet="_examples/java-interop/src/main/kotlin/interop/review/Stock.kt#stock"
class Stock(private val old: OldStock) {
    fun countOf(menu: String): Int = old.find(menu) ?: 0

    @JvmOverloads
    fun runningOut(low: Int = 0): List<String> = old.menus().filter { countOf(it) <= low }.sorted()
```

**코드: 같은 클래스의 `companion`이 글을 읽어 장부를 만들어요.**

```kotlin title="Stock.kt" snippet="_examples/java-interop/src/main/kotlin/interop/review/Stock.kt#load"
companion object {
    const val MAX = 99

    @JvmStatic
    @Throws(IOException::class)
    fun load(lines: List<String>): Stock {
        val old = OldStock()
        for (line in lines) {
            val count = line.substringAfter(' ').toIntOrNull() ?: throw IOException("못 읽은 줄: $line")
            old.put(line.substringBefore(' '), count.coerceAtMost(MAX))
        }
        return Stock(old)
    }
}
```

**코드: 새 자바 코드가 `Stock`을 불러요.**

```java title="Counter.java" snippet="_examples/java-interop/src/main/java/interop/review/Counter.java#counter"
public static String morning(List<String> lines) {
    try {
        Stock stock = Stock.load(lines);
        return "다 떨어짐 " + stock.runningOut() + ", 곧 떨어짐 " + stock.runningOut(3);
    } catch (IOException problem) {
        return problem.getMessage();
    }
}
```

**결과: `라떼 3`, `모카 0`, `차 20`을 넣었어요.**

```text fragment
다 떨어짐 [모카], 곧 떨어짐 [라떼, 모카]
```

다섯 가지를 짚어 봐요.

- **`?: 0`**: `find`가 `null`을 줄 수 있어요. 들어오는 자리에서 `0`으로 정하니 뒤의 코드는 `null`을 몰라도 돼요.
- **`@JvmOverloads`**: 자바에는 기본값이 없어요. 이것이 `runningOut()`을 하나 더 만들어 줘요.
- **`@JvmStatic`**: 자바가 `Stock.Companion.load(…)` 대신 `Stock.load(…)`로 불러요.
- **`@Throws`**: 이것이 없으면 자바의 `catch (IOException …)`이 컴파일되지 않아요.
- **`old`는 `private`**: 옛 클래스를 밖에 보이지 않으니, 나중에 지워도 아무도 몰라요.

고쳐 볼 곳도 있어요. `runningOut`은 메뉴마다 `countOf`로 다시 찾아요. 메뉴가 백만 개라면 느릴까요? 짐작하지 말고 [[40-08_JVM_성능_분석과_벤치마크|재 보고]] 정해요.

## 5. 스스로 확인하기

- [ ] 자바 메서드가 돌려준 값을 받을 때 `null`을 어디서 정할지 말할 수 있어요.
- [ ] 코틀린 함수가 자바에서 어떤 이름과 인자로 보일지 그려 볼 수 있어요.
- [ ] GC 기록 한 줄을 읽고 새는지 아닌지 말할 수 있어요.
- [ ] 라이브러리의 `jvmTarget`을 까닭과 함께 고를 수 있어요.
- [ ] `javap`로 내 함수 하나를 열어, 모르는 줄이 무엇인지 찾아볼 수 있어요.

## 6. 핵심 정리

코틀린과 자바는 같은 클래스 파일로 만나요. 경계에서 `null`, 이름, 예외를 정하고, 안쪽은 코틀린답게 써요. 실행할 때의 문제는 숫자 셋과 "처음 한 번"으로 가르고, 빠르기는 재서 정해요.

## 이 개념이 쓰이는 코틀린 노트

- [[47-01_컴파일러_단계_개요]] — 이 파일을 만드는 쪽의 이야기
- [[58-10_스프링_프로젝트_설정과_플러그인]] — 자바 프레임워크와 함께 쓰기
