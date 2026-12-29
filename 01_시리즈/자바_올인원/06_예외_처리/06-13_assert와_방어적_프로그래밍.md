---
id: "06-13"
title: assert와 방어적 프로그래밍
part: "[[06-00_예외_처리_지도]]"
level: 2
since: "1.4"
checked_jdk: 25
status: review
prereq: ["[[06-10_NullPointerException_정복]]", "[[06-11_예외_처리_베스트_프랙티스와_안티패턴]]"]
aliases: [assert, 단언, assertion, AssertionError, -ea, enableassertions, -da, -esa, $assertionsDisabled, desiredAssertionStatus, 방어적 프로그래밍, defensive programming, 방어적 복사, defensive copy, 계약에 의한 설계, design by contract, 사전 조건, precondition, 사후 조건, postcondition, 불변식, invariant, 도달 불가 코드]
tags: [java/exception, java/design, level/2]
---

# 06-13. assert와 방어적 프로그래밍

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 공개 메서드의 입구에서 잘못된 입력을 막고(06-10의 `requireNonNull`), 실패하면 상태를 그대로 두라고 했어요(06-11의 실패 원자성).
> **이 노트**에서는 그 반대편, **"내 코드가 맞다면 절대 일어날 수 없는 일"** 을 검사하는 도구 `assert`를 봐요. `assert`는 **기본으로 꺼져 있다**는 결정적인 특징이 있어서, 언제 쓰고 언제 쓰면 안 되는지가 분명해요. 켜고 끌 때 동작이 달라지는 함정을 직접 확인하고, 컴파일러가 `assert`를 어떻게 바꿔 놓는지(`$assertionsDisabled`) 봐요. 그리고 "남의 입력은 의심하고, 내 불변식은 검증하는" 방어적 프로그래밍의 기준을 정리해요.
> **다음**은 이 파트의 마지막, `Error`들을 하나씩 들여다봐요: [[06-14_Error_들여다보기|06-14 Error 들여다보기]]
>
> **본편** 약 15분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`assert 조건 : 메시지;`는 "여기서 이 조건은 반드시 참이어야 한다"는 내 코드에 대한 확신을 적는 문장이에요. JVM을 `-ea`로 실행할 때만 검사되고, 거짓이면 `AssertionError`를 던져요. 기본으로는 꺼져 있어서 아예 실행되지 않아요.**

> [!tip] 🏭 자바 공장 비유 — 시운전 때만 켜는 점검 센서
> 공장 라인 곳곳에 "이 지점에서 부품은 반드시 정렬돼 있어야 함" 같은 **점검 센서**를 달아 둬요. 시운전(개발·테스트) 때는 센서를 켜서 설계 실수를 바로 잡고, 정식 가동(운영) 때는 꺼서 속도를 내요. 센서는 **우리 라인의 설계 실수**를 찾는 장치이지, **외부에서 들어오는 불량 원자재**를 거르는 장치가 아니에요. 그건 입구의 **검수대**(입력 검사)가 항상 켜진 채로 해야 해요.
>
> **비유가 깨지는 지점**: 센서가 점검하면서 부품을 **건드리면**(부수 효과가 있는 `assert`), 센서를 켰을 때와 껐을 때 라인의 결과가 달라져요(3절의 함정).

## 2. 왜 필요할까 — 입력 검사와 불변식 검사는 다르다

06-10에서 공개 메서드의 입구에서 `null`과 잘못된 값을 막으라고 했어요. 그건 **남이 준 입력**이라 언제든 틀릴 수 있으니까요. 그런데 내 클래스 **안쪽**에는 "내 코드가 맞다면 항상 성립하는" 조건들이 있어요.

- 이진 탐색을 부르기 전, 배열은 **이미 정렬돼 있어야** 해요(정렬은 내 코드가 했으니까).
- 내부 리스트의 크기는 항상 `count` 필드와 같아야 해요.
- `switch`의 `default`에는 **도달할 수 없어야** 해요(모든 경우를 다뤘으니까).

이런 조건을 매번 `if`로 검사하면 운영 성능을 쓰고, 검사하지 않으면 버그가 **조용히 잘못된 결과**를 낼 수 있어요. `assert`는 "개발·테스트 땐 검사, 운영에선 비용 0"이라는 절충이에요.

## 3. `assert`의 동작 — 기본은 꺼져 있다

실습 `Asserts.java`를 그냥 실행할 때와 `-ea`로 실행할 때를 비교해요.

```java
static int find(int[] sorted, int key) {
    assert isSorted(sorted) : "정렬되지 않은 배열: " + Arrays.toString(sorted);
    return Arrays.binarySearch(sorted, key);
}

assert check();                       // check()는 호출 횟수를 셈
assert queue.remove("a");             // ❌ 부수 효과가 있는 assert
```

```text
=== 기본(꺼짐)                          === -ea
assert 켜짐? false                       assert 켜짐? true
check() 실행 횟수: 0                     check() 실행 횟수: 1
queue = [a, b]                           queue = [b]
find = 2                                 AssertionError: 정렬되지 않은 배열: [5, 1, 3]
```

- **꺼져 있으면 조건식 자체가 실행되지 않아요.** `check()`는 한 번도 불리지 않았어요(`실행 횟수: 0`).
- 그래서 **부수 효과가 있는 `assert`는 재앙**이에요. `assert queue.remove("a")`는 `-ea`일 때만 원소를 지워요. 테스트(보통 `-ea`)와 운영(보통 꺼짐)의 동작이 달라져요.
- 꺼진 상태에서 `find`는 정렬 안 된 배열로 `2`를 돌려줬어요. 이번엔 우연히 맞았지만, 정렬 안 된 배열의 이진 탐색 결과는 **보장되지 않아요.** 켜 두면 원인 바로 앞에서 잡혀요.

| 옵션 | 뜻 |
|---|---|
| `-ea`(`-enableassertions`) | 모든 애플리케이션 클래스의 `assert` 켜기 |
| `-ea:com.shop...` / `-ea:Asserts` | 그 패키지(하위 포함) / 그 클래스만 |
| `-da`(`-disableassertions`) | 끄기(위와 같은 형식으로 일부만 끌 수도) |
| `-esa` | JDK 같은 **시스템 클래스**의 `assert` 켜기 |

테스트를 띄우는 도구(메이븐 Surefire의 `enableAssertions`, 그레이들 `Test.enableAssertions`, IDE의 JUnit 실행 설정)는 **기본으로 `-ea`를 켜요.** JUnit 자체가 켜는 건 아니에요. 그래서 `assert`는 테스트 중에 일하고, 운영에서는 쉬어요.

> [!example]- 🔮 예측해 보기: 운영(`-ea` 없음)에서 출력은? (클릭해서 정답 확인)
> ```java
> int retries = 0;
> assert ++retries < 3 : "재시도 초과";
> assert ++retries < 3 : "재시도 초과";
> assert ++retries < 3 : "재시도 초과";
> System.out.println(retries);
> ```
> **정답**: `0`
> **해설**: `assert`가 꺼져 있으면 `++retries`가 실행되지 않아요. `-ea`로 실행하면 세 번째 `assert`에서 `retries`가 3이 되어 `AssertionError: 재시도 초과`가 나요. 같은 코드가 환경에 따라 **결과도, 예외 여부도** 달라지는 거예요. `assert`의 조건식은 **읽기만** 하세요.

## 4. 언제 `assert`, 언제 `if`-`throw`

| | `assert` | `if (…) throw new …Exception` |
|---|---|---|
| 검사 대상 | **내 코드의 정확성**(불변식, 사후 조건, 도달 불가) | **남이 준 입력**(공개 API의 인자, 외부 데이터) |
| 운영에서 | 꺼짐(비용 0) | 항상 켜짐 |
| 실패하면 | `AssertionError`(= 버그 발견) | `IllegalArgumentException` 등(= 호출자 잘못) |
| 쓰면 안 되는 곳 | 공개 메서드의 인자 검사, 부수 효과가 있는 식 | 매우 비싼 내부 일관성 검사(운영 성능) |

**규칙 하나**: `assert`를 지워도 프로그램의 **정상 동작은 똑같아야** 해요. 지웠을 때 동작이 달라진다면 그건 `assert`가 아니라 진짜 로직이에요.

### 도달 불가 코드에는 `throw new AssertionError()`

```java
switch (c) {
    case RED:   return "#F00";
    case GREEN: return "#0F0";
    default:    throw new AssertionError("알 수 없는 색: " + c);   // 항상 동작
}
```

"절대 오지 않는다"고 믿는 자리는 `assert false`보다 `throw new AssertionError(…)`가 좋아요. 꺼짐 여부와 상관없이 **항상** 동작하고, 컴파일러도 그 뒤로 흐름이 이어지지 않는다는 걸 알아요(`return` 누락 오류가 안 남). 다만 `enum`이나 `sealed` 타입이라면 `default` 없는 `switch` 표현식이 더 좋아요. 새 경우가 생기면 컴파일 오류로 알려 주니까요(05-06).

**핵심 정리** — `assert`는 기본 **꺼짐**이라 조건식이 실행조차 안 돼요. 그래서 ① 부수 효과 금지 ② 공개 API 입력 검사에 쓰지 않기 ③ 내 코드의 불변식·사후 조건 검사에만. 도달 불가 자리는 `throw new AssertionError()`, 닫힌 타입은 `default` 없는 `switch`.

### 이 기준의 이름 — 계약에 의한 설계

"무엇을 누가 책임지는가"로 나누는 이 생각에는 이름이 있어요. **계약에 의한 설계**(design by contract)예요. 메서드를 부르는 쪽과 만드는 쪽이 계약을 맺는다고 봐요.

| 계약 조항 | 뜻 | 지킬 사람 | 자바에서 |
|---|---|---|---|
| **사전 조건**(precondition) | 부르기 **전에** 참이어야 하는 것 | 호출자 | 공개 메서드는 `if`-`throw`, `private`은 `assert` |
| **사후 조건**(postcondition) | 정상으로 끝난 **뒤에** 참이어야 하는 것 | 메서드 | `assert`, 테스트 |
| **불변식**(invariant) | 메서드 앞뒤로 **늘** 참이어야 하는 것 | 클래스 | 생성자·변경 메서드 끝의 `assert` |

계좌에서 돈을 꺼내는 메서드에 세 조항을 모두 적어 봤어요(`Contract.java`).

```java
long withdraw(long amount) {
    if (amount <= 0) throw new IllegalArgumentException("출금액은 양수: " + amount);     // 사전 조건
    if (amount > balance) throw new IllegalStateException("잔액 " + balance + " < 출금 " + amount);
    long before = balance;

    balance -= amount;
    out += amount;

    assert balance == before - amount : "사후 조건 깨짐";                                // 사후 조건
    assert balance >= 0 && balance + out == in : "불변식 깨짐";                          // 불변식
    return balance;
}
```

그리고 출금할 때마다 10원을 더 빼는 버그를 일부러 넣어 봤어요.

```text
정상 계좌 withdraw(-5)   → 호출자 잘못: IllegalArgumentException: 출금액은 양수: -5        (켜든 끄든 같음)
버그 계좌 withdraw(300)  → 내 코드 잘못: AssertionError: 사후 조건 깨짐: 1000 - 300 ≠ 690   (-ea)
버그 계좌 withdraw(300)  → 잔액 690                                                       (꺼짐: 조용히 틀림)
```

어느 조항이 깨졌는지가 곧 **누구를 고쳐야 하는지**예요. 사전 조건이 깨지면 부른 쪽을, 사후 조건이나 불변식이 깨지면 이 클래스를 고쳐요.

자바에는 계약을 적는 전용 문법이 없어요. 그래서 사전 조건은 Javadoc의 `@param`·`@throws`에, 사후 조건은 `@return`에 말로 적고, 코드로는 위처럼 나눠 검사해요. 하위 클래스가 계약을 바꿀 때의 규칙은 [[04-22_SOLID|04-22]]의 리스코프 치환 원칙에서 봤어요.

**핵심 정리** — 사전 조건은 호출자 책임이라 늘 검사하고, 사후 조건·불변식은 내 책임이라 `assert`로 검사해요. 깨진 조항이 고칠 사람을 알려 줘요(실측).

## 5. 방어적 프로그래밍 — 어디까지 의심할까

| 경계 | 무엇을 | 도구 |
|---|---|---|
| **외부 → 우리 시스템**(HTTP·파일·DB·메시지) | 형식·범위·필수 값 전부 | 검증 라이브러리, 레코드 간결 생성자, `Result` 반환(05-09) |
| **공개 API → 내 클래스** | 인자 `null`·범위·상태 | `Objects.requireNonNull`, `checkIndex`, `IllegalArgumentException`·`IllegalStateException` |
| **내 클래스 → 밖으로 내보내는 내부 상태** | 가변 객체 노출 | **방어적 복사**·불변 뷰(04-20) |
| **내 클래스 안쪽** | 불변식·사후 조건 | `assert`, 테스트 |

방어적 프로그래밍의 핵심은 "**모든 곳에서 모든 것을 검사**"가 아니라 "**신뢰 경계마다 한 번, 확실하게**"예요. 경계 안쪽에서 같은 검사를 반복하면 코드가 읽기 어려워지고, "여기선 `null`이면 어떻게 하지?"라는 결정이 곳곳에 흩어져요(06-10의 흔한 오해).

> [!warning] ⚠️ 함정: `assert`로 보안·권한을 검사하지 마세요
> `assert user.isAdmin();`은 운영에서 **꺼져 있어서** 아무것도 막지 않아요. 권한·결제 금액·입력 크기 제한처럼 "어겨지면 안 되는 규칙"은 항상 켜져 있는 코드로 검사하세요. `assert`는 "어겨질 리 없다고 믿는 것"을 위한 도구예요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `assert 조건 : 메시지;` — 거짓이면 `AssertionError`. **기본 꺼짐**, `-ea`로 켜야 검사(테스트 도구는 보통 켬)
> 2. 꺼져 있으면 조건식이 **실행되지 않음** → 부수 효과 있는 `assert` 금지(켜고 끔에 따라 동작이 달라짐)
> 3. `assert`: 내 코드의 불변식·사후 조건 / `if`-`throw`: 남이 준 입력. 공개 API 인자 검사에 `assert` ❌
> 4. 지워도 정상 동작이 같아야 `assert`다 · 계약에 의한 설계: 사전 조건(호출자 책임, `if`-`throw`) · 사후 조건·불변식(내 책임, `assert`)
> 5. 도달 불가 자리: `throw new AssertionError(…)`(항상 동작), 닫힌 타입은 `default` 없는 `switch`
> 6. 방어적 프로그래밍 = 신뢰 경계마다 한 번 확실하게(외부 입력·공개 API·내부 상태 노출). 보안 규칙은 절대 `assert`로

## 7. ✅ 스스로 설명해 보기

- [ ] `assert`가 꺼져 있을 때 조건식이 어떻게 되는지 말할 수 있다
- [ ] 공개 메서드의 인자 검사에 `assert`를 쓰면 안 되는 이유를 말할 수 있다
- [ ] 도달 불가 코드에 `assert false`보다 `throw new AssertionError()`가 나은 이유를 말할 수 있다
- [ ] 사전 조건·사후 조건·불변식을 메서드 하나로 예를 들고, 각각 깨졌을 때 누가 고쳐야 하는지 말할 수 있다
- [ ] "신뢰 경계"가 무엇인지 예를 들어 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 잘못 쓴 `assert`를 고르세요 (클릭해서 정답 확인)
> ```java
> public void setAge(int age) { assert age >= 0 : "음수 나이"; this.age = age; }        // (가)
> private void rebalance() { … assert size == countNodes(root) : "크기 불일치"; }       // (나)
> void process() { assert iterator.hasNext(); String s = iterator.next(); }            // (다)
> void pay(long amount) { assert amount <= limit : "한도 초과"; charge(amount); }       // (라)
> ```
> **정답**: (가)와 (라)가 잘못됐어요. (다)는 경계선이에요.
> **해설**: (가) 공개 메서드의 **인자**는 남이 준 값이라 운영에서도 검사해야 해요(`IllegalArgumentException`). (라) 결제 한도는 **업무 규칙**이라 꺼지면 안 돼요. (나)는 내부 자료구조의 불변식이라 `assert`의 모범 사례예요(`countNodes`가 비싸도 운영에선 안 돌아요). (다)는 부수 효과는 없지만, `hasNext()`가 거짓일 수 있는 상황이 정말 "버그"뿐인지 따져 봐야 해요. 외부 데이터에 따라 비어 있을 수 있다면 `if`로 처리해야 해요.

> [!example]- 🧩 퀴즈 2: `-ea`로 테스트할 땐 통과, 운영에선 실패하는 버그 (클릭해서 정답 확인)
> ```java
> void load(List<String> lines) {
>     assert lines.removeIf(String::isBlank) || true;     // 빈 줄 제거(?)
>     lines.forEach(this::parse);                           // 빈 줄을 parse하면 예외
> }
> ```
> **정답**: 테스트(`-ea`)에서는 `removeIf`가 실행돼 빈 줄이 지워지니 통과하고, 운영(꺼짐)에서는 `removeIf`가 **실행되지 않아** 빈 줄이 남고 `parse`에서 예외가 나요.
> **해설**: `|| true`로 `assert`가 실패하지 않게 만든 "꼼수"지만, 조건식 전체가 꺼지면 사라진다는 걸 잊은 거예요. 빈 줄 제거는 **로직**이니 `assert` 밖에서 `lines.removeIf(String::isBlank);`로 해야 해요.

> [!success] ➡️ 다음 노트
> [[06-14_Error_들여다보기|06-14 Error 들여다보기]] — `OutOfMemoryError`의 여러 얼굴, `StackOverflowError`, 그리고 헷갈리기 쉬운 `NoClassDefFoundError`와 `ClassNotFoundException`의 차이를 실험으로 확인해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(컴파일러가 만드는 `$assertionsDisabled`, 켜짐 여부는 클래스 초기화 때 정해진다, 꺼진 `assert`는 JIT이 없앤다) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/06-13/` (`Asserts.java`, `Contract.java`)

> [!todo] 🛠️ 실습 1 — 켜고 끄기
> ```bash
> cd _examples/06-13
> javac -d out Asserts.java
> java -cp out Asserts
> java -ea -cp out Asserts
> java -ea:Asserts -cp out Asserts          # 이 클래스만
> ```

> [!todo] 🛠️ 실습 2 — 컴파일된 모습
> ```bash
> javap -c -p -cp out Asserts | grep -E "assertionsDisabled|desiredAssertionStatus|AssertionError"
> ```

> [!todo] 🛠️ 실습 3 — 계약 세 조항
> ```bash
> javac -d out Contract.java
> java -cp out Contract                     # 버그가 조용히 지나감
> java -ea -cp out Contract                 # 사후 조건이 버그를 잡음
> ```
> `Account` 생성자의 `feeBug`를 0으로 두고 `out += amount;`를 지워 보세요. 이번엔 어느 조항이 잡나요?

### 🔬 내부 동작

#### 컴파일러가 만드는 `$assertionsDisabled`

`assert`를 쓴 클래스에는 컴파일러가 합성 필드를 하나 넣어요.

```text
static final boolean $assertionsDisabled;
```

그리고 클래스 초기화(`<clinit>`)에서 `$assertionsDisabled = !Asserts.class.desiredAssertionStatus();`로 값을 정해요. 각 `assert`는 이렇게 바뀌어요.

```java
// assert isSorted(a) : "메시지";
if (!$assertionsDisabled && !isSorted(a)) throw new AssertionError("메시지");
```

바이트코드에서는 `getstatic $assertionsDisabled` → `ifne`(꺼져 있으면 건너뜀) → 조건 계산 → `new AssertionError`예요(실습 2). `-ea`/`-da` 옵션은 클래스 로더가 이 `desiredAssertionStatus()`의 답을 정하는 데 쓰여요.

#### 켜짐 여부는 클래스 초기화 때 고정돼요

`$assertionsDisabled`는 `static final`이고 `<clinit>`에서 한 번 정해지니, **클래스가 초기화된 뒤에는** `ClassLoader.setDefaultAssertionStatus()` 등으로 바꿔도 이미 초기화된 클래스에는 영향이 없어요. `assert`의 켜짐 여부는 사실상 "JVM 시작 옵션"이에요(04-05의 클래스 초기화 시점).

#### 꺼진 `assert`는 JIT이 없애요

`$assertionsDisabled`가 `static final`이고 값이 `true`로 정해지면, JIT은 이 값을 **상수로 취급**해서 `assert` 전체를 죽은 코드로 제거해요(04-15의 `static final` 상수 접기). 그래서 운영에서 꺼진 `assert`는 **기계어에 남지 않아요.** 인터프리터 단계에서는 `getstatic`과 분기 하나가 남지만 무시할 만해요. 다만 `assert`가 아주 많으면 바이트코드가 커져서 **인라인 한도**(바이트코드 크기 기준)에 영향을 줄 수 있다는 게 알려진 미묘한 비용이에요 → [[17-03_JIT_최적화_기법|17-03 JIT 최적화 기법]]

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.4 | `assert` 키워드, `AssertionError`, `-ea`/`-da`/`-esa` | JSR 41 |
| 5 | `assert`가 완전한 키워드로 정착(1.4에서는 `-source 1.4`가 필요했음) | JDK 5 |
| 7 | `AssertionError(String, Throwable)` 생성자 | JDK 7 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`assert`는 테스트 코드의 `assertEquals`와 같다"
> **사실**: 이름만 비슷해요. JUnit의 `assertEquals`·AssertJ의 `assertThat`은 **테스트 코드**에서 항상 동작하는 검증 메서드이고, 자바 언어의 `assert`는 **제품 코드** 안에 넣어 두고 `-ea`일 때만 동작하는 문장이에요 → [[21-05_AssertJ|21-05 AssertJ]]

> [!bug] 🙅 흔한 오해: "`assert`는 쓸모없으니 아무도 안 쓴다"
> **사실**: JDK 자체 코드에도 내부 불변식 검사용 `assert`가 많이 있어요(`-esa`로 켤 수 있어요). 테스트 실행 시 기본으로 켜지니, 복잡한 자료구조나 알고리즘의 불변식을 적어 두면 테스트가 그 불변식까지 검사해 주는 셈이에요.

### 🏭 20년차 실무 노트

- **복잡한 내부 상태에는 `checkInvariants()` + `assert`.** 자료구조나 상태 기계를 직접 구현한다면 불변식을 검사하는 메서드를 만들고 변경 메서드 끝에 `assert checkInvariants();`를 두세요. 운영 비용 없이 테스트가 모든 경로에서 불변식을 확인해요.
- **팀 규칙을 정하세요.** "`assert`는 private 메서드와 내부 불변식에만, 공개 API 인자는 `Objects`/표준 예외로" 같은 규칙을 정하고, 부수 효과 있는 `assert`는 정적 분석(Error Prone의 관련 검사, IntelliJ 검사)으로 막아요.
- **운영에서 `-ea`를 켤지는 신중하게.** 켜면 비싼 불변식 검사가 운영 성능을 먹고, 그동안 숨어 있던 `AssertionError`가 갑자기 터질 수 있어요. 켜려면 스테이징에서 충분히 돌려 보세요.

> [!danger] 🔥 실무 사고 — "테스트는 다 통과했는데 운영에서만 주문 합계가 틀려요"
> **증상**: 장바구니 합계가 운영에서만 가끔 틀렸어요. 같은 데이터로 테스트를 돌리면 항상 맞았어요.
> **원인**: 합계 계산 코드에 `assert cart.normalize() : "정규화 실패";`가 있었어요. `normalize()`는 같은 상품의 중복 줄을 합치는 **로직**이었는데, 누군가 "정규화가 잘 됐는지 확인하는 코드"로 착각하고 `assert` 안에 넣었어요. 테스트(`-ea`)에서는 실행돼 중복이 합쳐졌고, 운영(꺼짐)에서는 실행되지 않아 중복 줄이 남아 할인 계산이 어긋났어요(퀴즈 2와 같은 구조).
> **해결**: `cart.normalize();`를 `assert` 밖으로 꺼내고, 정규화 결과는 `assert cart.isNormalized();`(읽기만 하는 검사)로 따로 확인하게 했어요. 부수 효과 있는 `assert`를 잡는 정적 분석 규칙도 켰어요.
> **교훈**: `assert` 안의 코드는 **운영에서 존재하지 않는다**고 생각하세요. "테스트에서는 되는데 운영에서만"이라는 증상이면 `assert`·`-ea` 차이를 의심해 볼 만해요.

### 🎤 면접 포인트

> [!question]- Q. 자바의 `assert`는 언제 쓰고, 언제 쓰면 안 되나요?
> **답변 뼈대**: `assert`는 기본적으로 비활성화되어 있고 `-ea` 옵션으로 켰을 때만 조건을 평가하며, 거짓이면 `AssertionError`를 던집니다. 꺼져 있으면 조건식 자체가 실행되지 않습니다. 그래서 프로그램이 올바르다면 항상 참이어야 하는 내부 불변식, 사후 조건, 도달할 수 없는 경로 같은 "내 코드의 정확성"을 개발과 테스트 단계에서 검증하는 데 씁니다. 반대로 공개 메서드의 인자 검사, 보안이나 업무 규칙 검사처럼 운영에서도 반드시 동작해야 하는 검사에는 쓰면 안 되고, 부수 효과가 있는 식을 넣으면 활성화 여부에 따라 동작이 달라지므로 금지합니다. 도달 불가 지점은 항상 동작하는 `throw new AssertionError()`를 씁니다.
> **꼬리 질문** → "`assert`는 어떻게 구현되나요?" → 컴파일러가 클래스에 `static final boolean $assertionsDisabled` 필드를 만들고 클래스 초기화 때 `desiredAssertionStatus()`로 값을 정한 뒤, 각 `assert`를 이 필드를 확인하는 `if`문으로 바꿉니다. 꺼져 있으면 JIT이 상수로 보고 코드를 제거합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `Asserts.java`(기본/`-ea` 비교: 조건식 미실행, 부수 효과 차이, `AssertionError` 메시지, `AssertionError`로 도달 불가 표시), `javap -c -p`(`$assertionsDisabled`, `desiredAssertionStatus`, `AssertionError.<init>(Object)`)
- 실행 확인(2026-12-30, JDK 25.0.5.1): `Contract.java`(기본/`-ea` 비교: 사전 조건은 늘 동작, 사후 조건은 `-ea`에서만 버그를 잡음)
- 버트런드 마이어 『Object-Oriented Software Construction』(계약에 의한 설계, 에펠 언어의 `require`·`ensure`·`invariant`)
- JLS 25 §14.10 (The `assert` Statement: 비활성 시 평가하지 않음, 변환 규칙), §12.4.2 (클래스 초기화 시점의 활성 여부 결정)
- `java.lang.Class#desiredAssertionStatus`, `java.lang.ClassLoader#setDefaultAssertionStatus` Javadoc · Oracle 문서 "Programming With Assertions" · JSR 41
