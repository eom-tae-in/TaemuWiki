---
id: "59-14"
title: Parcelize 플러그인
part: "[[59-00_트랙_안드로이드_지도]]"
type: concept
level: 2
scope: platform
platforms: [android]
stability: stable
prereq:
  - "[[59-01_안드로이드_앱_모델과_수명_주기]]"
  - "[[13-06_data_class]]"
related:
  - "[[48-04_공식_컴파일러_플러그인]]"
  - "[[36-02_kotlinx.serialization_기초]]"
  - "[[59-07_Compose_상태와_끌어올리기]]"
aliases: [Parcelize, Parcelable, Parceler, parcelableCreator, TransactionTooLargeException]
examples:
  - _examples/android-lab/parcel/src/main/kotlin/order/Order.kt
  - _examples/android-lab/parcel/src/test/kotlin/order/OrderTest.kt
sources:
  - android-docs:parcelize
  - android-docs:parcelables-and-bundles
  - android-docs:saving-states
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/android]
---

# 59-14. Parcelize 플러그인 — 객체를 상자에 담는 코드를 대신 써요

> **한 줄 요약**: 안드로이드에서 객체를 다른 화면이나 저장 가방에 보내려면 값을 하나씩 상자에 담아야 해요. `@Parcelize`를 붙이면 **담고 꺼내는 코드**를 컴파일러가 만들어요.

![[59-14_bag.svg]]

- 주 생성자의 프로퍼티만 담겨요. 몸통의 것은 빠져요.
- 상자는 잠깐 나르는 데만 써요. 파일로 남기지 않아요.
- 큰 것 대신 번호를 보내요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[59-07_Compose_상태와_끌어올리기|`rememberSaveable`]]에 담을 수 있는 값은 정해져 있다고 했어요.
> **이 노트**는 우리 클래스도 담을 수 있게 해요.
> **다음**은 [[59-15_안드로이드_테스트|안드로이드 테스트]]예요.
>
> 이 노트의 목표
> 1. `@Parcelize`가 만드는 코드를 설명할 수 있어요.
> 2. 담기지 않는 프로퍼티를 알아볼 수 있어요.
> 3. 상자에 무엇을 넣지 말아야 하는지 가를 수 있어요.
>
> 읽는 시간 약 10분 · 회독 레벨 2

## 1. 왜 필요할까

앱의 화면은 언제든 없어졌다 다시 만들어져요. 다음 화면을 여는 일도 시스템을 거쳐요. 그 사이에 값을 건네려면 객체를 **메모리 밖으로** 내보내야 해요.

시스템은 우리 `Order` 클래스를 몰라요. 아는 것은 글자와 숫자뿐이에요.

## 2. 직관

가구를 택배로 보내는 것과 같아요. 조립된 책상은 상자에 안 들어가요. 다리, 상판, 나사로 풀어서 **정한 차례대로** 넣어요. 받는 쪽은 같은 차례로 꺼내 조립해요.

상자에는 이름표가 없어요. 차례가 어긋나면 나사 자리에 다리가 나와요.

> [!tip] 🧩 비유가 깨지는 지점
> 책상은 하나가 옮겨 가요. 객체는 옮겨 가지 않고 **새것이 만들어져요**. 보낸 쪽에 원래 것이 그대로 남아 있어요.

## 3. 정확한 정의

- **Parcel**: 값을 차례대로 담는 안드로이드의 상자예요.
- **Parcelable**: 상자에 담기고 상자에서 만들어질 수 있다는 약속이에요.
- **Parcelize**: 그 약속을 지키는 코드를 만드는 코틀린 컴파일러 플러그인이에요.

> [!info] 🖥️ 플랫폼: Android — [Parcelable 구현 만들기](https://developer.android.com/kotlin/parcelize)
> 저장할 프로퍼티는 모두 주 생성자에 있어야 해요. 기본 타입, 글자, `enum`, 컬렉션, `Duration`, `Uuid`, 다른 `Parcelable`과 `Serializable`을 담을 수 있어요.

![[59-14_body.svg]]

플러그인은 `org.jetbrains.kotlin.plugin.parcelize`이고 버전은 코틀린과 같아요.

## 4. 가장 작은 예제

**코드: 어노테이션 하나와 인터페이스 하나면 돼요.**

```kotlin title="Order.kt" snippet="_examples/android-lab/parcel/src/main/kotlin/order/Order.kt#order"
@Parcelize
data class Order(
    val menu: String,
    val cups: Int,
    val memo: String?,
) : Parcelable
```

**코드: 손으로 적으면 이만큼이에요. 프로퍼티를 더할 때마다 두 군데를 고쳐요.**

```kotlin title="Order.kt" snippet="_examples/android-lab/parcel/src/main/kotlin/order/Order.kt#by-hand"
class HandOrder(val menu: String, val cups: Int) : Parcelable {
    override fun describeContents() = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeString(menu)
        dest.writeInt(cups)
    }

    companion object CREATOR : Parcelable.Creator<HandOrder> {
        override fun createFromParcel(source: Parcel) =
            HandOrder(menu = source.readString()!!, cups = source.readInt())

        override fun newArray(size: Int) = arrayOfNulls<HandOrder>(size)
    }
}
```

`writeToParcel`이 넣고 `CREATOR`가 꺼내요. 둘의 차례가 어긋나도 컴파일러는 몰라요. 돌려 봐야 알아요.

## 5. 실행 과정 따라가기

상자에 넣었다가 꺼내 봐요. 컴퓨터에는 `Parcel`이 없어서 차례만 기억하는 작은 상자를 만들어 썼어요. 넣고 꺼내는 코드는 진짜 플러그인이 만든 거예요.

**코드: 담긴 값과 새로 만든 객체를 함께 돌려줘요.**

```kotlin title="OrderTest.kt" snippet="_examples/android-lab/parcel/src/test/kotlin/order/OrderTest.kt#copy"
private inline fun <reified T : Parcelable> throughTheBag(
    value: T,
): Pair<List<Any?>, T> {
    val parcel = Parcel()
    value.writeToParcel(parcel, 0)
    parcel.rewind()
    val copy = parcelableCreator<T>().createFromParcel(parcel)
    return parcel.values.toList() to copy
}
```

**코드: 상자 안에는 이름 없이 값 셋만 있어요.**

```kotlin title="OrderTest.kt" snippet="_examples/android-lab/parcel/src/test/kotlin/order/OrderTest.kt#order"
@Test
fun valuesGoInOneByOne() {
    val (inside, copy) = throughTheBag(Order("라테", 2, memo = null))

    assertEquals(listOf("라테", 2, null), inside)
    assertEquals(Order("라테", 2, memo = null), copy)
}
```

받은 `Order`는 원래 것과 같다고 나와요. `data class`라서 값으로 견주기 때문이에요.

## 6. 내부에서는

**결과: 만들어진 `writeToParcel`에서 부르는 것만 옮겼어요.**

```text title="javap -c order.Order"
invokevirtual Parcel.writeString   // menu
invokevirtual Parcel.writeInt      // cups
invokevirtual Parcel.writeString   // memo
```

손으로 적은 것과 같아요. `Order.CREATOR`도 생겼지만 코틀린 코드에서는 안 보여요. 컴파일이 끝난 뒤에야 있기 때문이에요. 그래서 `parcelableCreator<Order>()`로 얻어요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — 근거: `_examples/android-lab/parcel/src/main/kotlin/order/Order.kt`
> `Order$Creator`라는 클래스가 하나 더 생기고, `Order`에 `public static final CREATOR`가 생겨요. `describeContents()`도 함께 만들어져요. [[22-04_kotlin-reflect와_전체_리플렉션|리플렉션]]은 쓰지 않아요.

## 7. 다른 개념과의 관계

- **[[36-02_kotlinx.serialization_기초|kotlinx.serialization]]**: 이름이 있는 글(JSON)을 만들어요. 파일과 네트워크에는 그쪽이 맞아요. 이쪽은 휴대폰 안에서 잠깐 나르는 데 맞아요.
- **[[48-04_공식_컴파일러_플러그인|컴파일러 플러그인]]**: KSP는 새 파일을 만들 뿐 우리 클래스를 고치지 못해요. 클래스 안에 메서드를 넣어야 해서 컴파일러 플러그인이에요.
- **[[13-08_sealed_클래스와_닫힌_계층|sealed]]**: 부모에 한 번만 붙이면 자식에도 다 돼요.

**코드: 갈 수 있는 화면들이에요.**

```kotlin title="Order.kt" snippet="_examples/android-lab/parcel/src/main/kotlin/order/Order.kt#sealed"
@Parcelize
sealed interface Destination : Parcelable {
    data object Home : Destination
    data class Detail(val menuId: Long) : Destination
}
```

**코드: `data object`는 돌아와도 같은 객체 하나예요.**

```kotlin title="OrderTest.kt" snippet="_examples/android-lab/parcel/src/test/kotlin/order/OrderTest.kt#sealed"
@Test
fun oneMarkOnTheParentIsEnough() {
    val (inside, copy) = throughTheBag(Destination.Detail(menuId = 7))
    val (nothing, home) = throughTheBag(Destination.Home)

    assertEquals(listOf<Any?>(7L), inside)
    assertEquals(Destination.Detail(menuId = 7), copy)
    assertEquals(1, nothing.size)
    assertSame(Destination.Home, home)
}
```

## 8. 실전 판단 기준과 대안

![[59-14_choose.svg]]

### 모르는 타입이 섞였을 때

라이브러리의 `Money`는 `Parcelable`이 아니에요. 그대로 넣으면 컴파일이 멈춰요.

**결과: 담는 법을 모른다고 해요.**

```text title="컴파일 오류"
e: type is not directly supported by 'Parcelize'.
Annotate the parameter type with '@RawValue' if you want it
to be serialized using 'writeValue()'.
```

`@RawValue`는 권하지 않아요. 컴파일은 되지만 안드로이드가 모르는 타입이면 **실행 중에** 터져요.

**코드: 담는 법을 직접 가르쳐요.**

```kotlin title="Order.kt" snippet="_examples/android-lab/parcel/src/main/kotlin/order/Order.kt#parceler"
data class Money(val won: Long)   // 고칠 수 없는 라이브러리의 클래스

object MoneyParceler : Parceler<Money> {
    override fun Money.write(parcel: Parcel, flags: Int) =
        parcel.writeLong(won)

    override fun create(parcel: Parcel) = Money(parcel.readLong())
}

@Parcelize
@TypeParceler<Money, MoneyParceler>
data class Receipt(val menu: String, val paid: Money) : Parcelable
```

> [!note] 🕰️ Kotlin 2.4.20부터 — [맞춤 Parceler](https://developer.android.com/kotlin/parcelize)
> `Money`의 것 하나로 `Money?`도 담아요. 그전에는 널일 수 있는 것을 따로 만들어야 했어요.

> [!warning] 🧪 실험적 · Kotlin 2.5.0 — [다형 sealed 계층](https://developer.android.com/kotlin/parcelize)
> `@PolymorphicSealed`를 붙이면 sealed 부모에도 `CREATOR`가 생겨요. 앞에 번호표를 붙여 어느 자식인지 알아봐요. 아직 바뀔 수 있어요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 몸통의 프로퍼티도 따라올 줄 알아요
> 컴파일은 돼요. 경고 한 줄만 나와요. 받은 쪽에서는 **처음 값으로** 돌아가 있어요.

**코드: 잔 수는 생성자에 있어야 했어요.**

```kotlin title="Order.kt" snippet="_examples/android-lab/parcel/src/main/kotlin/order/Order.kt#body"
@Parcelize
class Cart(val menu: String) : Parcelable {
    var cups = 1

    @IgnoredOnParcel
    val label = "$menu 장바구니"
}
```

**코드: 세 잔을 보냈는데 한 잔이 왔어요.**

```kotlin title="OrderTest.kt" snippet="_examples/android-lab/parcel/src/test/kotlin/order/OrderTest.kt#body"
@Test
fun theBodyIsLeftBehind() {
    val cart = Cart("라테").apply { cups = 3 }
    val (inside, copy) = throughTheBag(cart)

    assertEquals(listOf<Any?>("라테"), inside)
    assertEquals(1, copy.cups)
}
```

`label`처럼 다시 계산하면 되는 값은 `@IgnoredOnParcel`로 일부러 뺐다고 적어요. 경고가 사라져서 진짜 실수가 눈에 띄어요.

- **"메뉴 목록 전체를 다음 화면에 넘긴다"**: 상자가 넘쳐 `TransactionTooLargeException`이 나요. 개발할 때는 메뉴가 열 개라 멀쩡해요.
- **"`Parcel`을 파일에 적어 두고 나중에 읽는다"**: 이름표가 없어서 프로퍼티를 하나만 더해도 옛 파일을 못 읽어요.

## 10. 주의점 — 성능·안전성·유지보수

> [!info] 🖥️ 플랫폼: Android — [Parcelable과 Bundle](https://developer.android.com/guide/components/activities/parcelables-and-bundles)
> 나르는 통로는 앱 전체에 1MB예요. 여러 일이 함께 써요. 화면을 여는 자료는 몇 KB, 저장해 두는 상태는 50KB보다 작게 하라고 해요.

- **성능**: 화면을 떠날 때마다 저장 가방을 싸요. 가방이 크면 떠날 때마다 버벅여요.
- **안전성**: 다른 앱에 우리 클래스를 보내지 않아요. 저쪽에 같은 판의 클래스가 없으면 풀지 못해요.
- **유지보수**: `java.io.Serializable`인 타입은 오류 없이 담겨요. 편하지만 느린 길이에요. 자주 쓰면 `Parceler`를 만들어요.

> [!note]- 🔎 이 노트에서 확인한 방법
> 진짜 Parcelize 컴파일러 플러그인 2.5.0을 JVM 모듈의 컴파일러에 끼웠어요. `android.os.Parcel`과 `Parcelable`은 이름만 같은 작은 클래스로 대신했어요. 오류와 경고 글은 그 컴파일러가 낸 그대로예요. 크기 한도와 예외는 기기에서 일으켜 보지 않고 문서로 확인했어요.

## 11. 확인 문제

1. `Order`에 `val size: String`을 가운데에 더했어요. 손으로 적은 쪽과 `@Parcelize` 쪽에서 각각 무엇을 고칠까요?
2. 상세 화면으로 갈 때 `Menu` 객체와 `menuId` 중 무엇을 넘길까요?
3. `@Parcelize class Cart(items: List<String>) : Parcelable`이 컴파일되지 않아요. 왜일까요?
4. 저장한 주문을 서버로 보내야 해요. `Parcel`의 바이트를 보내면 될까요?

> [!example]- 🧩 정답과 해설
> 1. 손으로 적은 쪽은 넣기와 꺼내기를 같은 차례로 두 군데 고쳐요. `@Parcelize` 쪽은 고칠 것이 없어요.
> 2. `menuId`예요. 받은 화면이 [[59-12_데이터_계층과_로컬_DB|로컬 DB]]에서 읽으면 늘 새 값이고 상자도 작아요.
> 3. `items`에 `val`이 없어요. 프로퍼티가 아니면 나중에 꺼내 담을 수가 없어요.
> 4. 안 돼요. 형식이 휴대폰의 판마다 다를 수 있어요. JSON처럼 약속된 형식을 써요.

## 12. 핵심 정리

`Parcel`은 값을 차례대로 담는 상자이고, `@Parcelize`는 담고 꺼내는 코드를 만들어요. 주 생성자의 프로퍼티만 담기고 몸통의 것은 처음 값으로 돌아가요. 모르는 타입은 `Parceler`로 담는 법을 알려 줘요. 상자는 작고 잠깐이어야 해요. 큰 자료는 번호만 보내고, 파일과 서버에는 JSON을 써요.

## 이 개념이 쓰이는 코틀린 노트

- [[59-07_Compose_상태와_끌어올리기]] — `rememberSaveable`에 담기
- [[48-04_공식_컴파일러_플러그인]] — 다른 공식 플러그인들
- [[60-04_Compose_내비게이션과_수명_주기]] — 화면 사이에 건네는 번호
