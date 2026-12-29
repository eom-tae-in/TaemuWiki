---
id: "08-05"
title: Instant·ZonedDateTime·OffsetDateTime
part: "[[08-00_날짜와_시간_지도]]"
level: 3
since: "8"
checked_jdk: 25
status: review
prereq: ["[[08-01_시간이란_무엇인가]]", "[[08-04_LocalDate·LocalTime·LocalDateTime]]"]
aliases: [Instant, ZonedDateTime, OffsetDateTime, OffsetTime, ZoneId, ZoneOffset, ZoneRegion, 시간대 있는 날짜, 순간 저장, 날짜 저장 전략, 무엇으로 저장하나, atZone, atOffset, toInstant, withZoneSameInstant, withZoneSameLocal, isEqual, timeLineOrder, ofStrict, ofLocal, withEarlierOffsetAtOverlap, withLaterOffsetAtOverlap, 서머타임 계산, plusDays vs plusHours, 미래 일정 저장, ZoneId.of UTC, ZoneOffset.UTC, Instant.parse, RFC 9557]
tags: [java/time, level/3, interview]
---

# 08-05. Instant·ZonedDateTime·OffsetDateTime — 정확히 "언제"를 담는 세 타입과 저장 전략

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 시간대 없는 `LocalDate`·`LocalDateTime`은 "정확히 언제"를 말할 수 없다는 걸 봤어요(08-04). 순간·오프셋·시간대의 개념은 08-01에서 다졌고요.
> **이 노트**에서는 타임라인 위의 한 점을 담는 세 타입, **`Instant`**(순간), **`OffsetDateTime`**(벽시계 + 오프셋), **`ZonedDateTime`**(벽시계 + 시간대 규칙)을 비교해요. 셋 사이를 오가는 법, `equals`와 `isEqual`이 다른 이유, **서머타임 위에서 "하루 더하기"가 어떻게 달라지는지**를 실험하고, 이 장의 핵심 질문인 **"그래서 DB와 API에는 무엇으로 저장하나"** 에 답해요.
> **다음**은 두 시점 사이의 "양"을 다루는 타입이에요: [[08-06_Duration·Period·ChronoUnit|08-06 Duration·Period·ChronoUnit]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 노트

## 1. 한 문장으로, 그리고 비유

> **`Instant`는 시간대 없는 타임라인 위의 한 점, `OffsetDateTime`은 그 점을 "벽시계 시각 + 고정 오프셋"으로 적은 것, `ZonedDateTime`은 "벽시계 시각 + 그 지역의 시간대 규칙"으로 적은 것이라, 셋 다 정확한 순간을 가리키지만 **계산할 때 규칙을 아는 건 `ZonedDateTime`뿐**이에요.**

> [!tip] 🏭 자바 공장 비유 — 마스터 시계 눈금, 스티커 붙은 사진, 규정집 딸린 사진
> 08-01의 공장으로 돌아가요. **`Instant`** 는 본사 마스터 시계의 **눈금 숫자**예요. 어느 지점과도 상관없는 숫자 하나죠.
> **`OffsetDateTime`** 은 서울 지점 벽시계를 찍은 **사진에 "+9시간" 스티커**를 붙인 거예요. 그 순간이 언제인지는 정확히 알 수 있지만, 사진 속 벽시계가 내일은 몇 시간을 더할지는 몰라요.
> **`ZonedDateTime`** 은 같은 사진에 **그 지점의 운영 규정집(시간대) 사본**까지 끼워 둔 거예요. "하루 뒤"를 계산하면 규정집을 펼쳐 "내일은 서머타임이라 +1시간"까지 반영해요.
>
> **비유가 깨지는 지점**: 규정집은 사본이 아니라 **JDK에 든 tzdb를 가리키는 이름표**(`ZoneId`)예요. 그래서 같은 `ZonedDateTime` 문자열이라도 JDK의 tzdata가 바뀌면 계산 결과가 달라질 수 있어요(08-01 멕시코 사고). 미래 일정에서는 이게 오히려 장점이에요(8절).

## 2. 왜 필요할까 — "언제"에는 세 가지 쓰임이 있다

08-04의 `LocalDateTime`은 "어느 도시의 16:30인가"를 몰라서 순간이 정해지지 않았어요. 순간이 필요한 곳은 많고, 쓰임새가 세 가지로 나뉘어요.

- **기계의 기록**: 주문·결제·로그가 **언제 일어났나**. 사람이 읽을 필요 없이 정확하기만 하면 돼요 → `Instant`
- **시스템 간 교환**: API JSON, DB 컬럼, 메시지로 시각을 **주고받기**. 받는 쪽이 해석할 수 있게 오프셋까지 적어 보내요 → `OffsetDateTime`
- **사람의 계산**: "뉴욕 시각으로 매일 정오", "서울 기준 다음 달 같은 날" → 시간대 규칙을 따라야 해요 → `ZonedDateTime`

## 3. 세 타입을 한눈에

![[08-05_instant-zoned.svg]]

> [!note] 🎬 장면 해설
> ① **`Instant`** 는 타임라인 위의 한 점이에요. 안에는 에포크부터의 초(`long`)와 나노초(`int`)뿐이라, "1개월 더하기"나 "몇 년?"을 물을 수 없어요.
> ② `atZone(Asia/Seoul)`로 그 점을 **서울 벽시계로 읽으면** `2026-10-23T16:30+09:00[Asia/Seoul]`이에요. 순간은 그대로이고 글자만 생겨요.
> ③ 같은 점을 UTC(07:30), 서울(16:30), 뉴욕(03:30, 서머타임 중 −04:00)으로 읽은 세 값은 **같은 순간**이라 `isEqual`은 `true`지만, 시간대가 달라 `equals`는 `false`예요.
> ④ 필드로 보면 `OffsetDateTime` = 벽시계 + 오프셋 숫자, `ZonedDateTime` = 벽시계 + 오프셋 + **시간대 ID**(tzdb 규칙)예요. 오프셋까지 들고 있는 건 "두 번 오는 01:30" 중 어느 쪽인지 기억하려고예요.
> ⑤ 뉴욕 서머타임 시작 전날 정오에 `plusDays(1)`: 규칙을 모르는 `OffsetDateTime`은 −05:00을 그대로 둬서 뉴욕 벽시계로 **13:00**이 되고, `ZonedDateTime`은 규칙을 보고 −04:00으로 바꿔 **정오**를 지켜요.
> ⑥ 저장은 무엇을 기록하느냐로 정해요. 지나간 순간은 `Instant`(UTC), 시스템끼리는 `OffsetDateTime`, 사람의 미래 일정은 `LocalDateTime` + 시간대 ID예요.

실습 `Three.java`로 같은 순간을 세 타입으로 만들어 봐요.

```text
① Instant        2026-10-23T07:30:00Z
   OffsetDateTime 2026-10-23T16:30+09:00
   ZonedDateTime  2026-10-23T16:30+09:00[Asia/Seoul]
```

| | `Instant` | `OffsetDateTime` | `ZonedDateTime` |
|---|---|---|---|
| 담는 것 | 에포크 초 + 나노초 | 벽시계 시각 + 오프셋 | 벽시계 시각 + 오프셋 + 시간대 ID |
| 문자열 | `…07:30:00Z` (항상 UTC) | `…16:30+09:00` | `…16:30+09:00[Asia/Seoul]` |
| 순간이 정해지나 | ✅ | ✅ | ✅ |
| 연·월·일·시를 읽을 수 있나 | ❌ (시간대가 없어서) | ✅ | ✅ |
| 서머타임 규칙을 아나 | — | ❌ (오프셋 고정) | ✅ |
| 주 용도 | 기록·저장·비교 | 교환(API·DB) | 사람 기준의 계산·표시 |

`Instant.toString()`은 서버 시간대와 상관없이 **항상 UTC(`Z`)** 로 찍어요. 08-02의 `Date.toString()`이 기본 시간대로 찍던 것과 정반대라, 로그에 남기기 좋아요.

**핵심 정리** — 셋 다 순간을 가리킨다. `Instant`는 숫자, `OffsetDateTime`은 벽시계 + 고정 숫자, `ZonedDateTime`은 벽시계 + 규칙. 규칙을 아는 건 `ZonedDateTime`뿐.

## 4. 서로 바꾸기, 시간대 바꾸기

```text
② zdt.toInstant() 2026-10-23T07:30:00Z, zdt.toOffsetDateTime() 2026-10-23T16:30+09:00, odt.atZoneSameInstant(뉴욕) 2026-10-23T03:30-04:00[America/New_York]
```

08-03의 `at`(더하기)/`to`(덜기) 규칙 그대로예요.

```mermaid
flowchart LR
    I["Instant<br>순간"] -- "atZone(zone)" --> Z["ZonedDateTime<br>벽시계 + 규칙"]
    I -- "atOffset(offset)" --> O["OffsetDateTime<br>벽시계 + 오프셋"]
    Z -- "toInstant()" --> I
    O -- "toInstant()" --> I
    Z -- "toOffsetDateTime()" --> O
    O -- "atZoneSameInstant(zone)" --> Z
    Z -- "toLocalDateTime()" --> L["LocalDateTime<br>벽시계만"]
    L -- "atZone(zone)" --> Z
    classDef q fill:#FFF3BF,stroke:#F59F00,color:#1F2328
    class I q
```

시간대를 바꾸는 방법은 **두 가지**이고, 결과가 완전히 달라요.

> [!example]- 🔮 예측해 보기: 서울 16:30을 뉴욕 시간대로 "바꾸면"? (클릭해서 정답 확인)
> ```java
> ZonedDateTime seoul = ZonedDateTime.parse("2026-10-23T16:30+09:00[Asia/Seoul]");
> System.out.println(seoul.withZoneSameInstant(ZoneId.of("America/New_York")));
> System.out.println(seoul.withZoneSameLocal(ZoneId.of("America/New_York")));
> ```
> **정답**:
> ```text
> ③ withZoneSameInstant(뉴욕) 2026-10-23T03:30-04:00[America/New_York]
>    withZoneSameLocal(뉴욕)   2026-10-23T16:30-04:00[America/New_York]  ← 13시간 다른 순간!
> ```
> **해설**: `withZoneSameInstant`는 **순간을 유지**하고 뉴욕 벽시계로 다시 읽어요("서울 16:30은 뉴욕으로 몇 시?"). `withZoneSameLocal`은 **벽시계 글자를 유지**하고 시간대만 갈아 끼워서 13시간 다른 순간이 돼요("16:30이라는 시각을 뉴욕에서 쓰면?"). 사용자에게 다른 나라 시각을 보여 줄 땐 거의 항상 `SameInstant`예요. `SameLocal`은 "시간대를 잘못 붙였던 값을 바로잡을 때"처럼 드문 경우에만 써요.

## 5. 비교 — `equals`와 `isEqual`은 다르다

```text
④ 서울 zdt.equals(UTC zdt) = false, isEqual = true, compareTo = 1, toInstant 비교 = true
```

- **`equals`** 는 "모든 필드가 같은가"예요. `ZonedDateTime`이면 벽시계·오프셋·시간대 ID가 **다 같아야** `true`라, 같은 순간이어도 시간대가 다르면 `false`예요.
- **`isEqual`/`isBefore`/`isAfter`** 는 **순간**만 비교해요. "같은 때인가"를 물을 땐 이쪽이에요.
- **`compareTo`** 는 먼저 순간을 비교하고, 같으면 벽시계 시각·시간대 ID 순으로 비교해요. 그래서 같은 순간인데도 1이 나와요(`equals`와 일관되게 하려는 설계예요). 순간만으로 정렬하려면 `Comparator.comparing(ZonedDateTime::toInstant)`, `OffsetDateTime`이면 `OffsetDateTime.timeLineOrder()`를 써요.

> [!warning] ⚠️ 함정: "UTC"에도 이름이 여럿이라 `equals`가 실패해요
> 실습 `Zones.java`예요.
> ```text
> ① ZoneId.of("UTC")       → UTC        클래스 ZoneRegion normalized Z
> ① ZoneId.of("Z")         → Z          클래스 ZoneOffset normalized Z
> ② 2026-10-23T07:30Z[UTC] vs 2026-10-23T07:30Z → equals false, isEqual true
> ```
> `ZoneId.of("UTC")`(지역 이름 "UTC")와 `ZoneOffset.UTC`(오프셋 0)는 **다른 객체**라, 같은 순간을 담은 두 `ZonedDateTime`이 `equals`로는 달라요. 테스트에서 "기대값은 `ZoneOffset.UTC`로, 실제값은 `ZoneId.of("UTC")`로" 만들어 놓고 `assertEquals`가 실패하는 일이 흔해요. 순간을 비교하는 테스트라면 `isEqual`이나 `toInstant()`를 비교하고, 시간대를 맞춰야 하면 `zone.normalized()`로 정규화해요.

**핵심 정리** — "같은 때인가"는 `isEqual`(또는 `toInstant()` 비교), `equals`는 시간대까지 같은가. 정렬은 순간 기준 비교자를 명시한다.

## 6. 서머타임 위의 계산 — 규칙을 아는 타입만 맞는다

실습 `DstMath.java`예요. 뉴욕의 서머타임이 시작되는 2026년 3월 8일 전날 정오에서 출발해요.

```text
① 시작 2026-03-07T12:00-05:00[America/New_York]
   plusDays(1)   = 2026-03-08T12:00-04:00[America/New_York]   ← 벽시계 기준(정오 유지)
   plusHours(24) = 2026-03-08T13:00-04:00[America/New_York]   ← 타임라인 기준(24시간)
   두 결과의 차이 = PT1H
② OffsetDateTime.plusDays(1) = 2026-03-08T12:00-05:00  → 뉴욕 벽시계로는 13:00 (정오가 아님)
```

- `ZonedDateTime`의 **날짜 단위**(일·주·월·년) 계산은 **벽시계 위에서** 해요. 벽시계에 하루를 더한 뒤(3/8 12:00) 규칙에 물어 오프셋을 다시 정해요(−04:00). 그래서 "내일 같은 시각"이 지켜져요.
- **시간 단위**(시·분·초) 계산은 **타임라인 위에서** 해요. 24시간을 정확히 흘려 보내니, 23시간짜리 하루를 지나면 13:00이 돼요.
- **`OffsetDateTime`은 규칙이 없어서** 하루를 더해도 오프셋이 −05:00 그대로예요. 결과 `12:00-05:00`은 순간으로는 멀쩡하지만, 그날 뉴욕 벽시계로는 13:00이에요. "매일 정오 알림"을 `OffsetDateTime`으로 계산하면 서머타임 전환 후 한 시간씩 어긋나요(🔥 실무 사고).

### 없는 시각, 두 번 오는 시각을 만들 때

```text
③ of(02:30)        = 2026-03-08T03:30-04:00[America/New_York]
   ofStrict(02:30)  → LocalDateTime '2026-03-08T02:30' does not exist in zone 'America/New_York' due to a gap in the local time-line, typically caused by daylight savings
④ of(01:30)        = 2026-11-01T01:30-04:00[America/New_York], 나중 = 2026-11-01T01:30-05:00[America/New_York], 선호 오프셋 지정 = 2026-11-01T01:30-05:00[America/New_York]
⑤ 00:30부터 1시간씩: 00:30-04:00  01:30-04:00  01:30-05:00  02:30-05:00
```

| 상황 | `ZonedDateTime.of` 기본 동작 | 바꾸는 방법 |
|---|---|---|
| **gap**(없는 시각) | 틈 길이만큼 **뒤로 밀어요**(02:30 → 03:30) | 오류로 받고 싶으면 `ofStrict` |
| **overlap**(두 번 오는 시각) | **앞쪽 오프셋**(보통 서머타임 쪽)을 골라요 | 뒤쪽은 `withLaterOffsetAtOverlap()`(되돌리기는 `withEarlierOffsetAtOverlap()`), 또는 `ofLocal(ldt, zone, 선호오프셋)` |

⑤는 겹침 구간을 시간 단위로 지나가는 모습이에요. 00:30 → 01:30(−04:00) → **01:30(−05:00)** → 02:30. 벽시계는 01:30이 두 번 나오지만 타임라인은 1시간씩 정확히 흘러요. 시간 단위 계산이 "타임라인 위"라는 게 이런 뜻이에요.

**핵심 정리** — `ZonedDateTime`의 날짜 단위 계산은 벽시계 기준(같은 시각 유지), 시간 단위는 타임라인 기준(정확한 경과). `OffsetDateTime`은 규칙이 없어 서머타임을 모른다. gap은 뒤로 밀고 overlap은 앞쪽을 고른다.

## 7. `Instant` — 사람의 단위가 없는 순간

```text
⑤ Instant + 1일 = 2026-10-24T07:30:00Z, 원래 순간의 epochMilli = 1792740600000
   Instant + 1개월 → Unsupported unit: Months
   Instant의 연도? → Unsupported field: Year
```

`Instant`에는 연·월·일이 없어요. "1일"은 정확히 86,400초로 계산해 주지만, "1개월"은 어느 시간대의 달력으로 셀지 정해지지 않아서 거부해요. 연도를 읽는 것도 마찬가지예요. 달력 계산이 필요하면 **`atZone(zone)`으로 시간대를 정한 뒤** 하고, 다시 `toInstant()`로 돌아와요.

```java
Instant nextMonth = instant.atZone(ZoneId.of("Asia/Seoul")).plusMonths(1).toInstant();
```

`Instant.parse`는 ISO 형식에 **`Z`나 오프셋이 반드시** 있어야 해요. `"2026-10-23T16:30:00"`처럼 오프셋이 없으면 어느 순간인지 모르니 파싱 실패예요(`could not be parsed at index 19`). JDK 25의 `Instant.parse`는 `+09:00` 같은 오프셋도 받아서 UTC로 바꿔 줘요(자바 11까지는 `Z`만 받았고, 12부터 오프셋도 받아요).

## 8. 저장은 무엇으로 하나

이제 이 장의 핵심 질문이에요. 답은 **"무엇을 기록하느냐"** 에 따라 달라요.

### 지나간 순간 → `Instant` (UTC)

주문 시각, 결제 시각, 로그, 이벤트처럼 **이미 일어난 일**은 타임라인 위의 점 하나면 충분해요. UTC 순간으로 저장하면 서버가 어느 나라에 있든, 서버 시간대 설정이 무엇이든 값이 같아요. 보여 줄 때만 사용자 시간대로 바꿔요(`instant.atZone(userZone)`).

### 시스템 사이의 교환 → `OffsetDateTime`

API JSON, 메시지, DB 드라이버처럼 **다른 시스템과 주고받을 땐** 오프셋이 붙은 ISO 문자열(`2026-10-23T16:30:00+09:00`)이 표준이에요. 인터넷 표준(RFC 3339)은 **초까지** 요구하는데, `toString()`은 초가 0이면 생략해서 `16:30+09:00`으로 찍으니, 외부로 보낼 문자열은 `DateTimeFormatter.ISO_OFFSET_DATE_TIME`으로 만들어요(08-07). 순간이 정확히 정해지고, 사람이 봐도 현지 시각을 알 수 있어요. JDBC 4.2도 SQL의 `TIMESTAMP WITH TIME ZONE`을 `OffsetDateTime`과 짝지어요(`ZonedDateTime`은 표준 짝이 없어요) → [[08-09_시간대_버그_사례집|08-09 시간대 버그 사례집]]

### 사람의 미래 일정 → `LocalDateTime` + 시간대 ID

"2027년 3월 15일 뉴욕 시각 9시 회의", "매일 서울 7시 알람"처럼 **아직 오지 않은, 사람의 벽시계 기준 약속**은 다르게 저장해요. 미래의 순간을 지금 계산해 `Instant`로 저장하면, 그 사이 **시간대 규칙이 바뀔 때** 약속 시각이 틀어져요. 실습 `Storage.java`는 08-01의 멕시코 사례를 재현해요. 2022년 여름에 "2023-07-01 09:00 상담"을 예약했고, 그때의 tzdata는 2023년 여름에도 서머타임(−05:00)이라고 믿었어요.

```text
① 현재 규칙의 2023-07-01 멕시코시티 오프셋 = -06:00
② A(순간으로 저장) 를 지금 표시 → 2023-07-01T08:00  ✗ 고객은 09:00을 원했음
③ B(벽시계+시간대) 를 지금 계산 → 2023-07-01T09:00-06:00[America/Mexico_City]  ✓ 09:00 그대로, 순간은 2023-07-01T15:00:00Z
   (저장 문자열: 2023-07-01T09:00 America/Mexico_City)
```

예약 당시 순간(A)으로 저장한 값은 규칙이 바뀐 뒤 **08:00**으로 보여요. 고객이 원한 건 "현지 9시"였으니 틀렸죠. 벽시계 + 시간대 ID(B)로 저장한 값은 계산할 때마다 **최신 규칙**을 적용하니 9시가 지켜져요. 미래 일정에서 지켜야 하는 건 순간이 아니라 **사람이 약속한 벽시계 시각**이기 때문이에요.

| 기록하는 것 | 저장 타입 | 예 | 이유 |
|---|---|---|---|
| 지나간 순간 | `Instant` (UTC) | `2026-10-23T07:30:00Z` | 서버·지역 무관, 비교·정렬 단순 |
| 시스템 간 교환 | `OffsetDateTime` | `2026-10-23T16:30:00+09:00` | 순간 + 현지 시각, 표준 ISO 형식(초까지) |
| 사람의 미래 일정 | `LocalDateTime` + `ZoneId` | `2027-03-15T09:00` + `America/New_York` | 규칙이 바뀌어도 약속한 벽시계 시각 유지 |
| 날짜만 | `LocalDate` | `1999-12-31` (생일) | 시간대가 의미 없음(08-04) |

**핵심 정리** — 지나간 순간은 `Instant`, 교환은 `OffsetDateTime`, 미래 일정은 벽시계 + 시간대 ID. `ZonedDateTime`은 계산·표시용으로 쓰고, 저장할 땐 이 셋 중 하나로 풀어 둔다.

## 9. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `Instant`(초+나노초, 항상 UTC로 출력) · `OffsetDateTime`(벽시계+오프셋) · `ZonedDateTime`(벽시계+오프셋+시간대 ID) — 셋 다 순간을 가리킨다
> 2. 바꾸기: `atZone`·`atOffset`(더하기), `toInstant`·`toOffsetDateTime`·`toLocalDateTime`(덜기)
> 3. 시간대 변경: `withZoneSameInstant`(순간 유지, 보통 이것) vs `withZoneSameLocal`(글자 유지)
> 4. "같은 때인가"는 `isEqual`, `equals`는 시간대까지. `ZoneId.of("UTC")` ≠ `ZoneOffset.UTC`
> 5. `ZonedDateTime`: 날짜 단위는 벽시계 기준, 시간 단위는 타임라인 기준. `OffsetDateTime`은 서머타임을 모른다
> 6. gap은 뒤로 밀고(`ofStrict`로 거부), overlap은 앞쪽 오프셋(`withLaterOffsetAtOverlap`)
> 7. 저장: 지나간 순간 = `Instant`, 교환 = `OffsetDateTime`, 미래 일정 = `LocalDateTime` + `ZoneId`

## 10. ✅ 스스로 설명해 보기

- [ ] 세 타입의 차이를 "무엇을 담는가"로 말할 수 있다
- [ ] `withZoneSameInstant`와 `withZoneSameLocal`의 차이를 예로 들 수 있다
- [ ] 서머타임 전환일에 `plusDays(1)`과 `plusHours(24)`가 다른 이유를 말할 수 있다
- [ ] 반복 일정을 `OffsetDateTime`으로 계산하면 안 되는 이유를 말할 수 있다
- [ ] 지나간 순간과 미래 일정을 다르게 저장해야 하는 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> ZonedDateTime a = ZonedDateTime.of(2026, 10, 23, 16, 30, 0, 0, ZoneId.of("Asia/Seoul"));
> ZonedDateTime b = a.withZoneSameInstant(ZoneId.of("Europe/London"));
> System.out.println(b.toLocalTime() + " " + a.equals(b) + " " + a.isEqual(b));
> ```
> **정답**: `08:30 false true`
> **해설**: 서울 16:30은 UTC 07:30이고, 10월 23일의 런던은 아직 서머타임(BST, +01:00)이라 08:30이에요(런던은 10월 25일에 서머타임이 끝나요). 같은 순간이라 `isEqual`은 `true`, 시간대가 달라 `equals`는 `false`예요.

> [!example]- 🧩 퀴즈 2: 런던 사무실의 "매일 09:00 회의"를 3일 뒤로 계산하면? (클릭해서 정답 확인)
> ```java
> ZonedDateTime z = ZonedDateTime.of(2026, 10, 23, 9, 0, 0, 0, ZoneId.of("Europe/London"));
> OffsetDateTime o = z.toOffsetDateTime();
> System.out.println(z.plusDays(3).toLocalTime() + " "
>         + o.plusDays(3).atZoneSameInstant(ZoneId.of("Europe/London")).toLocalTime());
> ```
> **정답**: `09:00 08:00`
> **해설**: 그 사이 10월 25일에 런던의 서머타임이 끝나(+01:00 → +00:00) 오프셋이 바뀌어요. `ZonedDateTime`은 규칙을 따라 10월 26일 09:00(+00:00)을 주지만, `OffsetDateTime`은 +01:00을 그대로 두어 10월 26일 09:00+01:00, 즉 런던 벽시계로 **08:00**이 돼요. 사람의 일정 계산은 `ZonedDateTime`으로 해요.

> [!success] ➡️ 다음 노트
> [[08-06_Duration·Period·ChronoUnit|08-06 Duration·Period·ChronoUnit]] — "몇 시간 남았나", "몇 개월 다녔나"를 계산해요. `Duration`의 하루와 `Period`의 하루는 왜 다를까요?

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`ZonedDateTime`이 만들어지는 규칙, 날짜·시간 단위 계산이 갈리는 코드, `ZoneId`의 두 하위 타입, 문자열의 `[Asia/Seoul]`과 RFC 9557, 모순된 문자열을 파싱하면) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/08-05/` (`Three.java`, `DstMath.java`, `Zones.java`, `Storage.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/08-05
> javac -d out *.java
> java -cp out Three
> java -cp out DstMath
> java -cp out Zones
> java -cp out Storage
> ```
> **변형 과제**
> 1. `DstMath`를 가을 전환일(2026-10-31 12:00, 뉴욕)로 바꿔 `plusDays(1)`과 `plusHours(24)`를 비교해 보세요. 이번엔 하루가 25시간이라 반대로 11:00이 나와요.
> 2. `ZonedDateTime.ofLocal(LocalDateTime.of(2026, 11, 1, 1, 30), ny, ZoneOffset.ofHours(-4))`와 `-5`를 각각 만들어 `toInstant()`를 비교해 보세요.
> 3. 같은 순간을 담은 `OffsetDateTime` 목록을 `Comparator.naturalOrder()`와 `OffsetDateTime.timeLineOrder()`로 정렬해 순서가 언제 달라지는지 보세요.

### 🔬 내부 동작

#### `ZonedDateTime`이 만들어지는 규칙

`ZonedDateTime`을 만드는 길은 결국 둘이에요(JDK 25 `ZonedDateTime`).

- **순간에서**(`ofInstant`, `Instant.atZone`): 그 순간의 오프셋은 규칙상 **항상 하나**예요. 그래서 모호함이 없어요.
- **벽시계에서**(`of`, `ofLocal`, `LocalDateTime.atZone`): `ZoneRules.getValidOffsets(localDateTime)`으로 유효한 오프셋 목록을 받아요. 1개면 그대로, 0개(gap)면 `ZoneRules.getTransition`으로 틈 길이를 구해 **그만큼 벽시계를 뒤로 민 뒤** 나중 오프셋을 써요. 2개(overlap)면 **선호 오프셋이 목록에 있으면 그것, 없으면 앞쪽(earlier)** 오프셋을 써요.

`of`는 선호 오프셋이 없는 `ofLocal`이에요. `ofStrict`는 "주어진 오프셋이 유효하지 않으면 예외"라 gap에서 실패해요(실습 ③).

#### 날짜 단위와 시간 단위가 갈리는 코드

```java
public ZonedDateTime plus(long amountToAdd, TemporalUnit unit) {
    if (unit instanceof ChronoUnit) {
        if (unit.isDateBased()) {
            return resolveLocal(dateTime.plus(amountToAdd, unit));     // 벽시계에 더하고 규칙으로 다시 해석
        } else {
            return resolveInstant(dateTime.plus(amountToAdd, unit));   // 타임라인 기준으로 해석
        }
    }
    return unit.addTo(this, amountToAdd);
}
```

`resolveLocal`은 `ofLocal(newDateTime, zone, offset)`, 즉 **기존 오프셋을 선호**하며 다시 해석해요. 그래서 결과가 overlap 구간에 떨어지면 원래 오프셋 쪽을 골라요. 10월 31일 01:30(−04:00)에 하루를 더하면 11월 1일의 두 01:30 중 −04:00 쪽이 되고, 11월 1일 01:10(−05:00)의 분을 30으로 바꾸면(`withMinute(30)`) −05:00 쪽 01:30이 돼요. `resolveInstant`는 `ofInstant(newDateTime, offset, zone)`으로, 벽시계에 더한 결과를 **원래 오프셋 기준의 순간**으로 바꾼 뒤 그 순간의 실제 오프셋을 찾아요. 결과적으로 시간 단위 계산은 타임라인 위의 정확한 경과가 돼요. `Duration`을 더하는 `plus(Duration)`도 시간 단위로, `Period`를 더하면 날짜 단위로 처리돼요(08-06).

#### `ZoneId`의 두 하위 타입

JDK 25 소스에서 `ZoneId`는 `public abstract sealed class ZoneId ... permits ZoneOffset, ZoneRegion`이에요(05-04의 sealed). 실습 ①의 결과가 이 구분이에요.

```text
① ZoneId.of("Asia/Seoul") → Asia/Seoul 클래스 ZoneRegion normalized Asia/Seoul
① ZoneId.of("+09:00")    → +09:00     클래스 ZoneOffset normalized +09:00
① ZoneId.of("UTC")       → UTC        클래스 ZoneRegion normalized Z
① ZoneId.of("Z")         → Z          클래스 ZoneOffset normalized Z
① ZoneId.of("UTC+09:00") → UTC+09:00  클래스 ZoneRegion normalized +09:00
① ZoneId.of("GMT")       → GMT        클래스 ZoneRegion normalized Z
```

- **`ZoneOffset`** 은 오프셋 하나를 시간대처럼 쓰는 것(규칙이 "항상 이 오프셋")이에요. 그래서 `ZonedDateTime`의 시간대 자리에 `ZoneOffset`이 오면 `OffsetDateTime`과 사실상 같아져요.
- **`ZoneRegion`** 은 tzdb 규칙을 가진 지역 ID예요. `UTC`, `GMT`, `UTC+09:00` 같은 접두사형 ID도 `ZoneRegion`이지만 규칙이 고정이라, `normalized()`가 `ZoneOffset`으로 줄여 줘요.
- 이 구분 때문에 5절의 `equals` 함정이 생겨요. 규칙이 같아도 **객체의 종류와 ID가 다르면** 다른 시간대예요.

#### 문자열의 `[Asia/Seoul]`과 RFC 9557

`ZonedDateTime.toString()`의 `2026-10-23T16:30+09:00[Asia/Seoul]`에서 대괄호 부분은 ISO-8601에 없던 **자바의 확장**이에요. 오프셋만으로는 시간대 규칙을 알 수 없어서 덧붙였죠. 이 형식은 2024년 **RFC 9557**(인터넷 타임스탬프에 추가 정보 붙이기)로 표준화됐고, 자바스크립트의 새 날짜 API(Temporal)도 같은 형식을 써요. 그래도 아직 많은 시스템이 대괄호를 모르니, 외부와 주고받을 땐 오프셋까지만 쓰는 `OffsetDateTime` 형식이 안전해요.

```text
③ parse("…+09:00").getZone() = +09:00, parse("…+09:00[Asia/Seoul]").getZone() = Asia/Seoul
```

대괄호 없이 파싱하면 시간대는 `+09:00`(`ZoneOffset`)이 돼요. **문자열이 `Asia/Seoul`이라는 정보를 실어 나르지 못하면, 받는 쪽은 서머타임 규칙을 복원할 수 없어요.** 미래 일정을 오프셋 문자열로만 주고받으면 안 되는 이유예요.

#### 오프셋과 시간대가 모순된 문자열

```text
④ parse("2026-07-01T09:00+10:00[Asia/Seoul]") = 2026-07-01T08:00+09:00[Asia/Seoul]
```

2026년 7월 서울은 +09:00인데 문자열은 +10:00이라고 해요. `ZonedDateTime.parse`는 예외를 던지지 않고, 오프셋으로 정해지는 **순간**(09:00+10:00 = 전날 23:00Z)을 우선해서 서울 규칙으로 다시 읽어요. 그래서 08:00+09:00이 돼요. 낡은 tzdata로 만든 문자열이 새 JDK에 들어오는 경우가 바로 이 상황이에요. "순간은 지키되 벽시계는 바뀐다"는 걸 알아 두세요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 8 | `Instant`·`OffsetDateTime`·`OffsetTime`·`ZonedDateTime`·`ZoneId`·`ZoneOffset`, gap/overlap 해석 규칙 명시 | JSR 310 |
| 8 | JDBC 4.2: `TIMESTAMP WITH TIME ZONE` ↔ `OffsetDateTime` | JDBC 4.2 |
| 12 | `Instant.parse`(`ISO_INSTANT`)가 `Z` 외의 오프셋도 받아 UTC로 변환 | JDK-8166138 |
| 17 | `InstantSource`(순간만 주는 시계, 08-08) | JDK 17 |
| 2024 | RFC 9557: `[시간대]` 접미사 표준화 | IETF RFC 9557 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`OffsetDateTime`이면 시간대를 저장한 것이다"
> **사실**: `OffsetDateTime`은 그 순간의 **오프셋 숫자 하나**만 담아요. `+09:00`만 보고는 서울인지 도쿄인지, 서머타임을 하는 지역인지 알 수 없어요. 지나간 순간을 적는 데는 충분하지만, 날짜 계산이나 미래 일정에는 시간대 ID가 필요해요.

> [!bug] 🙅 흔한 오해: "`ZonedDateTime`으로 저장하면 모든 정보가 남는다"
> **사실**: 자바 객체로는 그렇지만 **저장소가 받아 주지 않는 경우**가 많아요. 대부분의 DB 타입은 시간대 ID를 저장하지 않고(예: PostgreSQL `timestamptz`는 UTC 순간으로 바꿔 저장해요), JSON 라이브러리도 기본 설정에 따라 대괄호를 버리거나 UTC로 바꿔 써요. 시간대 ID가 필요하면 **별도 컬럼·필드**(`zone_id`)로 저장하세요(08-09).

> [!bug] 🙅 흔한 오해: "`Instant.toString()`은 서버 시간대로 찍힌다"
> **사실**: `Instant`는 항상 UTC(`Z`)로 찍혀요. 기본 시간대로 찍는 건 옛 `Date.toString()`이에요(08-02). 그래서 로그에 `Instant`를 남기면 서버마다 시간대 설정이 달라도 비교가 쉬워요.

### 🏭 20년차 실무 노트

- **"UTC로 저장, 표시 직전에 변환"을 팀 규칙으로.** 도메인 객체의 "발생 시각" 필드 타입을 `Instant`로 고정하면 `LocalDateTime.now()`가 끼어들 틈이 줄어요. 화면·리포트에서만 `atZone(userZone)`을 해요.
- **사용자·매장·조직의 시간대는 데이터예요.** `ZoneId`를 문자열(`Asia/Seoul`)로 저장해 두고, "그 매장의 오늘", "그 사용자의 이번 달"을 계산할 때 꺼내 써요. 서버 기본 시간대에 기대는 코드를 없애는 가장 확실한 방법이에요.
- **미래 일정은 "약속(벽시계 + 시간대)"과 "실행 순간"을 분리하세요.** 약속은 그대로 두고, 알림 발송 같은 실행 순간은 실행 직전에 최신 규칙으로 계산해요. 미리 계산한 순간을 캐시했다면 JDK(tzdata) 업데이트 후 다시 계산해요.
- **비교와 정렬은 순간으로.** 여러 시간대가 섞인 목록은 `Comparator.comparing(ZonedDateTime::toInstant)`로 정렬하고, 같음 판정은 `isEqual`로 해요. `equals`를 쓰는 `HashSet`·`Map` 키에 서로 다른 시간대로 같은 순간을 넣으면 중복이 생겨요.
- **API 스펙에는 "오프셋 필수"를 명시하세요.** `2026-10-23T16:30`처럼 오프셋 없는 문자열을 받으면 서버가 시간대를 짐작해야 해요. OpenAPI의 `format: date-time`(RFC 3339)은 오프셋과 **초**가 필수예요(`2026-10-23T16:30:00+09:00`).

> [!danger] 🔥 실무 사고 — "3월부터 미국 고객 정기 회의 알림이 한 시간 늦게 와요"
> **증상**: 서울 본사와 뉴욕 고객사의 "매주 화요일 뉴욕 09:00" 정기 회의 알림이 3월 둘째 주부터 뉴욕 시각 10:00에 울렸어요. 11월 초에는 다시 정상이 됐다가, 이듬해 3월에 또 반복됐어요.
> **원인**: 회의 엔티티가 첫 회의 시각을 `OffsetDateTime`(`…T09:00-05:00`)으로 저장했고, 다음 회의를 `plusWeeks(1)`로 계산했어요. `OffsetDateTime`은 서머타임 규칙을 몰라 3월 이후에도 −05:00을 유지했고, 그 순간은 뉴욕 서머타임(−04:00) 벽시계로 10:00이었어요(퀴즈 2와 같은 현상).
> **해결**: 회의를 "벽시계 시각(`09:00`) + 요일 + 시간대 ID(`America/New_York`)"로 저장하도록 바꾸고, 회차별 시각은 `ZonedDateTime`으로 계산해요. 알림 스케줄러는 다음 회차의 `Instant`만 그때그때 계산해 예약해요.
> **교훈**: 오프셋은 "그 순간"의 사실일 뿐, **반복되는 사람의 약속**을 담지 못해요. 반복·미래 일정은 시간대 ID로 저장하고, 서머타임 전환일을 테스트 케이스에 넣으세요(08-08).

### 🎤 면접 포인트

> [!question]- Q. `Instant`, `OffsetDateTime`, `ZonedDateTime`의 차이와, DB에 시각을 저장할 때 무엇을 쓰는지 설명해 주세요.
> **답변 뼈대**: `Instant`는 에포크부터의 초와 나노초로 타임라인 위의 한 점만 표현하고 시간대가 없습니다. `OffsetDateTime`은 벽시계 시각과 UTC 오프셋을, `ZonedDateTime`은 여기에 `Asia/Seoul` 같은 시간대 ID까지 담아 서머타임 규칙을 반영한 계산을 할 수 있습니다. 주문·로그처럼 이미 일어난 순간은 `Instant`로 UTC 기준 저장하고, 시스템 간 교환이나 JDBC의 `TIMESTAMP WITH TIME ZONE`에는 `OffsetDateTime`을 씁니다. 반면 미래의 회의나 반복 일정은 시간대 규칙이 바뀔 수 있으므로 순간으로 미리 바꾸지 않고 로컬 시각과 시간대 ID로 저장한 뒤, 필요할 때 `ZonedDateTime`으로 계산합니다.
> **꼬리 질문** → "서머타임 전환일에 `plusDays(1)`과 `plusHours(24)`는 어떻게 다른가요?" → `ZonedDateTime`에서 날짜 단위는 벽시계 기준이라 같은 시각을 유지하고 오프셋을 규칙으로 다시 정하며, 시간 단위는 타임라인 기준이라 정확히 24시간이 흐릅니다. 23시간인 날에는 `plusHours(24)`가 한 시간 늦은 벽시계 시각이 됩니다. `OffsetDateTime`은 규칙이 없어 `plusDays`도 오프셋을 그대로 둡니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, tzdb 2026b): `Three.java`(①\~⑤), `DstMath.java`(①\~⑤: 정오 vs 13:00, `OffsetDateTime` 오프셋 고정, gap·`ofStrict`, overlap·`ofLocal`, 겹침 구간 시간 단위 이동), `Zones.java`(①\~④: `ZoneRegion`/`ZoneOffset`, UTC `equals`, 대괄호 유무, 모순 문자열), `Storage.java`(멕시코 규칙 변경 재현), 예측·퀴즈 코드, `Instant.parse` 오프셋 없음 실패·`+09:00` 허용
- JDK 25 소스: `java.time.ZonedDateTime#plus`(`isDateBased` → `resolveLocal`/`resolveInstant`), `ofLocal`·`ofStrict` Javadoc(gap은 "adjusted to be later by the length of the gap", overlap은 "earlier offset"), `ZoneId`(`sealed … permits ZoneOffset, ZoneRegion`), `DateTimeFormatter.ISO_INSTANT` Javadoc(파싱 시 오프셋을 UTC로 변환), `OffsetDateTime.timeLineOrder`
- JDBC 4.2 · IETF RFC 9557(Date and Time on the Internet: Timestamps with Additional Information, 2024) · RFC 3339
