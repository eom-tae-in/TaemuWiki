---
id: "60-07"
title: Compose 데스크톱 배포
part: "[[60-00_트랙_Compose_Multiplatform_지도]]"
type: concept
level: 3
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[60-02_공유_UI_프로젝트_구성]]"
related:
  - "[[60-01_Compose_Multiplatform_개요와_안정성]]"
  - "[[58-08_Ktor_패키징과_배포]]"
  - "[[58-20_AOT_네이티브_이미지]]"
  - "[[61-04_명령줄_도구_만들기]]"
  - "[[51-05_CI_파이프라인_구성]]"
aliases: [jlink, createDistributable, runDistributable, suggestModules, 맥 앱 공증]
examples:
  - _examples/cmp-lab/desktopApp/build.gradle.kts
  - _examples/cmp-lab/record.sh
  - _examples/golden/cmp-package.txt
sources:
  - compose-docs:native-distribution
  - compose-docs:signing
  - compose-docs:whats-new-1130
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/multiplatform]
---

# 60-07. Compose 데스크톱 배포 — 자바가 없는 컴퓨터에서도 켜지게 해요

> **한 줄 요약**: 데스크톱 앱은 **필요한 자바를 골라 함께 묶어** 설치 파일로 나눠 줘요. 묶고 나면 빠진 자바 모듈 때문에 처음 보는 오류가 날 수 있으니, 묶은 앱을 꼭 켜 봐요.

![[60-07_pack.svg]]

- `run`에서 잘 되던 앱이 묶은 뒤에 멈추면 자바 모듈부터 의심해요.
- 설치 파일은 그 운영체제에서만 만들 수 있어요.
- 맥에서 남에게 나눠 주려면 서명과 공증을 받아야 해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 화면을 [[60-06_Compose_웹_타깃|브라우저]]에 띄웠어요.
> **이 노트**는 같은 화면을 설치하는 앱으로 만들어요.
> **다음**은 [[60-08_Compose_미리보기와_Hot_Reload|화면을 고치며 바로 보는 도구]]예요.
>
> 이 노트의 목표
> 1. 앱 폴더와 설치 파일을 만드는 태스크를 구분할 수 있어요.
> 2. 묶은 뒤에만 나는 `NoClassDefFoundError`를 고칠 수 있어요.
> 3. 배포하기 전에 확인할 목록을 만들 수 있어요.
>
> 읽는 시간 약 14분 · 회독 레벨 3

## 1. 왜 필요할까

사장님 컴퓨터에 주문 앱을 깔아 드리려고 해요. jar 파일을 드렸더니 열리지 않아요. 자바가 없거든요. "자바 21을 먼저 까세요"라고 부탁하는 앱은 쓰기 어려워요.

[[58-08_Ktor_패키징과_배포|서버를 배포할 때]]는 자바가 있는 서버를 우리가 골랐어요. 데스크톱 앱은 **남의 컴퓨터**에서 돌아요.

## 2. 직관

이사 갈 때 **밥솥까지 싸서 보내는 것**과 같아요. 쌀만 보내면 밥솥이 없는 집에서는 밥을 못 지어요. 그렇다고 부엌을 통째로 보내면 짐이 커져요. 쓸 것만 골라요.

> [!tip] 🧩 비유가 깨지는 지점
> 고르는 일은 도구가 다 해 주지 않아요. 빠뜨린 것이 있으면 상대방 집에서 밥을 짓다가 알게 돼요.

## 3. 정확한 정의

- **jlink**: 자바에서 필요한 모듈만 골라 작은 실행 환경을 만드는 도구예요.
- **jpackage**: 그 실행 환경과 우리 앱을 묶어 설치 파일을 만드는 도구예요. 둘 다 JDK에 들어 있어요.
- **서명과 공증**: 누가 만든 앱인지 도장을 찍고, 애플에 보내 검사를 받는 일이에요.

Compose의 Gradle 플러그인이 두 도구를 대신 불러 줘요.

| 태스크 | 만드는 것 |
|---|---|
| `run` | 묶지 않고 바로 켜요 |
| `createDistributable` | 설치 파일 없이 앱 폴더만 |
| `runDistributable` | 묶은 앱을 켜요 |
| `packageDistributionForCurrentOS` | 지금 운영체제의 설치 파일 |

## 4. 가장 작은 예제

**코드: 이름과 버전, 만들 파일의 종류를 적어요.**

```kotlin title="desktopApp/build.gradle.kts" snippet="_examples/cmp-lab/desktopApp/build.gradle.kts#package"
compose.desktop {
    application {
        nativeDistributions {
            targetFormats(
                TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb,
            )
            packageName = "HanJanDeo"
            packageVersion = "1.0.0"
            macOS { bundleID = "cafe.hanjandeo" }
        }
    }
}
```

**코드: 맥에서 앱 폴더를 만들어요.**

```bash fragment
./gradlew :desktopApp:createDistributable
```

`build/compose/binaries/main/app`에 `HanJanDeo.app`이 생겨요. 두 번 누르면 켜져요.

## 5. 실행 과정 따라가기

**결과: 앱 폴더를 열어 크기와 자바 모듈을 봤어요.**

```text title="cmp-package.txt" snippet="_examples/golden/cmp-package.txt#package"
runtime   77MB
app       35MB
java.base java.datatransfer java.xml java.prefs 
java.desktop java.logging jdk.crypto.ec
```

버튼 몇 개짜리 앱인데 112MB예요. 그중 77MB가 자바예요. 압축하면 49MB였어요. 화면을 더 만들어도 자바의 크기는 늘지 않아요.

아랫줄은 넣어 준 모듈이에요. 여기에 인터넷 요청을 보내는 `java.net.http`는 없어요.

![[60-07_module.svg]]

예제에서 `HttpClient`를 한 번 불러 봤더니 묶은 앱에서만 `NoClassDefFoundError`가 났어요. 무엇이 필요한지는 `suggestModules` 태스크가 짚어 줘요.

**결과: `suggestModules`가 알려 준 줄이에요.**

```text fragment
modules("java.instrument", "java.net.http", "jdk.unsupported")
```

`nativeDistributions` 안에 `modules("java.net.http")`를 적고 다시 묶자 통과했어요.

## 6. 내부에서는

맥의 `.app`은 사실 폴더예요. 안에는 작은 실행 파일 하나, 설정 파일, jar들, 자바 실행 환경이 있어요. 실행 파일은 설정에 적힌 대로 자바를 켜고 `MainKt`를 불러요.

자바가 켜질 때는 클래스를 아주 많이 읽어요. [[61-04_명령줄_도구_만들기|명령줄 도구]]에서 본 **AppCDS**는 읽은 모양을 파일로 남겨 두었다가 다음에 바로 쓰는 방법이에요.

![[60-07_startup.svg]]

**코드: 릴리스 묶음에 켜요.**

```kotlin fragment
buildTypes.release.aot { mode = AotMode.AppCdsAuto }
```

| 방식 | 필요한 JDK | 빨라지는 때 |
|---|---|---|
| `AppCdsAuto` | 19 | 두 번째 실행부터 |
| `AppCdsPrebuild` | 21 | 첫 실행부터 |
| `AotPrebuild` | 25 | 첫 실행부터, 가장 많이 |

뒤의 둘은 묶는 동안 앱을 한 번 켜 봐요. 화면이 없는 빌드 서버에서는 그 준비가 필요해요.

## 7. 다른 개념과의 관계

- **[[58-20_AOT_네이티브_이미지|네이티브 이미지]]**: 그쪽은 자바를 없애요. 여기서는 자바를 작게 줄여 함께 가져가요.
- **[[51-05_CI_파이프라인_구성|CI 파이프라인]]**: 설치 파일은 운영체제마다 따로 만들어요. 빌드 서버도 맥, 윈도우, 리눅스가 다 필요해요.
- **[[55-04_버전_정책과_변경_기록|버전 정책]]**: `packageVersion`은 숫자로 적어요. `1.0.0-beta`는 맥과 윈도우의 형식에 맞지 않아요.

## 8. 실전 판단 기준과 대안

![[60-07_os.svg]]

`upgradeUuid`는 앱의 주민등록번호예요. 한 번 정하면 바꾸지 않아요. 바뀌면 윈도우가 새 버전을 다른 앱으로 알아요.

> [!info] 🖥️ 플랫폼: JVM — [맥 서명과 공증](https://github.com/JetBrains/compose-multiplatform/blob/master/tutorials/Signing_and_notarization_on_macOS/README.md)
> 애플 개발자 계정과 `Developer ID Application` 인증서가 있어야 해요. 받지 않은 앱을 인터넷으로 나눠 주면 맥이 "손상되었다"며 열지 않아요.

회사 안에서 몇 명만 쓴다면 [[60-06_Compose_웹_타깃|웹]]이 더 간단해요. 자동 업데이트가 필요하면 플러그인에는 없으니 Conveyor 같은 바깥 도구를 살펴봐요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 릴리스 묶음이 우리 코드와 상관없이 멈출 수 있어요
> `createReleaseDistributable`은 ProGuard로 안 쓰는 코드를 지워요. 예제의 조합인 Compose 1.13.0과 Gradle 9.7.0에서는 이 단계가 `getStandardOutput(...) must not be null`로 실패했어요. `buildTypes.release.proguard { isEnabled.set(false) }`로 끄면 그 단계는 지나가요.

**오해 1 — "내 컴퓨터에서 켜졌으니 남의 컴퓨터에서도 켜진다."** 만든 앱을 맥의 검사 도구 `spctl`로 물어보니 `rejected`가 나왔어요. 서명은 내 컴퓨터용 임시 서명이었어요.

**오해 2 — "모듈이 헷갈리니 다 넣으면 된다."** `includeAllModules = true`면 되긴 해요. 그만큼 내려받는 크기가 커져요. 안 될 때만 써요.

**오해 3 — "코드를 줄이면 앱이 작아진다."** 예제의 우리 코드는 112MB 가운데 아주 조금이에요. 크기는 자바와 그리는 엔진이 정해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 첫 화면이 뜨기 전에 파일이나 서버를 기다리지 않아요. AppCDS가 줄여 주는 것은 클래스를 읽는 시간뿐이에요.
- **안전성**: 설정 파일과 jar는 누구나 열어 볼 수 있어요. 서버의 비밀번호를 넣지 않아요. 인증서와 비밀번호는 빌드 파일이 아니라 빌드 서버의 비밀 저장소에 둬요.
- **유지보수**: 함께 넣은 자바는 저절로 새로워지지 않아요. 자바에 보안 수정이 나오면 다시 묶어서 새 버전을 내요.

배포하기 전에 이 차례로 확인해요.

1. `suggestModules`를 돌려 모듈을 맞춰요.
2. `runDistributable`로 켜서 화면마다 눌러 봐요.
3. 자바가 없는 다른 컴퓨터에 설치해 봐요.

## 11. 확인 문제

1. 묶은 앱에서 데이터베이스를 열 때만 `java.sql` 클래스를 못 찾아요. 무엇을 할까요?
2. 맥 한 대로 윈도우용 `msi`까지 만들 수 있을까요?
3. `AppCdsAuto`를 켰는데 첫 실행이 오히려 느려요. 고장일까요?
4. 새 버전을 깔았더니 윈도우에 앱이 두 개 보여요. 무엇이 바뀌었을까요?

> [!example]- 🧩 정답과 해설
> 1. `modules("java.sql")`을 적고 다시 묶어요. `run`은 설치된 자바를 다 쓰기 때문에 거기서는 보이지 않아요.
> 2. 만들 수 없어요. 맞지 않는 운영체제의 태스크는 건너뛰어요. 윈도우 빌드 서버가 필요해요.
> 3. 아니에요. 첫 실행은 쓰는 클래스를 모아 두고, 끌 때 파일로 남기느라 느려요. 첫 실행도 빨라야 하면 `AppCdsPrebuild`를 써요.
> 4. `upgradeUuid`예요. 처음 정한 값을 계속 써야 같은 앱의 새 버전으로 알아요.

## 12. 핵심 정리

데스크톱 앱은 골라낸 자바와 함께 묶어서 나눠 줘요. 크기의 대부분은 자바와 그리는 엔진이에요. 묶은 앱에는 필요한 모듈만 있으니 `suggestModules`로 맞추고 `runDistributable`로 켜 봐요. 설치 파일은 운영체제마다 만들고, 맥에서는 서명과 공증을 받아요.

> [!note]- 🔎 이 노트에서 확인한 방법
> 맥에서 앱 폴더를 만들어 켜고, 모듈이 빠진 오류를 냈다가 고쳤어요. 시작 시간은 플러그인이 넣는 것과 같은 옵션을 앱의 설정 파일에 적어 다섯 번씩 쟀고, 묶자마자 처음 켠 한 번(1.6초)은 뺐어요. `dmg`는 디스크 공간이 모자라 끝까지 만들지 못했어요. 윈도우와 리눅스, 서명과 공증, JDK 25의 방식은 문서를 읽고 적었어요.

## 이 개념이 쓰이는 코틀린 노트

- [[58-08_Ktor_패키징과_배포]] — 서버를 묶을 때와 다른 점
- [[46-08_재현_가능한_빌드]] — 같은 코드에서 같은 설치 파일이 나오게
- [[60-01_Compose_Multiplatform_개요와_안정성]] — 데스크톱을 고를 때의 기준
