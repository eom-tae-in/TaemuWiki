---
id: "62-09"
title: JPA 엔티티를 data class로 만든 문제
part: "[[62-00_실전_사례_지도]]"
type: case
level: 2
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[13-06_data_class]]"
  - "[[58-14_JPA_엔티티_설계_함정]]"
related:
  - "[[57-02_운영_환경_진단]]"
  - "[[58-10_스프링_프로젝트_설정과_플러그인]]"
aliases: [장바구니에 남는 0잔, orphanRemoval이 안 되는 경우, 집합에서 못 지우는 엔티티, 엔티티 hashCode 고정]
examples:
  - _examples/server-lab/spring/src/test/kotlin/broken/Carts.kt
  - _examples/server-lab/spring/src/test/kotlin/broken/CartTest.kt
sources:
  - java-docs:set
  - kotlin-docs:data-classes
  - kotlin-docs:kotlin-jpa-plugin
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/server, kotlin/classes]
---

# 62-09. JPA 엔티티를 data class로 만든 문제 — 다 뺐는데 0잔이 남아 있어요

> **한 줄 요약**: `data class`는 **내용**으로 같은지를 정해서, 집합에 담긴 줄의 내용을 고치면 그 줄을 다시 못 찾아요. 엔티티는 보통 클래스로 두고 번호로 견줘요.

![[62-09_zero.svg]]

- `remove`는 못 찾아도 예외를 던지지 않아요. `false`만 돌려줘요.
- 같은 클래스가 반대쪽 사고도 내요. 다른 줄 둘을 하나로 합쳐요.
- `MutableList`로 바꾸면 증상만 옮겨 가요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[58-14_JPA_엔티티_설계_함정|엔티티에 data class를 쓰지 않는 까닭]]을 하나씩 배웠어요.
> **이 노트**는 이미 그렇게 만든 서비스에서 신고를 받고 거꾸로 찾아가요.
> **다음** 사례는 자바에서 온 `null`, [[62-10_플랫폼_타입으로_인한_NPE|플랫폼 타입]]이에요.
>
> 이 노트의 목표
> 1. "안 지워져요"라는 신고에서 동등성을 의심할 수 있어요.
> 2. 표의 줄까지 확인하는 테스트로 재현할 수 있어요.
> 3. 화면을 안 바꾸고 엔티티만 고칠 수 있어요.
>
> 읽는 시간 약 9분 · 회독 레벨 2

## 1. 증상

장바구니 신고가 두 가지 들어왔어요. 담당자가 따로 붙었어요.

![[62-09_two-reports.svg]]

서버의 기록에는 오류가 하나도 없어요. 요청은 모두 200이에요.

## 2. 재현

**코드: 장바구니와 그 안의 줄이에요**

```kotlin title="Carts.kt" snippet="_examples/server-lab/spring/src/test/kotlin/broken/Carts.kt#cart"
@Entity
class Cart {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @OneToMany(
        mappedBy = "cart", cascade = [CascadeType.ALL], orphanRemoval = true,
    )
    var lines: MutableSet<CartLine> = mutableSetOf()
}

@Entity
data class CartLine(
    val menu: String,
    var cups: Int,
    @ManyToOne(fetch = FetchType.LAZY) val cart: Cart,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
)
```

**코드: 빼기 단추가 부르는 함수예요**

```kotlin title="Carts.kt" snippet="_examples/server-lab/spring/src/test/kotlin/broken/Carts.kt#take-one"
/** 빼기 단추. 한 잔을 줄이고, 0잔이 되면 줄을 지운다 */
fun Cart.takeOne(menu: String): Boolean {
    val line = lines.first { it.menu == menu }
    line.cups -= 1
    return line.cups == 0 && lines.remove(line)
}
```

틀린 데가 없어 보여요. 요청 하나가 끝난 것처럼 저장하고 다시 읽는 테스트를 적어요.

**코드: 메모리가 아니라 표를 봐요**

```kotlin title="CartTest.kt" snippet="_examples/server-lab/spring/src/test/kotlin/broken/CartTest.kt#stays"
@Test
fun theLineStaysWithZeroCups() {
    val cart = Cart().apply { lines += CartLine("라테", 1, this) }
    val id = carts.save(cart).id!!
    startNewRequest()

    val removed = carts.findByIdOrNull(id)!!.takeOne("라테")
    startNewRequest()

    assertFalse(removed)
    assertEquals(listOf("라테 0잔"), rows("cart_line"))
}
```

## 3. 원인 찾기

`takeOne`이 `false`를 돌려줘요. 잔 수는 0이 됐으니 `lines.remove(line)`이 못 찾은 거예요. 방금 그 집합에서 꺼낸 줄인데도요.

`HashSet`은 담을 때 해시로 자리를 정해요. `CartLine`의 해시에는 `cups`가 들어가요. `cups -= 1`이 해시를 바꿨고, `remove`는 새 해시의 자리를 뒤졌어요. 집합에는 줄이 그대로 있으니 Hibernate도 지울 것이 없다고 봐요. 바뀐 잔 수만 저장해요.

> [!quote] 📜 명세 — [자바 21 API · `Set`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/Set.html)
> 바뀌는 객체를 담을 때는 아주 조심하라고 해요. 담긴 동안 `equals`의 답이 달라지게 값이 바뀌면, 집합이 어떻게 움직일지는 정해져 있지 않아요.

두 번째 신고도 같은 자리예요.

**코드: 라테를 따로 두 번 담았어요**

```kotlin title="CartTest.kt" snippet="_examples/server-lab/spring/src/test/kotlin/broken/CartTest.kt#merged"
@Test
fun twoSameLinesBecomeOne() {
    val cart = Cart()
    repeat(2) { cart.lines += CartLine("라테", 1, cart) }
    assertEquals(1, cart.lines.size)
}
```

저장하기 전의 줄은 번호가 둘 다 0이에요. 메뉴, 잔 수, 장바구니까지 같으니 `data class`는 같은 것이라고 답하고, 집합은 하나를 버려요.

## 4. 고치기

![[62-09_row-rules.svg]]

**코드: 보통 클래스로 바꾸고 견주는 법을 직접 적어요**

```kotlin title="Carts.kt" snippet="_examples/server-lab/spring/src/test/kotlin/broken/Carts.kt#safe-line"
@Entity
class SafeCartLine(
    var menu: String,
    var cups: Int,
    @ManyToOne(fetch = FetchType.LAZY) var cart: SafeCart,
) {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    override fun equals(other: Any?): Boolean =
        this === other ||
            (other is SafeCartLine && id != null && id == other.id)

    override fun hashCode(): Int = SafeCartLine::class.hashCode()
}
```

해시가 모두 같으면 느리지 않을까요? 장바구니 하나에 든 줄이 몇 개 안 되니 차이가 없어요. 한 집합에 수천 줄을 담는다면 그 관계부터 다시 봐요.

> [!warning] ⚠️ 함정: `MutableList`로 바꾸는 고침은 반만 맞아요
> 목록은 해시를 안 쓰니 첫째 증상은 사라져요. 그런데 `remove`가 `equals`로 찾는 것은 같아요. 내용이 같은 줄이 둘이면 **앞의 것**을 지워요. 손님이 누른 줄이 아닐 수 있어요.

## 5. 다시 생기지 않게

**코드: 둘을 담고 하나만 빼요. 두 신고를 한 번에 지켜요**

```kotlin title="CartTest.kt" snippet="_examples/server-lab/spring/src/test/kotlin/broken/CartTest.kt#safe"
@Test
fun theLineIsGone() {
    val cart = SafeCart()
    repeat(2) { cart.lines += SafeCartLine("라테", 1, cart) }
    val id = safeCarts.save(cart).id!!
    startNewRequest()

    assertTrue(safeCarts.findByIdOrNull(id)!!.takeOne("라테"))
    startNewRequest()

    assertEquals(listOf("라테 1잔"), rows("safe_cart_line"))
}
```

- **`@Entity data class`를 막아요.** 저장소에서 `@Entity` 다음 줄의 `data class`를 찾는 짧은 테스트면 돼요.
- **`remove`의 답을 봐요.** `check(lines.remove(line))`이라면 첫날 예외로 알았을 거예요.
- **테스트에서 `flush`와 `clear`**를 불러요. 안 부르면 메모리에 있는 같은 객체를 다시 받아서 표가 틀린 것을 못 봐요.

## 6. 확인 문제

1. `cups`를 생성자 밖으로 옮기면 `data class`여도 괜찮을까요?
2. 화면에 보내는 `CartLineView`는 `data class`로 만들어도 될까요?
3. 운영 표에 0잔인 줄이 이미 많아요. 코드를 고치면 사라질까요?

> [!example]- 🧩 정답과 해설
> 1. 첫째 증상은 사라져요. 해시에서 `cups`가 빠지니까요. 저장할 때 `id`가 0에서 바뀌는 것과, 같은 메뉴 둘이 합쳐지는 것은 그대로예요.
> 2. 네. 내용을 나르는 값이라 내용이 같으면 같은 것이 맞아요. 바뀌지도 않아요.
> 3. 아니요. 이미 저장된 줄은 따로 지워야 해요. 지우기 전에 정말 0잔을 뜻으로 쓰는 곳이 없는지 확인해요.

## 7. 핵심 정리

"지웠는데 남아요"와 "둘을 담았는데 하나예요"는 같은 원인일 수 있어요. `data class`가 내용으로 같은지를 정해서, 바뀌면 못 찾고 같으면 합쳐요. 엔티티는 보통 클래스로 두고, 번호가 있으면 번호로, 없으면 자기 자신과만 견줘요. 해시는 고정해요. 확인은 메모리가 아니라 표에서 해요.

## 이 개념이 쓰이는 코틀린 노트

- [[58-14_JPA_엔티티_설계_함정]] — 엔티티의 모양을 정하는 기준
- [[13-06_data_class]] — 자동으로 만들어지는 다섯 함수
- [[18-08_맵과_집합]] — 해시로 자리를 찾는 집합
- [[57-02_운영_환경_진단]] — 오류 기록이 없는 사고 찾기
