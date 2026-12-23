---
id: "15-03"
title: 변성 (out과 in)
part: "[[15-00_제네릭_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[15-02_제네릭_클래스와_함수]]"
  - "[[13-04_상속과_오버라이드]]"
related:
  - "[[15-04_사용_지점_변성과_스타_프로젝션]]"
  - "[[12-04_함수_타입]]"
  - "[[18-01_컬렉션_계층과_읽기_전용]]"
aliases: [변성, variance, 공변, covariance, 반공변, contravariance, 무공변, invariance, 선언 지점 변성, out, 생산자와 소비자]
examples:
  - _examples/core/src/commonMain/kotlin/core/generics/Variance.kt
  - _examples/core/src/compileErrors/kotlin/core/generics/VarianceRules.kt
viz: [core-variance]
sources:
  - kotlin-docs:generics
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/generics]
---

# 15-03. 변성 (out과 in) — 고양이 목록은 동물 목록일까

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[15-02_제네릭_클래스와_함수|제네릭 클래스와 함수]]를 만들었어요. 이제 `Box<Cat>`과 `Box<Animal>`이 **서로 어떤 사이인지** 물을 차례예요.
> **이 노트**는 제네릭에서 가장 어렵다고 소문난 `out`과 `in`이에요. 꺼내기만 하는지, 넣기만 하는지만 따지면 돼요.
> **다음**은 선언이 아니라 쓰는 자리에서 정하는 [[15-04_사용_지점_변성과_스타_프로젝션|사용 지점 변성과 스타 프로젝션]]이에요.
>
> 이 노트의 목표
> 1. `List<Cat>`은 `List<Animal>` 자리에 되고 `MutableList`는 안 되는 까닭을 예로 설명할 수 있어요.
> 2. `out`과 `in`을 우리 인터페이스에 붙일 수 있어요.
> 3. "in position", "out position" 오류를 읽을 수 있어요.
>
> 읽는 시간 약 30분 · 회독 레벨 2

## 1. 왜 필요할까

`Cat`은 `Animal`이에요. 그러면 동물의 이름을 부르는 함수에 고양이 목록을 넘겨도 될까요? 돼요. 그런데 비슷해 보이는 `MutableList<Cat>`을 `MutableList<Animal>` 자리에 넣으면 컴파일 오류예요. 둘의 차이를 모르면 오류를 `as`로 지우게 되고, 그 순간 안전장치가 꺼져요.

## 2. 직관

- **과일 자판기**. "과일이 나오는 자판기"가 필요한 곳에 **사과만 나오는 자판기**를 놓아도 돼요. 나오는 것이 사과여도 과일이니까요. → 꺼내기만 하면 **같은 방향**
- **쓰레기통**. "종이를 버릴 통"이 필요한 곳에 **무엇이든 버리는 통**을 놓아도 돼요. 종이도 받으니까요. → 넣기만 하면 **반대 방향**
- **냉장고**. 넣기도 하고 꺼내기도 해요. "과일 냉장고" 자리에 "사과 냉장고"를 놓으면 누군가 바나나를 넣고, 사과만 있다고 믿은 사람이 바나나를 꺼내요. → **바꿔 놓을 수 없음**

## 3. 정확한 정의

`Cat`이 `Animal`의 서브타입일 때, 제네릭 타입끼리의 관계를 **변성**이라고 해요.

| 이름 | 표시 | `T`를 쓰는 방식 | 대입할 수 있는 것 | 예 |
|---|---|---|---|---|
| 공변 | `out T` | 돌려주기만(생산) | `Shelter<Cat>` → `Shelter<Animal>` | `List`, `Iterable` |
| 반공변 | `in T` | 받기만(소비) | `Clinic<Animal>` → `Clinic<Cat>` | `Comparable`, `Comparator` |
| 무공변 | 없음 | 둘 다 | 서로 안 됨 | `MutableList`, `Array` |

> [!quote] 📜 명세 — [공식 문서 · 선언 지점 변성](https://kotlinlang.org/docs/generics.html#declaration-site-variance)
> 클래스 `C`의 타입 매개변수 `T`를 `out`으로 선언하면 `T`는 `C`의 멤버에서 out 자리에만 나올 수 있고, 그 대신 `C<Base>`는 `C<Derived>`의 슈퍼타입이 될 수 있어요. `in`은 그 반대로, 소비만 되고 생산되지 않아요. "소비자는 in, 생산자는 out!"

> [!tip] 🧩 비유가 깨지는 지점
> 자판기에는 안에 든 물건이 있어요. `out T`는 "`T`가 들어 있다"가 아니라 "`T`를 **돌려주기만 한다**"는 약속이에요. 안에 아무것도 저장하지 않고 그때그때 만들어 줘도 `out`이에요.

## 4. 가장 작은 예제

```kotlin title="Variance.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Variance.kt#covariant"
fun rollCall(animals: List<Animal>): String = animals.joinToString { it.name }

fun rollCallExample(): String {
    val cats: List<Cat> = listOf(Cat("나비"), Cat("보리"))
    return rollCall(cats)
}
```

`나비, 보리`예요. `List`가 `interface List<out E>`로 선언돼 있어서 `List<Cat>`을 그대로 넘길 수 있어요. 고양이 클래스는 이래요.

```kotlin title="Variance.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Variance.kt#animals"
open class Animal(val name: String)

class Cat(name: String) : Animal(name) {
    fun purr(): String = "$name: 가르릉"
}

class Dog(name: String) : Animal(name)
```

## 5. 실행 과정 따라가기

> [!viz] V10 · 변성 할당 검사기
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/core-variance/)
> **학습 목표**: Cat이 Animal의 서브타입일 때, 꺼내기만 하는 타입은 같은 방향으로, 넣기만 하는 타입은 반대 방향으로, 둘 다 하는 타입은 어느 쪽으로도 대입할 수 없다는 것을 실제 진단과 함께 설명할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 3개 · 10단계)
> > **① 꺼내기만 하는 List**
> > 1. Cat은 Animal의 서브타입이에요. Cat 하나를 Animal 자리에 넣을 수 있어요. (Variance.kt 18행)
> > 2. rollCall은 List<Animal>을 달라고 해요. 목록에서 Animal을 꺼내 이름을 읽기만 해요. (Variance.kt 15행)
> > 3. List<Cat>을 넘겨요. 꺼낸 것이 Cat이어도 Animal로 쓰는 데 모자람이 없으니 컴파일돼요. (Variance.kt 19행)
> >     - 🔮 rollCall(cats)는 컴파일될까요? → **돼요. 꺼내기만 하니까요**. List는 꺼내기만 하는 타입이라, 고양이 목록을 동물 목록으로 읽어도 틀린 일이 생기지 않아요.
> >
> > **② 넣기도 하는 MutableList**
> > 1. 이번에는 MutableList예요. 꺼내기도 하고 넣기도 해요. (VarianceRules.kt 9행)
> > 2. MutableList<Animal> 자리에 넣으려 하면 컴파일되지 않아요. 실제 오류: INITIALIZER_TYPE_MISMATCH — Initializer type mismatch: expected 'MutableList<Animal>', actual 'MutableList<Cat>'. (VarianceRules.kt 10행)
> >     - 🔮 Cat은 Animal이에요. MutableList<Cat>을 MutableList<Animal>에 넣을 수 있을까요? → **없어요. 넣는 일이 문제가 돼요**. MutableList<Animal>로 보이면 누군가 Dog를 넣을 수 있어요. 진짜 목록은 고양이 목록인데요.
> > 3. 허락했다면 생길 일이에요. addDog는 동물 목록에 강아지를 넣어요. 이 함수만 보면 잘못이 없어요. (VarianceRules.kt 25행)
> > 4. 강제로 바꿔 실행하면, 고양이 목록에서 꺼낸 강아지에게 purr()를 부르다가 멈춰요. 컴파일러가 앞에서 막은 까닭이에요. (VarianceRules.kt 32행)
> >
> > **③ 받기만 하는 Clinic**
> > 1. Clinic<in T>는 T를 받기만 해요. AnimalClinic은 어떤 동물이든 진료해요. (Variance.kt 51·55행)
> > 2. visit은 고양이를 볼 병원, Clinic<Cat>을 달라고 해요. 동물 병원을 넘겨도 돼요. 고양이도 동물이니까요. (Variance.kt 61·59행)
> >     - 🔮 고양이를 볼 병원이 필요해요. 어떤 동물이든 보는 병원을 넘겨도 될까요? → **돼요. 고양이도 볼 수 있어요**. 받는 쪽은 더 넓게 받아도 괜찮아요. 그래서 in은 방향이 뒤집혀요.
> > 3. 거꾸로, 고양이 병원을 동물 병원 자리에 넣을 수는 없어요. 강아지가 올 수 있으니까요. 실제 오류: RETURN_TYPE_MISMATCH — Return type mismatch: expected 'Clinic<Animal>', actual 'Clinic<Cat>'. (Variance.kt 22행)
> >
> > 상자와 화살표는 이해하기 쉽게 그린 개념 모델이고, 오류의 이름과 메시지는 컴파일러가 실제로 낸 것이에요. 화살표는 "아래의 것을 위의 자리에 넣을 수 있다"는 뜻이에요.

**① `MutableList`가 허락됐다면 생길 일이에요.** 오류를 강제로 무시해 봐요.

```kotlin title="Variance.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Variance.kt#hole"
fun addDog(animals: MutableList<Animal>) {
    animals += Dog("바둑이")
}

fun forcedHole(): List<String> {
    val cats: MutableList<Cat> = mutableListOf(Cat("나비"))
    @Suppress("UNCHECKED_CAST")
    addDog(cats as MutableList<Animal>)
    return cats.map { cat -> cat.purr() }
}
```

`addDog`는 아무 잘못이 없어요. 동물 목록에 동물을 넣었으니까요. `cats`를 읽는 쪽도 잘못이 없어요. 그런데 고양이 목록에 강아지가 있어요. JVM에서 실행하면 `ClassCastException`이에요. **잘못은 대입하는 줄**에 있고, 컴파일러는 그 줄을 막아요.

**② 꺼내기만 하는 인터페이스를 만들어요.**

```kotlin title="Variance.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Variance.kt#producer"
interface Shelter<out T> {
    fun next(): T
}

class CatShelter : Shelter<Cat> {
    override fun next(): Cat = Cat("나비")
}

fun adopt(shelter: Shelter<Animal>): String = "${shelter.next().name} 입양"

val adopted: String = adopt(CatShelter())
```

**③ 받기만 하는 인터페이스예요. 방향이 뒤집혀요.**

```kotlin title="Variance.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Variance.kt#consumer"
interface Clinic<in T> {
    fun treat(patient: T): String
}

class AnimalClinic : Clinic<Animal> {
    override fun treat(patient: Animal): String = "${patient.name} 진료"
}

fun visit(clinic: Clinic<Cat>): String = clinic.treat(Cat("보리"))

val visited: String = visit(AnimalClinic())
```

`visit`은 `Clinic<Cat>`을 달라고 했는데 `Clinic<Animal>`을 넘겼어요. 어떤 동물이든 보는 병원은 고양이도 볼 수 있어요.

**④ 약속을 어기면 이래요.**

```kotlin title="VarianceRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/generics/VarianceRules.kt#variance-rules"
open class Animal(val name: String)

class Cat(name: String) : Animal(name)

val cats: MutableList<Cat> = mutableListOf(Cat("나비"))
val animals: MutableList<Animal> = cats // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)

interface Shelter<out T> {
    fun next(): T
    fun accept(animal: T) // ❌ 컴파일 오류(TYPE_VARIANCE_CONFLICT_ERROR)
}

interface Clinic<in T> {
    fun treat(patient: T): String
    val last: T // ❌ 컴파일 오류(TYPE_VARIANCE_CONFLICT_ERROR)
}

fun narrow(clinic: Clinic<Cat>): Clinic<Animal> = clinic // ❌ 컴파일 오류(RETURN_TYPE_MISMATCH)
```

| 메시지 | 읽는 법 |
|---|---|
| `expected 'MutableList<Animal>', actual 'MutableList<Cat>'` | 무공변이에요. 어느 쪽으로도 안 돼요 |
| `declared as 'out' but occurs in 'in' position` | 돌려주기만 한다고 약속하고 받으려 했어요 |
| `declared as 'in' but occurs in 'out' position` | 받기만 한다고 약속하고 돌려주려 했어요 |
| `expected 'Clinic<Animal>', actual 'Clinic<Cat>'` | `in`인데 방향이 거꾸로예요 |

## 6. 내부에서는

**out 자리와 in 자리**는 이렇게 갈려요.

| 자리 | 종류 |
|---|---|
| 함수의 결과, `val`의 타입 | out |
| 함수의 매개변수 | in |
| `var`의 타입 | 둘 다(읽고 쓰니까) |
| 생성자의 매개변수 | 따지지 않아요. 만들어진 뒤에는 부를 수 없으니까요 |
| `private`이고 자기 자신에게만 쓰는 멤버 | 따지지 않아요. 밖에서 못 쓰니까요 |

마지막 두 줄 덕분에 이런 클래스도 돼요.

```kotlin title="Variance.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Variance.kt#out-position"
class Holder<out T>(private var stored: T) {
    fun current(): T = stored
    fun isSameAs(other: Any?): Boolean = stored == other
}
```

`stored`는 `var`지만 `private`이에요. `isSameAs`는 `T` 대신 `Any?`를 받아서 out 약속을 지켜요. `List<out E>`의 `contains`도 비슷한 고민을 표준 라이브러리가 따로 풀어 둔 거예요.

**함수 타입에도 변성이 있어요.** `(P) -> R`은 `P`가 in, `R`이 out이에요.

```kotlin title="Variance.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Variance.kt#function-types"
fun functionTypeExamples(): List<String> {
    val nameOf: (Animal) -> String = { it.name }
    val forCats: (Cat) -> Any = nameOf
    val cats = listOf(Cat("나비"), Cat("보리"))
    val byName: Comparator<Animal> = compareByDescending { it.name }
    return listOf(forCats(cats[0]).toString()) + cats.sortedWith(byName).map { it.name }
}
```

동물의 이름을 꺼내는 함수는 "고양이를 받아 아무거나 돌려주는 함수" 자리에 들어가요. 동물을 비교하는 `Comparator<Animal>`로 고양이를 정렬하는 것도 같은 까닭이에요.

## 7. 다른 개념과의 관계

- **[[18-01_컬렉션_계층과_읽기_전용|컬렉션 계층]]**: 읽기 전용 `List`가 따로 있는 큰 이득이 바로 공변이에요.
- **[[15-04_사용_지점_변성과_스타_프로젝션|사용 지점 변성]]**: 선언을 고칠 수 없는 `MutableList`를, 쓰는 자리에서 꺼내기 전용으로 좁혀요.
- **[[12-04_함수_타입|함수 타입]]**: 콜백을 넘길 때 변성을 이미 쓰고 있어요.

## 8. 실전 판단 기준과 대안

우리 인터페이스의 `T`를 훑으며 물어요.

1. `T`가 결과에만 나온다 → `out`
2. `T`가 매개변수에만 나온다 → `in`
3. 둘 다 나온다 → 그대로 두거나, **읽는 쪽과 쓰는 쪽을 나눌 수 있는지** 봐요([[15-07_제네릭_API_설계|15-07]])

고민된다면 붙이지 않고 시작해도 돼요. 쓰는 사람이 불편해질 때 붙이면 이미 있던 코드는 그대로 돌아가요. 거꾸로 붙였다가 떼면 깨져요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`out`은 읽기 전용이라는 뜻이다."** `T`를 받는 함수가 없다는 뜻일 뿐이에요. `clear()`처럼 `T`를 안 받는 함수로는 여전히 바꿀 수 있어요. 안전한 타입과 안 바뀌는 객체는 다른 이야기예요.

**오해 2 — "`in`은 특별한 곳에서만 쓴다."** `Comparator`, 콜백, 이벤트 처리기처럼 **받아서 일하는** 것이 모두 후보예요.

> [!warning] ⚠️ 함정
> **`@UnsafeVariance`나 `as`로 오류를 끄기 전에, 5절의 ①을 떠올려요.** 오류가 가리키는 것은 문법이 아니라 "강아지가 고양이 목록에 들어갈 길"이에요. 그 길이 정말 없는지 설명할 수 없다면, 받는 자리의 타입을 `Any?`로 넓히거나 인터페이스를 나누는 편이 안전해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `out`과 `in`은 컴파일러의 검사일 뿐이라 실행 속도와 상관없어요.
- **안전성**: JVM의 배열은 자바에서 공변이라 실행 중에 터질 수 있지만, 코틀린의 `Array`는 무공변이라 컴파일할 때 막아요.
- **유지보수**: 공개한 인터페이스에 `out`을 붙이면, 나중에 `T`를 받는 함수를 더할 수 없어요. 라이브러리라면 앞날도 생각해요.

## 11. 확인 문제

1. `interface Cache<T> { fun get(key: String): T?; fun put(key: String, value: T) }`에 `out`을 붙일 수 있을까요?
2. `(Cat) -> Unit`이 필요한 자리에 `(Animal) -> Unit`을 넘길 수 있을까요? 거꾸로는요?
3. `val things: List<Any> = listOf(1, 2)`는 되는데 `val things: MutableList<Any> = mutableListOf<Int>(1, 2)`는 안 되는 까닭은요?

> [!example]- 🧩 정답과 해설
> 1. 못 붙여요. `put`이 `T`를 받아요. 읽기만 하는 `CacheReader<out T>`를 나누면 그쪽에는 붙일 수 있어요.
> 2. 넘길 수 있어요. 동물을 다룰 줄 알면 고양이도 다뤄요. 거꾸로는 안 돼요. 강아지가 올 수 있어요.
> 3. `List`는 공변, `MutableList`는 무공변이에요. 뒤의 것이 된다면 `things.add("글자")`로 `Int` 목록에 글자가 들어가요.

## 12. 핵심 정리

변성은 `Cat`이 `Animal`일 때 `X<Cat>`과 `X<Animal>`이 어떤 사이인지를 정하는 규칙이에요. `T`를 돌려주기만 하면 `out`이고 같은 방향으로, 받기만 하면 `in`이고 반대 방향으로 대입할 수 있어요. 둘 다 하면 무공변이라 어느 쪽으로도 안 돼요. `MutableList<Cat>`을 `MutableList<Animal>`에 넣을 수 있다면 고양이 목록에 강아지가 들어가기 때문이에요. 오류가 나면 `T`가 결과 자리에 있는지 매개변수 자리에 있는지부터 봐요.

## 이 개념이 쓰이는 코틀린 노트

- [[15-04_사용_지점_변성과_스타_프로젝션]] — 쓰는 자리에서 좁히기
- [[18-01_컬렉션_계층과_읽기_전용]] — `List<out E>`의 이득
- [[15-08_변성_규칙과_JVM_시그니처(심화)]] — 자바에서 보이는 모습
