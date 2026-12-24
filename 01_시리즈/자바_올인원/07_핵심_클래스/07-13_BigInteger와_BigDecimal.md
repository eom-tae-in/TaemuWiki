---
id: "07-13"
title: BigInteger와 BigDecimal
part: "[[07-00_핵심_클래스_지도]]"
level: 2
since: "1.1"
checked_jdk: 25
status: review
prereq: ["[[03-07_정수_오버플로와_실수_오차]]", "[[07-12_Math와_수치_유틸]]", "[[04-17_equals와_hashCode]]"]
aliases: [BigDecimal, BigInteger, 돈 계산, 금액 계산, money, 정밀 계산, unscaledValue, scale, precision, RoundingMode, HALF_UP, HALF_EVEN, 은행가 반올림, setScale, MathContext, new BigDecimal(double), BigDecimal.valueOf, equals vs compareTo, stripTrailingZeros, toPlainString, Non-terminating decimal expansion, 1원 오차, modPow, isProbablePrime]
tags: [java/core-classes, java/numbers, level/2]
---

# 07-13. BigInteger와 BigDecimal — 오차 없는 계산, 그리고 `equals`와 `compareTo`가 다른 클래스

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `double`은 0.1도 정확히 담지 못하고(03-07), `long`도 넘친다는 걸 봤어요(07-12).
> **이 노트**에서는 크기 제한 없는 정수 `BigInteger`와, **돈 계산의 표준**인 `BigDecimal`을 봐요. `BigDecimal`이 속으로는 "정수 하나 + 소수점 위치(scale)"라는 걸 애니메이션으로 열어 보고, 그 구조 때문에 생기는 함정들, `2.0`과 `2.00`이 `equals`로는 다르다는 것, `new BigDecimal(0.1)`이 0.1이 아니라는 것, `1 ÷ 3`이 예외라는 것, 반올림 모드 8가지, 그리고 10,000원을 셋으로 나눌 때 1원이 사라지지 않게 하는 법까지 실험으로 확인해요.
> **다음**은 난수, `Random`부터 `SecureRandom`까지예요: [[07-14_난수|07-14 난수]]
>
> **본편** 약 20분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`BigInteger`는 메모리가 허락하는 만큼 커지는 불변 정수예요. `BigDecimal`은 그 정수(`unscaledValue`)에 "소수점을 오른쪽에서 몇 칸 옮길지"(`scale`)를 붙인 불변 십진수라서, `12.30`을 `1230 × 10⁻²`로 **정확하게** 저장해요. 대신 계산할 때마다 소수 자릿수와 반올림 방법을 **프로그래머가 정해야** 해요.**

> [!tip] 🏭 자바 공장 비유 — 동전 개수와 단위 표시
> `double`은 저울로 무게를 달아 "대략 12.3원어치"라고 적는 방식이에요. `BigDecimal`은 **동전을 정확히 세서**(정수 1230) "단위는 1/100원"(scale 2)이라고 함께 적어 둬요. 세는 방식이라 오차가 없어요. 대신 단위가 다른 장부끼리 더하려면 **단위를 먼저 맞추고**(자리 맞춤), 1/3처럼 동전으로 딱 나눌 수 없으면 **몇 번째 자리에서 어떻게 자를지** 정해야 해요.
>
> **비유가 깨지는 지점**: 진짜 장부에서 "1230 (1/100원)"과 "123 (1/10원)"은 같은 금액이라 같다고 하겠지만, `BigDecimal.equals`는 **단위 표시까지 같아야** 같다고 해요(4절).

## 2. 왜 필요할까

```text
③ 0.1을 10번: double 0.9999999999999999, BigDecimal 1.0
1회차  double 18 ms (999999.9998389754)   long 13 ms (1000000.00)   BigDecimal 196 ms (1000000.00)
```

실습 `Basics.java`, `MoneyCost.java`예요. 0.10을 1,000만 번 더했더니 `double`은 정확히 1,000,000이 아니라 999999.9998…로, **약 0.00016만큼 모자랐어요**(한 번의 오차는 아주 작지만 쌓여요). 금액·세금·이자·환율처럼 "1원이라도 틀리면 안 되는" 계산에서 `double`은 쓰면 안 돼요. 선택지는 두 가지예요.

- 소수가 없거나 단위가 고정이면 **`long`으로 가장 작은 단위를 세기**(원, 센트). 빠르고 정확해요. 넘침은 `Math.addExact`로 막아요(07-12).
- 소수 자릿수가 바뀌거나, 이율·환율처럼 중간 계산이 정밀해야 하면 **`BigDecimal`**. 정확한 대신 `long`보다 10배쯤 느려요(위 측정).

`BigInteger`는 `long`(약 9.2 × 10¹⁸)을 넘는 정수가 필요할 때 써요. 암호(RSA), 큰 조합 수, 임의 정밀 계산이에요.

## 3. 🎬 `BigDecimal`을 열어 보기

![[07-13_bigdecimal.svg]]

> [!note] 🎬 장면 해설
> ① `new BigDecimal("12.30")`은 정수 **1230**과 **scale 2**, 즉 `1230 × 10⁻²`로 저장돼요. 끝의 0도 그대로 기억해요.
> ② `"12.3"`은 정수 123, scale 1이에요. 값은 같지만 **모양이 달라요.**
> ③ `equals`는 정수와 scale을 **둘 다** 비교해서 `false`, `compareTo`는 자리를 맞춰 **값만** 비교해서 `0`이에요.
> ④ `12.30 + 0.005`는 scale을 큰 쪽(3)으로 맞춰 `12300 + 5 = 12305`, scale 3 → `12.305`. **정수끼리 더하니** 오차가 없어요.
> ⑤ `setScale(2, HALF_UP)`은 `12.31`, `HALF_EVEN`은 정확히 가운데라 앞자리(0)가 짝수 쪽으로 `12.30`이에요.
> ⑥ `new BigDecimal(0.1)`은 `double` 0.1의 **실제 이진 값**을 정확히 옮겨서 55자리가 돼요. `BigDecimal.valueOf(0.1)`은 우리가 뜻한 `0.1`이에요.
> ⑦ `1 ÷ 3`은 끝나지 않는 소수라 `ArithmeticException`이에요. 자릿수와 반올림 방법을 정해 주면 `0.3333`이에요.

```text
① 12.30                  unscaled=1230   scale=2 precision=4
   12.3                   unscaled=123    scale=1 precision=3
   1E+3                   unscaled=1      scale=-3 precision=1
```

scale은 **음수**일 수도 있어요. `1E+3`은 `1 × 10³`이에요. `precision`은 유효 숫자 개수예요.

## 4. 만들기와 비교의 함정

```text
② new BigDecimal(0.1)        = 0.1000000000000000055511151231257827021181583404541015625
   BigDecimal.valueOf(0.1)    = 0.1
   new BigDecimal("0.1")      = 0.1
④ 2.0 equals 2.00 ? false, compareTo = 0, HashSet 크기 2, TreeSet 크기 1
   stripTrailingZeros 후 equals ? true
⑤ 100.stripTrailingZeros() toString=1E+2, toPlainString=100, 0.0000001 → 1E-7 / 0.0000001
⑥ price.add(500) 후 price = 1000  ← 결과를 버림(07-01과 같은 함정)
```

- ② **`new BigDecimal(double)`을 쓰지 마세요.** `double`로 바뀌는 순간 이미 오차가 들어가 있고, 생성자는 그 오차까지 **정확히** 옮겨요. 문자열 생성자 `new BigDecimal("0.1")`이나, `double`밖에 없다면 `BigDecimal.valueOf(0.1)`(내부적으로 `Double.toString`을 거쳐 `"0.1"`)을 쓰세요.
- ④ **`equals`는 scale까지 비교**해요. `2.0`과 `2.00`은 다른 값으로 보고, `HashSet`·`HashMap`에 둘 다 들어가요. `compareTo`는 값만 비교해서 `TreeSet`에는 하나만 남아요. 같은 데이터가 컬렉션 종류에 따라 다르게 동작하는 거예요(04-17의 "`equals`와 `compareTo`의 일관성"을 일부러 어긴 클래스예요).
  - 값 비교는 **`compareTo(…) == 0`**, 키로 쓸 땐 **`stripTrailingZeros()`로 정규화**하거나 scale을 고정(`setScale(2)`)해서 넣으세요.
- ⑤ `toString()`은 지수 표기(`1E+2`, `1E-7`)를 쓸 수 있어요. 화면이나 파일에는 **`toPlainString()`을** 쓰세요(07-09의 실무 사고에서도 이걸 썼어요).
- ⑥ 불변이라 `add`의 결과를 받아야 해요. `price = price.add(…)`.

> [!example]- 🔮 예측해 보기: 출력은? (클릭해서 정답 확인)
> ```java
> Map<BigDecimal, String> m = new HashMap<>();
> m.put(new BigDecimal("1.0"), "하나");
> System.out.println(m.get(new BigDecimal("1.00")) + " " + m.get(BigDecimal.ONE) + " " + m.get(new BigDecimal("1.0")));
> System.out.println(new BigDecimal("1.0").compareTo(BigDecimal.ONE) + " " + new BigDecimal("1.0").equals(BigDecimal.ONE));
> ```
> **정답**: `null null 하나`, `0 false`
> **해설**: `HashMap`은 `equals`·`hashCode`로 찾는데, `1.0`(10, scale 1), `1.00`(100, scale 2), `ONE`(1, scale 0)은 모두 다른 키예요. 금액을 맵의 키로 쓴다면 넣고 찾을 때 똑같이 `setScale(2)` 같은 정규화를 해야 해요.

**핵심 정리** — 만들 땐 문자열 생성자나 `valueOf(double)`. 값 비교는 `compareTo`, `equals`는 scale까지 비교. 출력은 `toPlainString`. 불변이라 결과를 받기.

## 5. 반올림 모드 8가지

`setScale(자릿수, RoundingMode)`나 `divide(…, 자릿수, RoundingMode)`에 쓰는 반올림 규칙이에요. 실습 `Rounding.java`가 소수 첫째 자리를 정수로 만든 결과예요.

```text
값              5.5   2.5   1.6   1.1   1.0  -1.0  -1.1  -1.6  -2.5  -5.5
UP               6     3     2     2     1    -1    -2    -2    -3    -6
DOWN             5     2     1     1     1    -1    -1    -1    -2    -5
CEILING          6     3     2     2     1    -1    -1    -1    -2    -5
FLOOR            5     2     1     1     1    -1    -2    -2    -3    -6
HALF_UP          6     3     2     1     1    -1    -1    -2    -3    -6
HALF_DOWN        5     2     2     1     1    -1    -1    -2    -2    -5
HALF_EVEN        6     2     2     1     1    -1    -1    -2    -2    -6
UNNECESSARY     예외    예외    예외    예외     1    -1    예외    예외    예외    예외
```

| 모드 | 규칙 | 쓰임 |
|---|---|---|
| `UP` / `DOWN` | 0에서 **멀어지게** / **0 쪽으로**(버림) | 올림·절사 |
| `CEILING` / `FLOOR` | **양의 무한대** 쪽 / **음의 무한대** 쪽 | 부호를 고려한 올림·내림 |
| `HALF_UP` | 가운데면 0에서 멀어지게(우리가 배운 사사오입, 음수도 대칭) | 일반적인 금액 반올림 |
| `HALF_DOWN` | 가운데면 0 쪽으로 | 드묾 |
| `HALF_EVEN` | 가운데면 **짝수** 쪽(은행가 반올림) | 통계·금융 누적 계산(오차 치우침 방지), `double`의 기본 반올림 |
| `UNNECESSARY` | 반올림이 필요하면 **예외** | "여기선 반올림이 일어나면 안 된다"는 단언 |

`HALF_UP`이 `Math.round`(07-12)와 다르다는 데 주의하세요. `Math.round(-2.5)`는 `-2`지만 `HALF_UP`은 `-3`이에요(0에서 대칭). 세금·포인트·수수료 계산의 반올림 규칙은 **법·약관·회계 규정**이 정해요. 코드가 아니라 요구사항에서 모드를 가져오세요.

## 6. 나눗셈과 "1원 문제"

실습 `Divide.java`예요.

```text
① 1 ÷ 3 → Non-terminating decimal expansion; no exact representable decimal result.
② divide(3, 4, HALF_UP) = 0.3333, MathContext.DECIMAL64 = 0.3333333333333333
③ 10 ÷ 4 = 2.5 (나누어떨어지면 OK)
④ 10,000원 ÷ 3명: [3334, 3333, 3333] 합계 10000
⑤ 월 이자(중간값) = 3600.8204166667 → 원 단위 3601
```

- ① 자릿수 지정 없는 `divide(divisor)`는 **결과를 정확히 표현할 수 있을 때만** 돼요. `1/3`처럼 끝나지 않으면 예외예요. 운영에서 특정 금액 조합에서만 터지는 대표적인 버그예요.
- ② 항상 **자릿수와 반올림**을 주거나(`divide(b, 4, HALF_UP)`), 유효 숫자 수를 정하는 `MathContext`(`DECIMAL64` = 16자리, `DECIMAL128` = 34자리)를 주세요.
- ④ **나눠서 나온 몫을 다시 곱하면 원래 금액이 안 돼요**(3,333 × 3 = 9,999). 정산·분할 결제에서는 몫은 버림으로 구하고, **남은 금액을 누군가에게 몰아주는**(또는 차례로 1원씩 나눠 주는) 방식으로 합계를 보존해요.
- ⑤ 이자처럼 여러 단계 계산은 **중간에는 넉넉한 자릿수**로 계산하고 **마지막에 한 번만** 원 단위로 반올림해요. 단계마다 반올림하면 오차가 쌓여요.

> [!warning] ⚠️ 함정: `BigDecimal`도 `double`을 거치면 끝이에요
> `BigDecimal.valueOf(price * rate)`처럼 계산을 `double`로 한 뒤 감싸면 이미 오차가 들어간 값을 담는 거예요. 입력(문자열, DB의 `DECIMAL`)부터 출력까지 **처음부터 끝까지** `BigDecimal`로 계산하세요. JDBC는 `rs.getBigDecimal(…)`, JSON은 라이브러리의 `BigDecimal` 매핑을 쓰세요.

## 7. `BigInteger` — 넘치지 않는 정수

실습 `BigInts.java`예요.

```text
① 100! = 93326215443944152681… (158자리, 525비트)
② long 20! = 2432902008176640000, long 21! = -4249290049419214848  ← 넘침
③ 2^100 = 1267650600228229401496703205376, sqrt(2^100) = 1125899906842624
④ RSA n=3233 e=17 d=2753 : 65 → 2790 → 65
⑤ 2^127-1 소수? true, 다음 소수(10^18 이후) = 1000000000000000003
⑥ 10^30.longValueExact() → BigInteger out of long range, longValue() = 5076944270305263616
```

- ② `long`은 21!에서 넘쳐 음수가 됐어요. `BigInteger`는 메모리가 허락하는 만큼 커져요.
- ④ RSA 암호화의 핵심인 `modPow`(거듭제곱의 나머지), `modInverse`(역원)가 다 들어 있어요. 실제 RSA는 2048비트 이상의 수를 써요.
- ⑤ `isProbablePrime(확실성)`은 확률적 소수 판정이에요. 50이면 틀릴 확률이 2⁻⁵⁰ 이하예요.
- ⑥ `long`으로 바꿀 때 `longValue()`는 **조용히 잘라요**(하위 64비트). `longValueExact()`·`intValueExact()`로 넘침을 잡으세요(07-12의 Exact와 같은 원칙).

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `BigDecimal` = 정수(`unscaledValue`) × 10^(−`scale`), 불변. `BigInteger` = 크기 제한 없는 불변 정수
> 2. 돈: 고정 단위면 `long`(+Exact), 소수·이율이면 `BigDecimal`. `double` 금지
> 3. 만들기: `new BigDecimal("0.1")` 또는 `valueOf(0.1)`. `new BigDecimal(0.1)` ❌
> 4. `equals`는 scale까지(`2.0` ≠ `2.00`) → 값 비교는 `compareTo == 0`, 키는 정규화(`stripTrailingZeros`·`setScale`)
> 5. 출력은 `toPlainString()`(지수 표기 방지)
> 6. `divide`는 자릿수+`RoundingMode` 필수(아니면 끝나지 않는 소수에서 예외)
> 7. 반올림 모드: `HALF_UP`(일반), `HALF_EVEN`(은행가), `UP`·`DOWN`·`CEILING`·`FLOOR`, `UNNECESSARY`(단언). 규칙은 요구사항에서
> 8. 분할 시 합계 보존(나머지 배분), 여러 단계 계산은 마지막에 한 번 반올림
> 9. `BigInteger`: `modPow`·`isProbablePrime`·`sqrt`(9), 변환은 `longValueExact`

## 9. ✅ 스스로 설명해 보기

- [ ] `BigDecimal`이 `12.30`을 어떻게 저장하는지 말할 수 있다
- [ ] `new BigDecimal(0.1)`이 0.1이 아닌 이유를 말할 수 있다
- [ ] `equals`와 `compareTo`가 다른 결과를 내는 예와 그 결과로 생기는 컬렉션 문제를 말할 수 있다
- [ ] 10,000원을 3명에게 나누는 올바른 방법을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> BigDecimal a = new BigDecimal("1.10"), b = new BigDecimal("1.1");
> System.out.println(a.add(b) + " " + a.multiply(b) + " " + a.subtract(b) + " " + a.subtract(b).signum());
> System.out.println(new BigDecimal("2.345").setScale(2, RoundingMode.HALF_EVEN) + " " + new BigDecimal("2.355").setScale(2, RoundingMode.HALF_EVEN));
> ```
> **정답**: `2.20 1.210 0.00 0`, `2.34 2.36`
> **해설**: 덧셈·뺄셈 결과의 scale은 **큰 쪽**(2), 곱셈은 **합**(2 + 1 = 3)이에요. `0.00`은 값이 0이라 `signum()`이 0이에요. `HALF_EVEN`은 가운데(5)일 때 앞자리가 짝수가 되게 해서, `2.345`는 앞자리 4(짝수)를 유지해 `2.34`, `2.355`는 앞자리 5(홀수)를 올려 `2.36`이에요.

> [!example]- 🧩 퀴즈 2: 이 할인 계산의 버그는? (클릭해서 정답 확인)
> ```java
> BigDecimal price = new BigDecimal(order.getPriceAsDouble());          // 19900.0
> BigDecimal discounted = price.multiply(new BigDecimal(0.15));         // 15% 할인액
> BigDecimal perPerson = discounted.divide(BigDecimal.valueOf(people)); // 사람 수로 나누기
> ```
> **정답**: 세 가지예요. ① `double` 생성자 두 번이라 할인율 0.15에 이진 오차(`0.1499999…`)가 들어가요. ② 결과의 scale이 수십 자리라 그대로 저장·출력하면 이상한 값이 돼요. ③ `people`이 3이나 7이면 나누어떨어지지 않아 **`ArithmeticException`** 이 나요.
> **해설**: 가격은 처음부터 `BigDecimal`로 받고(`getPrice()`), 할인율은 `new BigDecimal("0.15")`, 나눗셈은 `divide(BigDecimal.valueOf(people), 0, RoundingMode.DOWN)`으로 원 단위로 자른 뒤 남은 금액을 배분하세요(6절 ④).

> [!success] ➡️ 다음 노트
> [[07-14_난수|07-14 난수]] — `Math.random`, `Random`, `ThreadLocalRandom`, `SecureRandom`, 그리고 JDK 17의 `RandomGenerator`까지, 어떤 상황에 무엇을 쓸지 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`BigDecimal`의 필드와 `long` 최적화, 결과 scale 규칙, `BigInteger`의 곱셈 알고리즘) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/07-13/` (`Basics.java`, `Rounding.java`, `Divide.java`, `MoneyCost.java`, `BigInts.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/07-13
> javac -d out *.java
> java -cp out Basics
> java -cp out Rounding
> java -cp out Divide
> java -cp out BigInts
> java -cp out MoneyCost
> javap -p java.math.BigDecimal | grep "private final\|private transient"
> ```

### 🔬 내부 동작

#### 필드 다섯 개와 `long` 최적화

```text
private final java.math.BigInteger intVal;      // 큰 정수 부분(필요할 때만)
private final int scale;                        // 소수점 위치
private transient int precision;                // 유효 숫자 수(처음 물어볼 때 계산해 저장)
private transient java.lang.String stringCache; // toString 결과 캐시
private final transient long intCompact;        // 정수 부분이 long에 들어가면 여기에
```

`javap -p` 결과예요. 정수 부분이 `long`에 들어가면(대부분의 금액) `BigInteger`를 만들지 않고 **`intCompact`(long)** 에 담아서 빨라요. 넘칠 때만 `intVal`(`BigInteger`)로 "부풀려요". `precision`과 `stringCache`는 `String`의 해시 캐시(07-03)처럼 처음 필요할 때 계산해 저장하는 무해한 캐시예요. 그래도 `long` 하나로 계산하는 것보다 객체 할당과 scale 맞춤 비용이 있어서, 실습에서 약 10배 느렸어요.

#### 결과의 scale 규칙

| 연산 | 결과 scale(정확한 결과일 때) |
|---|---|
| `add`, `subtract` | `max(a.scale, b.scale)` |
| `multiply` | `a.scale + b.scale` |
| `divide(b)`(정확) | `a.scale - b.scale`이 선호 scale, 정확히 표현하는 데 필요하면 더 큼 |
| `divide(b, s, mode)` | `s` |

곱셈을 반복하면 scale이 계속 커지니(1.1 × 1.1 × 1.1 … ), 반복 계산 중간에 `setScale`이나 `MathContext`로 자릿수를 관리하세요.

#### `BigInteger`의 곱셈은 크기에 따라 알고리즘이 바뀐다

`BigInteger`는 `int[]`(32비트 단위)에 큰 수를 담아요. 곱셈은 크기에 따라 학교식 곱셈 → **Karatsuba**(약 80워드 이상) → **Toom-Cook 3**(약 240워드 이상)로 바뀌고, 아주 큰 제곱에도 비슷한 문턱이 있어요. JDK 19의 `parallelMultiply`는 큰 수의 Toom-Cook 재귀를 포크·조인 풀(14장)로 병렬화해요. `isProbablePrime`은 밀러-라빈 테스트(크면 루카스 테스트도)를 써요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.1 | `java.math.BigInteger`, `BigDecimal` | JDK 1.1 |
| 5 | `BigDecimal` 대개편: `MathContext`, `precision`, `stripTrailingZeros`, `toPlainString`, 음수 scale 표기, `valueOf(double)` | JSR 13 |
| 5 | `RoundingMode` enum(그 전엔 `ROUND_HALF_UP` 같은 int 상수) | JDK 5 |
| 8 | `BigInteger.longValueExact`·`intValueExact`, 큰 수 곱셈 알고리즘(Karatsuba·Toom-Cook) | JDK 8 |
| 9 | `BigInteger.TWO`, `sqrt`, `BigDecimal.sqrt(MathContext)`, `ROUND_*` int 상수 deprecated | JDK 9 |
| 19 | `BigInteger.parallelMultiply` | JDK 19 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`BigDecimal`이면 무조건 정확하다"
> **사실**: **표현과 덧셈·뺄셈·곱셈**이 정확할 뿐이에요. 나눗셈·제곱근은 자릿수를 정해 반올림해야 하고, `double`을 거쳐 만들면 오차를 그대로 가져와요. 정확성은 "처음부터 끝까지 십진수로, 반올림은 의도한 곳에서만"일 때 지켜져요.

> [!bug] 🙅 흔한 오해: "`BigDecimal`의 `equals`로 금액을 비교하면 된다"
> **사실**: DB에서 `10000.00`으로 읽은 값과 코드의 `new BigDecimal("10000")`은 `equals`가 `false`예요. 금액 비교는 `compareTo`, 단위 테스트는 `assertThat(actual).isEqualByComparingTo("10000")`(AssertJ) 같은 값 비교를 쓰세요.

### 🏭 20년차 실무 노트

- **돈 타입을 따로 만드세요.** `record Money(BigDecimal amount, Currency currency)`처럼 감싸고, 생성할 때 통화의 소수 자릿수로 `setScale`을 고정하면(원화 0, 달러 2) `equals` 문제와 반올림 규칙이 한곳에 모여요(05-03의 간결 생성자). JSR 354(Money API, Moneta) 같은 라이브러리도 있어요.
- **DB 컬럼은 `DECIMAL(p, s)`, 자바는 `BigDecimal`.** `FLOAT`/`DOUBLE` 컬럼에 돈을 넣으면 DB에서 이미 틀려요. JPA 엔티티의 금액 필드도 `BigDecimal`로요.
- **반올림 위치를 문서화하세요.** "할인은 품목별로 원 단위 버림, 합계는 반올림 없음"처럼 반올림 시점과 모드를 정산 규칙 문서와 테스트에 남기세요. 정산 불일치의 대부분이 반올림 위치 차이예요.

> [!danger] 🔥 실무 사고 — "분할 결제 금액 합계가 결제 금액과 1원씩 달라요"
> **증상**: 공동 구매 분할 결제에서 정산팀이 "카드사 승인 합계와 주문 금액이 하루 수백 건씩 1~2원 차이 난다"고 알려 왔어요.
> **원인**: 금액을 인원수로 `divide(…, 0, HALF_UP)`해서 **모두에게 같은 금액**을 청구했어요. 10,000원 ÷ 3명이면 3,333원 × 3 = 9,999원(1원 부족), 20,000원 ÷ 3명이면 6,667원 × 3 = 20,001원(1원 초과)이었어요. 테스트는 나누어떨어지는 금액(9,000원 ÷ 3명)만 썼어요.
> **해결**: 몫은 `RoundingMode.DOWN`으로 구하고, 나머지는 주최자(첫 번째 사람)에게 더하는 방식으로 바꿔 **합계가 항상 원 금액**이 되게 했어요. "분할 금액의 합 == 원 금액"을 속성 기반 테스트로 무작위 금액·인원에 대해 검사했어요.
> **교훈**: 돈을 나눌 때는 "각자 얼마"보다 **"합계가 보존되는가"** 가 먼저예요. 반올림은 합계를 깨뜨리는 가장 흔한 원인이에요.

### 🎤 면접 포인트

> [!question]- Q. 돈 계산에 `double`을 쓰면 안 되는 이유와 대안은?
> **답변 뼈대**: `double`은 이진 부동소수점이라 0.1 같은 십진 소수를 정확히 표현할 수 없어 계산이 누적되면 오차가 생깁니다. 대안은 최소 단위를 `long`으로 세는 방법(원, 센트)과 `BigDecimal`입니다. `BigDecimal`은 정수와 scale로 십진수를 정확히 표현하지만, 문자열이나 `valueOf`로 생성해야 하고, 나눗셈에서는 자릿수와 `RoundingMode`를 반드시 지정해야 하며, `equals`가 scale까지 비교하므로 값 비교는 `compareTo`를 써야 합니다.
> **꼬리 질문** → "`HALF_UP`과 `HALF_EVEN`의 차이는?" → 정확히 가운데인 값에서 `HALF_UP`은 0에서 멀어지는 쪽으로, `HALF_EVEN`은 앞자리가 짝수가 되는 쪽으로 반올림합니다. `HALF_EVEN`은 많은 값을 누적할 때 반올림 오차가 한쪽으로 치우치지 않아 통계·금융에서 씁니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `Basics.java`(①\~⑥), `Rounding.java`(8모드 × 10값), `Divide.java`(①\~⑤), `BigInts.java`(①\~⑥), `MoneyCost.java`(double 오차 999999.9998389754, long 0\~13ms, BigDecimal 128\~196ms), `javap -p java.math.BigDecimal`(필드 5개), 예측·퀴즈 코드
- `java.math.BigDecimal` Javadoc(클래스 설명의 scale·equals 주의, `BigDecimal(double)`의 "unpredictable" 경고, 연산별 선호 scale 표), `RoundingMode` Javadoc(모드별 예시 표), `BigInteger` Javadoc(`isProbablePrime`, `parallelMultiply` `@since 19`)
- JSR 13 (Decimal Arithmetic Enhancement) · IEEE 754-2008 십진 반올림
