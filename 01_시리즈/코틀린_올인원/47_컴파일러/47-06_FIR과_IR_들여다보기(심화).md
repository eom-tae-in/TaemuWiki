---
id: "47-06"
title: FIR과 IR 들여다보기 (심화)
part: "[[47-00_컴파일러_지도]]"
type: deep-dive
level: 3
scope: implementation
platforms: [jvm]
stability: stable
prereq:
  - "[[47-01_컴파일러_단계_개요]]"
  - "[[40-10_JVM_백엔드_코드_생성(심화)]]"
related:
  - "[[47-05_언어_명세_읽기]]"
  - "[[22-06_메타프로그래밍_지도]]"
  - "[[47-02_K2_컴파일러와_마이그레이션]]"
aliases: [FIR, 프런트엔드 중간 표현, IR 덤프, ForLoopsLowering, CompilerPluginRegistrar, IrGenerationExtension]
examples:
  - _examples/compiler-lab/src/main/kotlin/compilerlab/stages/NameTag.kt
  - _examples/compiler-lab/src/main/kotlin/compilerlab/stages/LastNumber.kt
  - _examples/compiler-lab/src/main/kotlin/compilerlab/RunCompiler.kt
  - _examples/compiler-lab/src/main/kotlin/compilerlab/peek/PeekPlugin.kt
  - _examples/compiler-lab/src/test/kotlin/compilerlab/StagesTest.kt
sources:
  - kotlin-repo:fir-basics
  - kotlin-docs:custom-compiler-plugins
  - kotlin-spec:statements
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/compiler]
---

# 47-06. FIR과 IR 들여다보기 (심화) — 같은 뜻이 네 번 옷을 갈아입어요

> **한 줄 요약**: 컴파일러가 들고 있는 나무를 글로 찍으면, 편한 문법이 **어느 단계에서 무엇으로 풀리는지** 눈으로 볼 수 있어요. 뜻은 앞에서 정해지고, 뒤에서는 빠른 모양을 골라요.

![[47-06_shapes.svg]]

- FIR은 **우리가 쓴 문법에 가까운** 나무이고, 이름과 타입이 모두 정해져 있어요.
- IR은 **몇 가지 기본 모양만 쓰는** 나무라서 바꾸기 쉬워요.
- 로어링은 뜻을 지키면서 모양만 바꿔요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[47-01_컴파일러_단계_개요|단계 개요]]는 단계의 이름을, [[40-10_JVM_백엔드_코드_생성(심화)|JVM 백엔드]]는 마지막 결과를 봤어요.
> **이 노트**는 그 사이를 직접 찍어서 이어 붙여요.
> **다음**은 이 파트를 한 번에 떠올리는 [[47-99_컴파일러_복습|복습]]이에요.
>
> 이 노트의 목표
> 1. FIR과 IR의 차이를 같은 코드의 출력으로 설명할 수 있어요.
> 2. 로어링 하나의 앞뒤를 견줘 무엇이 바뀌었는지 말할 수 있어요.
> 3. 컴파일러 옵션으로 원하는 단계의 IR을 파일로 뽑을 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 3

> **분석 대상**: Kotlin 2.5.0의 JVM 컴파일러, `-jvm-target 21`

## 1. 무엇을 확인하나

두 가지를 확인해요.

- 명세는 `a?.c`가 어떤 `when`과 같다고 적었어요. **정말 컴파일러 안에 그 `when`이 있을까요?**
- `for (number in 1..last)`는 [[18-03_Iterator와_for_루프의_동작|반복자를 만들어 도는 것]]이라고 배웠어요. 그런데 바이트코드에는 반복자가 없었어요. **언제 사라졌을까요?**

**코드: 첫째 물음에 쓸 함수예요.**

```kotlin title="NameTag.kt" snippet="_examples/compiler-lab/src/main/kotlin/compilerlab/stages/NameTag.kt#name-of"
class Guest(val name: String)

fun nameOf(guest: Guest?) = guest?.name ?: "손님"
```

**코드: 둘째 물음에 쓸 함수예요.**

```kotlin title="NameTag.kt" snippet="_examples/compiler-lab/src/main/kotlin/compilerlab/stages/NameTag.kt#count-to"
fun countTo(last: Int) {
    for (number in 1..last) println(number)
}
```

## 2. 확인하는 방법

방법이 단계마다 달라요.

| 보고 싶은 것 | 방법 |
|---|---|
| FIR | 컴파일러 플러그인으로 찍어요. 전용 옵션이 없어요 |
| 로어링 앞의 IR | 같은 플러그인으로 찍어요 |
| 로어링 하나의 앞뒤 | `-Xphases-to-dump-before`, `-Xphases-to-dump-after` |
| 바이트코드 | `javap -c -p` |

![[47-06_plugin.svg]]

플러그인이라고 하면 어려워 보이지만, 우리는 읽기만 할 거라 짧아요. FIR은 **검사기**를 하나 더하는 자리에서 찍어요. 검사기는 뜻이 다 정해진 뒤에 불려요.

**코드: 파일 하나의 FIR을 받아 그대로 찍어요.**

```kotlin title="PeekPlugin.kt" snippet="_examples/compiler-lab/src/main/kotlin/compilerlab/peek/PeekPlugin.kt#fir"
object PrintFir : FirFileChecker(MppCheckerKind.Common) {
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: FirFile) {
        println("== FIR\n" + FirRenderer().renderElementAsString(declaration))
    }
}
```

**코드: IR은 전용 자리가 따로 있어요. 코틀린 비슷한 글로 찍어 줘요.**

```kotlin title="PeekPlugin.kt" snippet="_examples/compiler-lab/src/main/kotlin/compilerlab/peek/PeekPlugin.kt#ir"
object PrintIr : IrGenerationExtension {
    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        moduleFragment.files.forEach { println("== IR\n" + it.dumpKotlinLike()) }
    }
}
```

**코드: 두 가지를 컴파일러에 등록해요.**

```kotlin title="PeekPlugin.kt" snippet="_examples/compiler-lab/src/main/kotlin/compilerlab/peek/PeekPlugin.kt#register"
class PeekRegistrar : CompilerPluginRegistrar() {
    override val pluginId = "compilerlab.peek"
    override val supportsK2 = true

    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        FirExtensionRegistrarAdapter.registerExtension(object : FirExtensionRegistrar() {
            override fun ExtensionRegistrarContext.configurePlugin() { +::PeekFir }
        })
        IrGenerationExtension.registerExtension(PrintIr)
    }
}
```

컴파일러도 결국 프로그램이라, 함수처럼 부를 수 있어요. 예제는 컴파일러를 불러서 위의 플러그인을 `-Xplugin`으로 넘겨요.

**명령: 저장소의 `_examples`에서 두 함수의 모양을 모두 찍어요.**

```bash
./gradlew -q :compiler-lab:run
```

## 3. 결과 읽기

### 안전한 호출과 엘비스

**결과: FIR이에요. `R|…|`은 "이름을 찾았다"는 표시예요. 패키지 이름은 줄였어요.**

```text fragment
public final fun nameOf(guest: R|Guest?|): R|kotlin/String| {
    ^nameOf R|<local>/guest|?.{ $subj$.R|/Guest.name| } ?: String(손님)
}
```

`guest`는 지역 변수로, `name`은 `Guest.name`으로 정해졌어요. `?.`와 `?:`는 우리가 쓴 그대로예요. **FIR은 아직 코틀린이에요.**

**결과: IR이에요. 특별한 기호가 없어지고 `when`과 임시 변수만 남았어요.**

```text fragment
val tmp1_elvis_lhs: String? = { // BLOCK
  val tmp0_safe_receiver: Guest? = guest
  when { EQEQ(arg0 = tmp0_safe_receiver, arg1 = null) -> null
         else -> tmp0_safe_receiver /*as Guest */.<get-name>() }
}
when { EQEQ(arg0 = tmp1_elvis_lhs, arg1 = null) -> "손님"
       else -> tmp1_elvis_lhs }
```

첫 물음의 답이에요. 명세가 적은 풀이가 **그 모양 그대로** 들어 있어요. `/*as Guest */`는 [[11-04_스마트_캐스트|스마트 캐스트]]의 흔적이에요. `null`이 아닌 갈래에서만 붙어요.

이대로 바이트코드로 옮기면 어떨까요? `guest`가 `null`이면 `null`을 임시 변수에 담았다가, 그것이 또 `null`인지 물어요. 같은 것을 두 번 묻는 셈이에요.

**결과: 로어링이 끝난 IR이에요. `when` 하나로 접혔어요. 읽기 쉽게 줄여 적었어요.**

```text fragment
WHEN origin=FOLDED_ELVIS
  if: (guest != null) && { tmp1 = guest.name; tmp1 != null }  then: tmp1
  if: true                                                     then: "손님"
```

`FOLDED_ELVIS`라는 표시가 "엘비스를 접었다"는 뜻이에요. 그 결과가 바이트코드에서는 이렇게 돼요.

**결과: `nameOf`의 바이트코드예요.**

```text fragment
0: aload_0
1: dup
2: ifnull        12
5: invokevirtual Guest.getName
8: dup
9: ifnonnull     15
12: pop
13: ldc 손님
```

`null`을 묻는 명령이 둘뿐이에요. 하나는 `guest`를, 하나는 `name`을 물어요. 남은 한 줄은 `15: areturn`이에요.

### 숫자를 세는 for

![[47-06_loop.svg]]

**결과: 로어링 앞의 IR이에요. 명세의 풀이처럼 반복자를 써요.**

```text fragment
val <iterator>: IntIterator = 1.rangeTo(other = last).iterator()
while (<iterator>.hasNext()) { // BLOCK
  val number: Int = <iterator>.next()
  println(message = number)
}
```

**결과: `ForLoopsLowering` 하나를 지난 뒤예요. 코틀린처럼 풀어 적었어요.**

```text fragment
var inductionVariable = 1
if (inductionVariable <= last) {
  do {
    val number = inductionVariable
    println(number)
    if (number == last) break
    inductionVariable = inductionVariable + 1
  } while (true) }
```

둘째 물음의 답이에요. 범위 객체도 반복자도 여기서 사라졌어요. 98개쯤 되는 단계 가운데 **이름이 `ForLoopsLowering`인 것** 하나가 한 일이에요.

그런데 왜 `while (number <= last)`가 아니라 "끝값과 같으면 멈춘다"일까요? `last`가 가장 큰 `Int`일 때를 생각해 보세요. 1을 더하면 음수로 넘어가서 `<=`가 영원히 참이 돼요.

**코드: 가장 큰 `Int`까지 돌아도 두 번 만에 멈춰요.**

```kotlin title="LastNumber.kt" snippet="_examples/compiler-lab/src/main/kotlin/compilerlab/stages/LastNumber.kt#last-number"
fun lastTwoNumbers(): List<Int> = buildList {
    for (number in Int.MAX_VALUE - 1..Int.MAX_VALUE) add(number)
}
```

로어링은 빠르게만 만드는 일이 아니라, **어떤 값에서도 뜻을 지키는** 일이에요. 마지막에는 `inductionVariable`과 `number`가 변수 하나로 합쳐져서, 바이트코드에는 `iinc` 한 줄만 남아요.

## 4. 언어 의미와의 연결

> [!quote] 📜 명세 — [Statements](https://kotlinlang.org/spec/statements.html)
> `for (x in C)`는 `C.iterator()`를 한 번 부르고, `hasNext()`가 참인 동안 `next()`의 값을 `x`에 담아 몸통을 실행하는 것과 같아요.

명세는 **뜻**을 정해요. 컴파일러는 그 뜻과 결과가 같으면 다른 모양을 골라도 돼요. 숫자 범위는 반복자가 하는 일을 다 알고 있으니 숫자 세기로 바꿀 수 있어요. 내가 만든 `iterator()`라면 무슨 일을 할지 모르니 그대로 불러요.

FIR과 IR이 나뉜 까닭도 여기에 있어요.

| | FIR | IR |
|---|---|---|
| 묻는 것 | 이 코드가 맞나, 무슨 뜻인가 | 어떻게 옮길까 |
| 모양 | 쓴 문법에 가까워요 | 기본 모양 몇 가지뿐이에요 |
| 누가 쓰나 | 오류를 찾는 검사기, IDE | 로어링, 플랫폼별 뒷부분 |
| 좋은 점 | 오류를 쓴 사람의 말로 할 수 있어요 | 바꾸는 규칙이 짧아져요 |

`?:`가 일찍 사라졌다면 "엘비스의 오른쪽은 쓰이지 않아요"라는 경고를 내기 어려웠을 거예요.

## 5. 버전·옵션에 따라 바뀔 수 있는 부분

이 노트의 출력은 거의 다 **바뀔 수 있는 것**이에요.

- 임시 변수의 이름, 단계의 이름과 차례와 개수, `R|…|` 같은 표시는 약속이 아니에요.
- `-Xplugin`과 `-Xphases-to-dump-…`는 `-X` 옵션이에요.
- 플러그인이 쓰는 컴파일러의 API는 릴리스마다 바뀌어요. 이 예제도 코틀린을 올리면 고쳐야 할 수 있어요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [FIR basics](https://github.com/JetBrains/kotlin/blob/master/docs/fir/fir-basics.md)
> FIR은 처음부터 다 채워진 나무가 아니에요. 단계마다 조금씩 채워요. `import`, 상위 타입, 적어 둔 타입, 반환 타입이 없는 함수의 본문, 나머지 본문의 차례예요. 오류를 알리는 일은 맨 뒤의 검사 단계에 모여 있고, 그다음이 IR로 옮기기예요.

**로어링 하나만 뽑는 명령**은 이래요. `ir` 폴더에 앞과 뒤의 파일이 하나씩 생겨요.

```bash
kotlinc NameTag.kt -d out -Xphases-to-dump-before=ForLoopsLowering -Xphases-to-dump-after=ForLoopsLowering -Xdump-directory=ir
```

> [!warning] ⚠️ 함정: 덤프를 보고 코드를 거꾸로 맞춰요
> "`when` 하나로 접히니까 `?:`가 빠르다"처럼 덤프에서 습관을 만들면 다음 버전에서 틀린 말이 돼요. 덤프는 **궁금한 것을 확인하는 데** 쓰고, 빠르기는 [[40-08_JVM_성능_분석과_벤치마크|재서]] 정해요.

## 6. 확인 문제

1. FIR에는 `?:`가 있고 IR에는 없어요. 이 차이가 오류와 경고에 주는 좋은 점은 무엇인가요?
2. `for (item in myBag)`에서 `myBag`은 내가 만든 클래스예요. `ForLoopsLowering`이 이것도 숫자 세기로 바꿀까요?
3. 엘비스를 접지 않고 IR 그대로 옮겼다면, `guest`가 `null`일 때 `null`인지 묻는 일은 몇 번일까요?
4. `for (n in 1..last)`를 `while (n <= last)`로 바꾸면 안 되는 `last`의 값은 무엇인가요?

> [!example]- 🧩 정답과 해설
> 1. 쓴 문법이 남아 있어서 "엘비스 연산자의 오른쪽은 쓰이지 않아요"처럼 우리가 쓴 말로 알려 줄 수 있어요. IR만 있었다면 `when`의 갈래 이야기를 해야 해요.
> 2. 아니에요. 내 `iterator()`가 무엇을 하는지 모르니 그대로 불러요. 숫자 범위나 배열처럼 컴파일러가 잘 아는 것만 바꿔요.
> 3. 두 번이에요. `guest`를 한 번 묻고, 임시 변수에 담긴 `null`을 또 물어요. 접으면 한 번이에요.
> 4. `Int.MAX_VALUE`예요. 1을 더하면 음수가 돼서 멈추지 않아요.

## 7. 핵심 정리

FIR은 뜻이 채워진 코틀린이고, IR은 기본 모양으로 풀어 적은 것이에요. 명세의 풀이는 IR에서 그대로 보이고, 로어링은 같은 뜻의 더 가벼운 모양으로 바꿔요. 덤프는 플러그인과 `-Xphases-to-dump` 옵션으로 뽑아요. 모양은 버전마다 바뀌니 확인하는 데만 써요.

## 이 개념이 쓰이는 코틀린 노트

- [[48-01_코드_생성_방식_비교]] — FIR과 IR에 끼어드는 도구들
- [[47-99_컴파일러_복습]] — 이 파트를 한 번에
