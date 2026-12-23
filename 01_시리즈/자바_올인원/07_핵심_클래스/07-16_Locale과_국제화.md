---
id: "07-16"
title: Locale과 국제화
part: "[[07-00_핵심_클래스_지도]]"
level: 2
since: "1.1"
checked_jdk: 25
status: review
prereq: ["[[07-09_문자열_포맷팅]]", "[[07-04_char와_유니코드]]"]
aliases: [Locale, 국제화, i18n, internationalization, 지역화, l10n, ResourceBundle, 메시지 번들, properties, MessageFormat, NumberFormat, 통화 포맷, Collator, 한글 가나다순, 가나다 정렬, 다국어 정렬, BCP 47, forLanguageTag, Locale.of, Locale.ROOT, Locale.Category, 기본 로캘, DateTimeFormatter 로캘, 자연 정렬]
tags: [java/core-classes, java/i18n, level/2]
---

# 07-16. Locale과 국제화 — 언어·지역에 맞춘 메시지, 숫자, 정렬

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 숫자 포맷이 로캘에 따라 달라진다는 걸 봤어요(07-09). 그 "로캘"의 정체를 이 노트에서 제대로 봐요.
> **이 노트**에서는 서비스를 여러 언어·지역으로 확장할 때 쓰는 도구들을 정리해요. `Locale`(언어 + 지역), `ResourceBundle`로 메시지를 언어별로 분리하기, `MessageFormat`으로 어순이 다른 문장 채우기, `NumberFormat`으로 로캘별 숫자·통화, 그리고 **한글을 가나다순으로 정렬하는** `Collator`예요. "왜 기본 `sort()`로는 가나다순이 안 되는지", "번역 파일이 없으면 어떻게 떨어지는지"를 실험으로 확인해요.
> **다음**은 자주 쓰는 작은 유틸들, `UUID`·`Base64`·`HexFormat`이에요: [[07-17_작은_유틸_모음|07-17 작은 유틸 모음]]
>
> **본편** 약 15분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`Locale`은 "언어 + 지역"을 나타내는 작은 식별자(`ko-KR`, `en-US`)이고, 자바의 국제화 도구들(`ResourceBundle`, `NumberFormat`, `DateTimeFormatter`, `Collator`)은 이 `Locale`을 받아 그 지역의 관습에 맞게 메시지·숫자·날짜·정렬 순서를 바꿔 줘요. 핵심은 "사람에게 보이는 것은 로캘을 따르고, 기계가 읽는 것은 `Locale.ROOT`로 고정"이에요.**

> [!tip] 🏭 자바 공장 비유 — 지역별 포장 라인
> `Locale`은 **배송 라벨**("한국행", "미국행")이에요. 같은 제품(데이터)이라도 라벨에 따라 **포장 라인**이 달라져요. 한국행은 "안녕하세요", 숫자에 쉼표, 가나다순 정렬; 미국행은 "Hello", 달러 표기, 알파벳순. 공장은 라벨만 보고 알아서 바꿔요. 단, **창고 안에서 쓰는 관리 번호**(기계용 문자열)는 지역과 상관없이 한 형식(`Locale.ROOT`)으로 통일해요.
>
> **비유가 깨지는 지점**: 번역문(메시지)만큼은 공장이 **자동으로 만들지 못해요.** 사람이 언어별 파일(`ResourceBundle`)에 미리 써 둬야 해요. 숫자·날짜·정렬은 자바가 알아서 하지만, "문장"은 아니에요.

## 2. 왜 필요할까

- 같은 코드로 **여러 언어** 서비스: 메시지를 코드에서 분리(`ResourceBundle`).
- 숫자·통화·날짜를 **그 지역 관습대로**: `1,234,567` vs `1.234.567`, `₩` vs `€`, `2026년 10월 23일` vs `October 23, 2026`.
- **한글 가나다순 정렬**: 기본 `sort()`는 유니코드 코드포인트 순이라 한글은 가나다순이 되지만, 영어 대소문자가 섞이면 엉망이 돼요(3절).

## 3. `Locale`과 `ResourceBundle`

실습 `LocaleBasics.java`, `Messages.java`예요.

```text
ko-KR      언어=ko 지역=KR 표시이름(한국어)=한국어 (대한민국)
en-US      언어=en 지역=US 표시이름(그 언어)=English (United States)
zh-Hans-CN 언어=zh 지역=CN 표시이름(그 언어)=中文 (简体，中国)
```

- `Locale`은 **언어 코드**(`ko`) + **지역 코드**(`KR`) (+ 문자·변형)로 이뤄져요. `Locale.KOREA`, `Locale.of("en", "US")`(19+ 권장, 생성자는 deprecated), `Locale.forLanguageTag("zh-Hans-CN")`(BCP 47 태그)로 만들어요.
- `getDisplayName(어떤 로캘)`은 **그 로캘의 언어로** 로캘 이름을 보여 줘요(언어 선택 UI에 유용).

```text
ko-KR  안녕하세요            태인님, 주문이 1,234건 있습니다. (번들=ko)
en-US  Hello                태인, you have 1,234 orders. (번들=und)
ja-JP  こんにちは            태인さん、注文が1,234件あります。 (번들=ja)
fr     Hello                태인, you have 1 234 orders. (번들=und)
```

`ResourceBundle`은 언어별 `.properties` 파일에서 메시지를 읽어요.

```text
i18n/messages.properties        (기본/영어)  greeting=Hello
i18n/messages_ko.properties     (한국어)     greeting=안녕하세요
i18n/messages_ja.properties     (일본어)     greeting=こんにちは
```

- `ResourceBundle.getBundle("i18n.messages", locale)`은 `messages_ko_KR` → `messages_ko` → `messages`(기본) 순으로 **가장 구체적인 것부터** 찾아요(폴백). 프랑스어 파일(`_fr`)이 없어서 기본(`und`, root)으로 떨어졌어요.
- 메시지 안의 `{0}`, `{1}`은 `MessageFormat`으로 채우는데, **로캘을 함께 넘겨야** 숫자도 그 지역 형식이 돼요(`new MessageFormat(패턴, locale)`). 그래서 프랑스어는 `1 234`(좁은 공백), 다른 곳은 `1,234`예요.

> [!warning] ⚠️ 함정: `.properties` 파일의 인코딩
> JDK 9부터 `ResourceBundle`의 `.properties`는 **UTF-8**로 읽혀요(그 전엔 ISO-8859-1이라 한글을 `\uXXXX`로 이스케이프해야 했어요). 하지만 파일을 실제로 UTF-8로 저장했는지 확인하세요. 빌드 도구(메이븐 `resources` 인코딩)가 다른 인코딩으로 처리하면 한글이 깨져요. 아예 `.properties` 대신 UTF-8이 기본인 다른 메시지 소스(스프링 `MessageSource` 등)를 쓰기도 해요.

**핵심 정리** — `Locale` = 언어 + 지역. `ResourceBundle`은 `_언어_지역` → `_언어` → 기본 순으로 폴백. 메시지의 `{0}`은 `MessageFormat`에 로캘과 함께. 파일은 UTF-8(9+).

## 4. 로캘별 숫자·통화·날짜

실습 `NumbersDates.java`예요.

```text
ko-KR  숫자 1,234,567   통화 ₩12,000       퍼센트 8%
en-US  숫자 1,234,567   통화 $12,000.00    퍼센트 8%
de-DE  숫자 1.234.567   통화 12.000,00 €   퍼센트 8 %
ar-EG  숫자 ١٬٢٣٤٬٥٦٧   통화 ١٢٬٠٠٠٫٠٠ ج.م. 퍼센트 ٨٪
날짜(ko-KR): 2026년 10월 23일
날짜(en-US): October 23, 2026
날짜(fr-FR): 23 octobre 2026
독일어 "1.234.567,89" 파싱 = 1234567.89
```

- `NumberFormat.getNumberInstance(locale)` / `getCurrencyInstance` / `getPercentInstance`가 각각 숫자·통화·퍼센트를 로캘 형식으로 만들어요. 통화는 **기호와 소수 자릿수**까지(원화는 소수 없음) 로캘이 정해요.
- **날짜는 `java.time` + 로캘**이에요. `DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale)`가 그 지역의 긴 날짜 형식을 줘요. 옛 `SimpleDateFormat`은 쓰지 마세요(스레드 안전 X, 08장).
- **파싱도 로캘을 따라야** 해요. 독일어 `"1.234.567,89"`를 미국 로캘로 파싱하면 틀려요. 입력을 받는 쪽도 로캘을 맞추세요.

**핵심 정리** — 숫자·통화·퍼센트는 `NumberFormat.getXxxInstance(locale)`, 날짜는 `DateTimeFormatter...withLocale(locale)`. 파싱도 같은 로캘로. 기계용 숫자는 `Locale.ROOT`(07-09).

## 5. `Collator` — 한글 가나다순과 다국어 정렬

```text
① 원본          : [바나나, apple, 가지, Cherry, 딸기, Z, abc]
② 기본 정렬(코드포인트): [Cherry, Z, abc, apple, 가지, 딸기, 바나나]
③ 한국어 Collator : [abc, apple, Cherry, Z, 가지, 딸기, 바나나]
④ 이름 가나다순  : [강감찬, 김철수, 박민수, 이영희, 홍길동]
⑤ 코드포인트    : [Apple, Banana, banana, cherry]
⑥ Collator(대소문자 무시): [Apple, banana, Banana, cherry]
⑦ file 정렬(코드포인트): [file1, file10, file2]  ← file10이 file2보다 앞
```

실습 `Sorting.java`예요.

- ② 기본 `sorted()`(= `compareTo`, 07-07)는 **유니코드 코드포인트 순**이에요. 모든 대문자(`A`=65\~`Z`=90)가 소문자(`a`=97\~)보다 **앞에** 와서, `Cherry`가 `apple`보다 앞이 돼요. 한글(`가`=0xAC00\~)은 영어 뒤에 몰려요.
- ③ `Collator.getInstance(Locale.KOREA)`를 비교자로 주면 **사람이 기대하는 순서**예요. 영어는 대소문자 섞어 알파벳순, 한글은 가나다순, 그리고 둘 사이의 순서도 자연스러워요.
- ④ 한글 이름은 `Collator`로 정렬하면 가나다순이에요(사실 완성형 한글은 코드포인트가 이미 가나다순이라 ②로도 되지만, 자모·옛한글·영어가 섞이면 `Collator`가 필요해요).
- ⑤⑥ `Collator`의 **강도**(strength)로 "대소문자·악센트를 구분할지"를 정해요. `SECONDARY`면 대소문자를 무시해서 `Apple`·`banana`·`Banana`가 자연스럽게 섞여요.
- ⑦ "file1, file2, file10"처럼 **숫자를 숫자로** 보는 자연 정렬은 `Collator`도 기본으론 안 돼요. 코드포인트로도 `file10`이 `file2`보다 앞이에요. 자연 정렬이 필요하면 직접 비교자를 만들거나 라이브러리를 쓰세요.

> [!warning] ⚠️ 함정: 정렬을 DB와 자바 중 어디서 할지 정하세요
> DB의 정렬 순서(`ORDER BY name`)는 그 컬럼의 **콜레이션**(예: `utf8mb4_ko_0900_as_cs`)이 정해요. 자바의 `Collator`와 **다른 순서**가 나올 수 있어요. 목록을 DB에서 정렬해 페이징하는데 자바에서 다시 정렬하면 순서가 어긋나요. 한쪽에서만 정렬하거나, 양쪽의 콜레이션을 맞추세요.

**핵심 정리** — 사람에게 보이는 정렬은 `Collator.getInstance(locale)`, 기본 `sort()`는 코드포인트 순(대문자가 소문자보다 앞). 강도로 대소문자·악센트 민감도 조절. 자연 정렬·DB 콜레이션은 별도.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `Locale` = 언어(`ko`) + 지역(`KR`). `Locale.of`·`forLanguageTag`로 생성, 생성자는 deprecated
> 2. `ResourceBundle.getBundle("...", locale)`: `_언어_지역` → `_언어` → 기본 폴백. 파일은 UTF-8(9+)
> 3. 메시지의 `{0}`은 `MessageFormat`(로캘과 함께). 어순이 다른 언어를 위해 위치 지정
> 4. 숫자·통화·퍼센트는 `NumberFormat.getXxxInstance(locale)`, 날짜는 `DateTimeFormatter...withLocale(locale)`. 파싱도 로캘
> 5. 사람용 정렬은 `Collator.getInstance(locale)`, 기본 `sort()`는 코드포인트 순(대문자 먼저). 강도로 대소문자 민감도
> 6. **사람에게 보이는 것은 로캘, 기계가 읽는 것은 `Locale.ROOT`**(07-04, 07-09와 같은 원칙)

## 7. ✅ 스스로 설명해 보기

- [ ] `ResourceBundle`의 폴백 순서를 말할 수 있다
- [ ] 메시지에 `{0}`을 쓰고 `MessageFormat`에 로캘을 넘겨야 하는 이유를 말할 수 있다
- [ ] 기본 `sort()`로 영어 대소문자 섞인 목록이 이상하게 정렬되는 이유를 말할 수 있다
- [ ] "사람용"과 "기계용" 문자열을 어떤 로캘로 처리할지 말할 수 있다

> [!example]- 🔮 예측해 보기: 정렬 결과는? (클릭해서 정답 확인)
> ```java
> List<String> list = new ArrayList<>(List.of("banana", "Apple", "cherry"));
> list.sort(null);                       // null = 자연 순서(compareTo)
> System.out.println(list);
> ```
> **정답**: `[Apple, banana, cherry]`
> **해설**: `sort(null)`은 `compareTo`, 즉 코드포인트 순이에요. `Apple`의 `A`(65)가 `banana`의 `b`(98)보다 작아서 맨 앞이에요. 사용자에게는 이상해 보이죠. `list.sort(Collator.getInstance(Locale.ENGLISH))`로 바꾸면 자연스러운 순서가 돼요.

> [!example]- 🧩 퀴즈: 이 다국어 코드의 문제를 모두 고르세요 (클릭해서 정답 확인)
> ```java
> // (가) 상태 비교
> if (status.toUpperCase().equals("DONE")) { … }
> // (나) 가격 표시
> String label = String.format("%,d원", price);
> // (다) 사용자 이름 목록 정렬
> names.sort(Comparator.naturalOrder());
> // (라) 환영 메시지
> String msg = "Welcome, " + userName + "!";
> ```
> **정답**: 넷 다 국제화 문제가 있어요.
> **해설**: (가) 로캘 없는 `toUpperCase()`는 터키어 환경에서 깨져요(07-04) → `Locale.ROOT`. (나) 금액 포맷은 로캘을 따라야 하고(독일어는 `.`), "원"은 번역이 안 됨 → `NumberFormat.getCurrencyInstance(locale)`. (다) `naturalOrder()`는 코드포인트 순이라 가나다/알파벳순이 아님 → `Collator`. (라) 문장이 코드에 하드코딩됨 → `ResourceBundle`. 국제화는 "문자열을 만드는 모든 곳"을 점검하는 일이에요.

> [!success] ➡️ 다음 노트
> [[07-17_작은_유틸_모음|07-17 작은 유틸 모음]] — `UUID`, `Base64`, `HexFormat`(17), `Random` 없이 안전한 식별자 만들기 등 자주 쓰는 작은 도구들이에요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(CLDR 데이터, `Collator`의 정렬 키, 기본 로캘의 출처) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/07-16/` (`LocaleBasics.java`, `Messages.java`, `Sorting.java`, `NumbersDates.java`, `i18n/*.properties`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/07-16
> javac -d out *.java
> cp -r i18n out/                          # properties를 클래스패스에
> java -cp out LocaleBasics
> java -cp out Messages
> java -cp out Sorting
> java -cp out NumbersDates
> java -Duser.language=de -Duser.country=DE -cp out LocaleBasics   # 기본 로캘 바꿔 보기
> ```

### 🔬 내부 동작

#### 로캘 데이터는 CLDR에서 온다

숫자 구분자, 통화 기호, 월 이름, 정렬 규칙 같은 로캘별 데이터는 자바가 직접 들고 있는 게 아니라 유니코드 컨소시엄의 **CLDR**(Common Locale Data Repository)에서 와요. JDK 9부터 CLDR이 **기본 데이터 소스**가 됐어요(그 전엔 JRE 자체 데이터). 그래서 JDK 버전이 올라가면 CLDR 버전도 올라가서 **같은 로캘의 출력이 조금 달라질 수 있어요**(예: 날짜 형식의 쉼표, 통화 기호 위치). 테스트에서 날짜·숫자 문자열을 하드코딩으로 비교하면 JDK 업그레이드 때 깨질 수 있으니 주의하세요.

#### `Collator`는 "정렬 키"로 비교한다

`Collator`는 두 문자열을 비교할 때마다 규칙을 해석하는 대신, 각 문자열을 **정렬 키**(`CollationKey`)라는 바이트 열로 바꿔서 그걸 단순 비교해요. 같은 목록을 여러 번 정렬한다면 `collator.getCollationKey(s)`로 키를 미리 만들어 두면 빨라요(한 번 변환, 여러 번 비교 — 04-17의 해시 캐싱과 같은 아이디어). 정렬 키는 언어 규칙, 대소문자, 악센트를 **우선순위가 다른 바이트 구간**으로 인코딩해서, 강도(strength) 설정이 그중 어디까지 비교할지를 정해요.

#### 기본 로캘은 환경에서 온다

`Locale.getDefault()`는 JVM이 시작할 때 OS 환경(리눅스 `LANG`/`LC_*`, 윈도 지역 설정)이나 `-Duser.language`/`-Duser.country`에서 정해져요. 그리고 07-09에서 본 것처럼 **표시용**(`DISPLAY`)과 **형식용**(`FORMAT`)이 따로 있어요(`Locale.Category`). 서버 애플리케이션은 기본 로캘에 기대지 말고 **요청마다 사용자의 로캘**(HTTP `Accept-Language` 헤더 등)을 명시적으로 넘기는 게 안전해요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.1 | `Locale`, `ResourceBundle`, `NumberFormat`, `Collator`, `MessageFormat` | JDK 1.1 |
| 7 | BCP 47 지원(`forLanguageTag`, `toLanguageTag`), `Locale.Builder` | JDK 7 |
| 7 | `Locale.Category`(DISPLAY / FORMAT 분리) | JDK 7 |
| 9 | CLDR이 기본 로캘 데이터 소스로 | JEP 252 |
| 9 | `ResourceBundle`이 `.properties`를 UTF-8로 읽음(실패하면 ISO-8859-1) | JEP 226 |
| 19 | `Locale.of(...)`(생성자 대체) | JDK 19 |
| 19 | `Locale` 생성자 deprecated | JDK 19 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "한글은 코드포인트 순이 곧 가나다순이니 `Collator`가 필요 없다"
> **사실**: 완성형 음절(`가`~`힣`)만이라면 코드포인트 순이 가나다순과 거의 같아요. 하지만 자모(`ㄱ`, `ㅏ`)나 옛한글, 또는 **영어·숫자가 섞이면** 코드포인트 순은 어긋나요(대문자가 소문자보다 앞 등). 사용자 목록·검색 결과처럼 사람이 보는 정렬은 `Collator`가 안전해요.

> [!bug] 🙅 흔한 오해: "번역은 `ResourceBundle`에 넣으면 끝이다"
> **사실**: 메시지 문자열만 분리한 것일 뿐이에요. 숫자·날짜·통화 포맷, 정렬, 복수형(1 item vs 2 items), 어순, 글자 방향(아랍어 RTL)까지 국제화예요. 그리고 번역문에 `{0}`을 쓸 때 언어마다 **어순이 달라서** 위치 인자(`{1} 件 {0}`)가 필요해요.

### 🏭 20년차 실무 노트

- **로캘은 요청 컨텍스트로 흘려보내세요.** 전역 기본 로캘에 기대면 "서버 환경에 따라 다르게 동작"하는 버그(07-09의 독일 서버 CSV)가 나요. 웹이면 `Accept-Language`나 사용자 설정을 받아 요청 범위에서 명시적으로 넘기세요(스프링 `LocaleContextHolder` 등).
- **메시지 키는 의미로, 문장을 쪼개지 마세요.** `"당신은 " + count + "건의 주문이 있습니다"`처럼 문장을 이어 붙이면 어순이 다른 언어에서 번역이 불가능해요. `orders.count` 같은 키 하나에 `{0}`을 넣은 완성된 문장을 두세요.
- **JDK 업그레이드 시 로캘 출력 테스트를 돌리세요.** CLDR 변경으로 날짜·통화 문자열이 바뀔 수 있어요. 문자열 하드코딩 비교 대신 "파싱 → 값 비교"로 테스트하면 덜 깨져요.

> [!danger] 🔥 실무 사고 — "회원 목록 페이징에서 같은 사람이 두 번 나와요"
> **증상**: 관리자 화면의 회원 목록(이름 가나다순, 페이지당 50명)에서, 페이지를 넘기면 어떤 회원이 두 페이지에 걸쳐 나오거나 아예 빠졌어요.
> **원인**: DB에서 `ORDER BY name LIMIT 50 OFFSET ...`으로 페이징한 뒤, 자바에서 화면에 뿌리기 전에 `names.sort(Collator...)`로 **한 번 더 정렬**했어요. DB의 콜레이션과 자바 `Collator`의 순서가 미묘하게 달라서, 경계에 있는 이름들의 순서가 뒤바뀌어 페이지 경계에서 중복·누락이 생겼어요.
> **해결**: 정렬을 **한 곳(DB)에서만** 하고, 자바에서는 받은 순서를 그대로 유지하도록 바꿨어요. 정렬 기준이 필요하면 DB 콜레이션을 명시하고 자바 쪽 재정렬을 없앴어요.
> **교훈**: 정렬은 "어디서 하는가"가 하나여야 해요. 두 시스템의 정렬 규칙은 같아 보여도 경계에서 다를 수 있어요.

### 🎤 면접 포인트

> [!question]- Q. 한글을 가나다순으로 정렬하려면 어떻게 하나요?
> **답변 뼈대**: 기본 `Collections.sort`나 `compareTo`는 유니코드 코드포인트 순이라, 완성형 한글만이면 가나다순과 거의 같지만 영어 대소문자나 자모가 섞이면 어긋납니다. 사람이 기대하는 순서로 정렬하려면 `Collator.getInstance(Locale.KOREA)`를 비교자로 사용합니다. `Collator`는 언어별 규칙으로 정렬 키를 만들어 비교하고, 강도(strength) 설정으로 대소문자나 악센트 구분 여부를 조절할 수 있습니다. 또한 DB에서 정렬한다면 그 컬럼의 콜레이션과 자바 `Collator`의 순서가 다를 수 있어 정렬을 한 곳에서만 하는 것이 안전합니다.
> **꼬리 질문** → "국제화에서 로캘은 어떻게 관리하나요?" → 전역 기본 로캘에 의존하지 않고, 웹 요청의 `Accept-Language`나 사용자 설정에서 로캘을 받아 메시지·숫자·날짜·정렬에 명시적으로 넘깁니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `LocaleBasics.java`(로캘 구성, 표시 이름), `Messages.java`(ko/ja 번들, fr은 기본 폴백, `MessageFormat`의 로캘별 숫자), `Sorting.java`(①~⑦, 코드포인트 vs `Collator`, 강도), `NumbersDates.java`(로캘별 숫자·통화·퍼센트·날짜, 독일어 파싱)
- `java.util.Locale`·`ResourceBundle`·`java.text.Collator`·`NumberFormat`·`MessageFormat` Javadoc, `java.time.format.DateTimeFormatter`(로캘)
- JEP 252 (Use CLDR Locale Data by Default) · JEP 226 (UTF-8 Property Resource Bundles) · BCP 47 · Unicode CLDR
