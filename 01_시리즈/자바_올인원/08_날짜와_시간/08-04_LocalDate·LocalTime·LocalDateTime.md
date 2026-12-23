---
id: "08-04"
title: LocalDate·LocalTime·LocalDateTime
part: "[[08-00_날짜와_시간_지도]]"
level: 2
since: "8"
checked_jdk: 25
status: review
prereq: ["[[08-03_java.time_설계_철학]]"]
aliases: [LocalDate, LocalTime, LocalDateTime, YearMonth, MonthDay, Year, DayOfWeek, Month, 날짜 계산, plusMonths, 월말 보정, 말일 보정, 1월 31일 더하기 1개월, 결합법칙, TemporalAdjusters, lastDayOfMonth, firstDayOfMonth, lastInMonth, dayOfWeekInMonth, nextOrSame, 윤년, isLeapYear, datesUntil, 날짜 구간, 반열린 구간, half-open interval, 자정 넘는 시간 구간, atStartOfDay, epochDay, toEpochDay, ISO 주차, 분기]
tags: [java/time, level/2]
---

# 08-04. LocalDate·LocalTime·LocalDateTime — 시간대 없는 날짜와 시각

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `java.time`은 개념마다 불변 타입을 하나씩 두고, `Local`은 "시간대 없음"이라는 뜻이라는 걸 봤어요(08-03).
> **이 노트**에서는 그중 가장 단순한 세 타입, **날짜**(`LocalDate`), **하루 안의 시각**(`LocalTime`), 둘을 합친 **벽시계 시각**(`LocalDateTime`)을 손에 익혀요. 만들고 읽고, 더하고 바꾸고, 비교하고 구간을 다루는 법이에요. 특히 "1월 31일 + 1개월"처럼 **달의 끝에서 생기는 계산 규칙**과, 자정을 넘는 시각 구간의 함정을 실험으로 확인해요. 그리고 이 세 타입을 **써도 되는 곳과 쓰면 안 되는 곳**을 분명히 해요.
> **다음**은 여기에 시간대를 더한 타입들이에요: [[08-05_Instant·ZonedDateTime·OffsetDateTime|08-05 Instant·ZonedDateTime·OffsetDateTime]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`LocalDate`는 "2026년 10월 23일", `LocalTime`은 "09시 15분", `LocalDateTime`은 둘을 합친 "2026년 10월 23일 09시 15분"이라는 글자 그대로의 값이고, 어느 도시 기준인지는 들어 있지 않아요.**

> [!tip] 🏭 자바 공장 비유 — 도시 이름이 없는 달력 한 장과 시계 그림
> `LocalDate`는 탁상 달력에서 **뜯어낸 한 장**이에요. "10월 23일 금요일"은 적혀 있지만 어느 도시의 달력인지는 없어요. `LocalTime`은 **시계 문자판 그림**이고, `LocalDateTime`은 달력 한 장에 시계 그림을 **스테이플러로 찍어 붙인 것**이에요. 생일 카드나 "매일 9시 조회" 같은 데는 이걸로 충분해요. 하지만 이걸 들고 "정확히 언제냐"고 물으면 대답할 수 없어요. 서울의 10월 23일 9시와 뉴욕의 10월 23일 9시는 다른 순간이니까요.
>
> **비유가 깨지는 지점**: 종이 달력은 한 장씩 넘기면 끝이지만, `LocalDate`의 "한 달 더하기"는 **달마다 길이가 달라서** 규칙이 필요해요. 1월 31일에서 한 달을 넘기면 2월 31일이 없으니, 자바는 **그달의 마지막 날**(2월 28일)로 맞춰요(4절). 이 보정 때문에 계산 순서에 따라 결과가 달라져요.

## 2. 언제 쓰고, 언제 쓰면 안 될까

| 타입 | 이런 값에 써요 | 예 |
|---|---|---|
| `LocalDate` | 시간대와 상관없는 **날짜** 그 자체 | 생일, 공휴일, 계약 만기일, 휴가 기간, "이번 달" |
| `LocalTime` | 날짜와 상관없는 **하루 안의 시각** | 영업시간 09:00~18:00, 매일 07:00 알람 |
| `LocalDateTime` | 특정 지역 기준이라는 게 **문맥상 정해진** 벽시계 시각, 또는 시간대를 따로 저장하는 일정의 시각 부분 | 화면 입력값, "서울 매장 10월 23일 오픈"(시간대는 매장 정보에) |

그리고 **쓰면 안 되는 곳**이 분명해요. "언제 일어났나"를 기록하는 값, 즉 **순간**이에요.

> [!warning] ⚠️ 함정: 이벤트 발생 시각을 `LocalDateTime`으로 저장하지 마세요
> 실습 `NoZone.java`는 같은 순간(`2026-10-23T07:30Z`)에 세 서버가 `LocalDateTime.now()`를 저장하는 상황이에요.
> ```text
> ① Asia/Seoul       서버에서 LocalDateTime.now() = 2026-10-23T16:30
> ① UTC              서버에서 LocalDateTime.now() = 2026-10-23T07:30
> ① America/New_York 서버에서 LocalDateTime.now() = 2026-10-23T03:30
>    ↑ 같은 순간인데 값이 다르고, 어느 시간대였는지는 값에 남지 않아요
> ② 저장된 2026-10-23T16:30 을 서울로 해석 → 2026-10-23T07:30:00Z, UTC로 해석 → 2026-10-23T16:30:00Z  (9시간 차이)
> ```
> 값만 봐서는 어느 서버가 저장했는지 알 수 없고, 나중에 해석하는 쪽이 시간대를 잘못 고르면 9시간이 어긋나요. 주문 시각, 로그 시각, 결제 시각은 **`Instant`**(또는 `OffsetDateTime`)로 저장해요(08-05).

## 3. 만들기와 읽기

실습 `Basics.java`예요.

```text
① 2026-10-23 | 09:15 | 2026-10-23T09:15:30 | 09:15:00.000001 | 2026-02-28
   조립: d.atTime(t) = 2026-10-23T09:15, t.atDate(d) = 2026-10-23T09:15, d.atStartOfDay() = 2026-10-23T00:00
   분해: dt.toLocalDate() = 2026-10-23, dt.toLocalTime() = 09:15:30
   상수: 00:00 12:00 23:59:59.999999999 | -999999999-01-01 ~ +999999999-12-31
   다른 방법: ofYearDay(2026, 296) = 2026-10-23, ofEpochDay(0) = 1970-01-01, d.toEpochDay() = 20749
```

- 만들기는 `of`(값), `parse`(ISO 문자열), `now()`(현재, 08-08)예요. 달은 숫자(10)나 `Month.OCTOBER` 둘 다 돼요.
- `LocalTime`은 **나노초**까지 담아요(`09:15:00.000001`은 1,000나노초 = 1마이크로초). `toString`은 0인 뒷자리를 생략해서 `09:15`처럼 짧게 찍어요.
- 08-03의 `at`/`to` 규칙 그대로예요. 날짜 + 시각 = `atTime`, 날짜시각에서 날짜만 = `toLocalDate`. `atStartOfDay()`는 그날 00:00이에요.
- `toEpochDay()`는 1970-01-01부터 며칠째인지예요. 두 날짜 사이의 일수를 셀 때 내부적으로 이걸 써요(08-06).

```text
② 2026년 OCTOBER(10) 23일 FRIDAY(5), 올해 296번째 날
   이달 31일, 올해 365일, 윤년? false | 2028 윤년? true, 2100 윤년? false, 2000 윤년? true
   분기 4, ISO 주차 43, 일요일 값 = 7
```

- `getMonth()`는 enum(`OCTOBER`), `getMonthValue()`는 숫자(10)예요. 요일도 enum이고 **월요일 = 1, 일요일 = 7**이에요(ISO 기준). 미국식 "일요일 = 1"과 다르니 숫자로 저장·비교할 때 조심해요.
- 윤년은 **4로 나누어지면 윤년, 단 100으로 나누어지면 평년, 단 400으로 나누어지면 윤년**이에요. 그래서 2100년은 평년, 2000년은 윤년이에요. 직접 계산하지 말고 `isLeapYear()`·`Year.isLeap()`를 써요.
- 분기와 **ISO 주차**는 `IsoFields`로 읽어요. ISO 주차는 "월요일 시작, 그해 첫 목요일이 든 주가 1주차" 규칙이라, 연말·연초의 며칠은 **다른 해의 주차**에 속해요. 이게 08-07의 `YYYY` 사고의 원인이에요.

## 4. 계산 — 달의 끝에서 생기는 일

`plusDays`, `plusWeeks`, `plusMonths`, `plusYears`(그리고 `minus…`)로 더하고 빼요. 일·주는 단순하지만, **달과 해는 길이가 제각각**이라 규칙이 필요해요. 실습 `Calc.java`예요.

```text
① 1/31 + 1개월 = 2026-02-28, 3/31 - 1개월 = 2026-02-28, 2028/2/29 + 1년 = 2029-02-28
② 1/31 +1개월 +1개월 = 2026-03-28  vs  1/31 +2개월 = 2026-03-31
   1/31 +1개월 -1개월 = 2026-01-28  (원래대로 안 돌아옴)
```

- **규칙**: 달·해를 더한 결과의 "일"이 그달에 없으면, **그달의 마지막 날**로 맞춰요. 2월 31일 → 2월 28일, 윤년이 아닌 해의 2월 29일 → 2월 28일이에요. (08-02의 lenient `Calendar.set`으로 달만 바꾸면 3월 3일로 넘치지만, `plusMonths`는 넘치지 않아요.)
- **그래서 결합법칙이 깨져요.** "1개월 + 1개월"과 "2개월"이 달라요(3월 28일 vs 3월 31일). 첫 번째 계산에서 31일이 28일로 깎였고, 그 정보는 돌아오지 않아요. 같은 이유로 "+1개월 −1개월"도 원래 날짜로 돌아오지 않아요.

> [!example]- 🔮 예측해 보기: 매달 31일 결제, 두 가지 계산법의 결과는? (클릭해서 정답 확인)
> ```java
> LocalDate base = LocalDate.of(2026, 1, 31);   // 첫 결제일
> LocalDate cur = base;
> for (int i = 0; i < 6; i++) {
>     System.out.print(cur + " / " + base.plusMonths(i) + "\n");
>     cur = cur.plusMonths(1);                   // 직전 결제일에서 1개월씩
> }
> ```
> **정답**:
> ```text
> ③ 직전에서 +1개월씩: 1/31 2/28 3/28 4/28 5/28 6/28
>    기준일에서 +i개월:  1/31 2/28 3/31 4/30 5/31 6/30
> ```
> **해설**: 직전 결제일에서 한 달씩 더하면 2월에 28일로 깎인 뒤 **영원히 28일**에 머물러요. 첫 결제일(기준일)에서 매번 `plusMonths(i)`를 하면 매달 "31일, 없으면 말일"이라는 의도가 지켜져요. 반복 일정은 **항상 기준일에서 n번째를 계산**하세요(🔥 실무 사고).

**핵심 정리** — 달·해 계산은 없는 날을 **그달 말일로 맞춘다**. 그래서 순서에 따라 결과가 다르다. 반복 일정은 기준일에서 n개월을 더해 계산한다.

## 5. 바꾸기 — `with`와 조정기

`with…`는 일부만 바꾼 복사본을 만들어요. "이달 1일", "이달 말일", "다음 금요일" 같은 규칙은 **`TemporalAdjusters`** 에 이미 있어요(08-03에서 본 확장 지점).

```text
④ withDayOfMonth(1) = 2026-10-01, withMonth(2) of 3/31 = 2026-02-28, withYear(2027) = 2027-10-23, with(DAY_OF_WEEK, 1) = 2026-10-19
⑤ 이달 첫날 2026-10-01, 말일 2026-10-31, 다음 달 첫날 2026-11-01
   다음 금요일 2026-10-30, 오늘 포함 다음 금요일 2026-10-23, 이달 마지막 금요일 2026-10-30, 이달 둘째 화요일 2026-10-13
```

| 조정기 | 결과 |
|---|---|
| `firstDayOfMonth()` / `lastDayOfMonth()` | 이달 1일 / 말일 |
| `firstDayOfNextMonth()`, `firstDayOfYear()`, `lastDayOfYear()` … | 다음 달 1일, 올해 첫날·마지막 날 |
| `next(FRIDAY)` / `nextOrSame(FRIDAY)` | 다음 금요일 / **오늘이 금요일이면 오늘** |
| `previous(…)` / `previousOrSame(…)` | 지난 요일 |
| `firstInMonth(MONDAY)` / `lastInMonth(FRIDAY)` | 이달 첫 월요일 / 마지막 금요일 |
| `dayOfWeekInMonth(2, TUESDAY)` | 이달 둘째 화요일 |

- `withMonth(2)`도 말일 보정을 해요(3월 31일 → 2월 28일). 하지만 **`withDayOfMonth(31)`은 보정하지 않고 예외**예요(2월에 31일을 직접 지정한 거라서, 퀴즈 1). "말일"이 필요하면 `lastDayOfMonth()`를 쓰세요.
- `next`와 `nextOrSame`의 차이는 "오늘 포함 여부"예요. 금요일인 10월 23일에 `next(FRIDAY)`는 다음 주(30일), `nextOrSame`은 오늘(23일)이에요. "이번 주 금요일 마감"을 계산할 때 이 차이로 일주일이 밀려요.

## 6. 비교와 구간

실습 `Compare.java`예요.

```text
① a.isBefore(b) true, a.isAfter(b) false, a.compareTo(b) -2, a.isEqual(a) true
② 정렬 [2026-01-01, 2026-10-23, 2026-12-25], 최대 2026-12-25
③ 2026-10 평일 수 = 22, 금요일들 = [2, 9, 16, 23, 30]
④ 2026-10-31 은 10월 [10/1, 11/1) 안? true
④ 2026-11-01 은 10월 [10/1, 11/1) 안? false
```

- 비교는 `isBefore`·`isAfter`·`isEqual`이 가장 읽기 쉬워요. `Comparable`이라 정렬·`max`도 바로 돼요(10-07).
- `compareTo`가 **−2**를 돌려준 데 주목하세요. `LocalDate.compareTo`는 연도 차 → 월 차 → 일 차를 그대로 돌려줘서(10월 vs 12월 = −2), −1/0/1이 아니에요. **부호만** 보세요.
- `datesUntil(end)`(9+)은 날짜를 하나씩 흘려 주는 스트림이에요. 끝 날짜는 **포함하지 않아요**. 2026년 10월의 평일은 22일이에요.
- 기간은 **반열린 구간 `[시작, 끝)`** 으로 다루는 게 안전해요. "10월"을 `[10/1, 11/1)`로 표현하면 말일이 30일이든 31일이든 신경 쓸 필요가 없고, 연속된 구간이 겹치지도 비지도 않아요. 조건은 `!x.isBefore(start) && x.isBefore(end)`예요.

## 7. 자정을 넘는 시각

`LocalTime`은 날짜가 없어서 **자정을 넘으면 돌아와요**(08-03 퀴즈 2).

```text
⑥ 23:30 + 2시간 = 01:30, LocalDateTime으로는 2026-10-24T01:30
⑤ 01:30은 야간(22:00~06:00)? 단순 비교 false, 자정 넘김 처리 true
```

"22:00~06:00 야간 할증" 같은 구간을 `now.isAfter(start) && now.isBefore(end)`로 검사하면, 시작이 끝보다 늦은(자정을 넘는) 구간에서 **항상 false**가 나와요. 시작 > 끝이면 "시작 이후 **또는** 끝 이전"으로 바꿔야 해요.

```java
boolean inNight = start.isBefore(end)
        ? !now.isBefore(start) && now.isBefore(end)     // 같은 날 안의 구간
        : !now.isBefore(start) || now.isBefore(end);    // 자정을 넘는 구간
```

날짜가 걸린 계산(근무 시간 합계 등)이면 처음부터 `LocalDateTime`을 쓰는 게 더 단순해요.

## 8. 부분 타입 — `YearMonth`, `MonthDay`, `Year`

필요한 정보만 담는 타입도 있어요. 없는 정보를 억지로 채워 넣지 않아도 돼요.

```text
③ 카드 유효기간 2028-02 → 마지막 날 2028-02-29, 그달 29일
   생일 --02-29: 2026년에 있나? false → atYear(2026) = 2026-02-28, 2028년 = 2028-02-29
   Year.of(2026).atDay(296) = 2026-10-23, YearMonth.from(d) = 2026-10
```

- **`YearMonth`**: 카드 유효기간, 월별 통계, 청구월. `atEndOfMonth()`로 그달 말일을 바로 얻어요. "2028-02-01"처럼 가짜 일을 붙여 `LocalDate`로 저장하지 않아도 돼요.
- **`MonthDay`**: 해가 없는 기념일·생일. 2월 29일 생일은 평년에 `atYear`가 **2월 28일**로 맞춰요(정책이 3월 1일이라면 직접 처리해요).
- **`Year`**: 연도 하나. `isLeap()`, `atDay(296)`.

**핵심 정리** — `YearMonth`(유효기간·월 단위), `MonthDay`(기념일), `Year`. 가짜 값을 채운 `LocalDate`보다 의도가 분명하다.

## 9. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `LocalDate`(날짜), `LocalTime`(하루 안 시각, 나노초), `LocalDateTime`(둘을 합친 벽시계 시각) — **시간대 없음**
> 2. 생일·만기일·영업시간엔 OK, **이벤트 발생 시각(순간)엔 금지** → `Instant`(08-05)
> 3. 달은 1부터, 요일은 월=1 … 일=7, 윤년은 4/100/400 규칙(`isLeapYear()`로)
> 4. 달·해 더하기는 없는 날을 **말일로 보정** → 결합법칙이 깨짐. 반복 일정은 **기준일 + n개월**
> 5. `TemporalAdjusters`: 말일·다음 금요일·마지막 금요일·n번째 요일. `next` vs `nextOrSame`, `withDayOfMonth(31)`은 예외
> 6. 비교는 `isBefore/isAfter`, `compareTo`는 부호만. 구간은 **반열린 `[시작, 끝)`**, `datesUntil`도 끝 제외
> 7. `LocalTime`은 자정을 넘으면 돌아온다 → 자정 넘는 구간은 따로 처리. `YearMonth`·`MonthDay`로 필요한 정보만

## 10. ✅ 스스로 설명해 보기

- [ ] `LocalDateTime`을 써도 되는 곳과 안 되는 곳을 예로 말할 수 있다
- [ ] "1월 31일 + 1개월"의 결과와, 그 때문에 생기는 결합법칙 문제를 설명할 수 있다
- [ ] 매달 말일 결제일을 올바르게 계산하는 방법을 말할 수 있다
- [ ] 반열린 구간을 쓰는 이유를 말할 수 있다
- [ ] 자정을 넘는 시각 구간을 `LocalTime`으로 판정할 때의 함정을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> LocalDate d = LocalDate.of(2026, 3, 31);
> System.out.println(d.minusMonths(1) + " " + d.minusMonths(1).plusMonths(1));
> System.out.println(d.minusMonths(1).withDayOfMonth(31));
> ```
> **정답**: 첫 줄 `2026-02-28 2026-03-28`, 둘째 줄은 `DateTimeException: Invalid date 'FEBRUARY 31'`
> **해설**: 3월 31일 − 1개월은 2월 31일이 없어 말일(28일)로 보정되고, 다시 + 1개월 하면 3월 28일이에요(원래대로 안 돌아와요). `withDayOfMonth(31)`은 "31일로 정해라"라는 직접 지정이라 보정하지 않고 거부해요. 말일이 필요하면 `with(TemporalAdjusters.lastDayOfMonth())`예요.

> [!example]- 🧩 퀴즈 2: 2026-01-31에 가입한 사용자의 여섯 번째 월 결제일은? (기준일 방식) (클릭해서 정답 확인)
> **정답**: `2026-06-30` (`base.plusMonths(5)`)
> **해설**: 첫 결제가 1번째이니 6번째는 기준일 + 5개월이에요. 6월은 30일까지라 31일이 30일로 보정돼요. 직전 결제일에서 1개월씩 더해 왔다면 `2026-06-28`이 나와요(2월에 깎인 28일이 계속 이어져서). 둘 중 무엇이 "맞는지"는 약관이 정하지만, 대부분의 서비스가 원하는 건 기준일 방식이에요.

> [!success] ➡️ 다음 노트
> [[08-05_Instant·ZonedDateTime·OffsetDateTime|08-05 Instant·ZonedDateTime·OffsetDateTime]] — 이제 시간대를 붙여 "정확히 언제"를 다뤄요. 세 타입은 무엇이 다르고, DB와 API에는 무엇으로 저장해야 할까요?

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`plusMonths`의 말일 보정 코드, `plusDays`의 빠른 길과 에포크 일, `compareTo`가 차이를 돌려주는 이유, 0을 더하면 같은 객체) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/08-04/` (`Basics.java`, `Calc.java`, `Compare.java`, `NoZone.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/08-04
> javac -d out *.java
> java -cp out Basics
> java -cp out Calc
> java -cp out Compare
> java -cp out NoZone
> ```
> **변형 과제**
> 1. `Calc`의 기준일을 `2028-02-29`(윤일)로 바꾸고 `plusYears(1)`을 4번 반복한 결과와 `plusYears(4)`를 비교해 보세요.
> 2. `Compare`의 ③을 바꿔 "2026년 공휴일 목록"(`Set<LocalDate>`)을 빼고 영업일 수를 세어 보세요.
> 3. 오늘이 이번 달의 "마지막 영업일"인지 판정하는 `TemporalQuery<Boolean>`을 만들어 보세요(08-03의 `Extend.java` 참고).

### 🔬 내부 동작

#### `plusMonths`의 말일 보정은 코드 세 줄

`java.time.LocalDate#plusMonths`(JDK 25)는 이렇게 생겼어요.

```java
public LocalDate plusMonths(long monthsToAdd) {
    if (monthsToAdd == 0) {
        return this;                                       // 0이면 같은 객체
    }
    long monthCount = year * 12L + (month - 1);            // 0년 1월부터 몇 번째 달인지
    long calcMonths = monthCount + monthsToAdd;
    int newYear = YEAR.checkValidIntValue(Math.floorDiv(calcMonths, 12));
    int newMonth = Math.floorMod(calcMonths, 12) + 1;
    return resolvePreviousValid(newYear, newMonth, day);   // ← 여기서 말일 보정
}

private static LocalDate resolvePreviousValid(int year, int month, int day) {
    switch (month) {
        case 2 -> day = Math.min(day, IsoChronology.INSTANCE.isLeapYear(year) ? 29 : 28);
        case 4, 6, 9, 11 -> day = Math.min(day, 30);
    }
    return new LocalDate(year, month, day);
}
```

달을 "0년부터의 달 번호"로 바꿔 더한 뒤, `floorDiv`·`floorMod`(07-12)로 연·월을 되돌리고, `resolvePreviousValid`가 일을 그달 길이로 깎아요. 깎인 일은 어디에도 기록되지 않아요. 이게 결합법칙이 깨지는 정확한 이유예요. `withMonth`, `plusYears`도 같은 `resolvePreviousValid`를 써서 같은 보정을 해요. 반면 `withDayOfMonth`는 `of`처럼 값을 검증만 하니 예외가 나요.

#### `plusDays`의 빠른 길과 에포크 일

`plusDays`는 결과가 같은 달이나 다음 달 안이면(일 번호 59 이하) 연·월·일을 직접 고쳐서 바로 끝내요. 그보다 멀면 `toEpochDay()`로 "1970-01-01부터 며칠째"로 바꿔 더한 뒤 `ofEpochDay`로 되돌려요. `ofEpochDay`는 그레고리력이 **400년마다 정확히 146,097일**로 반복된다는 성질(`DAYS_PER_CYCLE`)을 써서, 루프 없이 산술만으로 연·월·일을 계산해요. 덕분에 `plusDays(1_000_000)`도 즉시 끝나요. 이 달력은 1582년 이전에도 그레고리력 규칙을 그대로 적용하는 **역산(proleptic) ISO 달력**이에요(08-02의 사라진 열흘 참고).

#### `compareTo`가 차이를 돌려주는 이유

```java
int compareTo0(LocalDate otherDate) {
    int cmp = (year - otherDate.year);
    if (cmp == 0) {
        cmp = (month - otherDate.month);
        if (cmp == 0) {
            cmp = (day - otherDate.day);
        }
    }
    return cmp;
}
```

필드끼리 뺀 값을 그대로 돌려주는 간단한 구현이라 −2, 22 같은 값이 나와요. `Comparable` 계약은 **부호**만 약속하니 계약 위반은 아니에요. 연도 범위가 ±10억 년이라 뺄셈이 `int`를 넘치지 않아서 안전하게 쓸 수 있는 방식이에요(07-12의 `Integer.compare` 이야기와 비교해 보세요). 하지만 이 값을 "몇 달 차이"로 쓰면 안 돼요. 차이는 `ChronoUnit.MONTHS.between`이에요(08-06).

#### 0을 더하면 같은 객체

`plusMonths(0)`, `plusDays(0)`은 `this`를 그대로 돌려줘요. 불변이라 가능한 최적화예요. 그래서 `d.plusDays(n) == d`가 n이 0일 때만 우연히 `true`가 돼요. `==`로 비교하는 코드가 테스트에서는 통과하고 운영에서 깨지는 이유가 되니, 08-03의 "값 기반 클래스는 `equals`로"를 지켜요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 8 | `LocalDate`·`LocalTime`·`LocalDateTime`·`YearMonth`·`MonthDay`·`Year`·`TemporalAdjusters` | JSR 310 |
| 9 | `LocalDate.datesUntil`, `LocalDate.ofInstant`/`LocalTime.ofInstant`, `LocalDate.EPOCH`, `LocalDate.toEpochSecond`/`LocalTime.toEpochSecond` | JDK 9 |

이 세 타입의 날짜 계산 규칙은 자바 8 이후 바뀌지 않았어요. 다만 `now()`의 정밀도는 자바 9부터 밀리초보다 세밀해졌고(08-08), `now()`·`ofInstant`처럼 **순간에서** 만들 때는 그 시간대의 tzdb 규칙이 결과를 정해요. 값이 한번 만들어진 뒤의 계산은 tzdb와 무관해요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "1개월 = 30일이다"
> **사실**: `plusMonths(1)`과 `plusDays(30)`은 다른 결과를 내요. 1월 31일 + 1개월은 2월 28일이지만, + 30일은 3월 2일이에요. 약관의 "1개월"이 어느 쪽인지 정하고 그에 맞는 메서드를 써요. 둘 사이 일수가 필요하면 `ChronoUnit.DAYS.between`이에요(08-06).

> [!bug] 🙅 흔한 오해: "서버가 한국에 있으니 `LocalDateTime`으로 저장해도 된다"
> **사실**: 지금은 그래요. 하지만 서버를 해외 리전·컨테이너(기본 UTC)로 옮기거나 해외 사용자가 생기는 순간 값의 기준이 섞여요. 이미 저장된 값에는 기준이 남아 있지 않아서 나중에 고칠 수도 없어요. 순간은 처음부터 `Instant`로 저장해요(08-09).

> [!bug] 🙅 흔한 오해: "`datesUntil(end)`와 `isBefore(end)` 조건에 끝 날짜가 포함된다"
> **사실**: 둘 다 끝을 **포함하지 않아요**(반열린 구간). "10월 1일~31일 포함"을 원하면 끝을 `11월 1일`로 주거나 `end.plusDays(1)`을 넘겨요. 끝을 포함하는 닫힌 구간과 섞어 쓰면 경계 날짜가 빠지거나 두 번 세져요.

### 🏭 20년차 실무 노트

- **반복 일정은 "규칙 + 기준일"로 저장하세요.** "매월 31일(없으면 말일)"이라는 규칙과 첫 날짜를 저장하고, n번째 날짜는 매번 `base.plusMonths(n)`으로 계산해요. 계산된 다음 날짜만 저장해 이어 가면 4절처럼 정보가 깎여요.
- **기간 컬럼은 `[시작, 끝)`로 통일하세요.** DB에서도 `start_date <= x AND x < end_date`로 일관되게 쓰면 "말일이 며칠이냐"와 "끝 포함이냐"를 잊어도 돼요. 화면에 "10/1~10/31"로 보여 주는 건 표시 계층의 일이에요.
- **DB 타입과 짝 맞추기**: SQL `DATE` ↔ `LocalDate`, `TIME` ↔ `LocalTime`, 시간대 없는 `TIMESTAMP` ↔ `LocalDateTime`. 마지막 짝은 "기준 시간대를 다른 곳에 확실히 정해 둔 경우"에만 써요(08-09).
- **2월 29일은 정책이에요.** 윤일 생일의 평년 처리(2/28 vs 3/1), 윤일 가입자의 "1년 뒤 만료"를 기획과 미리 정하고 테스트 케이스로 박아 두세요. 자바는 API마다 달라요. `plusYears`·`MonthDay.atYear`는 2월 28일로 맞추지만, `Period.between`으로 센 만 나이는 3월 1일에 올라가요(08-06). 더하기와 세기가 어긋나는 또 하나의 예예요.

> [!danger] 🔥 실무 사고 — "3월부터 정기결제일이 전부 28일로 바뀌었어요"
> **증상**: 매달 말일에 결제되던 구독들이 3월부터 매달 28일에 결제됐어요. 31일 가입자는 "결제가 3일 빨라졌다"고, 30일 가입자는 "2일 빨라졌다"고 문의했어요. 1월에는 아무 문제가 없었어요.
> **원인**: 결제 배치가 "다음 결제일 = 이번 결제일.plusMonths(1)"을 계산해 DB에 덮어썼어요. 1/31 → 2/28에서 31이 28로 깎였고, 그 뒤로는 28일에서 한 달씩 더했어요(4절 ③과 같은 계산).
> **해결**: 구독에 "기준 결제일(첫 결제일)"과 "결제 회차"를 저장하고, 다음 결제일을 `기준일.plusMonths(회차)`로 계산하게 바꿨어요. 이미 바뀐 구독은 가입일로 기준일을 복원했어요.
> **교훈**: 말일 보정은 **되돌릴 수 없는 정보 손실**이에요. 계산 결과를 다음 계산의 입력으로 쓰는 누적 계산을 피하고, 원본(기준일)에서 매번 계산하세요. 말일 가입자를 테스트 데이터에 꼭 넣으세요.

### 🎤 면접 포인트

> [!question]- Q. 1월 31일에 1개월을 더하면? 그리고 그게 왜 문제가 될 수 있나요?
> **답변 뼈대**: `java.time`은 결과 날짜가 그달에 없으면 그달의 마지막 날로 보정해서 2월 28일(윤년이면 29일)이 됩니다. 이 보정은 정보를 잃는 연산이라 1개월을 두 번 더한 결과(3월 28일)와 2개월을 더한 결과(3월 31일)가 달라 결합법칙이 성립하지 않습니다. 그래서 매달 말일 결제처럼 반복되는 일정을 직전 결과에 1개월씩 더해 계산하면 28일로 굳어 버리므로, 기준일에 n개월을 더하는 방식으로 계산해야 합니다.
> **꼬리 질문** → "`LocalDateTime`은 언제 쓰면 안 되나요?" → 시간대가 없어서 순간을 특정할 수 없으므로, 주문 시각이나 로그처럼 언제 일어났는지 기록하는 값에는 쓰면 안 됩니다. 저장한 서버의 기본 시간대에 따라 값이 달라지고 그 기준이 값에 남지 않습니다. 그런 값은 `Instant`나 `OffsetDateTime`으로 저장합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1): `Basics.java`(①\~③), `Calc.java`(①\~⑥: 말일 보정, 결합법칙, 결제일 두 방식, `with`·조정기, 자정 넘김), `Compare.java`(①\~⑤: `compareTo` −2, 평일 22일, 반열린 구간, 야간 구간), `NoZone.java`(고정 `Clock`으로 세 시간대 비교), 예측·퀴즈 코드
- JDK 25 소스: `java.time.LocalDate#plusMonths`·`resolvePreviousValid`·`plusDays`·`compareTo0`·`DAYS_PER_CYCLE`
- `java.time.LocalDate`·`LocalTime`·`LocalDateTime`·`YearMonth`·`MonthDay`·`java.time.temporal.TemporalAdjusters`·`IsoFields` Javadoc
