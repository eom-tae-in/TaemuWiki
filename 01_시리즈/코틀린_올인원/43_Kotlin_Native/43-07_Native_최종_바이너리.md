---
id: "43-07"
title: Native 최종 바이너리
part: "[[43-00_Kotlin_Native_지도]]"
type: concept
level: 3
scope: platform
platforms: [native]
stability: stable
since: "1.9.0"
prereq:
  - "[[43-01_Native_실행_모델]]"
  - "[[43-02_Native_타깃과_지원_등급]]"
related:
  - "[[44-05_멀티플랫폼_컴파일과_산출물]]"
  - "[[46-04_Kotlin_Gradle_플러그인(KGP)]]"
  - "[[43-05_C_상호운용(cinterop)]]"
aliases: [네이티브 바이너리 종류, sharedLib, staticLib, XCFramework, dylib, 정적 라이브러리, 동적 라이브러리, dSYM, smallBinary]
examples:
  - _examples/native-lab/receipt/build.gradle.kts
  - _examples/native-lab/receipt/src/nativeMain/kotlin/Receipt.kt
  - _examples/native-lab/receipt/c/main.c
sources:
  - kmp-docs:multiplatform-build-native-binaries
  - kotlin-docs:native-dynamic-libraries
  - kotlin-docs:apple-framework
  - kotlin-docs:native-improving-compilation-time
  - kotlin-docs:native-binary-options
  - kotlin-docs:native-binary-licenses
checked_kotlin: "2.5.0"
checked_on: 2026-12-30
status: review
tags: [kotlin/native]
---

# 43-07. Native 최종 바이너리 — 받는 쪽을 보고 골라요

> **한 줄 요약**: 같은 코틀린으로 **실행 파일, 라이브러리, 프레임워크**를 만들 수 있어요. 무엇을 만들지는 누가 가져다 쓰는지가 정해요.

![[43-07_who.svg]]

- 아무것도 안 적으면 다른 코틀린이 쓸 `.klib`과 테스트용 실행 파일만 나와요.
- 개발용(debug)과 배포용(release)이 따로 나와요. 크기와 빠르기는 배포용으로 재요.
- 배포용을 내보낼 때는 옆에 생긴 `dSYM` 폴더도 보관해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[43-05_C_상호운용(cinterop)|C]]와 [[43-06_Objective-C·Swift_상호운용|Swift]]가 코틀린과 말을 주고받는 법을 봤어요.
> **이 노트**는 그 코드를 어떤 파일에 담아 건네는지예요.
> **다음**은 건넨 파일이 [[43-08_Native_디버깅과_프로파일링|말썽을 부릴 때]]예요.
>
> 이 노트의 목표
> 1. 받는 쪽을 보고 바이너리의 종류를 고를 수 있어요.
> 2. 정적 라이브러리와 동적 라이브러리의 차이를 말할 수 있어요.
> 3. 빌드가 느리거나 파일이 클 때 무엇부터 볼지 알아요.
>
> 읽는 시간 약 15분 · 회독 레벨 3

## 1. 왜 필요할까

영수증을 만드는 코드를 짰더니 달라는 곳이 많아졌어요.

- 점장님은 터미널에서 바로 켜고 싶어 해요.
- 계산대 프로그램은 C로 되어 있어서 함수로 부르고 싶대요.
- 아이폰 팀은 Xcode에 끌어다 놓을 것을 달라고 해요.

코드는 하나인데 담는 그릇이 달라야 해요.

## 2. 직관

같은 원두를 파는 세 가지 방법을 떠올려요.

- **내린 커피**: 바로 마셔요. 실행 파일이에요.
- **갈아 둔 원두**: 다른 가게가 자기 메뉴에 섞어요. 정적 라이브러리예요.
- **원두 정기 배달**: 가게가 열 때마다 가져다 써요. 배달이 안 오면 문을 못 열어요. 동적 라이브러리예요.

> [!tip] 🧩 비유가 깨지는 지점
> 원두는 갈면 되돌릴 수 없지만 코드는 그대로 있어요. 태스크만 바꿔 부르면 언제든 다른 그릇으로 다시 만들어요.

## 3. 정확한 정의

- **최종 바이너리(final binary)**: 기계어까지 다 이어 붙인 결과물이에요. `.klib`은 아직 기계어가 아니라서 여기 안 들어가요.
- **빌드 종류**: `DEBUG`는 최적화하지 않고 디버그 정보를 담아요. `RELEASE`는 최적화하고 디버그 정보를 담지 않아요. 애플 타깃에서는 그 정보를 옆의 `dSYM` 폴더에 따로 둬요.

| 적는 말 | 나오는 것 | 태스크 이름의 예 |
|---|---|---|
| `executable` | 실행 파일 | `linkReleaseExecutableMacosArm64` |
| `sharedLib` | `.dylib`, `.so`, `.dll` | `linkReleaseSharedMacosArm64` |
| `staticLib` | `.a` | `linkReleaseStaticMacosArm64` |
| `framework` | `.framework`. 애플 타깃만 | `linkReleaseFrameworkIosArm64` |
| `XCFramework` | 여러 프레임워크의 묶음 | `assembleReceiptKitXCFramework` |

> [!info] 🍎 플랫폼: Native — [최종 네이티브 바이너리 만들기](https://kotlinlang.org/docs/multiplatform/multiplatform-build-native-binaries.html)
> 네이티브 타깃은 기본으로 `.klib`으로 컴파일돼요. 이 파일은 코틀린이 라이브러리로 쓸 수 있지만, 실행하거나 네이티브 라이브러리로 쓸 수는 없어요.

## 4. 가장 작은 예제

**코드: 나눠 줄 코드예요. 평범한 코틀린이에요.**

```kotlin title="Receipt.kt" snippet="_examples/native-lab/receipt/src/nativeMain/kotlin/Receipt.kt#receipt"
class Receipt(private val table: Int) {
    private val lines = mutableListOf<String>()
    fun add(name: String, price: Int) { lines += "$name ${price}원" }
    fun print(): String = "$table 번 자리: ${lines.joinToString()}"
}

fun total(price: Int, count: Int): Int = price * count
```

**코드: 그릇을 네 가지 적어요.**

```kotlin title="build.gradle.kts" snippet="_examples/native-lab/receipt/build.gradle.kts#binaries"
macosArm64 {
    binaries {
        executable { entryPoint = "main" }
        sharedLib { baseName = "receipt" }
        staticLib { baseName = "receipt" }
        framework { baseName = "Receipt" }
    }
}
```

`sharedLib`을 만들면 `libreceipt.dylib` 옆에 `libreceipt_api.h`가 함께 나와요. C에게 건네는 안내문이에요.

**코드: C 프로그램이 코틀린의 클래스를 써요.**

```c title="main.c" snippet="_examples/native-lab/receipt/c/main.c#c"
#include <stdio.h>
#include "libreceipt_api.h"

int main(void) {
    libreceipt_ExportedSymbols *lib = libreceipt_symbols();

    printf("%d\n", lib->kotlin.root.cafe.total(5000, 2));

    libreceipt_kref_cafe_Receipt receipt =
        lib->kotlin.root.cafe.Receipt.Receipt(7);
    lib->kotlin.root.cafe.Receipt.add(receipt, "라떼", 10000);
    const char *text = lib->kotlin.root.cafe.Receipt.print(receipt);
    printf("%s\n", text);

    lib->DisposeString(text);
    lib->DisposeStablePointer(receipt.pinned);
}
```

**결과: C로 만든 프로그램에서 코틀린이 답했어요.**

```text title="clang으로 만든 프로그램"
10000
7 번 자리: 라떼 10000원
```

- C에는 클래스가 없어서 `Receipt.add(receipt, …)`처럼 객체를 첫 인자로 넘겨요.
- 코틀린이 준 글자와 객체는 C가 직접 돌려줘야 해요. 마지막 두 줄이에요. 안 부르면 새어요.

## 5. 실행 과정 따라가기

같은 C 프로그램을 정적 라이브러리로도, 동적 라이브러리로도 이어 봤어요.

![[43-07_static-shared.svg]]

정적 라이브러리의 `.a` 파일은 1,322KB인데 앱은 812KB예요. 이어 붙이면서 쓰지 않는 것을 버렸기 때문이에요.

아이폰 팀에게는 기기용과 시뮬레이터용이 함께 필요해요. CPU가 같아도 [[43-02_Native_타깃과_지원_등급|서로 다른 타깃]]이라서요. 둘을 한 폴더로 묶은 것이 **XCFramework**예요.

**코드: 프레임워크 둘을 묶어요.**

```kotlin title="build.gradle.kts" snippet="_examples/native-lab/receipt/build.gradle.kts#xcframework"
val bundle = XCFramework("ReceiptKit")
listOf(iosArm64(), iosSimulatorArm64()).forEach {
    it.binaries.framework {
        baseName = "ReceiptKit"
        binaryOption("bundleId", "cafe.receipt")
        bundle.add(this)
    }
}
```

![[43-07_xcframework.svg]]

## 6. 내부에서는

영수증 프로그램을 여러 모양으로 만들어 크기를 쟀어요.

![[43-07_sizes.svg]]

그런데 개발용과 배포용은 크기만 다른 것이 아니에요. 만드는 시간도 달라요.

**결과: 마지막 단계(링크)에 걸린 시간이에요.**

```text title="./gradlew --profile의 보고서에서"
linkDebugExecutableMacosArm64     3.2초
linkReleaseExecutableMacosArm64  13.2초
```

배포용은 프로그램 전체를 놓고 무엇을 합치고 버릴지 따져요. 코드가 커지면 차이가 더 벌어져요. 공식 문서는 배포용이 [열 배쯤 오래 걸린다](https://kotlinlang.org/docs/native-improving-compilation-time.html)고 말해요.

## 7. 다른 개념과의 관계

- **[[44-05_멀티플랫폼_컴파일과_산출물|klib]]**: 다른 코틀린 프로젝트에 주는 것은 최종 바이너리가 아니라 klib이에요. 마지막 단계는 받아 쓰는 앱이 해요.
- **[[60-07_Compose_데스크톱_배포|jpackage]]**: 자바를 함께 담는 방법이에요. 자바 라이브러리를 쓰는 데스크톱 앱은 이쪽이에요.
- **[[43-06_Objective-C·Swift_상호운용|Swift export]]**: 프레임워크 대신 Swift 패키지가 나와요. Xcode에 붙이는 법은 [[45-03_iOS_앱_연동|iOS 앱 연동]]에 있어요.

## 8. 실전 판단 기준과 대안

| 상황 | 할 일 |
|---|---|
| 개발하면서 자주 돌려요 | 지금 필요한 `linkDebug…` 하나만 불러요. `build`는 다 만들어요 |
| 파일을 더 작게 만들고 싶어요 | 배포용인지 먼저 봐요. 그다음 `smallBinary`를 재 봐요 |
| 코틀린 모듈 여럿을 아이폰 앱에 줘요 | 묶는 모듈 하나를 두고 프레임워크를 하나만 만들어요 |
| 프레임워크에 다른 모듈의 타입도 보여야 해요 | 그 모듈만 골라 `export(…)`해요 |

**코드: 크기를 먼저 생각하는 빌드예요.**

```kotlin title="build.gradle.kts" snippet="_examples/native-lab/receipt/build.gradle.kts#small"
macosArm64().binaries.executable("small", listOf(RELEASE)) {
    entryPoint = "main"
    binaryOption("smallBinary", "true")
}
```

> [!warning] 🧪 실험적 · Kotlin 2.5.0 — [바이너리 옵션 smallBinary](https://kotlinlang.org/docs/native-binary-options.html)
> 이 프로그램에서는 543KB가 503KB로 줄었어요. 대신 실행이 느려질 수 있어요. 크기가 정말 문제일 때 양쪽을 재고 켜요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "프레임워크를 모듈마다 하나씩 만들면 깔끔하다."** 프레임워크마다 런타임과 표준 라이브러리가 따로 들어가요. 한쪽의 `Menu`를 다른 쪽에 넘기면 다른 타입이라고 해요. 묶는 모듈을 하나 둬요.

**오해 2 — "의존하는 것을 다 `export`해 두면 편하다."** 내보낸 모듈은 안 쓰는 것까지 다 담겨요. `transitiveExport`는 그 뒤에 딸린 것까지 담아서 문서도 권하지 않아요.

> [!warning] ⚠️ 함정: 동적 라이브러리를 못 찾아요
> 내 컴퓨터에서는 되는데 받은 사람은 `Library not loaded`를 만나요. 앱은 켜질 때 정해진 자리에서 `.dylib`을 찾아요. 앱과 함께 어디에 놓을지까지 정해서 건네요. 하나로 끝내고 싶으면 정적 라이브러리를 골라요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 개발용으로 잰 빠르기는 믿지 않아요. 최적화를 안 한 파일이에요.
- **안전성**: C에 건넨 객체는 C가 `DisposeStablePointer`로 돌려줄 때까지 GC가 못 치워요.
- **유지보수**: 배포할 때마다 바이너리, `dSYM`, 코드의 커밋을 한 묶음으로 보관해요. 나눠 줄 때는 [라이선스 파일](https://kotlinlang.org/docs/native-binary-licenses.html)도 넣어요.

## 11. 확인 문제

1. 다른 팀의 코틀린 프로젝트가 내 코드를 쓰려고 해요. `sharedLib`을 만들까요?
2. `./gradlew build`가 5분이 걸려요. 고친 것을 맥에서 한번 켜 보고 싶을 뿐이에요. 어떻게 할까요?
3. 아이폰 앱에 코틀린 프레임워크가 둘이에요. 한쪽의 객체를 다른 쪽에 넘기니 컴파일이 안 돼요. 왜일까요?
4. C 프로그램이 영수증을 하루에 만 번 만들어요. 메모리가 계속 늘어요. 어디부터 볼까요?

> [!example]- 🧩 정답과 해설
> 1. 아니에요. 코틀린끼리는 klib이면 돼요. 라이브러리로 [[45-05_멀티플랫폼_라이브러리_게시|게시]]해요.
> 2. `linkDebugExecutableMacosArm64`만 불러요. 배포용과 다른 타깃을 안 만들어 빨라요.
> 3. 프레임워크마다 타입이 따로 들어 있어요. 묶는 모듈로 하나를 만들어요.
> 4. `DisposeString`과 `DisposeStablePointer`를 부르는지 봐요.

## 12. 핵심 정리

네이티브의 최종 바이너리는 받는 쪽을 보고 골라요. 사람에게는 실행 파일, C에는 라이브러리와 헤더, 아이폰 앱에는 프레임워크, 다른 코틀린에는 klib이에요. 개발할 때는 디버그 하나만 만들고, 크기와 빠르기는 배포용으로 재요. 아이폰용은 기기와 시뮬레이터를 XCFramework로 묶고, 프레임워크는 하나로 합쳐요. 배포한 파일의 `dSYM`은 함께 보관해요.

> [!note]- 🔎 이 노트에서 확인한 방법
> M1 맥에서 2.5.0으로 모두 만들고, C 프로그램은 정적과 동적 두 방식으로 이어 돌렸어요. 크기는 바이트를 천으로 나눠 반올림했어요. XCFramework는 폴더를 열어 봤고 아이폰에서 돌리지는 않았어요. `smallBinary`가 실행을 느리게 하는지는 재지 않았어요. `.so`와 `.dll`은 만들지 않았어요.

## 이 개념이 쓰이는 코틀린 노트

- [[45-03_iOS_앱_연동]] — 프레임워크를 Xcode에 붙이기
- [[43-08_Native_디버깅과_프로파일링]] — dSYM을 쓰는 때
- [[45-05_멀티플랫폼_라이브러리_게시]] — klib으로 나눠 주기
