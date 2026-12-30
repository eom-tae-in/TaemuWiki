---
id: "43-08"
title: Native 디버깅과 프로파일링
part: "[[43-00_Kotlin_Native_지도]]"
type: concept
level: 3
scope: platform
platforms: [native]
stability: stable
since: "1.9.0"
prereq:
  - "[[43-07_Native_최종_바이너리]]"
  - "[[50-01_디버거_기초]]"
related:
  - "[[43-03_Native_메모리_관리]]"
  - "[[57-02_운영_환경_진단]]"
  - "[[40-08_JVM_성능_분석과_벤치마크]]"
aliases: [lldb, 심볼리케이션, symbolication, atos, konan_lldb, Instruments, 네이티브 크래시]
examples:
  - _examples/native-lab/crash/src/nativeMain/kotlin/Main.kt
  - _examples/native-lab/memory/build.gradle.kts
sources:
  - kotlin-docs:native-debugging
  - kotlin-docs:native-memory-manager
  - kotlin-docs:native-improving-compilation-time
checked_kotlin: "2.5.0"
checked_on: 2026-12-30
status: review
tags: [kotlin/native]
---

# 43-08. Native 디버깅과 프로파일링 — 주소만 남은 사고 기록 읽기

> **한 줄 요약**: 배포용 파일이 죽으면 **함수 이름과 주소만** 남아요. 그 빌드의 `dSYM`이 있으면 줄 번호로 되돌릴 수 있어요.

![[43-08_two-builds.svg]]

- 개발용 빌드는 줄 번호가 바로 나와요. 먼저 여기서 다시 일어나는지 봐요.
- 배포용 기록은 `dSYM`이 열쇠예요. 다시 빌드한 것으로는 못 열어요.
- 도구는 애플과 C의 것을 그대로 써요. `lldb`, `atos`, Instruments예요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 배포용을 만들 때 [[43-07_Native_최종_바이너리|dSYM을 보관하라]]고 했어요.
> **이 노트**에서 그 까닭을 봐요. 죽은 기록을 읽고, 멈춰 세워 값을 봐요.
> **다음**은 이 파트를 [[43-99_Kotlin_Native_복습|한 번에 복습]]해요.
>
> 이 노트의 목표
> 1. 배포용의 기록을 소스의 줄 번호로 되돌릴 수 있어요.
> 2. `lldb`로 멈추고 코틀린 값을 읽을 수 있어요.
> 3. 증상을 보고 도구를 고를 수 있어요.
>
> 읽는 시간 약 14분 · 회독 레벨 3

## 1. 왜 필요할까

매장에서 쓰는 도구가 꺼졌다며 점장님이 이런 글을 보내 왔어요.

**결과: 배포용 빌드가 남긴 전부예요. 주소는 줄였어요.**

```text title="crash.kexe, 배포용"
7번에 라떼
Uncaught Kotlin exception: kotlin.IllegalStateException: 모카: 자리가 없어요
    at 0   crash.kexe   0x1021d20b7   kfun:#main(){} + 1995
    at 1   crash.kexe   0x1021e74a3   Init_and_run_start + 535
```

무슨 일인지는 알겠어요. 그런데 어디일까요? `main`에서 났다고만 하고 줄 번호가 없어요. JVM이라면 `Main.kt:5`가 바로 나왔을 거예요.

## 2. 직관

택배 상자의 송장 번호를 떠올려요.

- 상자에는 번호만 적혀 있어요. 번호만 봐서는 무엇이 들었는지 몰라요.
- 보낸 곳의 장부에는 "이 번호는 라떼 원두 두 봉지"라고 적혀 있어요.
- 장부가 없으면 번호는 쓸모가 없어요. 다른 날의 장부를 펴도 맞지 않아요.

> [!tip] 🧩 비유가 깨지는 지점
> 송장은 상자 하나에 번호가 하나예요. 배포용 빌드에서는 함수 여럿이 하나로 합쳐져서, 주소 하나가 함수 네 개를 가리키기도 해요.

## 3. 정확한 정의

- **디버그 정보**: 기계어의 주소와 소스의 줄을 이어 주는 표예요. 형식의 이름은 DWARF예요.
- **`dSYM`**: 그 표를 따로 담은 폴더예요. 애플 타깃의 배포용에는 저절로 생겨요.
- **심볼리케이션(symbolication)**: 주소를 함수 이름과 줄 번호로 되돌리는 일이에요.
- **`lldb`**: 도는 프로그램을 멈춰 세우고 값을 보는 도구예요. Xcode에 들어 있어요.

> [!info] 🍎 플랫폼: Native — [Kotlin/Native 디버깅](https://kotlinlang.org/docs/native-debugging.html)
> 디버그 정보는 DWARF 2 형식이라 디버거는 코틀린을 C처럼 봐요. 멈추기, 한 줄씩 가기, 변수 보기는 돼요. 코틀린 식을 그 자리에서 계산하는 것은 안 돼요.

## 4. 가장 작은 예제

**코드: 자리 번호가 없는 주문이 하나 섞였어요.**

```kotlin title="Main.kt" snippet="_examples/native-lab/crash/src/nativeMain/kotlin/Main.kt#crash"
class Order(val menu: String, val table: Int?)

fun tableOf(order: Order): Int =
    order.table ?: error("${order.menu}: 자리가 없어요")

fun serve(orders: List<Order>) {
    for (order in orders) {
        val table = tableOf(order)
        println("${table}번에 ${order.menu}")
    }
}

fun main() = serve(listOf(Order("라떼", 7), Order("모카", null)))
```

**결과: 개발용 빌드는 줄 번호를 알려 줘요. 주소와 폴더는 뺐어요.**

```text title="crash.kexe, 개발용"
at 4   kfun:#tableOf(Order){}kotlin.Int + 359 (Main.kt:5:20)
at 5   kfun:#serve(kotlin.collections.List<Order>){} + 327 (Main.kt:9:21)
at 6   kfun:#main(){} + 407 (Main.kt:14:14)
```

`kfun:`은 코틀린 함수라는 표시예요. 5번째 줄의 20번째 칸, `error(…)`를 부른 자리예요.

## 5. 실행 과정 따라가기

이제 점장님이 보낸 기록을 되돌려요.

![[43-08_symbolicate.svg]]

**코드: 파일에서 `main`의 시작 주소를 찾고, 거기에 1995를 더해요.**

```bash fragment
nm crash.kexe | grep 'kfun:#main'
atos -i -o crash.kexe.dSYM/Contents/Resources/DWARF/crash.kexe 0x10001a0b6
```

둘째 줄의 주소는 찾은 값에 1995를 더하고 1을 뺀 것이에요. 기록에 남는 것은 "돌아올 자리"라서, 하나를 빼야 부른 자리가 돼요. `-i`는 합쳐진 함수도 풀어 달라는 뜻이에요.

**결과: 사라졌던 함수 셋이 되살아났어요.**

```text title="atos"
<inlined-out:error> (in crash.kexe) (Preconditions.kt:149)
kfun:#tableOf(Order){}kotlin.Int (in crash.kexe) (Main.kt:5)
kfun:#serve(kotlin.collections.List<Order>){} (in crash.kexe) (Main.kt:9)
kfun:#main(){} (in crash.kexe) (Main.kt:14)
```

최적화가 `tableOf`와 `serve`를 `main` 안에 합쳐서 이름이 안 보였던 거예요. 아이폰 앱이라면 Xcode가 이 일을 대신해 줘요. 그래도 짝이 맞는 `dSYM`은 있어야 해요.

## 6. 내부에서는

기록만으로 모자라면 멈춰 세워요.

![[43-08_lldb.svg]]

**결과: 9번 줄에서 멈추고 다음 줄로 간 뒤 변수를 봤어요. 가운데는 줄였어요.**

```text title="lldb crash.kexe"
(lldb) b Main.kt:9
(lldb) run
(lldb) n
(lldb) frame variable
(ObjHeader *) orders = [Order@1e8028, Order@1e8048]
(int) table = 7
(ObjHeader *) order = Order@1e8028
```

`ObjHeader *`는 "코틀린 객체의 주소"예요. 목록과 객체를 읽기 좋게 보려면 코틀린이 준 도우미를 먼저 불러요.

**코드: 버전에 맞는 폴더에 있어요.**

```text fragment
command script import ~/.konan/kotlin-native-prebuilt-macos-aarch64-2.5.0/tools/konan_lldb.py
```

IntelliJ의 멀티플랫폼 플러그인과 Xcode의 버튼도 속으로는 `lldb`를 써요. 버튼이 안 될 때 이 말들을 알면 도움이 돼요.

## 7. 다른 개념과의 관계

![[43-08_questions.svg]]

- **[[43-03_Native_메모리_관리|GC 로그]]**: 메모리가 늘면 로그부터 켜요. 청소 뒤에 남는 수가 계속 자라면 새는 거예요.
- **Instruments**: Xcode에 든 측정 도구예요. 어느 함수가 시간을 쓰는지, 메모리가 어떻게 늘었는지 봐요.
- **[[40-08_JVM_성능_분석과_벤치마크|JVM의 도구]]**: JFR이나 힙 덤프는 여기서 못 써요. 규칙을 담은 공통 코드라면 JVM에서 재는 것도 방법이에요.

GC가 멈춘 때를 Instruments의 시간 줄 위에 함께 그릴 수도 있어요.

**코드: 빌드 파일 옆의 설정이에요.**

```properties title="gradle.properties" fragment
kotlin.native.binary.enableSafepointSignposts=true
```

## 8. 실전 판단 기준과 대안

1. **공통 코드의 버그인가요?** JVM 타깃이 있으면 거기서 먼저 찾아요. 도구가 훨씬 편해요.
2. **개발용에서도 나나요?** 나면 줄 번호와 `lldb`로 끝나요.
3. **배포용에서만 나나요?** `dSYM`으로 자리를 찾고, 순서나 시간에 기대는 코드를 의심해요.
4. **느린가요?** 배포용으로 재요. 개발용은 원래 느려요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`dSYM`을 잃어버리면 같은 커밋으로 다시 만들면 된다."** 주소가 똑같이 나온다는 보장이 없어요. 도구나 옵션이 조금만 달라도 어긋나요. 배포한 날의 것을 보관해요.

**오해 2 — "멈춰서 `expr order.menu`를 치면 값이 나온다."** 이런 답이 와요.

**결과: 디버거가 코틀린을 몰라요.**

```text title="lldb"
error: use of undeclared identifier 'order'
note: Ran expression as 'Objective C++'.
```

변수는 `frame variable`로 봐요. 계산이 필요하면 코드에 `println`을 한 줄 넣는 편이 빨라요.

> [!warning] ⚠️ 함정: 아직 안 정해진 변수에 값이 보여요
> `val table = …` 줄에 멈춘 채 변수를 봤더니 `table = 1`이라고 나왔어요. 그 줄은 아직 안 돌았으니 쓰레기 값이에요. 한 줄 더 간 뒤에 읽어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 개발용 빌드의 측정값으로 결론을 내지 않아요.
- **안전성**: 받지 않은 예외는 프로그램을 끝내고 종료 코드 134를 남겨요. 스크립트에서 이 숫자를 보면 이쪽 사고예요.
- **유지보수**: 배포 스크립트에 "바이너리와 `dSYM`을 같은 이름으로 올리기"를 넣어요. 손으로 하면 언젠가 빠져요.

## 11. 확인 문제

1. 배포용 기록에 `kfun:#main(){} + 1995`만 있어요. 정말 `main`에서 난 오류일까요?
2. 앱 스토어에 올린 지 석 달 된 버전의 기록이 왔어요. 무엇부터 찾을까요?
3. 공통 코드의 할인 계산이 틀려요. 네이티브 디버거를 켜야 할까요?
4. 앱이 점점 느려져요. 배포용에서 GC 로그의 남는 수는 그대로예요. 다음은 무엇일까요?

> [!example]- 🧩 정답과 해설
> 1. 알 수 없어요. 다른 함수가 `main` 안으로 합쳐졌을 수 있어요. `atos -i`로 풀어요.
> 2. 그 버전을 배포할 때 보관한 `dSYM`이에요. 앱의 버전과 짝이 맞아야 해요.
> 3. 먼저 JVM에서 테스트로 다시 일으켜요. 같은 값이 틀리면 거기서 고쳐요.
> 4. 메모리는 아니에요. Instruments로 시간을 쓰는 함수를 찾아요.

## 12. 핵심 정리

개발용 빌드는 줄 번호를 바로 알려 주고, 배포용은 합쳐진 함수의 주소만 남겨요. 배포한 날의 `dSYM`과 `atos -i`로 원래의 함수와 줄을 되찾아요. 멈춰서 볼 때는 `lldb`에 코틀린 도우미를 불러 `frame variable`로 읽어요. 공통 코드의 문제는 JVM에서 먼저 찾는 편이 빨라요.

> [!note]- 🔎 이 노트에서 확인한 방법
> 같은 코드를 개발용과 배포용으로 만들어 일부러 죽이고, `atos`와 `lldb`를 M1 맥의 터미널에서 돌렸어요. Instruments와 `enableSafepointSignposts`는 문서로 확인하고 켜 보지 않았어요. 아이폰의 사고 기록을 Xcode에서 푸는 것도 해 보지 않았어요.

## 이 개념이 쓰이는 코틀린 노트

- [[57-02_운영_환경_진단]] — 운영에서 기록을 모으는 법
- [[50-02_코틀린_스택_트레이스_읽기]] — 기록을 읽는 순서
- [[45-04_멀티플랫폼_테스트]] — 한쪽에서만 틀릴 때
