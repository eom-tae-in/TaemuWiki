---
id: "43-05"
title: C 상호운용 (cinterop)
part: "[[43-00_Kotlin_Native_지도]]"
type: concept
level: 3
scope: platform
platforms: [native]
stability: beta
since: "1.3.0"
prereq:
  - "[[43-01_Native_실행_모델]]"
  - "[[43-03_Native_메모리_관리]]"
related:
  - "[[40-04_코틀린에서_자바_호출하기]]"
  - "[[38-01_kotlinx-io_멀티플랫폼_입출력]]"
  - "[[53-04_공개_API에_opt-in_요구하기]]"
aliases: [cinterop, C 라이브러리 부르기, def 파일, CPointer, memScoped, StableRef, staticCFunction, usePinned, platform.posix]
examples:
  - _examples/native-lab/scale/build.gradle.kts
  - _examples/native-lab/scale/src/nativeInterop/cinterop/scale.h
  - _examples/native-lab/scale/src/nativeMain/kotlin/Scale.kt
  - _examples/native-lab/scale/src/nativeMain/kotlin/Main.kt
  - _examples/native-lab/scale/src/nativeTest/kotlin/ScaleTest.kt
sources:
  - kotlin-docs:native-c-interop
  - kotlin-docs:native-definition-file
  - kotlin-docs:native-lib-import-stability
  - kotlin-docs:native-platform-libs
checked_kotlin: "2.5.0"
checked_on: 2026-12-30
status: review
tags: [kotlin/native]
---

# 43-05. C 상호운용 (cinterop) — 저울 회사가 C 파일을 줬어요

> **한 줄 요약**: C의 헤더 파일을 알려 주면 **코틀린 선언을 자동으로** 만들어 줘요. 다만 C에게 빌린 메모리와 포인터는 내가 챙겨야 해요.

![[43-05_bridge.svg]]

- 함수 이름은 C 그대로 보여요. 연결 코드를 손으로 쓰지 않아요.
- 포인터를 만지는 부분은 얇은 코틀린 함수 하나로 감싸요. 나머지 코드는 C를 몰라도 돼요.
- C 라이브러리 가져오기는 2.5.0에서 아직 Beta예요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 코틀린 객체는 [[43-03_Native_메모리_관리|런타임이 치운다]]고 했어요.
> **이 노트**는 런타임이 모르는 메모리, 곧 C의 세계와 만나는 법이에요.
> **다음**은 애플의 언어인 [[43-06_Objective-C·Swift_상호운용|Objective-C와 Swift]]예요.
>
> 이 노트의 목표
> 1. 헤더 파일 하나를 코틀린에서 부를 수 있어요.
> 2. 구조체, 글자, 배열, 콜백을 안전하게 주고받을 수 있어요.
> 3. 메모리를 누가 치우는지 하나하나 말할 수 있어요.
>
> 읽는 시간 약 18분 · 회독 레벨 3

## 1. 왜 필요할까

원두를 다는 전자저울을 샀어요. 회사가 준 것은 `scale.h`라는 C 파일뿐이에요. 자바 라이브러리도, 코틀린 라이브러리도 없어요.

**코드: 저울 회사가 준 선언이에요.**

```c title="scale.h" snippet="_examples/native-lab/scale/src/nativeInterop/cinterop/scale.h#header"
#define SCALE_MAX_GRAMS 5000

typedef struct { int grams; double celsius; } Reading;

/* 성공하면 0이고, 잰 값은 out에 적는다 */
static int scale_read(int slot, Reading *out);

static const char *scale_name(void);

static int scale_total(const int *grams, int count);

/* 잴 때마다 listener를 부른다. owner는 그대로 돌려준다 */
typedef void (*Listener)(int grams, void *owner);
static void scale_watch(int times, Listener listener, void *owner);
```

운영체제의 기능과 오래된 라이브러리는 대부분 이런 모양이에요. C를 부를 수 있으면 세상의 절반이 열려요.

## 2. 직관

외국 회사와 일하는 통역사를 떠올려요.

- 통역사는 상대 회사의 안내문(헤더)을 읽고 우리말 안내문을 만들어 줘요.
- 말은 통하게 됐지만 일하는 관습은 그대로예요. 상대는 "빌려 간 접시는 직접 돌려주세요"라고 해요.
- 그래서 창구 직원 한 명만 그 관습을 익히고, 다른 직원은 창구에만 부탁해요.

> [!tip] 🧩 비유가 깨지는 지점
> 사람은 접시를 잊으면 전화가 와요. C는 아무 말도 안 해요. 안 돌려준 메모리는 조용히 쌓이고, 돌려준 뒤에 또 쓰면 이상한 값이 나와요.

## 3. 정확한 정의

**cinterop**은 C 헤더를 읽어 코틀린 선언이 담긴 klib을 만드는 도구예요. 무엇을 읽을지는 `.def` 파일에 적어요.

**코드: 세 줄이면 돼요.**

```properties fragment
headers = scale.h
headerFilter = scale.h
package = scale
```

- `headers`: 읽을 파일이에요.
- `headerFilter`: 그 파일이 끌고 오는 다른 헤더는 빼라는 뜻이에요. 안 적으면 시스템 헤더까지 다 들어와요.
- `package`: 코틀린에서 부를 패키지 이름이에요.

이미 빌드된 라이브러리라면 `linkerOpts`나 `staticLibraries`로 어디 있는지도 적어요. 이 저울은 함수의 몸까지 헤더에 있어서 필요 없었어요.

> [!warning] 🅱️ 베타 · Kotlin 2.5.0 — [C 라이브러리 가져오기의 안정성](https://kotlinlang.org/docs/native-lib-import-stability.html)
> 코틀린, 라이브러리, Xcode의 버전이 바뀌면 만들어지는 선언도 바뀔 수 있어요. 그래서 C 함수를 부르는 코드에는 `@ExperimentalForeignApi`를 켜는 표시가 필요해요.

## 4. 가장 작은 예제

**코드: 빌드에 저울을 하나 등록해요.**

```kotlin title="build.gradle.kts" snippet="_examples/native-lab/scale/build.gradle.kts#cinterop"
compilations.getByName("main").cinterops.create("scale") {
    includeDirs("src/nativeInterop/cinterop")
}
```

**코드: C 함수를 부르고, 코틀린다운 모양으로 바꿔 돌려줘요.**

```kotlin title="Scale.kt" snippet="_examples/native-lab/scale/src/nativeMain/kotlin/Scale.kt#read"
class Weight(val grams: Int, val celsius: Double)

/** 칸이 없으면 null. C의 숫자 약속은 여기서 끝난다 */
fun weigh(slot: Int): Weight? = memScoped {
    val out = alloc<Reading>()
    if (scale_read(slot, out.ptr) != 0) return null
    Weight(out.grams, out.celsius)
}
```

- C의 관습은 "성공하면 0, 값은 네가 준 칸에"예요.
- 코틀린의 관습은 "없으면 `null`"이에요. `weigh`가 둘 사이를 바꿔 줘요.

**코드: 쓰는 쪽에는 포인터가 하나도 없어요.**

```kotlin title="Main.kt" snippet="_examples/native-lab/scale/src/nativeMain/kotlin/Main.kt#main"
fun main() {
    val weight = weigh(slot = 1)
    println("${scaleName()}, 최대 ${SCALE_MAX_GRAMS}g")
    println("둘째 칸 ${weight?.grams}g, ${weight?.celsius}도")
    println("없는 칸 ${weigh(slot = 9)}")
    println("세 잔 ${totalGrams(intArrayOf(18, 19, 18))}g")
    println("지켜본 값 ${watch(times = 3)}")
}
```

**결과: C가 잰 값이 코틀린으로 왔어요.**

```text title="scale.kexe"
저울 A-2, 최대 5000g
둘째 칸 250g, 23.5도
없는 칸 null
세 잔 55g
지켜본 값 [18, 19, 20]
```

## 5. 실행 과정 따라가기

`weigh` 안에서 메모리가 언제 생기고 사라지는지 봐요.

![[43-05_scope.svg]]

`memScoped`는 "이 블록 안에서 빌린 것은 나갈 때 모두 돌려준다"는 약속이에요. 중간에 `return`해도, 예외가 나도 지켜져요. 그래서 블록 밖으로는 코틀린 객체만 들고 나가요.

> [!warning] ⚠️ 함정: 돌려준 칸을 다시 읽으면 우연히 맞아요
> 빌린 `IntVar`를 블록 밖으로 들고 나와 읽어 봤더니 넣어 둔 250이 그대로 나왔어요. 오류가 없어서 맞는 코드처럼 보여요. 그 자리는 이미 남의 것이라, 다음 날에는 다른 값이 나올 수 있어요.

## 6. 내부에서는

C의 것이 코틀린에서 어떻게 보이는지 짝지으면 이래요.

![[43-05_types.svg]]

**글자**는 `toKString()`으로 코틀린 문자열을 새로 만들어요. C 쪽 글자가 사라져도 괜찮아요.

**코드: C의 글자가 없을 수도 있어서 물음표가 붙어요.**

```kotlin title="Scale.kt" snippet="_examples/native-lab/scale/src/nativeMain/kotlin/Scale.kt#string"
fun scaleName(): String = scale_name()?.toKString() ?: "이름 없음"
```

**배열**은 `refTo(0)`으로 첫 칸의 주소를 건네요. C가 읽는 동안 배열이 움직이지 않게 붙잡아 두는데, 이것을 **고정(pinning)이라고** 해요.

**코드: 빈 배열은 첫 칸이 없어서 먼저 걸러요.**

```kotlin title="Scale.kt" snippet="_examples/native-lab/scale/src/nativeMain/kotlin/Scale.kt#array"
fun totalGrams(shots: IntArray): Int =
    if (shots.isEmpty()) 0 else scale_total(shots.refTo(0), shots.size)
```

빈 배열에 `refTo(0)`을 부르면 `ArrayIndexOutOfBoundsException`이 나요. 여러 번 불러야 하거나 주소를 오래 들고 있어야 하면 `usePinned { }` 블록을 써요.

**콜백**은 가장 까다로워요. C에 넘기는 함수는 바깥 변수를 기억할 수 없어요.

![[43-05_ticket.svg]]

**코드: 목록 대신 번호표를 맡겼다가, 콜백에서 되찾아요.**

```kotlin title="Scale.kt" snippet="_examples/native-lab/scale/src/nativeMain/kotlin/Scale.kt#callback"
fun watch(times: Int): List<Int> {
    val seen = mutableListOf<Int>()
    val owner = StableRef.create(seen)
    scale_watch(times, staticCFunction { grams, back ->
        back!!.asStableRef<MutableList<Int>>().get().add(grams)
    }, owner.asCPointer())
    owner.dispose()
    return seen
}
```

C 라이브러리는 대개 `void *` 칸을 하나 줘요. "네 물건을 맡기면 콜백 때 그대로 돌려주겠다"는 자리예요. `StableRef`가 그 칸에 넣을 번호표예요.

## 7. 다른 개념과의 관계

- **플랫폼 라이브러리**: 운영체제의 C 함수는 코틀린이 미리 만들어 뒀어요. `.def` 없이 `import platform.posix.…`로 바로 써요.

**코드: 홈 폴더의 위치를 운영체제에 물어요.**

```kotlin title="Main.kt" snippet="_examples/native-lab/scale/src/nativeMain/kotlin/Main.kt#posix"
fun home(): String = getenv("HOME")?.toKString() ?: "모름"
```

- **[[40-04_코틀린에서_자바_호출하기|자바 부르기]]**: 자바의 객체는 같은 GC가 치워요. C는 메모리의 주인이 달라서 할 일이 늘어요.
- **[[38-01_kotlinx-io_멀티플랫폼_입출력|kotlinx-io]]**: 파일을 읽는 일이라면 POSIX를 직접 부르기 전에 이런 라이브러리부터 봐요.

## 8. 실전 판단 기준과 대안

![[43-05_who-frees.svg]]

| 하려는 것 | 쓸 것 |
|---|---|
| 잠깐 쓸 칸 하나 | `memScoped { alloc<T>() }` |
| 블록보다 오래 쓸 칸 | `nativeHeap.alloc`과 `nativeHeap.free` |
| 배열을 한 번 건네기 | `refTo(0)` |
| 배열의 주소를 여러 번 쓰기 | `usePinned { it.addressOf(0) }` |
| 코틀린 객체를 맡기기 | `StableRef`와 `dispose()` |
| 매크로 함수 부르기 | `.def`의 `---` 아래에 C 함수로 감싸기 |

C를 부르기 전에 물어요. **멀티플랫폼 라이브러리가 이미 있나요?** 있으면 그쪽이 편해요. 남이 이미 이 표를 다 챙겨 뒀어요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "코틀린이니까 C의 메모리도 GC가 치운다."** 런타임은 C가 만든 메모리를 몰라요. 만든 쪽의 설명서대로 돌려줘요.

**오해 2 — "콜백에서도 람다답게 바깥 변수를 쓰면 된다."** 컴파일러가 막아요.

**결과: 번호표 없이 목록을 직접 쓰려고 했을 때예요.**

```text title="kotlinc-native의 오류"
error: kotlinx.cinterop.staticCFunction must take an unbound, non-capturing
function or lambda, but captures at:
    a.kt:3:84: seen
```

C의 함수 포인터에는 주소 하나만 들어가요. 기억한 변수까지 담을 자리가 없어요.

**오해 3 — "`@OptIn`이 뜨면 못 쓰는 기능이다."** 바뀔 수 있다는 것을 알고 쓰겠다는 표시예요. 감싼 함수가 있는 파일에만 붙이면 앱 전체로 퍼지지 않아요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 작은 함수를 수백만 번 넘나들기보다 배열을 한 번에 건네는 편이 나아요.
- **안전성**: 콜백 안에서 예외가 새어 나가지 않게 막아요. C에는 코틀린의 예외를 받을 자리가 없어요.
- **유지보수**: C를 부르는 코드를 파일 하나에 모아요. 라이브러리가 바뀌어도 고칠 곳이 거기뿐이에요.

## 11. 확인 문제

1. `weigh`가 `Weight` 대신 `Reading`을 그대로 돌려주면 무엇이 잘못될까요?
2. `watch`에서 `owner.dispose()`를 빼먹었어요. 어떤 일이 생길까요?
3. C 함수가 "돌려준 글자는 `scale_free`로 지워 주세요"라고 해요. `toKString()`만 하면 될까요?
4. 헤더를 읽었더니 쓰지도 않는 시스템 함수가 수천 개 생겼어요. 무엇을 적을까요?

> [!example]- 🧩 정답과 해설
> 1. `memScoped`가 끝나며 그 칸을 돌려줘요. 받은 쪽은 이미 남의 것이 된 자리를 읽어요.
> 2. 번호표가 목록을 계속 붙잡아요. 부를 때마다 목록이 하나씩 새어요.
> 3. 글자를 옮긴 뒤 원래 것을 `scale_free`로 돌려줘야 해요. `toKString()`은 복사만 해요.
> 4. `.def`의 `headerFilter`에 필요한 헤더만 적어요.

## 12. 핵심 정리

cinterop은 `.def`에 적은 C 헤더를 읽어 코틀린 선언을 만들어요. 포인터와 숫자 약속은 얇은 함수 하나로 감싸고, 밖에는 코틀린 타입만 내보내요. 잠깐 쓸 메모리는 `memScoped`에서 빌리고, 블록 밖으로는 값을 옮겨 담아 나가요. 콜백에 내 객체가 필요하면 `StableRef`로 맡기고 다 쓰면 `dispose()`해요. GC가 치우는 것은 코틀린 객체뿐이에요.

> [!note]- 🔎 이 노트에서 확인한 방법
> 저울 헤더는 이 책이 지어낸 것이고, M1 맥에서 2.5.0으로 빌드해 테스트 여섯 개를 통과했어요. 오류 문장은 일부러 틀린 코드를 컴파일해 얻었고, 줄은 폭에 맞춰 나눴어요. 이미 빌드된 라이브러리를 잇는 `linkerOpts`와 `staticLibraries`는 공식 문서로만 확인했어요.

## 이 개념이 쓰이는 코틀린 노트

- [[43-07_Native_최종_바이너리]] — 거꾸로 C에게 코틀린을 건네기
- [[43-99_Kotlin_Native_복습]] — 파일을 읽는 프로그램
- [[38-02_atomicfu_라이브러리]] — C 없이 푸는 동시성
