---
id: "03-19"
title: 주석과 Javadoc
part: "[[03-00_기본_문법_지도]]"
level: 1
since: ""
checked_jdk: 25
status: review
prereq: ["[[02-11_코드_컨벤션과_좋은_이름_짓기]]", "[[03-13_메서드_기초]]"]
aliases: [주석, comment, 한 줄 주석, 블록 주석, 문서 주석, Javadoc, javadoc 태그, "@param", "@return", "@throws", "@see", "@since", "@deprecated", "{@code}", "{@link}", "{@snippet}", 마크다운 문서 주석, ///, doclint, "@Deprecated forRemoval"]
tags: [java/basics, level/1]
---

# 03-19. 주석과 Javadoc — 무엇을 적고, 어떻게 문서가 되나

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 좋은 이름은 코드가 "무엇을 하는지"를 말해 준다고 했어요([[02-11_코드_컨벤션과_좋은_이름_짓기|02-11]]).
> **이 노트**에서는 이름으로 다 말할 수 없는 것을 적는 **주석**을 정리해요. 주석의 세 종류, 좋은 주석과 나쁜 주석, 그리고 `/** */` 주석 몇 줄로 자바 공식 API 문서 같은 HTML을 만들어 주는 **Javadoc**까지요. 자바 18의 `{@snippet}`, 자바 23의 **마크다운 문서 주석**(`///`)도 직접 만들어 봐요.
> **다음**에는 3장의 마지막으로, 자바의 모든 키워드와 이름 규칙을 한 번에 정리해요: [[03-20_키워드·식별자_총정리|03-20 키워드·식별자 총정리]]
>
> **본편** 약 14분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌱 Lv1

## 1. 한 문장으로, 그리고 비유

> **주석은 컴파일러가 무시하는, 사람을 위한 글이에요. `//`와 `/* */`는 코드 안의 메모이고, `/** */`(또는 23부터 `///`)는 Javadoc 도구가 읽어서 API 문서(HTML)로 만드는 문서 주석이에요. 좋은 주석은 "무엇"이 아니라 "왜"를 적어요.**

> [!tip] 🏭 자바 공장 비유 — 지시서 여백의 메모와 사용 설명서
> 지시서(코드) 여백에 연필로 적은 메모가 **주석**이에요. 번역가(`javac`)는 메모를 읽지 않고 지시만 번역해요. 그래서 메모는 다음에 이 지시서를 고칠 동료를 위한 거예요. "여기서 왜 순서를 이렇게 했는지" 같은 것들이요.
> 지시서 맨 위의 **정해진 양식 칸**(`/** */`)에 적은 글은 따로 모아서 **사용 설명서**(API 문서)로 인쇄돼요. 이 설명서는 지시서 안쪽을 볼 필요가 없는 **사용자**를 위한 거예요.
>
> **비유가 깨지는 지점**: 번역가가 메모를 **완전히** 무시하는 건 아니에요. 메모 속의 `\u000a` 같은 유니코드 이스케이프는 읽기 전에 바뀌어서 코드가 될 수 있어요(03-03). 그리고 메모는 지시서가 바뀌어도 **저절로 고쳐지지 않아서**, 오래된 메모는 거짓말이 돼요.

## 2. 왜 필요할까 — 코드가 말하지 못하는 것

```java
return isMember ? sum * 90 / 100 : sum;
```

이 줄은 "무엇을" 하는지는 잘 보여요. 그런데 이런 건 안 보여요.

- **왜** 나누기를 곱하기 **뒤에** 했을까? (`sum / 100 * 90`과 결과가 달라요. 정수 나눗셈 오차가 커져요)
- 이 메서드를 쓰는 사람은 무엇을 넘겨야 하고, 무엇이 돌아오고, **언제 예외가 나는지**?

첫 번째는 코드를 고칠 사람을 위한 **주석**이, 두 번째는 코드를 쓸 사람을 위한 **문서**(Javadoc)가 답해요. `String`, `List` 같은 표준 클래스를 쓰면서 우리가 보는 공식 API 문서가 바로 JDK 소스의 Javadoc 주석으로 만든 거예요.

## 3. 주석의 세 종류

```java
// 한 줄 주석: 줄 끝까지

/* 블록 주석:
   여러 줄 가능. 단, 안에 또 블록 주석을 넣을 수는 없어요 */

/**
 * 문서 주석: Javadoc이 읽어요. 클래스·필드·메서드 바로 위에.
 */

/// 마크다운 문서 주석(23+): 줄마다 ///로 시작
```

블록 주석은 **겹칠 수 없어요.** `/* … /* … */ … */`는 첫 `*/`에서 끝나 버려서 뒤의 `… */`가 코드로 읽혀 컴파일 오류가 나요. 코드 덩어리를 잠시 막을 땐 IDE의 줄 주석 단축키(`Ctrl+/`, `⌘/`)를 써요.

## 4. 좋은 주석, 나쁜 주석

| 좋은 주석 👍 | 나쁜 주석 👎 |
|---|---|
| **왜**: `// 곱하고 나누면 반올림 오차가 한 번만 생겨요` | **무엇**을 반복: `i++; // i를 1 증가` |
| 의도·제약: `// 외부 API가 초당 10회 제한이라 여기서 줄 세움` | 거짓말이 된 주석(코드는 바뀌었는데 주석은 그대로) |
| 경고: `// 이 순서를 바꾸면 데드락이 생겨요(이슈 #123)` | 주석 처리한 옛 코드 덩어리(버전 관리가 기억해요) |
| `TODO`/`FIXME` + 담당·이슈 번호 | 이름을 못 지어서 단 설명 `int d; // 경과 일수` |

원칙은 02-11과 같아요. **"무엇"은 이름이 말하게 하고, 주석은 이름으로 말할 수 없는 "왜"를 적어요.** 주석이 필요하다고 느껴지면, 먼저 이름이나 메서드 추출로 코드가 스스로 말하게 할 수 없는지 봐요.

## 5. Javadoc — 문서 주석에서 API 문서로

실습 파일 `PriceCalculator.java`의 한 메서드예요.

```java
/**
 * 상품 가격들의 합계를 구해요. 회원이면 할인을 적용해요.        ← 첫 문장 = 요약(목록에 표시)
 *
 * <p>사용 예:                                                ← 본문에 HTML을 써요
 * {@snippet :
 * long total = PriceCalculator.total(new long[] {12000, 8000}, true);
 * }
 *
 * @param prices   상품 가격들(원). {@code null}이면 안 돼요      ← 매개변수마다
 * @param isMember 회원이면 {@code true}
 * @return 할인까지 적용한 합계(원)                              ← 반환값
 * @throws ArithmeticException 합계가 {@code long} 범위를 넘으면 ← 던지는 예외
 * @see #MEMBER_DISCOUNT_PERCENT                               ← 함께 볼 것
 */
public static long total(long[] prices, boolean isMember) { … }
```

### 자주 쓰는 태그

| 태그 | 뜻 |
|---|---|
| `@param 이름 설명` | 매개변수 설명 |
| `@return 설명` | 반환값 설명 |
| `@throws 예외 설명` | 어떤 조건에서 어떤 예외가 나는지 |
| `@see 대상` | 함께 볼 클래스·메서드 |
| `@since 버전` | 처음 생긴 버전(JDK 문서의 `@since 25` 같은 것) |
| `@deprecated 설명` | 쓰지 말라는 표시와 대안(아래) |
| `{@code 코드}` | 본문 안의 코드 모양 글자 |
| `{@link 클래스#메서드}` | 다른 API로 가는 링크 |
| `{@snippet : …}` (18+) | 예제 코드 블록(강조·링크 표시 가능) |

`javadoc` 명령으로 HTML을 만들어요(JDK에 들어 있어요, 02-02).

```bash
javadoc -d docs -sourcepath src com.example
```

`docs/index.html`을 열면 표준 API 문서와 같은 모양의 문서가 나와요. 이때 경고도 함께 나와요(JDK 25 실제 출력).

```text
PriceCalculator.java:57: warning: no @param for prices
PriceCalculator.java:57: warning: no @return
PriceCalculator.java:11: warning: use of default constructor, which does not provide a comment
PriceCalculator.java:63: warning: no comment
```

빠진 `@param`·`@return`, 문서 주석이 없는 공개 메서드를 알려 줘요. 컴파일할 때 `javac -Xdoclint:all`로도 같은 검사를 할 수 있어요.

> [!example]- 🔮 예측해 보기: 문서 주석의 첫 문장은 왜 특별할까요? (생각한 뒤 펼치기)
> 첫 문장(첫 마침표까지)은 **요약**으로 따로 뽑혀서, 클래스의 메서드 목록 표에 한 줄 설명으로 나와요. 그래서 첫 문장만 읽어도 무슨 메서드인지 알 수 있게 써야 해요. "이 메서드는 …하는 메서드입니다"처럼 군더더기를 붙이지 말고, `"상품 가격들의 합계를 구해요."`처럼 **동사로 바로** 시작하는 게 표준 API의 관례예요(`String.length()`: "Returns the length of this string.").

### `@deprecated`와 `@Deprecated`

```java
/**
 * @deprecated 넘침을 검사하지 않아요. {@link #total(long[], boolean)}을 쓰세요.   ← 문서: 왜, 대신 무엇을
 */
@Deprecated(since = "1.1", forRemoval = true)                                    ← 컴파일러: 경고를 내라
public static int legacyTotal(int[] prices) { … }
```

문서 태그(`@deprecated`, 소문자)는 **사람에게** 이유와 대안을 알려 주고, 어노테이션(`@Deprecated`, 대문자)은 **컴파일러에게** 알려서 쓰는 쪽에 경고를 내게 해요. `forRemoval = true`(9+)면 경고가 더 강해져요.

```text
warning: [removal] legacyTotal(int[]) in PriceCalculator has been deprecated and marked for removal
```

### 마크다운 문서 주석 (☕23+)

HTML 태그(`<p>`, `<b>`) 대신 **마크다운**으로 문서 주석을 쓸 수 있어요. 줄마다 `///`로 시작해요(JEP 467).

```java
/// 배송비를 구해요. **3만 원 이상**이면 무료예요.
///
/// 링크도 대괄호로: [#total(long[], boolean)]
///
/// @param total 상품 합계(원)
/// @return 배송비(원)
public static long shippingFee(long total) { … }
```

JDK 25의 `javadoc`으로 만들면 `**3만 원 이상**`이 `<strong>3만 원 이상</strong>`으로 바뀌어 있어요(실습에서 확인). 태그(`@param` 등)는 그대로 써요.

**핵심 정리** — 문서 주석(`/** */`, `///`)은 클래스·메서드 **바로 위**에. 첫 문장은 요약, `@param`·`@return`·`@throws`는 빠짐없이. `javadoc`이 HTML 문서를 만들고 빠진 걸 경고해요. 폐기할 API는 `@deprecated`(이유·대안) + `@Deprecated`(경고).

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `//` 한 줄, `/* */` 블록(**겹칠 수 없음**), `/** */` 문서 주석, `///` 마크다운 문서 주석(23+)
> 2. 주석은 **"왜"** 를 적어요. "무엇"은 이름이, 이력은 버전 관리가
> 3. 주석 처리한 옛 코드는 지우고, 거짓말이 된 주석은 고쳐요
> 4. Javadoc 태그: `@param` `@return` `@throws` `@see` `@since` `@deprecated`, `{@code}` `{@link}` `{@snippet}`(18+)
> 5. **첫 문장 = 요약**(목록 표에 표시). 동사로 바로 시작
> 6. `javadoc -d docs -sourcepath src 패키지` → HTML. 빠진 태그는 경고(`javac -Xdoclint:all`도)
> 7. 폐기: `@deprecated`(문서, 이유·대안) + `@Deprecated(since, forRemoval)`(컴파일러 경고)

## 7. ✅ 스스로 설명해 보기

- [ ] 주석의 세(네) 종류와 각각의 쓰임을 말할 수 있다
- [ ] 좋은 주석과 나쁜 주석의 예를 하나씩 들 수 있다
- [ ] 공개 메서드에 `@param`·`@return`·`@throws`를 갖춘 Javadoc을 쓸 수 있다
- [ ] `@deprecated`와 `@Deprecated`의 차이를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 아래 코드는 컴파일될까요? (클릭해서 정답 확인)
> ```java
> /* 임시로 막아 둠
> int a = 1; /* a는 개수 */
> int b = 2;
> */
> ```
> **정답**: **안 돼요.**
> **해설**: 블록 주석은 겹칠 수 없어서, 첫 `/*`는 둘째 줄 끝의 `*/`에서 끝나요. 그러면 `int b = 2;`는 코드가 되고, 마지막 줄의 `*/`는 혼자 남아 문법 오류가 나요. 코드를 막을 땐 줄 주석(`//`)을 쓰거나, 더 좋게는 그냥 지우고 버전 관리에 맡겨요.

> [!example]- 🧩 퀴즈 2: 팀원이 이렇게 썼어요. 무엇이 문제일까요? (클릭해서 정답 확인)
> ```java
> // 사용자 목록을 가져온다
> List<User> list = repo.findAll();
> // 목록을 돌면서
> for (User u : list) {
>     // 나이가 19 이상이면 추가한다
>     if (u.age() >= 19) result.add(u);
> }
> ```
> **정답**: 주석이 모두 코드를 **다시 읽어 주기**만 해요. 정보가 늘지 않고, 코드가 바뀌면 거짓말이 될 거리만 늘었어요.
> **해설**: 대신 이름으로 말하게 해요: `List<User> adults = users.stream().filter(User::isAdult).toList();`. 그리고 정말 필요한 정보, 예를 들어 "왜 19세인지(법적 기준, 국가별로 다를 수 있음)"만 주석으로 남겨요.

> [!success] ➡️ 다음 노트
> [[03-20_키워드·식별자_총정리|03-20 키워드·식별자 총정리]] — `goto`는 왜 예약어일까요? `var`, `record`, `yield`는 왜 변수 이름으로 쓸 수 있을까요? 자바의 모든 키워드를 한 장에 정리하며 3장을 마쳐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작 → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/03-19/src/com/example/PriceCalculator.java`

> [!todo] 🛠️ 실습 1 — API 문서 만들기
> ```bash
> cd _examples/03-19
> javadoc -d docs -sourcepath src com.example
> open docs/index.html          # 윈도는 start, 리눅스는 xdg-open
> ```
> 경고 4개를 확인하고, `noDoc` 메서드에 문서 주석을 달아 경고를 없애 보세요. `{@snippet}`의 `@highlight`가 `true`를 굵게 표시한 것, 마크다운 주석의 굵은 글씨, "Deprecated, for removal" 표시도 확인해요.

> [!todo] 🛠️ 실습 2 — 컴파일하며 문서 검사
> ```bash
> javac -Xdoclint:all -d out src/com/example/PriceCalculator.java
> ```

### 🔬 내부 동작

#### 주석은 클래스 파일에 남지 않아요

`javac`는 소스를 토큰으로 나눌 때(03-03의 유니코드 이스케이프 변환 **다음** 단계) 주석을 버려요. 문서 주석도 마찬가지라, **클래스 파일에는 주석이 한 글자도 없어요.** 그래서 JAR만 받은 라이브러리는 IDE에서 Javadoc이 안 보이고, 라이브러리 배포자는 문서를 위해 `-javadoc.jar`(HTML)나 `-sources.jar`(소스)를 따로 올려요. 반면 `@Deprecated`는 **어노테이션**이라 클래스 파일에 남고(`RuntimeVisibleAnnotations`), 그래서 JAR만 쓰는 쪽에서도 컴파일러가 경고를 낼 수 있어요 → [[19-03_어노테이션_심화|19-03 어노테이션 심화]]

#### `javadoc`은 컴파일러의 앞부분을 써요

`javadoc` 도구는 `javac`와 같은 파서로 소스를 읽어서, 클래스·메서드 구조와 그 위의 문서 주석을 함께 분석해요(`com.sun.source.doctree` API). 그래서 `{@link #total(long[], boolean)}`처럼 **존재하지 않는 메서드를 가리키면** 오류를 낼 수 있어요. 주석인데도 "컴파일되는" 문서인 셈이에요. `{@snippet}`은 예제 코드를 별도 파일에서 가져와 **실제로 컴파일되는 코드**로 관리할 수도 있어서(외부 스니펫), 문서의 예제가 낡지 않게 해 줘요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `//`, `/* */`, `/** */`와 `javadoc` 도구 | |
| 5 | `@Deprecated` 어노테이션(전에는 `@deprecated` 태그만) | |
| 8 | `-Xdoclint`(문서 주석 검사), JDK 문서에 `@apiNote`·`@implSpec`·`@implNote` 관례 | |
| 9 | `@Deprecated(since, forRemoval)`, Javadoc 검색창·HTML5 출력 | JEP 277, JEP 225 |
| 18 | **`{@snippet}`** | JEP 413 |
| 23 | **마크다운 문서 주석 `///`** | JEP 467 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "주석은 많을수록 좋다"
> **사실**: 주석도 **유지보수할 코드**예요. 코드가 바뀔 때 주석을 같이 고치지 않으면 틀린 정보가 돼요. 틀린 주석은 주석이 없는 것보다 해로워요. 꼭 필요한 "왜"만 남기고, 나머지는 이름과 구조로 표현해요.

> [!bug] 🙅 흔한 오해: "Javadoc은 공개 라이브러리 만드는 사람만 쓴다"
> **사실**: 회사 안의 공통 모듈, 팀 간 API, 오래 갈 서비스 코드도 결국 "남이 쓰는 코드"예요. IDE는 Javadoc을 마우스 오버로 보여 줘서(`Ctrl+Q`), 동료가 소스를 열지 않고도 메서드의 계약(매개변수 조건, 예외)을 알 수 있어요.

### 🏭 20년차 실무 노트

- **`@throws`와 "`null`이면?"은 꼭 적어요.** 메서드 사용자가 가장 궁금한 건 "무엇을 넘기면 안 되고, 언제 터지나"예요. 표준 API 문서도 `@throws NullPointerException if …`를 꼼꼼히 적어요 → [[25-07_API_설계_원칙|25-07 API 설계 원칙]]
- **`TODO`는 주인과 기한을 붙여요.** `// TODO` 혼자는 영원히 남아요. `// TODO(taein, #482): 재시도 횟수 설정으로 빼기`처럼 이슈와 연결하면 추적이 돼요.
- **주석보다 테스트가 더 정확한 문서예요.** "이 함수는 음수면 0을 돌려준다"는 주석은 틀려도 아무도 모르지만, 같은 내용의 테스트는 틀리면 빌드가 깨져요 → [[21-03_테스트의_기초|21-03 테스트의 기초]]

### 🎤 면접 포인트

> [!question]- Q. `@deprecated` 태그와 `@Deprecated` 어노테이션의 차이는?
> **답변 뼈대**: `@deprecated`는 Javadoc 태그로 사람이 읽는 문서에 폐기 이유와 대안을 적는 것이고, `@Deprecated`는 어노테이션으로 클래스 파일에 남아 컴파일러가 사용하는 코드에 경고를 내게 합니다. 둘을 함께 쓰는 게 관례입니다. 자바 9부터는 `@Deprecated(since = "…", forRemoval = true)`로 언제부터인지와 제거 예정 여부를 표시할 수 있고, 제거 예정이면 `[removal]` 경고가 나옵니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `javadoc -d docs -sourcepath src com.example`의 경고 4개(`no @param for prices`, `no @return`, `use of default constructor …`, `no comment`), 생성된 HTML의 `<strong>3만 원 이상</strong>`(마크다운 주석)·스니펫 강조·"Deprecated, for removal" 표시, `javac -Xdoclint:all` 경고, `[removal] legacyTotal(int[]) … has been deprecated and marked for removal` 경고
- JLS 25 §3.7 (Comments: 블록 주석은 중첩 불가)
- JEP 413 (Code Snippets in Java API Documentation), JEP 467 (Markdown Documentation Comments), JEP 277 (Enhanced Deprecation)
- "How to Write Doc Comments for the Javadoc Tool" (Oracle) — 첫 문장 요약 관례
