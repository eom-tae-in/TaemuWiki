---
id: "36-05"
title: KSerializer로 직렬화기 만들기
part: "[[36-00_직렬화_지도]]"
type: concept
level: 2
scope: platform
platforms: [common]
stability: stable
prereq:
  - "[[36-03_직렬화_세부_설정]]"
  - "[[13-09_object와_companion_object]]"
related:
  - "[[13-11_value_class]]"
  - "[[36-07_직렬화_플러그인의_생성_코드(심화)]]"
aliases: [KSerializer, SerialDescriptor, 사용자 정의 직렬화기, custom serializer, 대리 직렬화기, surrogate, JsonTransformingSerializer]
examples:
  - _examples/serialization/src/commonMain/kotlin/ser/HandMade.kt
  - _examples/serialization/src/commonTest/kotlin/ser/HandMadeTest.kt
  - _examples/serialization/src/compileErrors/kotlin/ser/PlainParameter.kt
exercises: [36-serialization]
sources:
  - kotlin-docs:serialization-serializers
  - kotlin-docs:serialization-transform
  - repo:kotlinx-serialization
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/serialization]
---

# 36-05. KSerializer로 직렬화기 만들기 — 모양이 다를 때만, 가장 쉬운 길로

> **한 줄 요약**: 클래스의 모양과 글의 모양이 다르면 `KSerializer`를 만들어요. 값 하나면 **글자로**, 모양이 다르면 **대리 클래스로** 옮겨 적는 것이 쉬워요.

![[36-05_choose.svg]]

- 감싸기만 한 `value class`는 **만들 것이 없어요.**
- 적는 일과 읽는 일을 **짝으로** 만들고 왕복을 테스트해요.
- JSON만 이상하다면 클래스가 아니라 **JSON을** 고쳐 읽어요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[36-04_다형성_직렬화|다형성 직렬화]]까지, 플러그인이 만들어 준 직렬화기를 썼어요.
> **이 노트**는 플러그인이 못 만들거나, 만든 모양이 우리가 원하는 것과 다를 때예요.
> **다음**은 [[36-06_JSON_외_직렬화_형식|JSON 외 직렬화 형식]]이에요. 여기서 만든 직렬화기가 다른 형식에서도 일해요.
>
> 이 노트의 목표
> 1. 직접 만들지 않아도 되는 경우를 먼저 가려내요.
> 2. 값 하나를 글자로 적는 직렬화기를 만들 수 있어요.
> 3. 고칠 수 없는 클래스를 대리 클래스로 적고 읽을 수 있어요.
>
> 읽는 시간 약 16분 · 회독 레벨 2

## 1. 왜 필요할까

테마 색을 저장해요. 앱에서는 빨강, 초록, 파랑을 숫자 셋으로 들고 있어요. 그대로 적으면 이래요.

```text fragment
{"red":255,"green":140,"blue":0}
```

그런데 디자이너와 웹 화면은 `"#ff8c00"`을 원해요. 클래스는 그대로 두고 **적는 모양만** 바꾸고 싶어요.

## 2. 직관

통역사를 떠올려요. 나는 우리말로 말하고 상대는 자기 말로 들어요. 통역사는 양쪽 방향을 다 해요. 한쪽만 하는 통역사와는 대화할 수 없어요.

직렬화기는 `Color`와 글 사이의 통역사예요.

> [!tip] 🧩 비유가 깨지는 지점
> 통역사는 상대가 어느 나라 사람인지 알아요. 직렬화기는 몰라요. "글자 하나를 적어 줘"라고만 말하고, 따옴표를 붙일지 길이를 앞에 적을지는 형식이 정해요.

## 3. 정확한 정의

`KSerializer<T>`를 만들려면 셋을 채워요.

![[36-05_three.svg]]

- **descriptor**: 이 타입이 글에서 어떤 모양인지 적은 설명서예요. 이름은 겹치지 않게 지어요.
- **`Encoder`와 `Decoder`**: 값을 하나씩 받아 적거나 읽어 주는 쪽이에요. 형식마다 있어요.

descriptor에 글자라고 적었으면 `encodeString`과 `decodeString`을 써요. 어긋나면 어떤 형식에서는 되고 어떤 형식에서는 망가져요.

## 4. 가장 작은 예제

먼저 만들지 않아도 되는 경우예요. 원 단위 금액을 감싼 `value class`는 표시만 붙이면 돼요.

**코드: 감싼 껍질은 글에 나타나지 않아요.**

```kotlin title="HandMade.kt" snippet="_examples/serialization/src/commonMain/kotlin/ser/HandMade.kt#won"
@Serializable
@JvmInline
value class Won(val amount: Int)

@Serializable
data class PriceTag(val menu: String, val price: Won)
```

`PriceTag("라테", Won(5000))`은 `{"menu":"라테","price":5000}`이 돼요.

이제 색이에요.

**코드: 색 하나를 글자 하나로 옮겨요.**

```kotlin title="HandMade.kt" snippet="_examples/serialization/src/commonMain/kotlin/ser/HandMade.kt#color"
object ColorAsHex : KSerializer<Color> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("cafe.ColorAsHex", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Color) {
        val parts = listOf(value.red, value.green, value.blue)
        encoder.encodeString(parts.joinToString("", prefix = "#") { it.toByte().toHexString() })
    }

    override fun deserialize(decoder: Decoder): Color {
        val (red, green, blue) = decoder.decodeString().removePrefix("#").chunked(2).map { it.hexToInt() }
        return Color(red, green, blue)
    }
}
```

## 5. 실행 과정 따라가기

만든 직렬화기는 쓸 자리에 붙여요.

**코드: 프로퍼티에도, 목록 안의 타입에도 붙어요.**

```kotlin title="HandMade.kt" snippet="_examples/serialization/src/commonMain/kotlin/ser/HandMade.kt#use"
@Serializable
data class Theme(
    val name: String,
    @Serializable(with = ColorAsHex::class) val main: Color,
    val accents: List<@Serializable(with = ColorAsHex::class) Color> = emptyList(),
)
```

**코드: 왕복을 한 번에 확인해요.**

```kotlin title="HandMadeTest.kt" snippet="_examples/serialization/src/commonTest/kotlin/ser/HandMadeTest.kt#color"
val autumn = Theme("가을", main = Color(255, 140, 0), accents = listOf(Color(0, 0, 0)))
val text = """{"name":"가을","main":"#ff8c00","accents":["#000000"]}"""

assertEquals(text, Json.encodeToString(autumn))
assertEquals(autumn, Json.decodeFromString(text))
```

1. `Theme`은 플러그인이 만든 직렬화기가 적어요.
2. `main`을 만나면 `ColorAsHex`에게 넘겨요.
3. `ColorAsHex`는 `encodeString("#ff8c00")`을 부르고 끝이에요.

읽을 때 `"주황"` 같은 글이 오면 16진수로 바꾸다 실패해요. 이때도 `IllegalArgumentException`이라 [[36-02_kotlinx.serialization_기초|36-02]]의 문 앞에서 함께 잡혀요.

## 6. 내부에서는

플러그인이 만들어 주지 못하는 클래스도 있어요.

**코드: 글을 받아 프로퍼티를 채우는 클래스예요.**

```kotlin title="PlainParameter.kt" snippet="_examples/serialization/src/compileErrors/kotlin/ser/PlainParameter.kt#parameter"
@Serializable // ❌ 컴파일 오류(PRIMARY_CONSTRUCTOR_PARAMETER_IS_NOT_A_PROPERTY)
class Hours(text: String) {
    val open: Int = text.substringBefore("-").toInt()
    val close: Int = text.substringAfter("-").toInt()
}
```

플러그인은 주 생성자의 매개변수가 모두 프로퍼티여야 일해요. 읽을 때 무엇을 넘겨야 할지 알아야 하니까요. 이런 클래스에는 직접 만든 것을 붙여요.

**코드: 직렬화기를 지정하면 컴파일돼요.**

```kotlin title="HandMade.kt" snippet="_examples/serialization/src/commonMain/kotlin/ser/HandMade.kt#hours"
@Serializable(with = OpenHoursSerializer::class)
class OpenHours(text: String) {
    val open: Int = text.substringBefore("-").toInt()
    val close: Int = text.substringAfter("-").toInt()
}
```

이제 `OpenHoursSerializer`를 만들 차례예요. 프로퍼티를 하나하나 적는 대신, 모양이 맞는 **대리 클래스**에 옮겨요.

![[36-05_surrogate.svg]]

**코드: 글과 모양이 같은 대리 클래스예요.**

```kotlin title="HandMade.kt" snippet="_examples/serialization/src/commonMain/kotlin/ser/HandMade.kt#paper"
@Serializable
@SerialName("OpenHours")
private data class HoursOnPaper(val open: Int, val close: Int) {
    init {
        require(open < close) { "여는 시각이 닫는 시각보다 늦어요" }
    }
}
```

**코드: 옮겨 적고, 나머지는 플러그인에 맡겨요.**

```kotlin title="HandMade.kt" snippet="_examples/serialization/src/commonMain/kotlin/ser/HandMade.kt#surrogate"
object OpenHoursSerializer : KSerializer<OpenHours> {
    private val paper = HoursOnPaper.serializer()

    override val descriptor: SerialDescriptor = SerialDescriptor("cafe.OpenHours", paper.descriptor)

    override fun serialize(encoder: Encoder, value: OpenHours) =
        encoder.encodeSerializableValue(paper, HoursOnPaper(value.open, value.close))

    override fun deserialize(decoder: Decoder): OpenHours {
        val onPaper = decoder.decodeSerializableValue(paper)
        return OpenHours("${onPaper.open}-${onPaper.close}")
    }
}
```

대리 클래스의 `init`에 규칙을 적은 것도 눈여겨봐요. 글로 들어오는 값의 검사를 한곳에 모았어요.

## 7. 다른 개념과의 관계

- **[[13-11_value_class|value class]]**: 타입을 나누면서 글의 모양은 그대로 두는 가장 쉬운 방법이에요.
- **[[13-09_object와_companion_object|object]]**: 직렬화기는 상태가 없어서 하나면 돼요. 그래서 `object`로 만들어요.
- **[[36-07_직렬화_플러그인의_생성_코드(심화)|생성 코드]]**: 플러그인이 만든 직렬화기도 `KSerializer`예요. 프로퍼티가 여럿일 때 손으로 적으면 어떤 모양인지 거기서 봐요.

## 8. 실전 판단 기준과 대안

| 상황 | 고를 것 |
|---|---|
| 이름만 달라요 | `@SerialName` |
| 값 하나로 적고 싶어요 | 4절의 방법. `PrimitiveSerialDescriptor` |
| 고칠 수 없는 클래스, 모양이 다른 클래스 | 6절의 대리 클래스 |
| 상대가 JSON을 들쭉날쭉 보내요 | `JsonTransformingSerializer` |

마지막은 이런 때예요. 태그가 하나면 글자로, 여럿이면 배열로 와요.

**코드: 하나로 오면 목록으로 감싸고 나서 읽어요.**

```kotlin title="HandMade.kt" snippet="_examples/serialization/src/commonMain/kotlin/ser/HandMade.kt#one-or-many"
object OneOrMany : JsonTransformingSerializer<List<String>>(ListSerializer(String.serializer())) {
    override fun transformDeserialize(element: JsonElement): JsonElement =
        element as? JsonArray ?: JsonArray(listOf(element))
}

@Serializable
data class Tagged(@Serializable(with = OneOrMany::class) val tags: List<String>)
```

이것은 JSON을 고치는 일이라 다른 형식에서는 못 써요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "직렬화기를 만들면 어디서나 자동으로 쓰인다."** 붙인 자리에서만 써요. 클래스에 붙이면 그 클래스가 나오는 곳마다, 프로퍼티에 붙이면 거기서만이에요. 한 파일에서 여러 번 붙인다면 파일 맨 위에 `@file:UseSerializers(ColorAsHex::class)`를 적어요.

**오해 2 — "날짜와 시간도 만들어야 한다."** `Instant`, `Duration`, `Uuid`는 이미 있어요. 만들기 전에 [공식 문서의 목록](https://kotlinlang.org/docs/serialization-create-and-use-serializers.html)을 봐요.

> [!warning] ⚠️ 함정: 왕복하면 같아 보이지만 정보가 줄어요
> `Color`에 투명도가 있었다면 `#ff8c00`으로 적는 순간 사라져요. 테스트에 **가장 복잡한 값**을 넣어야 드러나요. 기본값만 넣은 왕복 테스트는 늘 통과해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 대리 클래스는 객체를 하나 더 만들어요. 대개는 티가 나지 않아요.
- **안전성**: `deserialize`는 밖에서 온 글을 다뤄요. `!!`나 인덱스로 바로 꺼내지 말고 모양을 확인해요. `chunked(2)`로 자른 조각이 셋보다 적으면 색을 만들지 못해요.
- **유지보수**: 직접 만든 직렬화기는 프로퍼티를 더할 때 **아무도 알려 주지 않아요.** 대리 클래스는 생성자가 어긋나 컴파일 오류가 나니 조금 나아요.

## 11. 확인 문제

1. `UserId(val value: String)`을 글에서는 그냥 글자로 적고 싶어요. 무엇이 필요할까요?
2. 자바의 `java.net.URI`를 프로퍼티로 두고 싶어요. 어떤 방법이 좋을까요?
3. `serialize`에서 `encodeInt`를 부르면서 descriptor에는 `PrimitiveKind.STRING`이라고 적었어요. 무엇이 문제일까요?

> [!example]- 🧩 정답과 해설
> 1. `@Serializable value class`면 돼요. 직렬화기를 만들지 않아요.
> 2. 고칠 수 없는 클래스이고 값 하나로 적을 수 있어요. 4절처럼 `toString()`으로 적고 `URI(…)`로 읽는 `object`를 만들어 프로퍼티에 붙여요.
> 3. 설명서와 하는 일이 달라요. JSON에서는 돌아갈 수도 있지만, 설명서를 믿고 일하는 다른 형식에서는 어떻게 될지 몰라요.

## 12. 핵심 정리

만들기 전에 `@SerialName`과 `value class`로 되는지 봐요. 값 하나면 글자로 적는 `object`를, 모양이 다르면 대리 클래스를 써요. 상대의 JSON만 들쭉날쭉하면 JSON을 고쳐 읽어요. 적기와 읽기는 짝이니 가장 복잡한 값으로 왕복을 확인해요.

## 이 개념이 쓰이는 코틀린 노트

- [[36-06_JSON_외_직렬화_형식]] — 만든 직렬화기를 다른 형식에서 쓰기
- [[36-07_직렬화_플러그인의_생성_코드(심화)]] — 플러그인이 만든 것과 견주기
- [[37-02_kotlinx-datetime_기초]] — 날짜를 글로 적는 모양
