---
id: "61-02"
title: DataFrame과 Kandy
part: "[[61-00_트랙_데이터와_스크립팅_지도]]"
type: concept
level: 2
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[38-06_그_밖의_공식_라이브러리]]"
  - "[[18-06_그룹화와_집계]]"
related:
  - "[[61-01_대화형·노트북_환경]]"
  - "[[48-04_공식_컴파일러_플러그인]]"
  - "[[46-03_Gradle_의존성_관리]]"
  - "[[11-02_nullable_타입]]"
aliases: [readCsv, convertTo, DataSchema, 데이터 스키마, 타입 추론 CSV, pivot, 피벗, Kandy 그래프]
examples:
  - _examples/data-lab/table/src/main/kotlin/table/Sales.kt
  - _examples/data-lab/table/src/test/kotlin/SalesTest.kt
sources:
  - repo:dataframe
  - repo:kandy
  - dataframe-docs:read
  - dataframe-docs:schemas
  - dataframe-docs:compiler-plugin
  - dataframe-docs:convert-to
  - dataframe-docs:cast
  - kandy-docs:quick-start
  - kotlin-docs:data-analysis-libraries
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/stdlib]
---

# 61-02. DataFrame과 Kandy — 표는 들어올 때 한 번 의심해요

> **한 줄 요약**: 파일은 글자뿐이라 라이브러리가 열의 타입을 **짐작**해요. 짐작을 데이터 클래스에 맞춰 보고 나면, 그 뒤의 계산은 컴파일러가 지켜 줘요.

![[61-02_boundary.svg]]

- 파일에서 읽은 표는 바로 쓰지 말고 `convertTo`로 약속한 모양에 맞춰요.
- 전화번호나 우편번호는 숫자가 아니에요. **글자로 읽으라고** 적어요.
- 그래프는 Kandy로 그려요. 실험적이라 버전을 고정해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[38-06_그_밖의_공식_라이브러리|코드로 만든 표]]를 거르고 묶어 봤어요.
> **이 노트**는 파일에서 읽은 표를 믿을 수 있게 만들고, 묶고, 그래프로 저장해요.
> **다음**은 이런 일을 명령 하나로 되풀이하는 [[61-03_코틀린_스크립트_활용|스크립트]]예요.
>
> 이 노트의 목표
> 1. 파일을 약속한 모양의 표로 바꿔요.
> 2. 예외 없이 틀리는 경우를 테스트로 막아요.
> 3. 묶은 결과를 그래프 파일로 저장해요.
>
> 읽는 시간 약 15분 · 회독 레벨 2

## 1. 왜 필요할까

지점에서 매출 파일을 보내왔어요. 전화번호 열도 있어서 그대로 문자를 보내려고 했어요.

`01012345678`이 `1012345678`이 되어 있어요. 앞의 0이 사라졌어요. 오류는 한 번도 안 났고요.

CSV 파일에는 글자만 있어요. 어떤 열이 숫자인지는 읽는 쪽이 **짐작**해요. 짐작이 맞는지 확인하는 자리가 있어야 해요.

## 2. 직관

식당에 들어오는 재료를 떠올려요. 상자에는 "양파"라고만 적혀 있어요. 좋은 식당은 **받는 자리에서** 상자를 열어 보고, 주방에서는 다시 의심하지 않아요.

표도 똑같아요. 들어올 때 한 번 맞춰 보면 그 뒤의 계산은 마음 놓고 해요.

> [!tip] 🧩 비유가 깨지는 지점
> 검수하는 사람은 상한 양파를 알아봐요. `convertTo`는 타입과 이름만 봐요. 가격이 `-4500`이어도 숫자이기만 하면 들여보내요. 값의 규칙은 우리가 따로 봐야 해요.

## 3. 정확한 정의

| 말 | 뜻 |
|---|---|
| **DataFrame** | 이름과 타입이 있는 열들의 모음이에요. 바꾸면 새 표가 나와요 |
| **스키마(schema)** | 열의 이름과 타입의 목록이에요 |
| `@DataSchema` | 데이터 클래스를 스키마로 쓰겠다는 표시예요 |
| **집계** | 여러 줄을 묶어 한 줄로 만드는 일이에요 |

[컴파일러 플러그인](https://kotlin.github.io/dataframe/compiler-plugin.html)이 스키마를 읽어 `price`나 `menu` 같은 이름을 만들어 줘요. 그래서 없는 열을 부르면 [[38-06_그_밖의_공식_라이브러리|컴파일에서 멈춰요]].

> [!warning] 🧪 실험적 · Kandy 0.8.6 — [Kandy](https://github.com/Kotlin/kandy)
> [DataFrame](https://github.com/Kotlin/dataframe)은 1.0.0부터 안정이지만 그래프를 그리는 Kandy는 아직 실험적이에요. 버전을 올릴 때 코드가 깨질 수 있어요. 2026년 12월 25일에 확인했어요.

## 4. 가장 작은 예제

하루의 매출 파일이에요. 식혜 한 줄은 몇 잔인지 아직 안 적었어요.

**파일: `sales.csv`의 일부예요.**

```text title="sales.csv"
time,branch,menu,cups,price
09:10,본점,라떼,2,4500
10:05,역앞점,식혜,,4000
```

**코드: 이 파일이 이런 모양이라고 약속해요. 비어도 되는 열은 `?`를 붙여요.**

```kotlin title="Sales.kt" snippet="_examples/data-lab/table/src/main/kotlin/table/Sales.kt#schema"
/** 파일의 한 줄. 아직 안 적은 잔 수는 null이다 */
@DataSchema
data class Sale(
    val time: LocalTime,
    val branch: String,
    val menu: String,
    val cups: Int?,
    val price: Int,
)
```

**코드: 읽고, 약속에 맞춰요.**

```kotlin title="Sales.kt" snippet="_examples/data-lab/table/src/main/kotlin/table/Sales.kt#read"
fun readSales(file: File): DataFrame<Sale> =
    DataFrame.readCsv(file).convertTo<Sale>(ExcessiveColumns.Fail)
```

`readCsv`는 `time`을 시각으로, `cups`를 `Int?`로 알아서 짐작했어요. `convertTo`가 그 짐작을 `Sale`에 맞춰 봐요.

## 5. 실행 과정 따라가기

**코드: 빈 줄을 빼고, 곱하고, 메뉴로 묶어 더해요.**

```kotlin title="Sales.kt" snippet="_examples/data-lab/table/src/main/kotlin/table/Sales.kt#totals"
@DataSchema
data class MenuTotal(val menu: String, val total: Int)

fun totalsByMenu(sales: DataFrame<Sale>): DataFrame<MenuTotal> = sales
    .dropNulls { cups }
    .add("amount") { price * cups }
    .groupBy { menu }
    .aggregate { sum { amount } into "total" }
    .sortByDesc { total }
    .cast<MenuTotal>()
```

![[61-02_shape.svg]]

`dropNulls` 덕분에 `price * cups`에 `!!`가 필요 없어요. 빼먹으면 컴파일러가 null일 수 있다고 막아요. 마지막의 `cast`는 결과에 이름표를 붙이는 줄이에요. 까닭은 6절에서 봐요.

**결과: 메뉴마다의 매출이에요.**

```text
     menu  total
0      라떼  45000
1      홍차   9000
2      식혜   8000
```

`pivot`은 한 열의 값을 새 열로 펼쳐요. 지점을 옆으로 늘어놓을 때 써요.

**코드: 메뉴를 세로로, 지점을 가로로 놓아요.**

```kotlin title="Sales.kt" snippet="_examples/data-lab/table/src/main/kotlin/table/Sales.kt#pivot"
fun cupsByBranch(sales: DataFrame<Sale>) = sales
    .dropNulls { cups }
    .pivot { branch }.groupBy { menu }.sum { cups }
```

**결과: 역앞점은 식혜를 판 기록이 없어요.**

```text
   menu              branch
0    라떼     { 본점:3, 역앞점:7 }
1    홍차     { 본점:1, 역앞점:2 }
2    식혜            { 본점:2 }
```

정말 안 팔았을까요? 아니에요. 안 적은 줄을 뺐을 뿐이에요. 표에서 사라진 것은 **0이 아니라 모름**이에요.

### 그래프로 저장해요

**코드: 표를 막대로 그려요.**

```kotlin title="Sales.kt" snippet="_examples/data-lab/table/src/main/kotlin/table/Sales.kt#chart"
fun salesChart(sales: DataFrame<Sale>) = plot(totalsByMenu(sales)) {
    bars {
        x(menu) { axis.name = "메뉴" }
        y(total) { axis.name = "매출(원)" }
    }
    layout.title = "오늘의 매출"
    layout.style { plotCanvas.background { fillColor = Color.WHITE } }
}
```

![[61-02_sales.svg]]

위의 그림은 `salesChart(sales).save("sales.svg", path = "build")`가 만든 파일이에요. 이름을 `.png`로 바꾸면 PNG로 저장해요. 노트북이 없어도 돼요. 배경은 투명이 기본이라 어두운 화면에서는 글자가 안 보여요. 그래서 흰색을 깔았어요.

## 6. 내부에서는

`Sale`에 없는 `total`을 어떻게 이름으로 쓸까요? 컴파일러 플러그인이 `aggregate`를 읽고 **그 자리에서** 새 스키마를 만들어요. 이 스키마에는 우리가 부를 이름이 없어요.

그래서 이 표를 `public` 함수의 결과로 돌려주면 밖에서는 `total`이 안 보여요. 앞의 코드가 `MenuTotal`을 따로 적고 `cast`한 까닭이에요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — 근거: `_examples/data-lab/table`의 `SalesTest`
> 플러그인의 버전은 코틀린과 같은 2.5.0이에요. 공식 문서는 코틀린 2.4.0보다 낮으면 증분 컴파일을 끄라고 해요. 2.5.0에서는 끄지 않아도 돌아갔어요. 결과 타입을 적지 않은 `public` 함수를 다른 함수에서 부르니 `Unresolved reference 'total'`이 났고, `private`으로 바꾸거나 `cast`하면 풀렸어요.

이름을 부르면 안에서는 열을 이름으로 찾아 타입을 바꿔요. 그래서 표의 진짜 모양이 스키마와 다르면 **실행할 때** 터져요. 읽는 자리에서 맞춰 보는 것이 중요한 까닭이에요.

## 7. 다른 개념과의 관계

- **[[18-06_그룹화와_집계|groupBy]]**: 목록의 `groupBy`는 `Map`을 줘요. 표의 `groupBy`는 묶인 표를 주고, 집계가 끝나면 다시 표예요.
- **[[36-06_JSON_외_직렬화_형식|직렬화]]**: 줄 하나하나를 객체로 바꾸는 일이에요. 열이 정해져 있고 줄마다 할 일이 있으면 이쪽이 나아요.
- **[[62-14_예상치_못한_박싱|박싱]]**: 큰 숫자 배열을 되풀이해 계산할 때는 표보다 `IntArray`가 맞아요.
- **SQL**: 데이터가 데이터베이스에 있으면 거기서 묶어요. 표로 다 가져온 뒤 거르면 느려요.

## 8. 실전 판단 기준과 대안

### 약속에 맞추는 방법이 둘이에요

![[61-02_convert-cast.svg]]

**결과: 가격 칸에 `무료`라고 적힌 파일을 `convertTo`로 읽었을 때예요.**

```text fragment
CellConversionException: Failed to convert '무료'
  from kotlin.String to kotlin.Int in column 'price' …, row 0
```

[`cast`](https://kotlin.github.io/dataframe/cast.html)는 값을 바꾸지 않아요. 코드 안에서 만든 표처럼 모양을 이미 알 때 써요. 파일에서 온 표에는 `convertTo`를 써요.

### 그래프 하나에 딸려 오는 것들

![[61-02_weight.svg]]

**코드: 쓰지 않는 형식을 빼요.**

```kotlin title="build.gradle.kts" snippet="_examples/data-lab/table/build.gradle.kts#table"
plugins { kotlin("plugin.dataframe") }

dependencies {
    implementation("org.jetbrains.kotlinx:dataframe-core:1.0.0")
    implementation("org.jetbrains.kotlinx:dataframe-csv:1.0.0")
    implementation("org.jetbrains.kotlinx:kandy-lets-plot:0.8.6") {
        // 엑셀, 데이터베이스, Arrow를 읽는 부품은 쓰지 않는다
        exclude(module = "dataframe-excel")
        exclude(module = "dataframe-jdbc")
        exclude(module = "dataframe-arrow")
    }
}
```

내 컴퓨터에서만 돌리면 그대로 두어도 돼요. 서버나 도구에 넣는다면 재 보고 빼요. 엑셀 파일을 읽는 코드가 생기면 다시 넣어야 하고요.

| 상황 | 고를 것 |
|---|---|
| 파일을 살피고 묶고 그려요 | DataFrame과 Kandy |
| 줄마다 규칙을 검사하고 저장해요 | 데이터 클래스와 직렬화 |
| 화면에 움직이는 그래프가 필요해요 | 그 화면의 그래프 라이브러리 |
| 이미 파이썬으로 된 분석이 있어요 | 그대로 두고 결과 파일만 읽어요 |

## 9. 흔한 오해와 실패 사례

![[61-02_quiet.svg]]

> [!warning] ⚠️ 함정: 열 이름이 바뀌었는데 오류가 안 나요
> `cups`가 `count`로 바뀐 파일을 `convertTo<Sale>()`로 읽으면 `cups`가 전부 `null`이 돼요. 비어도 된다고 약속한 열이니까요. 합계는 조용히 0줄이 돼요.

**코드: 정말 그런지 확인한 테스트예요.**

```kotlin title="SalesTest.kt" snippet="_examples/data-lab/table/src/test/kotlin/SalesTest.kt#renamed"
private val renamed = """
    time,branch,menu,count,price
    09:10,본점,라떼,2,4500
""".trimIndent()

@Test
fun aRenamedColumnBecomesNullsQuietly() {
    val sales = DataFrame.readCsvStr(renamed).convertTo<Sale>()
    assertEquals(null, sales.first().cups)
}
```

그래서 `readSales`에는 `ExcessiveColumns.Fail`을 넣었어요. 약속에 없는 `count`가 보이면 바로 멈춰요. 열이 자주 늘어나는 파일이라면 멈추는 대신 이름만 비교해 경고를 남겨요.

**코드: 앞의 0을 지키려면 글자로 읽으라고 적어요.**

```kotlin title="SalesTest.kt" snippet="_examples/data-lab/table/src/test/kotlin/SalesTest.kt#leading-zero"
@Test
fun phoneNumbersLoseTheirZero() {
    val csv = "phone\n01012345678"
    assertEquals(1012345678, DataFrame.readCsvStr(csv).first()["phone"])

    val asText = mapOf("phone" to ColType.String)
    val fixed = DataFrame.readCsvStr(csv, colTypes = asText)
    assertEquals("01012345678", fixed.first()["phone"])
}
```

- **"빈칸은 0으로 친다"**: `sum`과 `mean`은 빈칸을 건너뛰어요. `1, 빈칸, 3`의 평균은 `2.0`이에요. 0으로 치려면 `fillNulls`로 먼저 채워요.
- **"`4,500`은 어디서나 4500이다"**: 쉼표가 천 단위인지 소수점인지는 [로케일에 따라 달라요](https://kotlin.github.io/dataframe/read.html). 독일식 설정에서는 4.5가 될 수 있어요. 파일의 로케일을 `ParserOptions`로 정해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 표 전체를 메모리에 올려요. 힙보다 큰 파일은 데이터베이스나 나눠 읽는 방법으로 다뤄요.
- **안전성**: 이름과 전화번호가 든 표는 `print`만 해도 로그에 남아요. 필요 없는 열은 읽자마자 `remove`로 지워요.
- **유지보수**: 스키마가 곧 파일과의 약속서예요. 실제 파일에서 몇 줄을 떼어 [[49-01_테스트_기초|테스트]]에 넣어 두면, 보내는 쪽이 모양을 바꾼 날 바로 알아요.

## 11. 확인 문제

1. `price` 열이 빠진 파일을 `convertTo<Sale>()`로 읽으면 어떻게 될까요? `cups`가 빠졌다면요?
2. 우편번호 `06236`이 `6236`으로 나와요. 어디를 고칠까요?
3. 묶은 표를 돌려주는 함수를 다른 파일에서 불렀더니 `total`을 못 찾아요. 왜 그럴까요?
4. 식혜의 합계가 지난주보다 적어요. 파일에서 먼저 볼 것은 무엇일까요?

> [!example]- 🧩 정답과 해설
> 1. `price`는 비면 안 되는 열이라 없다는 예외가 나요. `cups`는 `Int?`라서 전부 `null`로 채우고 지나가요.
> 2. 읽을 때 그 열을 `ColType.String`으로 정해요. 읽은 뒤에는 앞의 0이 있었는지 알 수 없어요.
> 3. 묶으면서 생긴 스키마에는 이름이 없어서 `public` 함수 밖으로 나가지 못해요. 스키마를 적고 `cast`해요.
> 4. `cups`가 빈 줄이에요. 더하기 전에 빠졌을 수 있어요. 몇 줄을 뺐는지 함께 적으면 이런 일을 빨리 알아요.

## 12. 핵심 정리

파일의 열은 라이브러리가 짐작한 것이에요. `convertTo`로 데이터 클래스에 맞추고, 약속에 없는 열이 보이면 멈추게 해요. 그 뒤의 `add`, `groupBy`, `aggregate`는 컴파일러가 이름과 타입을 지켜 줘요. 그래프는 Kandy가 파일로 저장해 주고, 쓰지 않는 의존성은 재 보고 빼요.

## 이 개념이 쓰이는 코틀린 노트

- [[61-01_대화형·노트북_환경]] — 표를 칸마다 살펴보기
- [[61-04_명령줄_도구_만들기]] — 합계를 명령 하나로
- [[38-07_공식_라이브러리_목록과_안정성]] — 안정 단계 비교
