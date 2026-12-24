---
id: "07-07"
title: String API 총정리
part: "[[07-00_핵심_클래스_지도]]"
level: 1
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[07-01_String_기초와_불변성]]", "[[07-04_char와_유니코드]]"]
aliases: [String 메서드, String API, split, split 함정, replace vs replaceAll, replaceAll $, strip vs trim, isBlank, isEmpty, lines, repeat, indent, transform, formatted, stripIndent, translateEscapes, splitWithDelimiters, indexOf, contains, matches, compareTo, String.join, Pattern.quote, Matcher.quoteReplacement, StringUtils 대체]
tags: [java/core-classes, java/string, level/1]
---

# 07-07. String API 총정리 — 분류별 지도와 버전별로 추가된 메서드

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `String`의 성질(불변, 풀, 내부 구조)과 글자 단위(07-04)를 봤어요.
> **이 노트**는 매일 쓰는 `String` 메서드를 **분류별 지도**로 한 번에 정리하고, 실무 버그를 가장 많이 만드는 **`split`과 `replaceAll`의 함정**, 그리고 JDK 11 이후에 추가되어 외부 유틸 라이브러리를 대신하는 메서드들(`strip`, `isBlank`, `lines`, `repeat`, `formatted`…)을 실행 결과로 확인해요. 사전처럼 찾아보는 용도로도 써요.
> **다음**은 여러 줄 문자열을 쓰는 법, 텍스트 블록이에요: [[07-08_텍스트_블록|07-08 텍스트 블록]]
>
> **본편** 약 15분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌱 Lv1

## 1. 한 문장으로, 그리고 비유

> **`String`의 메서드는 크게 "길이·비어 있음 확인, 찾기, 자르기·나누기, 바꾸기, 비교, 다듬기, 만들기·변환"으로 나뉘어요. 모두 원본을 바꾸지 않고 결과를 돌려주고(07-01), 이름에 `regex`가 들어간 매개변수(`split`, `replaceAll`, `matches`)는 그 문자열을 **정규식**으로 해석한다는 점만 기억하면 대부분의 함정을 피할 수 있어요.**

> [!tip] 🏭 자바 공장 비유 — 서랍이 나뉜 공구함
> `String` 메서드는 **서랍이 나뉜 공구함**이에요. "찾기" 서랍엔 `indexOf`·`contains`, "자르기" 서랍엔 `substring`·`split`, "다듬기" 서랍엔 `strip`·`trim`이 있어요. 문제는 몇몇 공구가 **겉모습은 같은데 작동 원리가 다르다**는 거예요. `replace`는 글자 그대로 바꾸는 가위고, `replaceAll`은 패턴을 읽는 **정밀 기계**예요. `.` 하나를 넣었는데 정밀 기계는 "아무 글자"로 읽어요.
>
> **비유가 깨지는 지점**: 공구함은 시간이 지나도 그대로지만, `String`의 서랍은 **JDK 버전마다 늘어나요**. 예전엔 외부 라이브러리에서 빌려 쓰던 공구(`isBlank`, `repeat`)가 지금은 기본으로 들어 있어요(6절).

## 2. 왜 필요할까

`String` 메서드는 너무 익숙해서 오히려 **동작을 확인하지 않고** 써요. 그 결과가 이런 버그들이에요.

- CSV를 `split(",")`로 나눴는데 **끝의 빈 칸이 사라져** 열 개수가 틀려요.
- 버전 번호 `"1.2.3".split(".")`이 **빈 배열**이에요.
- `replaceAll("price", "$5")`가 **예외**를 던져요.
- `trim()`이 전각 공백을 못 지워 "같은 이름"이 중복 등록돼요.

## 3. 분류별 지도

| 분류 | 메서드 | 기억할 점 |
|---|---|---|
| 길이·비어 있음 | `length()`, `isEmpty()`(6), `isBlank()`(11) | `length()`는 `char` 수(07-04). `isBlank`는 공백만 있어도 `true` |
| 글자 꺼내기 | `charAt(i)`, `codePointAt(i)`, `chars()`, `codePoints()`, `toCharArray()` | `chars()`는 `int` 스트림 |
| 찾기 | `indexOf`, `lastIndexOf`, `contains`(5), `startsWith`, `endsWith`, `indexOf(ch, 시작, 끝)`(21) | 못 찾으면 `-1` |
| 자르기·나누기 | `substring(시작, 끝)`, `split(regex)`, `split(regex, limit)`, `splitWithDelimiters`(21), `lines()`(11) | 끝은 **제외**. `split`은 정규식(4절) |
| 바꾸기 | `replace(char, char)`, `replace(CharSequence, CharSequence)`(5), `replaceAll(regex, …)`, `replaceFirst` | `replace`는 글자 그대로 **전부** 바꿈(5절) |
| 비교 | `equals`, `equalsIgnoreCase`, `compareTo`, `compareToIgnoreCase`, `contentEquals`, `matches(regex)`, `regionMatches` | `matches`는 **전체**가 맞아야 함 |
| 다듬기 | `strip()`·`stripLeading()`·`stripTrailing()`(11), `trim()`, `indent(n)`(12), `stripIndent()`(15) | `strip`은 유니코드 공백, `trim`은 U+0020 이하만 |
| 대소문자 | `toUpperCase(Locale)`, `toLowerCase(Locale)` | 기계용은 `Locale.ROOT`(07-04) |
| 만들기 | `String.valueOf(…)`, `String.join(구분자, …)`(8), `repeat(n)`(11), `concat`, `formatted(…)`(15), `String.format(…)` | `join`은 `null`을 `"null"`로 |
| 변환 | `getBytes(Charset)`(6), `new String(bytes, Charset)`, `transform(f)`(12), `translateEscapes()`(15) | 바이트 변환은 **인코딩 명시**(01-06) |

## 4. `split`의 함정 다섯 가지

실습 `SplitTraps.java`예요(빈 문자열이 보이게 따옴표로 감쌌어요).

```text
① "a,b,,".split(",")        = 2개 ["a", "b"]
   "a,b,,".split(",", -1)    = 4개 ["a", "b", "", ""]
② ",a".split(",")           = 2개 ["", "a"]
   "".split(",")             = 1개 [""]
③ "1.2.3".split(".")        = 0개 []
   "1.2.3".split("\\.")      = 3개 ["1", "2", "3"]
   "a|b".split("|")          = 3개 ["a", "|", "b"]
   split(Pattern.quote("|"))   = 2개 ["a", "b"]
④ "a  b".split(" ")          = 3개 ["a", "", "b"]
   " a  b ".strip().split("\\s+") = 2개 ["a", "b"]
⑤ "a1b22c".splitWithDelimiters("\\d+", 0) = 5개 ["a", "1", "b", "22", "c"]
```

- ① **끝의 빈 문자열은 버려요.** CSV에서 마지막 열들이 비어 있으면 열 개수가 줄어요. 모두 남기려면 **`limit`에 `-1`**(음수)을 주세요.
- ② 반대로 **앞의** 빈 문자열은 남아요. 그리고 빈 문자열을 나누면 빈 배열이 아니라 `[""]`(1개)예요.
- ③ 인자는 **정규식**이에요. `.`은 "아무 글자"라 모든 글자가 구분자가 되고, 남은 빈 문자열은 ①의 규칙으로 전부 버려져 **0개**가 돼요. `|`는 "또는"이라 빈 패턴과 맞아 글자마다 나뉘어요. 정규식 특수 문자(`. $ | ( ) [ { ^ ? * + \`)를 글자 그대로 쓰려면 `\\.`처럼 이스케이프하거나 `Pattern.quote("|")`를 쓰세요.
- ④ 공백이 여러 개면 그 사이마다 빈 문자열이 생겨요. 단어로 나누려면 `strip()` 후 `\\s+`.
- ⑤ JDK 21의 `splitWithDelimiters`는 구분자도 결과에 남겨요.

> [!example]- 🔮 예측해 보기: 출력은? (클릭해서 정답 확인)
> ```java
> String line = "kim,,seoul,";
> System.out.println(line.split(",").length + " " + line.split(",", -1).length);
> System.out.println("2026-10-23".split("-").length + " " + "a.b".split(".").length);
> ```
> **정답**: `3 4`, `3 0`
> **해설**: `"kim,,seoul,"`은 `["kim", "", "seoul", ""]`인데 기본은 끝의 빈 칸을 버려 3개, `-1`이면 4개예요. 가운데의 빈 칸은 남아요. `-`는 정규식 특수 문자가 아니라 그대로 구분자예요. `.`은 특수 문자라 0개예요.

**핵심 정리** — `split`은 정규식. 끝의 빈 칸은 버림(`limit -1`로 유지), 앞의 빈 칸은 남김. 특수 문자는 `\\`나 `Pattern.quote`로.

## 5. `replace` vs `replaceAll`, 그리고 작은 함정들

실습 `ReplaceTraps.java`예요.

```text
① replace(".", "/")    = a/b/c
   replaceAll(".", "/") = /////   ← 정규식 . = 아무 글자
② replaceAll(…, "$5") → IndexOutOfBoundsException: No group 5
   quoteReplacement → $5, replace → $5
③ "abc".matches("b") = false, contains("b") = true  ← matches는 전체가 맞아야 함
④ "B".compareTo("a") = -31, "10".compareTo("9") = -8, "apple".compareTo("app") = 2
⑤ "hello".indexOf("z") = -1, indexOf('l', 0, 3) = 2, lastIndexOf('l') = 3
⑥ String.join(",", "a", null, "c") = a,null,c
⑦ "hi".chars() = [104, 105]  ← 글자가 아니라 int
```

- ① **`replace`도 모든 곳을 바꿔요.** 이름 때문에 `replace`는 하나만, `replaceAll`은 전부라고 오해하기 쉬운데, 차이는 개수가 아니라 **정규식이냐 아니냐**예요. 글자 그대로 바꾸려면 언제나 `replace`.
- ② `replaceAll`의 **바꿀 문자열**에서도 `$숫자`는 "그룹 참조", `\`는 이스케이프예요. 사용자 입력이나 금액(`$`)을 넣을 땐 `Matcher.quoteReplacement`로 감싸거나 `replace`를 쓰세요.
- ③ `matches`는 **문자열 전체**가 패턴과 맞아야 `true`예요. 일부를 찾으려면 `contains`나 `Pattern.compile(…).matcher(s).find()`.
- ④ `compareTo`는 **`char` 값**으로 비교해요. 대문자(`B`=66)가 소문자(`a`=97)보다 앞이고, 숫자 문자열은 자릿수와 상관없이 글자 순서라 `"10"`이 `"9"`보다 앞이에요. 한쪽이 다른 쪽의 앞부분이면 **길이 차**를 돌려줘요. 사람에게 보여 줄 정렬(한글 가나다순 등)은 `Collator`를 써요 → [[07-16_Locale과_국제화|07-16 Locale과 국제화]]
- ⑥ `String.join`은 `null` 요소를 `"null"`로 붙여요.

> [!warning] ⚠️ 함정: 반복문 안의 `replaceAll`·`split`은 매번 정규식을 컴파일해요
> `replaceAll`은 호출할 때마다 `Pattern.compile(regex)`를 해요. 수백만 줄을 처리하는 반복문이라면 `private static final Pattern P = Pattern.compile(…)`로 **한 번만** 컴파일하고 `P.matcher(s).replaceAll(…)`을 쓰세요. `split`은 한 글자짜리 일반 구분자(`","`, `"\t"`)나 `"\\."`처럼 이스케이프된 두 글자에는 정규식 없이 처리하는 **빠른 경로**가 있어서 괜찮아요(🔎) → [[07-10_정규표현식|07-10 정규표현식]]

**핵심 정리** — 글자 그대로는 `replace`(전부 바꿈), 패턴은 `replaceAll`(바꿀 문자열의 `$`·`\` 주의). `matches`는 전체 일치, `compareTo`는 `char` 값 순서.

## 6. JDK 11 이후의 새 메서드 — 외부 유틸을 대신하는 것들

실습 `NewApis.java`예요.

```text
① trim: [　 hello]  strip: [hello]  ← U+3000(전각 공백)
② "".isEmpty()=true  "  ".isEmpty()=false  "  ".isBlank()=true  "\u00A0".isBlank()=false
③ lines(): [a, b, c, d]  vs split("\n"): [a\r, b\rc, d]
④ "=".repeat(10) = ==========
⑤ indent(4): "    line1\n    line2\n"
⑥ transform: 84
⑦ formatted: 태인님 1,234,567원
⑧ translateEscapes: 탭	끝 / stripIndent: [a⏎  b]
```

- ① `strip()`은 유니코드 공백(`Character.isWhitespace`) 기준이라 전각 공백(U+3000)도 지워요. `trim()`은 U+0020 이하의 제어 문자만 지워요. 단, 둘 다 NBSP(U+00A0)는 못 지워요(07-04).
- ② `isBlank()`는 "비어 있거나 공백뿐"이에요. NBSP만 있는 문자열은 공백으로 치지 않아요.
- ③ `lines()`는 `\r\n`, `\r`, `\n`을 **모두** 줄바꿈으로 인식해요. `split("\n")`은 윈도 줄바꿈의 `\r`을 남기고 옛 맥 줄바꿈(`\r`)은 못 나눠요.
- ⑤ `indent(n)`은 줄마다 앞에 공백을 더하고(음수면 제거), **끝에 줄바꿈을 붙여요.**
- ⑥ `transform(f)`은 `f.apply(this)`예요. 메서드 체인 중간에 내 함수를 끼울 때 써요.
- ⑦ `formatted`는 `String.format(this, …)`과 같아요(07-09). ⑧은 텍스트 블록과 함께 쓰는 메서드예요(07-08).

| 예전에 쓰던 것 | 지금 JDK 기본 |
|---|---|
| Apache `StringUtils.isBlank(s)` | `s == null \|\| s.isBlank()`(11) |
| `StringUtils.strip(s)` | `s.strip()`(11) |
| `StringUtils.repeat("=", 10)`, Guava `Strings.repeat` | `"=".repeat(10)`(11) |
| Guava `Joiner.on(",").join(list)` | `String.join(",", list)`(8) |
| `BufferedReader`로 줄 나누기 | `s.lines()`(11) |
| `StringUtils.defaultIfBlank(s, "기본")` | `s == null \|\| s.isBlank() ? "기본" : s` 또는 `Objects.requireNonNullElse` 조합 |

다만 `StringUtils`의 장점인 **`null` 안전성**(`null`을 넣어도 예외가 안 남)은 JDK 메서드에 없어요. `null`이 올 수 있으면 먼저 확인하세요(06-10).

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 매개변수 이름이 `regex`인 메서드(`split`, `replaceAll`, `replaceFirst`, `matches`)는 **정규식**으로 해석
> 2. `split`: 끝의 빈 칸은 버림(`limit -1`로 유지), 앞의 빈 칸은 남음, `"".split(",")`은 `[""]`, 특수 문자는 `\\`·`Pattern.quote`
> 3. `replace`도 전부 바꿈(글자 그대로). `replaceAll`의 바꿀 문자열에서 `$`·`\`는 특수 → `Matcher.quoteReplacement`
> 4. `matches` = 전체 일치, `compareTo` = `char` 값 순서(`"B" < "a"`, `"10" < "9"`)
> 5. `strip`(유니코드 공백) vs `trim`(U+0020 이하), `isBlank`(11), `lines`(11, 모든 줄바꿈), `repeat`(11), `indent`·`transform`(12), `formatted`·`stripIndent`·`translateEscapes`(15), `splitWithDelimiters`(21)
> 6. 반복문의 `replaceAll`은 `Pattern`을 미리 컴파일

## 8. ✅ 스스로 설명해 보기

- [ ] `"a,b,,".split(",")`의 결과와 끝의 빈 칸을 유지하는 법을 말할 수 있다
- [ ] `replace`와 `replaceAll`의 진짜 차이를 말할 수 있다
- [ ] `trim()`과 `strip()`의 차이를 말할 수 있다
- [ ] `"10".compareTo("9")`가 음수인 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> System.out.println("a+b+c".split("+").length);
> ```
> **정답**: 출력 대신 `PatternSyntaxException`(Dangling meta character '+')이 나요.
> **해설**: `+`는 정규식에서 "앞의 것이 한 번 이상"이라는 뜻인데 앞에 아무것도 없어서 문법 오류예요. `split("\\+")` 또는 `split(Pattern.quote("+"))`로 고치면 3개예요. 정규식 특수 문자는 `. $ | ( ) [ { ^ ? * + \`예요.

> [!example]- 🧩 퀴즈 2: CSV 파싱 버그 (클릭해서 정답 확인)
> ```java
> String[] cols = "1001,김태인,,".split(",");   // 번호,이름,전화,메모
> String memo = cols[3];
> ```
> **정답**: `ArrayIndexOutOfBoundsException`(배열 길이 2)
> **해설**: 끝의 빈 칸 두 개(전화, 메모)가 버려져 `["1001", "김태인"]`만 남아요. `split(",", -1)`로 고치면 4개예요. 다만 진짜 CSV에는 따옴표로 감싼 쉼표(`"서울, 강남"`)도 있으니, 실무에서는 CSV 라이브러리를 쓰는 게 안전해요.

> [!success] ➡️ 다음 노트
> [[07-08_텍스트_블록|07-08 텍스트 블록]] — `"""`로 여러 줄 문자열을 쓰는 법, 들여쓰기가 어떻게 계산되는지, `\`와 `\s` 이스케이프를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`split`의 빠른 경로, `replaceAll`의 매번 컴파일, `compareTo`가 돌려주는 값, `indexOf` 인트린식) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/07-07/` (`SplitTraps.java`, `ReplaceTraps.java`, `NewApis.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/07-07
> javac -d out *.java
> java -cp out SplitTraps
> java -cp out ReplaceTraps
> java -cp out NewApis
> ```
> JShell(02-09)에서 `"a,b,,".split(",", -1)`처럼 한 줄씩 바꿔 보면 규칙이 빨리 익어요.

### 🔬 내부 동작

#### `split`의 빠른 경로

JDK 소스의 `split`은 정규식 엔진을 쓰기 전에 먼저 확인해요. 구분자가 ① 정규식 특수 문자(`.$|()[{^?*+\`)가 **아닌 한 글자**이거나 ② `\`로 시작하는 **두 글자**(두 번째가 숫자·영문자가 아님, 예: `"\\."`, `"\\|"`)면, `Pattern`을 만들지 않고 `indexOf`로 직접 잘라요. 그래서 `split(",")`, `split("\t")`, `split("\\.")`은 빠르고, `split("\\s+")`, `split(", ")`(두 글자, 이스케이프 아님)는 매번 `Pattern.compile`을 거쳐요. 반면 `replaceAll`은 무조건 `Pattern.compile(regex).matcher(this).replaceAll(replacement)`예요.

#### `compareTo`가 돌려주는 값

Javadoc에 정해져 있어요. 처음 다른 위치 `k`가 있으면 `this.charAt(k) - other.charAt(k)`, 없으면(한쪽이 다른 쪽의 앞부분이면) `this.length() - other.length()`. 실습의 `-31`은 `'B'(66) - 'a'(97)`, `2`는 `5 - 3`이에요. 그래서 "음수/0/양수"만 믿고 **구체적인 값에 의존하지 마세요**(다른 `Comparable` 구현은 -1/0/1만 돌려주기도 해요) → [[10-07_Comparable과_Comparator|10-07 Comparable과 Comparator]]

#### `indexOf`·`equals`는 CPU 명령으로

`indexOf`, `equals`, `compareTo`, `hashCode` 같은 핵심 메서드는 HotSpot이 SIMD 명령을 쓰는 **인트린식**으로 바꿔 실행해요(07-03 🔬). 그래서 직접 `for`문으로 글자를 비교하는 것보다 빠른 경우가 많아요. "더 빠르게 하려고" 표준 메서드를 손으로 다시 짜는 건 대개 손해예요.

### 🕰️ 버전별 변화

| 버전 | 추가된 것 | 근거 |
|---|---|---|
| 1.4 | `split`, `replaceAll`, `replaceFirst`, `matches`, `subSequence`, `contentEquals(StringBuffer)` | JDK 1.4(`java.util.regex` 도입) |
| 5 | `contains`, `replace(CharSequence, CharSequence)`, `String.format`, 코드 포인트 메서드 | JDK 5 |
| 6 | `isEmpty`, `getBytes(Charset)`, `new String(bytes, Charset)` | JDK 6 |
| 8 | `String.join`, `chars()`·`codePoints()`(`CharSequence` 기본 메서드) | JDK 8 |
| 11 | `strip`·`stripLeading`·`stripTrailing`, `isBlank`, `lines`, `repeat` | JDK 11 |
| 12 | `indent`, `transform`, `describeConstable` | JDK 12 |
| 15 | `formatted`, `stripIndent`, `translateEscapes`(텍스트 블록과 함께) | JEP 378 |
| 21 | `splitWithDelimiters`, `indexOf(ch/str, 시작, 끝)` | JDK 21 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`replace`는 처음 하나만, `replaceAll`은 전부 바꾼다"
> **사실**: 둘 다 **전부** 바꿔요. 차이는 정규식 해석 여부예요. 처음 하나만 바꾸는 건 `replaceFirst`(정규식)예요.

> [!bug] 🙅 흔한 오해: "`trim()`과 `strip()`은 같다"
> **사실**: `trim()`은 1.0 시절 정의대로 코드 값 U+0020 이하만 지워요. `strip()`은 유니코드 공백(전각 공백 U+3000, 각종 공백 문자)까지 지워요. 새 코드는 `strip()`을 쓰세요. 단, 둘 다 NBSP(U+00A0)는 못 지워요.

### 🏭 20년차 실무 노트

- **입력 정규화 한 곳 만들기.** 사용자 입력은 `strip()` + NBSP·전각 공백 치환 + 필요하면 `Normalizer`(01-06)를 **한 함수**에 모아 경계에서 한 번 적용하세요. 메서드마다 `trim()`을 흩뿌리면 빠지는 곳이 생겨요.
- **`split`은 간단한 형식에만.** 따옴표·이스케이프가 있는 CSV, 키=값 설정, URL 쿼리는 전용 파서(CSV 라이브러리, `URI`, `Properties`)를 쓰세요.
- **정적 분석이 잡아 주는 것들**: `split`의 빈 문자열 처리 함정(Error Prone `StringSplitter`: 끝의 빈 칸이 사라지는 동작을 경고하고 Guava `Splitter` 등을 권함), 결과를 버린 `strip()`(07-01), 로캘 없는 대소문자 변환(07-04).

> [!danger] 🔥 실무 사고 — "엑셀로 받은 주문 파일의 일부 행이 사라져요"
> **증상**: 거래처가 보낸 주문 파일을 처리하는 배치가 가끔 "메모" 열이 빈 행에서 `ArrayIndexOutOfBoundsException`을 내고, 그 행이 통째로 누락됐어요.
> **원인**: `line.split(",")`로 열을 나눴어요. 마지막 열들(메모, 비고)이 비어 있으면 **끝의 빈 문자열이 버려져** 배열이 짧아졌고, `cols[7]`에서 예외가 났어요. 예외를 행 단위로 잡아 로그만 남기고 넘어가서(06-11의 삼키기) 누락을 한참 뒤에야 알았어요.
> **해결**: `split(",", -1)`로 바꾸고, 열 개수가 맞지 않는 행은 **실패로 집계**해 배치 결과에 드러나게 했어요. 이후 따옴표 안의 쉼표 문제까지 겪고 CSV 라이브러리로 교체했어요.
> **교훈**: `split`의 기본 동작(끝의 빈 칸 제거)은 데이터 형식과 맞지 않을 때가 많아요. 그리고 "행 단위로 잡고 넘어가기"는 실패를 **세어서 보이게** 해야 해요.

### 🎤 면접 포인트

> [!question]- Q. `String.split`을 쓸 때 주의할 점은?
> **답변 뼈대**: 인자가 정규식이라 `.`, `|`, `+` 같은 메타 문자는 이스케이프하거나 `Pattern.quote`를 써야 합니다. 또 기본 `limit` 0에서는 결과 끝의 빈 문자열이 제거되므로, CSV처럼 빈 칸이 의미 있는 형식은 `limit`에 음수를 줘야 합니다. 성능 면에서는 한 글자 일반 구분자 등은 빠른 경로로 처리되지만, 그 외 정규식은 호출마다 컴파일되므로 반복이 많으면 `Pattern`을 미리 컴파일해 재사용합니다.
> **꼬리 질문** → "`trim`과 `strip`의 차이는?" → `trim`은 U+0020 이하 문자만, `strip`(JDK 11)은 유니코드 공백 정의에 따라 전각 공백 등도 제거합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `SplitTraps.java`(①\~⑤), `ReplaceTraps.java`(①\~⑦, `$5`는 `IndexOutOfBoundsException: No group 5`), `NewApis.java`(①\~⑧), 예측·퀴즈 코드(`"a+b+c".split("+")`의 `PatternSyntaxException` 포함)
- JDK 25 `java.lang.String` 소스(각 메서드의 `@since`, `split`의 빠른 경로 주석, `replaceAll` 구현) · `String.split`·`compareTo`·`strip`·`trim`·`lines`·`indent` Javadoc
- `java.util.regex.Pattern`·`Matcher.quoteReplacement` Javadoc · JEP 378
