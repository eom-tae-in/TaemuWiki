---
id: "19-06"
title: MethodHandle·VarHandle
part: "[[19-00_리플렉션과_메타프로그래밍_지도]]"
level: 4
since: "7"
checked_jdk: 25
status: review
prereq: ["[[19-02_리플렉션_API]]", "[[15-07_invokedynamic과_MethodHandle]]", "[[14-10_원자적_연산과_CAS]]"]
aliases: [MethodHandle, 메서드 핸들, VarHandle, 변수 핸들, MethodHandles.Lookup, Lookup, lookupModes, privateLookupIn, dropLookupMode, publicLookup, findVirtual, findStatic, findGetter, findVarHandle, unreflect, unreflectGetter, unreflectSetter, invokeExact, invoke, invokeWithArguments, WrongMethodTypeException, asType, withInvokeExactBehavior, toMethodHandle, AccessMode, byteArrayViewVarHandle, MethodHandleProxies, asInterfaceInstance, LambdaMetafactory, 권한 객체, capability]
tags: [java/reflection, java/jvm, level/4, interview]
---

# 19-06. MethodHandle·VarHandle — 리플렉션과 무엇이 다른가

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(19-02) 리플렉션으로 메서드를 부르고 필드를 바꿨어요. 15-07에서는 `invokedynamic`의 바탕인 메서드 핸들을 만들고 조합해 봤어요.
> **이 노트**는 둘을 나란히 놓고 **무엇이 다른지**를 실측으로 봐요. 남의 `private` 메서드는 리플렉션이든 핸들이든 거부됐는데, 거부되는 **시점**이 달랐어요. 그리고 그 클래스가 직접 만들어 건네준 핸들은 **부를 때 아무 검사 없이** 동작했어요. 대상이 던진 예외는 `InvocationTargetException`으로 싸이지 않고 그대로 나왔어요. `final` 필드는 리플렉션으로는 바뀌었지만 `VarHandle`은 `set`을 거부했어요. 필드 네 개를 읽는 직렬화기를 다섯 가지로 만들어 보니, 상수가 아닌 핸들(3.5 ns)이 `Field.get`(5.2 ns)보다 조금 빨랐을 뿐, 직접 읽기(1.1 ns)에 닿은 건 `static final` 핸들뿐이었어요.
> **다음**은 핸들로도 안 되는 일, 클래스 자체를 만들고 고치는 바이트코드 조작이에요: [[19-07_바이트코드_조작|19-07 바이트코드 조작]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🔥 Lv4

## 1. 한 문장으로, 그리고 비유

> **`MethodHandle`은 "이 메서드를 부를 수 있는 권리"가 담긴 타입 있는 호출 장치이고, `VarHandle`은 필드·배열 칸 하나에 연결된 읽고 쓰는 장치예요. 리플렉션은 부를 때마다 "부르는 쪽이 누구인지" 검사하지만, 핸들은 만들 때 `Lookup`(권한 객체)으로 한 번 검사하고 끝이에요. 대신 호출 모양(타입)이 정확해야 하고, 예외를 포장하지 않으며, `static final`에 두면 JIT이 직접 호출처럼 인라인해요.**

> [!tip] 🏭 자바 공장 비유 — 원격 조작반과 발급된 전용 버튼
> 19-02의 리플렉션은 **원격 조작반**이었어요. 아무 기계 이름이나 넣고 버튼을 누를 수 있지만, 누를 때마다 조작반이 "당신 이 버튼 누를 자격 있어요?"를 확인해요(열쇠 `setAccessible`로 건너뛸 수 있고요).
> 메서드 핸들은 **발급된 전용 버튼**이에요.
> - 버튼은 **신분증을 가진 사람**(`Lookup`)이 발급받아요. 발급할 때 한 번 자격을 확인해요.
> - 발급받은 버튼은 **다른 사람에게 건네도 그대로 눌려요**. 기계 주인이 직접 버튼을 만들어 협력 업체에 줄 수도 있어요(실측 `Vault.handOut()`).
> - `VarHandle`은 계기판 **눈금 하나에 연결된 다이얼**이에요. 그냥 읽기, 확실히 읽기(volatile), "지금 값이 5면 9로"(CAS) 같은 읽는 방식을 골라요. 봉인된 눈금(`final`)은 읽기만 돼요.
>
> **비유가 깨지는 지점**: 진짜 버튼은 손가락으로 누르든 주먹으로 누르든 눌려요. `invokeExact` 버튼은 **누르는 손 모양**(호출 지점의 타입)이 버튼에 적힌 모양과 한 글자라도 다르면 안 눌려요. 결과를 `int` 대신 `Object`로 받기만 해도요(4절).

## 2. 권한 — 언제, 누가 검사하나

남의 클래스 `Vault`의 `private int secret(int)`을 불러 봤어요.

```java
class Vault {
    private int secret(int x) { return 1000 + x; }
    static MethodHandle handOut() throws ReflectiveOperationException {     // 주인이 직접 만들어 건네줌
        return MethodHandles.lookup().findVirtual(Vault.class, "secret", methodType(int.class, int.class));
    }
    static MethodHandles.Lookup lookupFor() { return MethodHandles.lookup(); }   // 자기 신분증을 건네줌
}
```

```text
리플렉션 m.invoke(v, 1) → IllegalAccessException: class HandleLab cannot access a member of class Vault with modifiers "private"
핸들 lookup().findVirtual(Vault, "secret") → IllegalAccessException ← IllegalAccessError: class HandleLab tried to access private method 'int Vault.secret(int)'
Vault가 건네준 핸들 invokeExact(v, 1) → 1001   ← 부를 때는 검사 없음
Vault의 Lookup으로 findVirtual → 1002 · lookupModes [PUBLIC, PRIVATE, PROTECTED, PACKAGE, MODULE, ORIGINAL]
```

- **리플렉션은 부르는 순간 검사해요.** `getDeclaredMethod`로 `Method`를 얻는 건 성공했고, `invoke`할 때 스택을 거슬러 "누가 부르나(호출자 클래스)"를 찾아 막았어요. 그래서 `setAccessible(true)`로 이 검사를 끄는 거예요(19-02).
- **핸들은 만드는 순간 검사해요.** `findVirtual`이 `Lookup`의 권한(여기선 `HandleLab`의 권한)으로 검사해서 아예 핸들을 안 줬어요.
- **건네받은 핸들은 그냥 불려요.** `Vault` 자신이 만든 핸들이니 `Vault`의 권한으로 이미 검사를 통과했고, 그 뒤로는 **누가 부르든** 검사가 없어요. 핸들은 **권한 그 자체**(capability)예요. 반대로 말하면 핸들을 밖에 흘리는 건 `private` 메서드를 공개하는 것과 같아요.
- **`Lookup`도 건넬 수 있어요.** `Vault.lookupFor()`가 준 `Lookup`은 `Vault`의 권한을 그대로 들고 있어서, 받은 쪽이 `Vault`의 `private`을 찾을 수 있었어요.

마지막 성질이 모듈 시대의 프레임워크 설계에 쓰여요. 라이브러리가 사용자 클래스의 `private`에 접근해야 할 때, 사용자에게 `opens`를 요구하는 대신 **"`MethodHandles.lookup()`을 넘겨 주세요"라고** 하는 방식이에요(`Framework.register(MethodHandles.lookup())`). 사용자가 열어 줄 범위를 자기 손으로 정하는 거예요.

**핵심 정리** — 리플렉션은 **부를 때마다** 호출자를 검사하고(`setAccessible`로 끔), 핸들은 **만들 때 한 번** `Lookup`의 권한으로 검사해요. 만들어진 핸들은 권한 그 자체라 누가 불러도 동작해요(실측 1001).

## 3. `Lookup` — 권한을 들고 다니는 객체

`MethodHandles.lookup()`은 **부른 클래스**의 권한을 담은 `Lookup`을 돌려줘요(호출자 민감 메서드). 권한은 비트(모드)로 들어 있어요.

```text
내 Lookup HandleLab · [PUBLIC, PRIVATE, PROTECTED, PACKAGE, MODULE, ORIGINAL]
privateLookupIn(Vault, 내 Lookup) → Vault · [PUBLIC, PRIVATE, PROTECTED, PACKAGE, MODULE] · secret(3) = 1003
privateLookupIn(String, 내 Lookup) → IllegalAccessException: module java.base does not open java.lang to unnamed module @4f023edb
dropLookupMode(PRIVATE) → [PUBLIC, PACKAGE, MODULE] · 같은 클래스의 private findStatic → IllegalAccessException: member is private: HandleLab.hidden()String/invokeStatic
publicLookup() → [UNCONDITIONAL]
```

| 얻는 법 | 권한 | 쓰는 곳 |
|---|---|---|
| `MethodHandles.lookup()` | 부른 클래스의 전부 + `ORIGINAL`(원본 표시) | 내 클래스의 핸들 만들기 |
| `privateLookupIn(대상, 내 Lookup)` (9) | 대상 클래스의 `private`까지, 단 **모듈이 열어 줬을 때만** | 깊은 리플렉션의 핸들판. 같은 모듈이면 통과(실측 1003), `java.base`는 거부 |
| `lookup.dropLookupMode(모드)` (9) | 그 모드를 뺀 약한 권한 | 남에게 넘기기 전에 권한을 줄이기 |
| `MethodHandles.publicLookup()` | 모든 곳의 `public`만(`UNCONDITIONAL`) | 아무 권한 없는 쪽에서 공개 API만 |

- `privateLookupIn`은 리플렉션의 `setAccessible`과 **같은 모듈 규칙**을 따라요. `java.lang`을 열지 않았으니 `String`은 거부됐고(19-02의 `String.value`와 같은 메시지), 열려면 똑같이 `--add-opens`가 필요해요. 핸들이 강한 캡슐화의 뒷문이 되진 않아요.
- `privateLookupIn`으로 얻은 `Lookup`엔 `ORIGINAL`이 없어요(실측). 그 클래스가 직접 `lookup()`으로 만든 원본만 가진 표시라, 숨은 클래스의 클래스 데이터 꺼내기(`MethodHandles.classData`)와 호출자 민감 메서드의 핸들 만들기는 원본 `Lookup`을 요구해요(JDK 25 소스).
- `dropLookupMode(PRIVATE)` 뒤에는 **자기 클래스의** `private` 메서드도 못 찾았어요. 프레임워크에 `Lookup`을 넘길 때 필요한 만큼만 남겨서 넘기는 용도예요.

### 무엇을 찾을 때 무엇을 부르나

`Lookup`에는 찾을 대상마다 메서드가 따로 있어요. `int count` 필드와 `int add(int)` 메서드가 있는 `Counter` 클래스로 하나씩 불러 봤어요(`FindTable.java`).

| 찾는 것 | 메서드 | 나온 핸들의 타입 (실측) |
|---|---|---|
| 인스턴스 메서드 | `findVirtual(C, "add", (int)int)` | `(Counter,int)int` |
| `static` 메서드 | `findStatic(C, "label", (int)String)` | `(int)String` |
| 생성자 | `findConstructor(C, (int)void)` | `(int)Counter` |
| 부모의 메서드(`super.m()`) | `findSpecial(부모, "toString", ()String, 나)` | `(Loud)String` |
| 필드 읽기·쓰기 | `findGetter` · `findSetter` (`static`은 `findStaticGetter` · `findStaticSetter`) | `(Counter)int` · `(Counter,int)void` |
| 필드의 `VarHandle` | `findVarHandle` (`static`은 `findStaticVarHandle`) | 좌표 `Counter`, 값 `int` |
| 배열 칸의 `VarHandle` | `MethodHandles.arrayElementVarHandle(int[].class)` | 좌표 `int[]`, `int` · 값 `int` |
| 이미 가진 `Method`·`Field` | `unreflect` · `unreflectGetter` · `unreflectVarHandle` … | 위와 같음 |

- **받는 객체는 찾을 때는 안 적고, 부를 때는 첫 인자예요.** `findVirtual`에 `(int)int`를 줬는데 나온 핸들은 `(Counter,int)int`였어요.
- **생성자의 반환 타입은 `void`로 적어요.** 바이트코드의 `<init>`이 `void`이기 때문이에요. `Counter`라고 적으면 `NoSuchMethodException`이에요.
- **`findVirtual`은 실제 객체를 보고 골라요.** `Object.toString`으로 찾은 핸들에 `Loud` 객체를 주자 재정의된 `Counter(1)!!`이 나왔고, `findSpecial`로 찾은 핸들은 부모 것 `Counter(1)`이 나왔어요(04-10의 오버라이딩과 `super`).
- **타입까지 정확해야 찾아요.** `int add(int)`를 `(int)long`으로 찾으면 `NoSuchMethodException`, `static` 메서드를 `findVirtual`로 찾으면 `IllegalAccessException`이에요. 이름만으로 찾는 리플렉션보다 까다롭지만, 틀리면 **만들 때** 바로 알려 줘요.

**핵심 정리** — `Lookup`은 "누구의 권한인가 + 어디까지인가"를 담은 객체예요. `privateLookupIn`은 모듈이 열어 줘야 동작하고(실측 `java.base` 거부), `dropLookupMode`로 권한을 줄여서 넘길 수 있어요.

## 4. 예외와 타입 — 포장하지 않고, 정확해야 하고

```text
리플렉션 rm.invoke(null, 0) → InvocationTargetException ← IllegalStateException: 재고 없음
핸들 mh.invokeExact(0)      → IllegalStateException: 재고 없음
twice.type() = (int)int
(int) twice.invokeExact(21)          → 42
(Object) twice.invokeExact(21)       → WrongMethodTypeException: handle's method type (int)int but found (int)Object
(int) twice.invokeExact((Integer)21) → WrongMethodTypeException: handle's method type (int)int but found (Integer)int
(long) twice.invoke((Integer)21)     → 42   ← invoke는 asType으로 맞춰 줌
twice.invoke("21")                   → WrongMethodTypeException: cannot convert MethodHandle(int)int to (String)Object
twice.invokeWithArguments(List.of(21)) → 42
```

**예외**: 핸들은 대상이 던진 예외를 **그대로** 던져요. 그래서 `invokeExact`·`invoke`는 `throws Throwable`로 선언돼 있어요. 19-05의 프록시 처리기에서 `InvocationTargetException`을 벗기던 수고가 핸들에선 없어요. 대신 검사 예외를 선언하지 않은 메서드 안에서 핸들을 부르면 `Throwable`을 어떻게 처리할지 직접 정해야 해요.

**타입**: 세 가지 부르는 법의 차이예요.

| 부르는 법 | 호출 지점 타입 | 맞지 않으면 | 비용 |
|---|---|---|---|
| `invokeExact` | 컴파일러가 인자·캐스트로 정한 모양 그대로 | `WrongMethodTypeException`(실측: `Object`로 받기만 해도) | 가장 쌈 — 맞추기 없음 |
| `invoke` | 같음 | `asType`으로 박싱·언박싱·넓히기를 해서 맞춤, 못 맞추면 WMTE(`String`→`int`) | 맞추기 한 겹. 같은 모양이 반복되면 핸들이 변환 결과를 캐시 |
| `invokeWithArguments` | 늘 `Object...` | 리플렉션처럼 `Object[]`로 받아 맞춤 | 가장 비쌈 — 배열·박싱 |

`invokeExact`와 `invoke`는 **시그니처 다형성** 메서드라서 `javac`가 호출할 때 쓴 타입을 그대로 바이트코드의 디스크립터에 적어요(15-07). `(int) h.invokeExact(21)`는 `(I)I`, `(Object) h.invokeExact(21)`는 `(I)Ljava/lang/Object;`로 컴파일돼서 실행 중에 핸들 타입과 비교돼요. **캐스트가 곧 타입**이라는 점이 낯설어요. 결과를 버리는 문장 `h.invokeExact(21);`은 반환 타입이 `void`로 적혀서 그것도 WMTE예요.

**핵심 정리** — 핸들은 예외를 포장하지 않아요(실측 `IllegalStateException` 그대로). `invokeExact`는 호출 지점의 타입(캐스트 포함)이 핸들 타입과 정확히 같아야 하고, `invoke`는 `asType`으로 맞춰 주며, `invokeWithArguments`는 리플렉션처럼 `Object`로 다뤄요.

## 5. `final` 필드 — 리플렉션은 바꿔 주고, `VarHandle`은 거부

```text
Field.setInt(final v, 2) → v = 2
VarHandle get → 2 · SET 지원? false · CAS 지원? false
VarHandle set(b, 3) → UnsupportedOperationException: set
lookup.unreflectSetter(f) (setAccessible한 Field) → 성공 v = 4
lookup.unreflectSetter(새 Field) → IllegalAccessException: unexpected set of a final field: Box.v/int/putField
```

- **`VarHandle`은 `final` 필드를 읽기 전용으로 만들어요.** `privateLookupIn`으로 전체 권한을 가져도 `SET`·`CAS` 같은 쓰기 모드는 아예 지원 안 함(`false`)이고, 불러 보면 `UnsupportedOperationException`이에요. 9에 새로 설계된 API라 처음부터 "final은 final"로 만들었어요.
- **리플렉션은 여전히 바꿔 줘요**(JDK 25, 19-02). 이 옛 구멍과 짝을 맞추느라 `unreflectSetter`도 **`setAccessible(true)`를 한 `Field`에서** 만들면 `final` 인스턴스 필드의 setter 핸들을 줬어요(실측 `v = 4`). 같은 필드라도 `setAccessible` 안 한 `Field`면 거부됐어요.
- JDK 26부터 이 리플렉션 쪽 `final` 쓰기에 경고가 붙기 시작했어요(JEP 500). 새 코드에서 `final`을 다뤄야 한다면 `VarHandle`의 태도가 앞으로의 자바예요.

**핵심 정리** — `VarHandle`은 `final` 필드에 쓰기 모드를 아예 주지 않아요(실측 `UnsupportedOperationException`). 리플렉션과 `setAccessible`한 `Field`에서 만든 `unreflectSetter`만 바꿀 수 있고, 그 길은 JDK 26부터 경고 대상이에요.

## 6. `VarHandle` — 필드 하나에 연결된 핸들

`VarHandle`은 9에 `sun.misc.Unsafe`의 필드 조작을 안전하게 대신하려고 들어왔어요(JEP 193). 동시성에서 쓰는 법(CAS, 접근 모드의 강도)은 14-10과 13-09에서 봤으니, 여기선 **리플렉션의 `Field`와 다른 점**에 집중해요.

```text
hits.varType()=int · coordinateTypes=[Counter]
GET 모드 타입 (Counter)int · CAS 모드 타입 (Counter,int,int)boolean
compareAndSet(0→5) true · getAndAdd(10) 이전값 5 · 지금 15
Object o = hits.get(c) → 15 (Integer)
withInvokeExactBehavior: Object o = exact.get(c) → WrongMethodTypeException: handle's method type (Counter)int but found (Counter)Object
withInvokeExactBehavior: (int) exact.get(c)      → 15
toMethodHandle(GET_AND_ADD).type() = (Counter,int)int
```

- **좌표(coordinate)와 값 타입**: 필드 핸들은 "어느 객체의(`Counter`)" `int` 하나, 배열 핸들은 "어느 배열의 몇 번 칸", 정적 필드는 좌표가 없어요. 접근 모드마다 `MethodType`이 정해져요(CAS는 `(Counter,int,int)boolean`).
- **`Field`에는 없는 연산**: `compareAndSet`, `getAndAdd`, `getAcquire`/`setRelease`, `getOpaque`… 필드 하나에 원자적·순서 보장 연산을 바로 해요. `Field`는 `get`/`set`(그리고 `volatile` 필드면 volatile 의미)뿐이에요.
- **기본은 `invoke`처럼 맞춰 줘요.** `Object o = hits.get(c)`도 박싱해서 동작했어요. 성능이 중요한 코드에서 이런 숨은 박싱을 막으려면 `withInvokeExactBehavior()`(16)로 **정확한 호출만 허용**하는 핸들을 만들어요. 그러면 실수가 바로 WMTE로 드러나요.
- `toMethodHandle(모드)`로 접근 모드 하나를 메서드 핸들로 바꿔 조합기에 넣을 수 있어요.

**바이트 배열을 정수 배열처럼** — 네트워크 패킷이나 파일 헤더를 읽을 때 쓸모 있어요.

```java
VarHandle le = MethodHandles.byteArrayViewVarHandle(int[].class, ByteOrder.LITTLE_ENDIAN);
int first = (int) le.get(packet, 0);     // packet[0..3]을 리틀 엔디언 int로 — 인덱스는 '바이트' 위치
```

```text
byte[] 12칸을 int로 보기 LE: 1, 255, 2130706432 · BE: 16777216, -16777216, 127
le.get(packet, 9) (범위 밖) → ArrayIndexOutOfBoundsException: Index 9 out of bounds for length 9
le.get(packet, 1) (안 맞는 위치, plain) → -16777216 · getVolatile → UnsupportedOperationException: getVolatile
```

- 바이트를 손으로 `(b[0] & 0xFF) | (b[1] & 0xFF) << 8 | …`로 조립하는 대신 한 번에 읽고, 바이트 순서(엔디언)를 핸들이 처리해요. 같은 바이트가 LE로 `1`, BE로 `16777216`이었어요.
- 인덱스는 바이트 위치예요. 12바이트 배열에서 `int`를 읽을 수 있는 마지막 위치는 8이라, 9는 `length 9`(= 12 − 4 + 1)짜리 범위 검사에 걸렸어요. 메시지의 `length`가 배열 길이가 아니라서 처음 보면 헷갈려요.
- **`byte[]` 보기는 일반 `get`/`set`만 돼요(실측 25).** `getVolatile`·CAS는 위치가 맞아도 지원하지 않았어요(`isAccessModeSupported` 모두 `false`). `byte[]`의 원소는 1바이트 정렬만 보장되고 GC가 배열을 옮길 수도 있어서, JDK 22에서 "힙의 바이트 배열 접근은 정렬을 보장하지 않는다"로 명세를 고쳤어요. 원자적 접근이 필요하면 다이렉트 버퍼(정렬 맞으면 됨, 아니면 `IllegalStateException: Misaligned access`)나 FFM의 `MemorySegment`를 써요.

**핵심 정리** — `VarHandle`은 좌표(객체·배열·인덱스)와 값 타입을 가진 필드·칸 핸들로, `Field`에 없는 원자적·순서 연산을 줘요. 기본은 타입을 맞춰 주니(박싱) 성능 코드엔 `withInvokeExactBehavior()`(16)를 쓰고, `byte[]` 보기는 엔디언 처리는 되지만 원자적 모드는 안 돼요(실측).

## 7. 핸들을 인터페이스로 — `MethodHandleProxies`와 `LambdaMetafactory`

핸들을 받는 쪽이 `IntUnaryOperator` 같은 **평범한 인터페이스**를 원할 때가 있어요. 방법이 두 가지예요.

```java
IntUnaryOperator viaProxy = MethodHandleProxies.asInterfaceInstance(IntUnaryOperator.class, twice);
IntUnaryOperator viaLmf = (IntUnaryOperator) LambdaMetafactory.metafactory(L, "applyAsInt", methodType(IntUnaryOperator.class),
        methodType(int.class, int.class), twice, methodType(int.class, int.class)).getTarget().invokeExact();
```

```text
MethodHandleProxies  applyAsInt(21)=42 · 클래스 jdk.MHProxy2.IntUnaryOperator/0x… · hidden true · Proxy? false
LambdaMetafactory    applyAsInt(21)=42 · 클래스 HandleLab$$Lambda/0x… · hidden true · Proxy? false
메서드 참조           applyAsInt(21)=42 · 클래스 HandleLab$$Lambda/0x… · hidden true · Proxy? false
isWrapperInstance(viaProxy) true · wrapperInstanceTarget == twice? true
```

- `MethodHandleProxies.asInterfaceInstance`(7)는 JDK 21까지 **19-05의 `java.lang.reflect.Proxy`로** 만들었어요. JDK 22에서 숨은 클래스로 다시 구현돼서 이제 `Proxy.isProxyClass`가 `false`고, 이름이 `jdk.MHProxyN.인터페이스/0x…`예요. 아무 핸들이나 감쌀 수 있고, 나중에 `wrapperInstanceTarget`으로 원래 핸들을 꺼낼 수 있어요.
- `LambdaMetafactory`는 **람다를 만드는 바로 그 장치**예요(11-06·15-07). 결과 클래스가 메서드 참조와 같은 `$$Lambda` 숨은 클래스였어요. 대신 직접 메서드 핸들(`findStatic`·`findVirtual`로 찾은 것)만 받고, 조합기로 만든 핸들은 못 받아요.
- 둘 다 실행 중에 클래스를 하나 만들어요. 그래서 이런 객체를 **필드 하나마다** 만드는 직렬화기는 클래스가 필드 수만큼 생겨요(메타스페이스, 15-13).

**핵심 정리** — 핸들을 인터페이스 객체로 바꾸는 길은 `MethodHandleProxies`(JDK 22부터 숨은 클래스, 실측 `jdk.MHProxy2…`)와 `LambdaMetafactory`(람다와 같은 `$$Lambda`)예요. 둘 다 클래스를 새로 만들어요.

## 8. 비용 — 무엇이 빠르게 만드나

필드 네 개(`name`·`city`·`email`·`phone`)를 가진 `Person` 1,000개를 직렬화기처럼 훑어 문자열 길이를 더했어요. "필드 목록을 배열로 들고 순회"하는 게 프레임워크의 현실적인 모양이에요. 필드 읽기 한 번당 시간이에요(2천 바퀴 × 5회 중 최소, 세 번 실행 범위).

| 방법 | ns/필드 | 왜 |
|---|---|---|
| 직접 필드 읽기 `p.name` | 1.05~1.46 | 기준 |
| `static final` 핸들 4개 (`MH_NAME.invokeExact(p)`) | 1.07 | 상수라 JIT이 핸들 속 필드 읽기까지 인라인 → 직접과 같음 |
| `MethodHandle[]` 순회 (`invokeExact`) | 3.37~3.61 | 상수가 아님 → 핸들의 내부 표현(LambdaForm)을 따라 호출 |
| `Field[]` 순회 (`Field.get`) | 5.12~5.27 | JDK 18부터 속은 핸들(JEP 416) + `Field` 접근 검사·한 겹 더 |
| `VarHandle[]` 순회 (`get`) | 5.15~5.60 | 상수가 아님 + 접근 모드 분기·타입 맞추기 |
| `MethodHandleProxies` 객체 리스트 | 5.21~5.46 | 클래스 4개가 한 호출 지점에 → 메가모픽 인터페이스 호출 + 핸들 |
| `LambdaMetafactory` 함수 리스트 | 5.79~6.22 | 같은 이유로 메가모픽(17-04) |

결론이 분명해요.

1. **빠름은 "상수"에서 와요.** `static final` 핸들은 직접 호출과 같았어요(15-07의 0.35 vs 0.37 ns와 같은 결론). 핸들을 배열·리스트·맵에 넣는 순간 JIT은 그게 뭔지 모르고, 그때부터 핸들이든 `Field`든 `VarHandle`이든 **3~6 ns로 비슷해져요.**
2. **리플렉션을 핸들로 바꾸는 것만으론 큰 이득이 없어요.** JDK 18 이후 리플렉션 자체가 핸들 위에 있어서(19-02), 상수가 아닌 상황에선 1.5배 정도 차이예요. "리플렉션은 느리고 핸들은 빠르다"는 JDK 17 이전의 이야기에 가까워요.
3. **함수 객체로 감싸면 오히려 느려질 수 있어요.** 필드마다 다른 클래스가 한 호출 지점에 몰려 메가모픽이 됐어요(5.8~6.2 ns).
4. 직렬화기가 직접 읽기 속도를 원하면 **클래스마다 코드를 생성**해서 필드 읽기를 진짜 바이트코드(`getfield`)로 만들어야 해요. 그게 다음 노트의 바이트코드 조작이고, 컴파일 시간에 하면 19-04의 어노테이션 프로세서예요.

**핵심 정리** — `static final` 핸들만 직접 호출과 같았고(1.07 ns), 배열에 든 핸들 3.5 ns, `Field`·`VarHandle` 5.2 ns, 함수 객체 리스트 5.2~6.2 ns(실측). 상수가 아니면 도구를 바꿔도 크게 안 빨라져요. 진짜 속도는 상수화나 코드 생성에서 나와요.

> [!example]- 🔮 예측해 보기: 사내 JSON 직렬화기가 필드마다 `Field.get`을 썼어요. "리플렉션은 느리다"며 팀원이 `List<MethodHandle>`로 바꾸고 `invokeExact`로 부르게 고쳤어요. 기대는 수십 배였는데 결과는? (클릭해서 정답 확인)
> **정답**: 1.5배 정도(실측 `Field.get` 5.2 ns → 핸들 배열 3.5 ns)예요. 직접 읽기(1.1 ns)와는 여전히 3배 차이예요.
> **해설**: 핸들이 빠른 건 JIT이 그 핸들을 **상수**로 보고 대상까지 인라인할 때예요(`static final` 1.07 ns). 리스트에서 꺼낸 핸들은 무엇인지 모르니 인라인이 안 되고, JDK 18부터 `Field.get`도 속은 핸들이라 둘의 차이가 작아요. 더구나 `invokeExact` 대신 `invoke`를 쓰거나 타입이 안 맞으면 맞추는 비용이 더해져요. 직렬화가 진짜 병목이면 클래스마다 접근 코드를 생성하거나(19-07, 또는 컴파일 시간 생성 19-04), 레코드라면 컴포넌트 접근자를 쓰는 생성 코드를 고려해요.
> **흔한 오해**: "MethodHandle은 언제나 리플렉션보다 몇십 배 빠르다" — JDK 17 이전, 그리고 `static final`일 때의 이야기예요.
> **더 생각해 보기**: 같은 측정을 JDK 17에서 돌리면 `Field.get`이 어떻게 달라질지(JEP 416 이전) 예상해 보세요.

## 9. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 리플렉션 = **부를 때마다** 호출자 검사(`setAccessible`로 끔) · 핸들 = **만들 때 한 번** `Lookup` 권한으로 검사 → 핸들은 권한 그 자체(건네받으면 누구든 호출, 실측)
> 2. `Lookup`: `lookup()`(원본, `ORIGINAL`) · `privateLookupIn`(모듈이 열어 줘야, `java.base` 거부) · `dropLookupMode`로 줄여서 넘기기 · `publicLookup`
> 3. 예외는 포장 없이 그대로(`InvocationTargetException` 없음) · `invokeExact`는 캐스트까지 정확히, `invoke`는 `asType`, `invokeWithArguments`는 `Object`
> 4. `final` 필드: `VarHandle`은 쓰기 모드 없음(UOE) · 리플렉션과 `setAccessible`한 `Field`의 `unreflectSetter`만 바꿈 · JDK 26 경고
> 5. `VarHandle`: 좌표+값 타입 · CAS·acquire/release·opaque · `withInvokeExactBehavior`(16)로 숨은 박싱 막기 · `byte[]` 보기는 엔디언 OK, 원자적 모드 X(22 명세 수정)
> 6. 인터페이스로: `MethodHandleProxies`(22부터 숨은 클래스) · `LambdaMetafactory`(람다와 같은 `$$Lambda`)
> 7. 비용: `static final` 핸들 = 직접(1.07 ns) · 배열 속 핸들 3.5 · `Field`·`VarHandle` 5.2 · 함수 리스트 5.2~6.2 ns → 빠름은 **상수화**에서

## 10. ✅ 스스로 설명해 보기

- [ ] 리플렉션과 메서드 핸들이 접근 권한을 검사하는 시점과 주체의 차이를 설명할 수 있다
- [ ] `Lookup`을 다른 코드에 넘기는 것이 어떤 의미인지, 왜 모듈 시대에 유용한지 말할 수 있다
- [ ] `invokeExact`가 `WrongMethodTypeException`을 내는 경우를 캐스트와 함께 설명할 수 있다
- [ ] `VarHandle`이 `Field`보다 할 수 있는 것과 못 하는 것(`final`)을 말할 수 있다
- [ ] 메서드 핸들이 직접 호출만큼 빠른 조건과, 그렇지 않을 때의 대안을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. 메서드 핸들은 `invokeExact`할 때마다 호출자 클래스의 접근 권한을 검사한다
> B. 대상 메서드가 던진 런타임 예외는 메서드 핸들 호출에서 그대로 전파된다
> C. `privateLookupIn(String.class, lookup())`은 `--add-opens` 없이도 `String`의 `private` 필드 핸들을 만들 수 있다
> D. `final` 인스턴스 필드에 대해 만든 `VarHandle`은 `set`을 지원하지 않는다
> E. 핸들을 `List`에 담아 꺼내 쓰면 `static final` 핸들보다 느리다
> **정답**: B, D, E
> **해설**: 핸들의 접근 검사는 만들 때(`find…`) 한 번이에요(A, 실측 건네받은 핸들 1001). `privateLookupIn`도 모듈 규칙을 따라서 `java.lang`이 열려 있지 않으면 `IllegalAccessException`이에요(C, 실측).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> import java.lang.invoke.*;
> import java.lang.reflect.*;
>
> public class Quiz {
>     static int half(int x) {
>         if (x % 2 != 0) throw new IllegalArgumentException("홀수");
>         return x / 2;
>     }
>
>     public static void main(String[] args) throws Throwable {
>         MethodHandle h = MethodHandles.lookup().findStatic(Quiz.class, "half", MethodType.methodType(int.class, int.class));
>         Method m = Quiz.class.getDeclaredMethod("half", int.class);
>         System.out.println((int) h.invokeExact(10) + " " + h.invoke(8) + " " + m.invoke(null, 6));
>         String[] names = { "invoke", "reflect", "exact" };
>         for (int i = 0; i < 3; i++) {
>             try {
>                 Object r = switch (i) {
>                     case 0 -> h.invoke(3);
>                     case 1 -> m.invoke(null, 3);
>                     default -> h.invokeExact(3);
>                 };
>                 System.out.println(names[i] + " " + r);
>             } catch (Throwable t) {
>                 System.out.println(names[i] + " " + t.getClass().getSimpleName());
>             }
>         }
>     }
> }
> ```
> **정답**:
> ```text
> 5 4 3
> invoke IllegalArgumentException
> reflect InvocationTargetException
> exact WrongMethodTypeException
> ```
> **해설**: 첫 줄의 `h.invoke(8)`은 캐스트가 없어 호출 지점 타입이 `(int)Object`예요. `invoke`라서 `asType`으로 맞춰 4(박싱된 `Integer`)를 돌려줘요. 루프에서 `h.invoke(3)`은 `half`가 던진 `IllegalArgumentException`이 **그대로** 나왔고, 리플렉션 `m.invoke(null, 3)`은 같은 예외를 `InvocationTargetException`으로 쌌어요. 마지막 `h.invokeExact(3)`은 `switch` 식 안이라 캐스트가 없어서 호출 지점 타입이 `(int)Object`예요. 핸들 타입 `(int)int`와 달라 **`half`를 부르기도 전에** `WrongMethodTypeException`이에요. 3이 홀수라는 건 따질 기회도 없었어요. 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[19-07_바이트코드_조작|19-07 바이트코드 조작]] — 핸들로도 상수로 못 만드는 경우, 클래스를 직접 생성하고 고쳐요. ASM·ByteBuddy, 그리고 JDK 24의 ClassFile API예요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`Field.get`의 속, `asType` 캐시, 호출자 민감 메서드와 `Lookup`) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/19-06/` (`HandleLab.java` — ① 권한, ② 예외와 타입, ③ `final` 필드, ④ `VarHandle`, ⑤ 핸들을 인터페이스로, ⑥ 비용 / `FindTable.java` — 3절의 찾기 메서드 표 / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/19-06
> javac -d out HandleLab.java && java -Dstdout.encoding=UTF-8 -cp out HandleLab
> java -Dstdout.encoding=UTF-8 FindTable.java                    # 찾기 메서드마다 나온 핸들의 타입
> javap -c -cp quiz/out Quiz | grep -n "invokeExact\|invoke:"     # 호출마다 다른 디스크립터 (I)I, (I)Ljava/lang/Object;
> java -XX:+UnlockDiagnosticVMOptions -XX:+PrintInlining -cp out HandleLab 2>/dev/null | grep -m5 "LambdaForm"   # 핸들이 인라인된 흔적
> ```
> **변형 과제**
> 1. ⑥의 `MethodHandle[]`를 `invokeExact` 대신 `invoke`로, 그리고 `asType` 없이(정확한 `(Person)String` 타입 그대로) 부르게 바꿔 비용이 어떻게 달라지는지 재 보세요.
> 2. ⑥에 "필드 네 개를 한 번에 읽는 `static final` 핸들 하나"(`MethodHandles.filterReturnValue`·`foldArguments`로 조합)를 추가해, 조합된 핸들도 상수면 직접 호출만큼 빠른지 확인해 보세요.
> 3. `Vault`에 `static MethodHandles.Lookup lookupFor()`를 두되 `dropLookupMode(PRIVATE)`한 것을 돌려주게 바꾸고, 받은 쪽에서 `secret`을 찾을 수 있는지 보세요.

### 🔬 내부 동작

#### `Field.get`의 속

JDK 18(JEP 416)부터 `Field`의 읽기·쓰기 장치는 `MethodHandles`가 만든 **직접 필드 핸들**이에요. `Field.get(obj)`는 ① `override`(`setAccessible`)가 아니면 호출자 검사, ② 대상 객체 타입 검사, ③ 핸들 호출(필드 타입에 맞춘 `Object` 변환) 순서로 가요. 그래서 상수가 아닌 상황의 `Field.get`(5.2 ns)과 배열 속 `VarHandle.get`(5.2 ns)이 거의 같았어요. 둘 다 결국 "상수가 아닌 핸들을 통한 필드 읽기 + 약간의 검사"예요. `static final Field`라면 JIT이 꽤 많이 접어 줘요(19-02의 `static final` `Method` 1.5 ns와 같은 이치).

#### `asType` 캐시

`invoke`는 호출 지점 타입이 핸들 타입과 다르면 `asType`으로 변환 핸들을 만들어 불러요. 매번 새로 만들면 비싸니 핸들마다 **가장 최근 변환 결과를 하나** 캐시해요(JDK 버전에 따라 조금 더 똑똑해졌어요). 같은 호출 지점에서 늘 같은 모양으로 부르면 캐시가 맞아 거의 공짜고, 한 핸들을 서로 다른 모양으로 번갈아 부르면 캐시가 계속 깨져요. 정확한 타입을 알면 `invokeExact`를 쓰고, 공용 핸들은 미리 `asType`해서 원하는 모양으로 저장해 두는 게 정석이에요(⑥의 `asType(methodType(Object.class, Object.class))`).

#### 호출자 민감 메서드와 `Lookup`

`MethodHandles.lookup()`, `Class.forName(String)`, `Method.invoke`처럼 **누가 불렀는지에 따라 결과가 달라지는** 메서드를 호출자 민감(caller-sensitive) 메서드라고 해요. JDK는 이런 메서드를 `@CallerSensitive`로 표시하고 스택에서 호출자를 찾아요. 이걸 핸들로 바꾸면 "누가 부르는가"가 모호해지니, 핸들을 만든 `Lookup`의 클래스를 호출자로 **고정**해요. 그래서 `lookup().findStatic(Class.class, "forName", …)`으로 만든 핸들은 누가 부르든 그 `Lookup` 클래스의 로더로 클래스를 찾아요. 이렇게 호출자를 고정하는 일은 위험하니, `ORIGINAL` 권한이 있는 `Lookup`만 할 수 있어요. 없으면 `Attempt to lookup caller-sensitive method using restricted lookup object`로 거부돼요(JDK 25 소스 `findBoundCallerLookup`). 권한이 핸들에 묶여 다니는 원리와 같은 이야기예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 7 | `java.lang.invoke`: `MethodHandle`·`MethodType`·`Lookup`·`MethodHandleProxies`, `invokedynamic` | JSR 292 |
| 8 | `LambdaMetafactory`로 람다 구현, `Lookup.revealDirect` | JSR 335 |
| 9 | `VarHandle`(필드·배열·바이트 배열 보기), `privateLookupIn`, `dropLookupMode`, `Lookup.UNCONDITIONAL`, 조합기 추가(루프·`tryFinally`) | JEP 193, JEP 274 |
| 15 | `Lookup.defineHiddenClass` — 숨은 클래스 | JEP 371 |
| 16 | `VarHandle.withInvokeExactBehavior`, `Lookup.ORIGINAL` | |
| 18 | 리플렉션(`Method`·`Field`·`Constructor`)을 메서드 핸들로 재구현 | JEP 416 |
| 22 | `MethodHandleProxies.asInterfaceInstance`를 숨은 클래스로 재구현 / 힙 `byte[]` 보기의 정렬 보장 명세 삭제 / FFM API 정식(메모리 세그먼트 접근도 `VarHandle`) | JDK-8312331, JDK-8318966, JEP 454 |

### 🔁 다른 언어로 치면

- **C#**: `MethodInfo.CreateDelegate`로 메서드를 강타입 대리자로 바꾸면 리플렉션 `Invoke`보다 훨씬 빨라요. 자바의 `LambdaMetafactory`와 같은 발상이에요. 식 트리(`Expression.Compile`)로 접근자 코드를 실행 중에 만드는 것은 19-07의 코드 생성에 해당해요.
- **C/C++**: 함수 포인터가 핸들에 가장 가까워요. 다만 타입 검사도 권한 개념도 없고, 잘못된 포인터를 부르면 그냥 터져요. 핸들은 타입(`MethodType`)과 권한(`Lookup`)이 붙은 안전한 함수 포인터예요.
- **Kotlin**: `::함수` 참조가 `KFunction` 객체가 되고, JVM에선 대개 `invokedynamic`(람다와 같은 길)로 컴파일돼요.
- **JavaScript**: 함수가 원래 값이라 핸들이 필요 없어요. 대신 `private`(`#field`)은 언어가 막아서 리플렉션으로도 못 열어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "MethodHandle은 리플렉션보다 늘 수십 배 빠르다"
> **사실**: `static final`일 때만 직접 호출과 같아요(1.07 ns). 배열에 든 핸들(3.5 ns)은 `Field.get`(5.2 ns)과 1.5배 차이였어요(실측, JDK 18 이후).

> [!bug] 🙅 흔한 오해: "핸들도 부를 때 권한을 검사하니까 넘겨도 안전하다"
> **사실**: 검사는 만들 때 한 번이에요. 받은 쪽은 검사 없이 불러요(실측 `Vault`가 건넨 핸들 1001). 핸들과 `Lookup`은 권한 그 자체라 넘기는 범위를 신중히 정해야 해요.

> [!bug] 🙅 흔한 오해: "`VarHandle`로 리플렉션처럼 `final`도 바꿀 수 있다"
> **사실**: `final` 필드의 `VarHandle`은 쓰기 모드를 지원하지 않아요(`UnsupportedOperationException`, 실측).

### 🏭 20년차 실무 노트

- **핸들은 `static final`에 두는 게 기본이에요.** 클래스마다 한 번 찾아 `static final`로 들고 있으면 직접 호출과 같아요. 동시성 코드의 `VarHandle`(14-10)이 늘 `private static final VarHandle X`로 쓰이는 이유예요.
- **`invokeExact`의 캐스트는 코드 리뷰 항목이에요.** `(String) h.invokeExact(…)`와 `(Object) h.invokeExact(…)`는 다른 호출이에요. 테스트에선 우연히 통과하던 코드가 리팩터링으로 반환을 변수에 담는 순간 WMTE가 나기도 해요. 성능이 중요하지 않은 곳이면 `invoke`가 덜 위험해요.
- **라이브러리가 사용자 클래스의 비공개 멤버를 다뤄야 하면 `Lookup`을 받으세요.** `opens`를 모듈 전체에 거는 것보다 범위가 좁고, 사용자가 명시적으로 권한을 주는 모양이 돼요.
- **바이너리 프로토콜 파싱엔 `byteArrayViewVarHandle`이 깔끔해요.** 단 원자적 모드는 안 되니(실측), 공유 메모리를 다룬다면 FFM `MemorySegment`로 가세요.

> [!danger] 🔥 실무 사고 — 핸들 하나로 내부 API가 열려 버렸어요
> **증상**: 보안 점검에서 "플러그인이 결제 모듈의 내부 메서드 `forceApprove(orderId)`를 호출할 수 있다"는 지적이 나왔어요. 그 메서드는 `private`이었고 플러그인 쪽엔 `--add-opens`도 없었어요.
> **원인**: 결제 모듈이 플러그인 확장 지점에 "편의상" 자기 `MethodHandles.lookup()`을 넘겨주고 있었어요. 플러그인이 "결제 완료 이벤트를 위한 콜백 메서드를 찾을 때" 쓰라는 의도였죠. 그런데 그 `Lookup`은 결제 클래스의 **전체 권한**(`PRIVATE` 포함)을 담고 있어서, 플러그인이 `findVirtual(…, "forceApprove", …)`로 핸들을 만들 수 있었어요(2절 실측: 건네받은 `Lookup`으로 `secret` 호출 1002).
> **해결**: 확장 지점에서 `Lookup`을 없애고 필요한 콜백만 인터페이스로 노출했어요. 꼭 `Lookup`이 필요한 곳은 `dropLookupMode(PRIVATE)`(실측: `private` 찾기 거부)로 줄인 것을 넘기고, 넘기는 곳을 코드 검색 규칙으로 막았어요.
> **교훈**: `Lookup`과 핸들은 "권한 증서"예요. 넘기는 순간 그 권한을 위임한 거예요. 넘길 땐 최소 권한으로 줄여서 넘기세요.

### 🎤 면접 포인트

> [!question]- Q. 리플렉션과 MethodHandle의 차이를 설명해 주세요.
> **답변 뼈대**: 둘 다 실행 중에 메서드·필드를 다루지만, 첫째로 접근 검사 시점이 다릅니다. 리플렉션은 `invoke`할 때마다 호출자를 검사하고 `setAccessible`로 끌 수 있고, 메서드 핸들은 `Lookup`으로 핸들을 만들 때 한 번 검사합니다. 만들어진 핸들은 권한 그 자체라 누가 불러도 동작합니다. 둘째로 타입이 있습니다. 핸들은 `MethodType`을 갖고 `invokeExact`는 호출 지점 타입이 정확해야 하며, 시그니처 다형성 덕분에 박싱·배열 없이 부를 수 있습니다. 셋째로 예외를 `InvocationTargetException`으로 포장하지 않습니다. 넷째로 `static final` 핸들은 JIT이 대상까지 인라인해 직접 호출과 같은 속도가 납니다. 다만 JDK 18부터 리플렉션도 내부적으로 핸들을 써서, 핸들을 컬렉션에 담아 쓰는 상황에선 차이가 1.5배 정도로 작습니다. 필드 쪽은 `VarHandle`이 `Field`를 대신하며 CAS·메모리 순서 연산을 주고, `final` 필드엔 쓰기를 허용하지 않습니다.
> **꼬리 질문** → "그럼 프레임워크는 언제 핸들을 쓰고 언제 코드 생성을 하나요?" → 호출 대상이 클래스 로딩 시점에 정해져 `static final`이나 상수 호출 지점(`invokedynamic`)에 묶을 수 있으면 핸들로 충분합니다. 많은 클래스·필드를 일반 루프로 다뤄야 하고 직접 호출 속도가 필요하면 클래스마다 접근 코드를 생성(실행 중 바이트코드 생성, 또는 컴파일 시간 어노테이션 프로세서)합니다.

### 🔗 근거

- 실행 확인(2026-12-30, JDK 25.0.5.1): `FindTable.java`(3절의 찾기 메서드별 핸들 타입과 잘못 찾았을 때의 예외, 기본 두 번 + `-Xint` 동일)
- 실행 확인(JDK 25.0.4.1, 리눅스 6.18 x86_64): `HandleLab.java`(① 리플렉션·핸들의 `IllegalAccessException` 문구, 건네받은 핸들·`Lookup`, `lookupModes` 비트, `privateLookupIn`·`dropLookupMode`·`publicLookup`, ② 예외 전파와 WMTE 문구 5가지, ③ `final` 필드의 `Field`·`VarHandle`·`unreflectSetter`, ④ `VarHandle` 모드 타입·exact 동작·`byte[]` 보기와 범위·정렬·원자 모드 미지원, ⑤ `MethodHandleProxies`·`LambdaMetafactory` 클래스, ⑥ 비용 세 번 실행 범위), 다이렉트·힙 `ByteBuffer` 보기의 `getVolatile` 비교, 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- `java.lang.invoke` API 문서(JDK 25: `MethodHandles.Lookup`의 모드 설명, `MethodHandle.asType`, `VarHandle` 접근 모드, `byteArrayViewVarHandle`), JEP 193·274·371·416·454
- [JDK-8312331](https://bugs.openjdk.org/browse/JDK-8312331)(22 `MethodHandleProxies` 재구현 릴리스 노트), [JDK-8318966](https://bugs.openjdk.org/browse/JDK-8318966)(힙 메모리 정렬 보장 명세 수정)
