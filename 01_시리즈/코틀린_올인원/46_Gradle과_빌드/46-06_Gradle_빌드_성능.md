---
id: "46-06"
title: Gradle 빌드 성능
part: "[[46-00_Gradle과_빌드_지도]]"
type: concept
level: 2
scope: implementation
platforms: [common]
stability: stable
prereq:
  - "[[46-01_Gradle_핵심_개념과_빌드_단계]]"
  - "[[46-04_Kotlin_Gradle_플러그인(KGP)]]"
related:
  - "[[46-05_멀티_모듈과_컨벤션_플러그인]]"
  - "[[47-04_증분_컴파일과_ABI]]"
  - "[[46-08_재현_가능한_빌드]]"
aliases: [빌드 캐시, build cache, 구성 캐시, configuration cache, Gradle 데몬, Gradle daemon, 빌드 리포트, build report]
examples:
  - _examples/convention-lab/gradle.properties
  - _examples/lifecycle-lab/app/build.gradle.kts
sources:
  - gradle-docs:configuration-cache
  - gradle-docs:build-cache
  - gradle-docs:daemon
  - gradle-docs:performance
  - kotlin-docs:gradle-compilation-and-caches
  - kotlin-docs:gradle-best-practices
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/build]
---

# 46-06. Gradle 빌드 성능 — 하지 않아도 되는 일을 건너뛰어요

> **한 줄 요약**: 빌드를 빠르게 하는 방법은 거의 다 "이미 한 일을 다시 하지 않기"예요. 데몬, 구성 캐시, 최신 확인, 빌드 캐시가 서로 다른 일을 건너뛰어요.

![[46-06_four-skips.svg]]

- 먼저 **어디가 느린지** 봐요. 단계마다 약이 달라요.
- 구성 캐시와 빌드 캐시는 기본으로 꺼져 있어요. `gradle.properties`에 한 줄씩 적어 켜요.
- `clean`은 버릇처럼 붙이지 않아요. 건너뛸 수 있던 일을 다 되살려요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[46-01_Gradle_핵심_개념과_빌드_단계|빌드 단계]] 셋을 봤고, [[47-04_증분_컴파일과_ABI|증분 컴파일]]이 바뀐 파일만 컴파일하는 원리도 (컴파일러 파트에서) 다뤄요.
> **이 노트**는 명령을 치고 기다리는 시간을 단계별로 줄여요.
> **다음**은 빠르면서도 늘 같은 결과를 내는 [[46-08_재현_가능한_빌드|재현 가능한 빌드]]예요.
>
> 이 노트의 목표
> 1. 네 가지 건너뛰기가 각각 무엇을 아끼는지 말할 수 있어요.
> 2. 빌드 출력을 보고 어디가 느린지 짚을 수 있어요.
> 3. 구성 캐시를 켜고, 막히면 까닭을 읽고 고칠 수 있어요.
>
> 읽는 시간 약 18분 · 회독 레벨 2

## 1. 왜 필요할까

함수 하나를 고치고 테스트를 돌려요. 40초를 기다려요. 그동안 메신저를 열었다가 하던 생각을 잊어요. 하루에 백 번이면 한 시간이 넘어요.

그래서 인터넷에서 찾은 옵션을 잔뜩 붙여 봐요. 빨라졌는지는 잘 모르겠어요. 느린 까닭이 빌드 파일을 읽는 데 있는데 컴파일러 옵션을 바꾸고 있었을지도 몰라요.

## 2. 직관

아침마다 여는 빵집을 떠올려요.

- 오븐을 **밤새 켜 두면** 데우는 시간이 없어요. 데몬이에요.
- 어제와 메뉴가 같으면 **어제 쓴 작업표**를 그대로 써요. 구성 캐시예요.
- 진열대에 **아직 있는 빵**은 새로 굽지 않아요. 최신 확인이에요.
- 냉동고에 **똑같은 반죽으로 구운 빵**이 있으면 꺼내요. 빌드 캐시예요.

> [!tip] 🧩 비유가 깨지는 지점
> 냉동 빵은 갓 구운 빵만 못해요. 빌드 캐시에서 꺼낸 결과는 새로 만든 것과 같아요. 단, 태스크가 자기 입력을 빠짐없이 신고했을 때만 그래요.

## 3. 정확한 정의

- **데몬**: 명령이 끝나도 꺼지지 않고 다음 명령을 기다리는 Gradle 프로세스예요. JVM을 켜고 데우는 시간을 아껴요.
- **구성 캐시**: 구성 단계의 결과인 태스크 그래프를 디스크에 저장해요. 다음에는 빌드 파일을 실행하지 않아요.
- **빌드 캐시**: 태스크의 입력을 열쇠로 삼아 결과물을 보관해요. 입력이 같으면 꺼내 와요.

최신 확인(`UP-TO-DATE`)은 [[05-03_빌드와_의존성_기초|빌드 기초]]에서 봤어요. 빌드 캐시와 헷갈리기 쉬워요.

![[46-06_clean.svg]]

## 4. 가장 작은 예제

켜는 방법은 프로젝트 맨 위의 `gradle.properties`에 적는 거예요.

**코드: 네 줄이면 돼요.**

```properties title="gradle.properties" snippet="_examples/convention-lab/gradle.properties#speed"
org.gradle.configuration-cache=true
org.gradle.caching=true
org.gradle.parallel=true
org.gradle.jvmargs=-Xmx1g -XX:MaxMetaspaceSize=768m
```

셋째 줄은 서로 기대지 않는 모듈을 동시에 빌드하라는 말이에요. 넷째 줄은 데몬의 메모리예요.

**결과: 같은 명령을 두 번 실행했어요. 첫 줄끼리 견줘 봐요.**

```text fragment
Calculating task graph as no cached configuration is available for tasks: :app:run test
Reusing configuration cache.
```

## 5. 실행 과정 따라가기

`clean`으로 결과를 지운 뒤 `:app:jar`를 다시 시켜 봐요. 빌드 캐시는 켜 두었어요.

**결과: 컴파일 셋은 캐시에서 꺼냈고 `jar`는 다시 만들었어요.**

```text
> Task :app:buildInfo
> Task :calendar:compileKotlin FROM-CACHE
> Task :planner:compileKotlin FROM-CACHE
> Task :app:compileKotlin FROM-CACHE
> Task :app:jar

5 actionable tasks: 2 executed, 3 from cache
```

`jar`가 캐시에 없는 까닭은 일부러 뺐기 때문이에요. 파일을 모아 담는 일은 캐시에서 꺼내는 것과 걸리는 시간이 비슷해요.

우리가 만든 `buildInfo`도 다시 실행됐어요. 직접 짠 태스크는 "캐시에 넣어도 된다"고 따로 알려 줘야 들어가요. 입력과 출력만 적었다면 최신 확인까지만 돼요.

### 숫자로 보면

![[46-06_measured.svg]]

모듈이 셋인 연습 프로젝트에서는 차이가 거의 없었어요. **열 개가 넘는 모듈**에서 차이가 뚜렷했어요. 남의 숫자보다 내 프로젝트에서 재 봐요.

## 6. 내부에서는

구성 캐시는 "빌드 파일이 바뀌었는가"만 보지 않아요. 구성하는 동안 **읽어 간 것**을 다 적어 둬요.

![[46-06_config-cache-key.svg]]

```text fragment
Calculating task graph as configuration cache cannot be reused because environment variable 'WHO' has changed.
```

그래서 빌드 파일에서 현재 시각이나 커밋 번호를 읽으면 캐시가 매번 버려져요. 정말 필요한 태스크 안으로 옮겨요.

저장하려면 조건이 있어요. 태스크가 실행될 때 `project`를 들여다보면 안 돼요. 저장한 그래프에는 빌드 파일을 실행한 흔적이 없으니까요.

**코드: 앞은 막히고 뒤는 통과해요. 필요한 값을 미리 꺼내 둬요.**

```kotlin title="app/build.gradle.kts" snippet="_examples/lifecycle-lab/app/build.gradle.kts#project-at-execution"
tasks.register("badInfo") {
    doLast { println("이름=" + project.name) }        // 실행할 때 project를 찾는다
}

tasks.register("goodInfo") {
    val moduleName = project.name                      // 구성할 때 값만 꺼내 둔다
    doLast { println("이름=$moduleName") }
}
```

**결과: `badInfo`는 까닭을 알려 주고 멈춰요.**

```text fragment
- Task `:app:badInfo` of type `org.gradle.api.DefaultTask`: invocation of 'Task.project' at execution time is unsupported with the configuration cache.
```

> [!note] 🕰️ Gradle 10.0부터 — [Configuration Cache](https://docs.gradle.org/current/userguide/configuration_cache.html)
> 구성 캐시가 기본으로 켜질 예정이에요. 9.0부터 이미 권장하는 방식이고요. 새 프로젝트라면 처음부터 켜 두고, 오래된 프로젝트라면 `--configuration-cache`로 한 번 돌려 막히는 곳을 찾아요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [Compilation and caches](https://kotlinlang.org/docs/gradle-compilation-and-caches.html)
> 코틀린 컴파일러는 Gradle 데몬이 아니라 따로 뜨는 **코틀린 데몬**에서 돌아요. Gradle 데몬과 함께 꺼지고, 컴파일이 없으면 두 시간 뒤 스스로 꺼져요. 메모리는 Gradle 데몬의 설정을 물려받아요. 따로 정하려면 `kotlin.daemon.jvmargs`를 써요.

## 7. 다른 개념과의 관계

- **[[47-04_증분_컴파일과_ABI|증분 컴파일]]**: 태스크 하나의 **안쪽**에서 건너뛰는 일이에요. 여기의 넷은 태스크 바깥의 일이고요.
- **[[46-05_멀티_모듈과_컨벤션_플러그인|멀티 모듈]]**: 모듈의 경계가 좋아야 건너뛸 태스크도 많아져요.
- **[[48-03_kapt의_동작과_한계|kapt]]**: 느린 빌드의 흔한 범인이에요. KSP로 옮기는 것이 어떤 캐시보다 나을 때가 있어요.
- **[[40-08_JVM_성능_분석과_벤치마크|벤치마크]]**: 한 번 재고 믿지 않는 태도는 빌드에도 똑같아요.

## 8. 실전 판단 기준과 대안

![[46-06_slow-build.svg]]

한 모듈의 컴파일이 길다면 코틀린 빌드 리포트를 켜 봐요. 태스크 하나의 안을 보여 줘요.

```bash fragment
./gradlew :app:jar -Pkotlin.build.report.output=file
```

**결과: 모듈마다 걸린 시간이 큰 것부터 나와요.**

```text
Total time for Kotlin tasks: 0.750 s (98.7 % of all tasks time)
Time   |% of Kotlin time|Task
0.313 s|41.7 %          |:calendar:compileKotlin
0.178 s|23.7 %          |:app:compileKotlin
0.176 s|23.5 %          |:planner:compileKotlin
```

리포트에는 증분 컴파일을 하지 못한 까닭도 적혀요. 입력을 알 수 없었다면 `Non-incremental compilation will be performed`가 보여요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "이상하면 `clean`부터 한다."** `clean`은 최신 확인을 통째로 버려요. 결과가 이상했던 진짜 까닭도 함께 사라져서 다음에 또 만나요. 어느 태스크가 잘못 건너뛰었는지 `--info`로 먼저 봐요.

**오해 2 — "`--no-daemon`이 더 깨끗하고 안전하다."** 명령마다 JVM을 새로 켜요. 연습 프로젝트에서 할 일이 하나도 없을 때 재 보니, 새 데몬은 9초, 떠 있던 데몬은 1초였어요.

> [!warning] ⚠️ 함정: 데몬의 메모리가 모자라면 매번 새로 떠요
> 기본값은 힙 512MiB, 메타스페이스 384MiB예요. 코틀린 플러그인과 컨벤션 플러그인을 함께 쓰니 모듈 셋에서도 모자랐어요.

**결과: 빌드는 성공했는데 데몬이 곧 꺼진다는 말이 붙어요.**

```text fragment
The Daemon will expire after the build after running out of JVM Metaspace.
```

이 줄이 보이면 다음 빌드는 또 처음부터 데워요. `org.gradle.jvmargs`로 늘려요. 반대로 필요 없이 크게 잡으면 다른 프로그램이 느려져요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 병렬 실행은 서로 기대지 않는 모듈에만 효과가 있어요. 한 줄로 늘어선 모듈은 나란히 할 것이 없어요.
- **안전성**: 태스크가 입력을 빠뜨리고 신고하면 캐시가 **옛 결과**를 꺼내요. 환경 변수나 바깥 파일을 읽는 태스크는 `inputs`에 적어요.
- **안전성**: 구성 캐시에는 태스크가 쥔 값이 들어가요. Gradle이 암호화해 두지만, `.gradle` 폴더를 저장소에 올리지 않아요.
- **유지보수**: 빌드 캐시를 팀이 나눠 쓰는 원격 서버도 둘 수 있어요. 보통 CI만 넣고 개발자는 꺼내기만 해요.

## 11. 확인 문제

1. 다음 줄은 각각 무엇을 아꼈다는 뜻인가요? `Reusing configuration cache.` / `:app:compileKotlin UP-TO-DATE` / `:app:compileKotlin FROM-CACHE`
2. 빌드 파일에 `val now = System.currentTimeMillis()`를 적고 jar 이름에 넣었어요. 어떤 캐시들이 힘을 잃을까요?
3. 아무것도 고치지 않았는데 `gradlew :app:jar`가 12초 걸려요. 태스크는 다 `UP-TO-DATE`예요. 무엇부터 해 볼까요?
4. 직접 만든 태스크가 `FROM-CACHE`로 나온 적이 없어요. 고장일까요?

> [!example]- 🧩 정답과 해설
> 1. 차례로 빌드 파일을 읽는 시간, 이 폴더에 이미 있는 결과를 다시 만드는 시간, 예전에 만든 결과를 다시 만드는 시간이에요.
> 2. jar의 입력이 매번 달라지니 최신 확인이 실패하고, 그 jar를 입력으로 쓰는 태스크도 캐시에서 찾지 못해요. 시각은 정말 필요한 배포 때만 넣어요.
> 3. 태스크는 하는 일이 없으니 구성 단계가 길어요. 구성 캐시를 켜 보고, 막힌다면 빌드 파일이 구성 단계에 파일을 읽거나 명령을 부르는지 찾아요.
> 4. 아니에요. 직접 만든 태스크는 캐시에 넣겠다고 표시해야 들어가요. 금방 끝나는 일이면 그대로 두는 편이 나아요.

## 12. 핵심 정리

데몬은 켜는 시간을, 구성 캐시는 빌드 파일을 읽는 시간을, 최신 확인은 이 폴더에 있는 결과를, 빌드 캐시는 예전에 만든 결과를 다시 하지 않게 해 줘요. 구성 캐시와 빌드 캐시는 `gradle.properties`에서 켜요. 느리면 먼저 출력을 봐요. 할 일이 없는데 느리면 구성, 한 모듈이 길면 빌드 리포트, 데몬이 자꾸 뜨면 메모리예요.

## 이 개념이 쓰이는 코틀린 노트

- [[47-04_증분_컴파일과_ABI]] — 태스크 안쪽의 건너뛰기
- [[46-08_재현_가능한_빌드]] — 캐시가 믿을 만하려면
- [[48-03_kapt의_동작과_한계]] — 느린 빌드의 흔한 범인
- [[40-08_JVM_성능_분석과_벤치마크]] — 재는 태도
