---
tags: [java, spring]
---
# 3부. JUnit으로 읽기 쉽고 믿을 만한 테스트 쓰기 ^part-3

이전: [[TE-2부_입력과_정답을_설계하는_방법|2부]] · [[TE_학습_로드맵|학습 로드맵]] · 다음: [[TE-4부_테스트_대역과_변경하기_쉬운_설계|4부]]

> [!abstract] 3부에서 할 수 있게 되는 일
> 2부까지는 `main` 하나로 충분했어요. 이제 테스트를 **수백 개로 늘려도** 믿을 수 있게 만들어요. 정말 돌았는지, 서로 방해하지 않는지, 실패가 원인을 말해 주는지, 내일도 같은 답인지를 차례로 확인해요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-08\|08장]] | IDE에서는 되는데 빌드에서는 왜 0건일까? | 테스트가 사라진 자리를 찾고, 사례 수를 지켜요 |
| [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-09\|09장]] | 하나씩 돌리면 되는데 같이 돌리면 왜 깨질까? | 함께 쓰는 것을 찾아 끊어요 |
| [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-10\|10장]] | 실패 메시지를 보면 원인이 바로 보일까? | 원인을 말하는 검증을 쓰고, 엉뚱한 예외를 거르고, 돈을 정확히 비교해요 |
| [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-11\|11장]] | 정해진 시간과 임의 값을 어떻게 통제할까? | 시계와 시드를 밖에서 주고, 닿지 않는 시계를 말해요 |

---

## 08장. IDE에서는 되는데 빌드에서는 왜 0건일까? ^te-08

### 먼저 답부터

**테스트를 찾아 실행하는 길이 중간에서 끊겼기 때문이에요. 끊겨도 빌드는 초록색일 수 있어서, 색이 아니라 실행된 사례 수를 확인해야 해요.**

![[te-08-1_테스트가_지나는_길.svg]]

- `@Test`를 붙였다고 저절로 돌지 않아요. **찾아 주는 엔진**이 있어야 해요.
- 초록색은 "실패가 없었다"는 뜻이에요. **0건도 실패가 없어요.**
- 메서드 수, 사례 수, 비교 횟수는 서로 다른 숫자예요.

### 어떤 일이 있었나요

> 600초 결함을 잡는 테스트를 열 건 써서 올렸어요. 내 화면에서는 열 건이 모두 초록색이었고, 서버의 빌드도 초록색이었어요. 그런데 결함은 그대로 배포됐어요. 서버의 보고서를 열어 보니 **실행된 테스트가 0건**이었어요.

이 장을 마치면 테스트가 0건인 원인을 차례대로 좁히고, 몇 건이 돌아야 하는지를 빌드가 지키게 만들 수 있어요. 테스트의 모양([[TE-1부_테스트가_알려_주는_것#^te-01|01장]])만 알면 돼요.

### 지킬 약속: 열 건이 정말 돌아요

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 요금 함수의 JUnit 테스트 클래스 하나 |
| 처음 상태 | `fee-lab` 프로젝트. 테스트 메서드 3개 |
| 일어나는 일 | `./gradlew test` |
| 기대 결과 | 결과 파일에 사례 **10건**, 실패 0건 |
| 있으면 안 되는 일 | 10건보다 적은데 빌드가 초록색인 것 |

### main으로 하던 검사를 JUnit으로 옮겨요

**JUnit**은 자바의 테스트 도구예요. 세 덩어리로 나뉘어 있어요.

| 이름 | 하는 일 | 이 프로젝트에서 |
|---|---|---|
| JUnit Platform | 테스트를 찾고 실행하는 **판**. 엔진을 꽂는 자리가 있어요 | `junit-platform-launcher` |
| JUnit Jupiter | 우리가 쓰는 `@Test` 문법과, 그것을 알아보는 **엔진** | `junit-jupiter` |
| JUnit Vintage | 옛 JUnit 3·4 테스트를 알아보는 엔진 | 쓰지 않아요 |

**설정 파일 `build.gradle.kts`**

```kotlin src=fee-lab/build.gradle.kts#junit
dependencies {
    testImplementation(platform("org.junit:junit-bom:6.0.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
```

`useJUnitPlatform()` 한 줄이 Gradle과 JUnit을 이어 줘요. **BOM**(bill of materials)은 서로 맞는 버전의 묶음이라서, 그 아래 줄에는 버전을 적지 않아요.

**테스트 `src/test/java/study/FeePolicyTest.java`**

```java src=fee-lab/FeePolicyTest#first
@ParameterizedTest(name = "초과 {0}초의 요금은 {1}원")
@CsvSource({
    "0, 0", "1, 200", "599, 200", "600, 200",
    "601, 400", "1199, 400", "1200, 400", "1201, 600"
})
void chargesOnlyStartedBlocks(long seconds, long won) {
    assertEquals(won, FeePolicy.price(seconds), "overSeconds=" + seconds);
}

@Test
void rejectsNegativeOverage() {
    assertThrows(IllegalArgumentException.class, () -> FeePolicy.price(-1));
}
```

- `@CsvSource`의 `"600, 200"`은 처음에는 **글자**예요. JUnit이 쉼표로 자르고, 받는 자리의 자료형(`long`)에 맞춰 숫자로 바꿔 넣어요.
- `assertThrows`의 `() -> FeePolicy.price(-1)`은 **나중에 실행할 일을 건네는 것**이에요. JUnit이 그 안을 실행하고 예외가 나는지 봐요.

> [!quote]- 코드 원본: 파일 전체
> `settings.gradle.kts`에는 `rootProject.name = "fee-lab"` 한 줄만 있어요.
> ```kotlin src=fee-lab/build.gradle.kts
> plugins {
>     java
> }
> 
> repositories {
>     mavenCentral()
> }
> 
> java {
>     toolchain {
>         languageVersion.set(JavaLanguageVersion.of(21))
>     }
> }
> 
> dependencies {
>     testImplementation(platform("org.junit:junit-bom:6.0.3"))
>     testImplementation("org.junit.jupiter:junit-jupiter")
>     testRuntimeOnly("org.junit.platform:junit-platform-launcher")
> }
> 
> tasks.test {
>     useJUnitPlatform()
> }
> ```
> `src/main/java/study/FeePolicy.java`
> ```java src=fee-lab/FeePolicy
> public final class FeePolicy {
>     private FeePolicy() {}
> 
>     public static long price(long overSeconds) {
>         if (overSeconds < 0) throw new IllegalArgumentException("overSeconds");
>         if (overSeconds == 0) return 0;
>         return 200 * (1 + (overSeconds - 1) / 600);
>     }
> }
> ```
> `src/test/java/study/FeePolicyTest.java`
> ```java src=fee-lab/FeePolicyTest
> class FeePolicyTest {
>     @ParameterizedTest(name = "초과 {0}초의 요금은 {1}원")
>     @CsvSource({
>         "0, 0", "1, 200", "599, 200", "600, 200",
>         "601, 400", "1199, 400", "1200, 400", "1201, 600"
>     })
>     void chargesOnlyStartedBlocks(long seconds, long won) {
>         assertEquals(won, FeePolicy.price(seconds), "overSeconds=" + seconds);
>     }
> 
>     @Test
>     void rejectsNegativeOverage() {
>         assertThrows(IllegalArgumentException.class, () -> FeePolicy.price(-1));
>     }
> 
>     @Test
>     void matchesIndependentlyCountedStarts() {
>         for (long s = 0; s <= 3600; s++) {
>             long expected = 0;
>             for (long start = 1; start <= s; start += 600) expected += 200;
>             assertEquals(expected, FeePolicy.price(s), "overSeconds=" + s);
>         }
>     }
> }
> ```

실행은 프로젝트 폴더에서 해요. Windows에서는 `./gradlew` 대신 `gradlew.bat`을 써요.

```bash
./gradlew --version                              # Gradle과 JVM 버전
./gradlew test --tests 'study.FeePolicyTest'     # 이 클래스만
./gradlew test --rerun-tasks --no-build-cache    # 지난 결과 없이 다시
```

> [!note]- 직접 실행: Wrapper와 의존성 확인
> `gradlew`는 **Gradle Wrapper**예요. 정해 둔 버전(여기서는 8.14.3)의 Gradle을 내려받아 써요. 그래서 컴퓨터마다 Gradle을 따로 깔지 않아도 돼요. Wrapper가 없는 프로젝트라면 Gradle을 한 번 설치한 뒤 `gradle wrapper --gradle-version 8.14.3`으로 만들어요.
>
> 실제로 어떤 JUnit이 들어왔는지는 `./gradlew dependencies --configuration testRuntimeClasspath`로 봐요.

### "테스트가 몇 개예요?"의 답은 셋이에요

![[te-08-3_세_가지_수.svg]]

Gradle이 세는 것은 가운데의 **사례**예요. 3,601번 비교하는 테스트도 사례로는 한 건이라, 도중에 틀리면 거기서 멈추고 뒤는 확인하지 않아요. 숫자를 말할 때는 무엇을 센 것인지 함께 말해요.

결과는 두 곳에 남아요. 사람은 HTML을, 도구는 XML을 읽어요.

![[te-08-5_Gradle_보고서.png]]

> [!quote]- 결과 파일 원본: XML
> `build/test-results/test/TEST-study.FeePolicyTest.xml`의 일부예요. 화면의 보고서는 `build/reports/tests/test/index.html`에 있어요.
> ```text out=unit/08-xml
> <testsuite name="study.FeePolicyTest" tests="10" skipped="0" failures="0" errors="0" timestamp="2026-12-23T18:07:26.258Z" hostname="vm" time="0.072">
>   <testcase name="초과 &quot;0&quot;초의 요금은 &quot;0&quot;원" classname="study.FeePolicyTest" time="0.041"/>
>   <testcase name="초과 &quot;1&quot;초의 요금은 &quot;200&quot;원" classname="study.FeePolicyTest" time="0.001"/>
>   <testcase name="초과 &quot;599&quot;초의 요금은 &quot;200&quot;원" classname="study.FeePolicyTest" time="0.001"/>
>   <testcase name="초과 &quot;600&quot;초의 요금은 &quot;200&quot;원" classname="study.FeePolicyTest" time="0.001"/>
>   <testcase name="rejectsNegativeOverage()" classname="study.FeePolicyTest" time="0.003"/>
>   <testcase name="matchesIndependentlyCountedStarts()" classname="study.FeePolicyTest" time="0.004"/>
> ```

보고서의 `"600"`에 따옴표가 있는 것은 JUnit 6부터 글자로 받은 인자를 따옴표로 감싸 보여주기 때문이에요. 빼려면 `@ParameterizedTest(quoteTextArguments = false)`로 적어요.

#### 실행 직전: 한 군데씩 망가뜨리면 빌드는 무슨 색일까요?

같은 프로젝트를 베껴 한 군데만 바꿔요. 여섯 가지 중 **초록색으로 끝나는 것**이 몇 개일지 골라 보세요.

**코드: 바꾼 곳**

```bash
# useJUnitPlatform 빠짐      tasks.test { }
# 폴더 이름이 src/tests       src/test → src/tests
# 붙은 태그를 뺌              @Tag("slow")를 붙이고 excludeTags("slow")
# @Test만 JUnit 4 것          import org.junit.Test
# 엔진이 없음                 junit-jupiter → junit-jupiter-params
# 없는 이름으로 거름           --tests 'study.FeeTest'
```

#### 실행 직후: 네 가지가 초록색이었어요

![[te-08-2_초록색_0건.svg]]

> [!quote]- 실행 기록 원본: Gradle 8.14.3
> `zero/zero.sh`
> ```text out=unit/08-zero-8
> Gradle 8.14.3
> 그대로 | 초록 | 10건
> useJUnitPlatform 빠짐 | 초록 | 0건
> 폴더 이름이 src/tests | 초록 | 0건 | :test NO-SOURCE
> 엔진 없이 도구만 | 빨강 | 0건 | :test FAILED
>     Cannot create Launcher without at least one TestEngine
> @Test만 JUnit 4 것 | 초록 | 8건
> 붙은 태그를 뺌 | 초록 | 0건
> 없는 이름으로 거름 | 빨강 | 0건 | :test FAILED
>     No tests found for given includes: [study.FeeTest](--tests filter)
> 한 번 더 실행 | 초록 | 10건 | :test UP-TO-DATE
> ```

> [!quote]- 실행 기록 원본: Gradle 9.4.1, 사례 수 검사
> `GRADLE=9.4.1 zero/zero.sh`
> ```text out=unit/08-zero-9
> Gradle 9.4.1
> 그대로 | 초록 | 10건
> useJUnitPlatform 빠짐 | 빨강 | 0건 | :test FAILED
>     There are test sources present and no filters are applied, but the test task did not discover any tests to e
> 폴더 이름이 src/tests | 초록 | 0건 | :test NO-SOURCE
> 엔진 없이 도구만 | 빨강 | 0건 | :test FAILED
> @Test만 JUnit 4 것 | 초록 | 8건
> 붙은 태그를 뺌 | 초록 | 0건
> 없는 이름으로 거름 | 빨강 | 0건 | :test FAILED
>     No tests found for given includes: [study.FeeTest](--tests filter)
> 한 번 더 실행 | 초록 | 10건 | :test UP-TO-DATE
> ```
> `GUARD=1 zero/zero.sh`
> ```text out=unit/08-zero-guard
> Gradle 8.14.3
> 그대로 | 초록 | 10건
> useJUnitPlatform 빠짐 | 빨강 | 0건
>     테스트 사례가 0건뿐이에요. 10건이어야 해요
> 폴더 이름이 src/tests | 빨강 | 0건 | :test NO-SOURCE
>     테스트 사례가 0건뿐이에요. 10건이어야 해요
> 엔진 없이 도구만 | 빨강 | 0건 | :test FAILED
>     Cannot create Launcher without at least one TestEngine
> @Test만 JUnit 4 것 | 빨강 | 8건
>     테스트 사례가 8건뿐이에요. 10건이어야 해요
> 붙은 태그를 뺌 | 빨강 | 0건
>     테스트 사례가 0건뿐이에요. 10건이어야 해요
> 없는 이름으로 거름 | 빨강 | 0건 | :test FAILED
>     No tests found for given includes: [study.FeeTest](--tests filter)
> 한 번 더 실행 | 초록 | 10건 | :test UP-TO-DATE
> ```

Gradle 9부터는 테스트 소스가 있는데 하나도 못 찾으면 실패해요(`failOnNoDiscoveredTests`). 좋아졌지만 전부는 아니에요.

- **폴더 이름이 틀리면** Gradle 눈에는 테스트 소스가 아예 없어요. `NO-SOURCE`라고 적고 지나가요.
- **태그로 다 빼면** "일부러 뺐다"고 보고 넘어가요.
- **JUnit 4에서 온 `@Test`** 하나가 가장 위험해요. 0건이 아니라 **10건이 8건으로** 줄어요. 두 메서드만 조용히 사라지고 나머지는 멀쩡히 돌아요.

### IDE와 빌드는 다른 길로 테스트를 찾을 수 있어요

`useJUnitPlatform`이 빠진 프로젝트도, JUnit의 실행기에 클래스를 직접 건네면 열 건을 모두 찾아요. IDE가 자기 실행기를 쓰면 바로 이 상황이 돼요.

> [!quote]- 실행 기록 원본: 실행기에 직접 물었을 때
> 이 책의 작은 실행기 `study.tool.Show`가 JUnit Platform을 직접 불러요. Gradle 설정은 읽지 않아요.
> ```text out=unit/08-launcher
> ✓ chargesOnlyStartedBlocks(long, long) > 초과 "0"초의 요금은 "0"원
> ✓ chargesOnlyStartedBlocks(long, long) > 초과 "1"초의 요금은 "200"원
> ✓ chargesOnlyStartedBlocks(long, long) > 초과 "599"초의 요금은 "200"원
> ✓ chargesOnlyStartedBlocks(long, long) > 초과 "600"초의 요금은 "200"원
> ✓ chargesOnlyStartedBlocks(long, long) > 초과 "601"초의 요금은 "400"원
> ✓ chargesOnlyStartedBlocks(long, long) > 초과 "1199"초의 요금은 "400"원
> ✓ chargesOnlyStartedBlocks(long, long) > 초과 "1200"초의 요금은 "400"원
> ✓ chargesOnlyStartedBlocks(long, long) > 초과 "1201"초의 요금은 "600"원
> ✓ rejectsNegativeOverage
> ✓ matchesIndependentlyCountedStarts
> 발견 10, 성공 10, 실패 0, 건너뜀 0
> ```

**정확히 말하면** IntelliJ는 Gradle 프로젝트의 테스트를 기본으로 Gradle에 맡겨요. 설정에서 IntelliJ IDEA 실행기로 바꿀 수 있고, 그때는 빌드 파일의 태그나 필터가 적용되지 않을 수 있어요. 둘이 다르면 **서버가 쓰는 쪽, 곧 `./gradlew test`의 결과**를 믿어요.

### 0건이면 길을 앞에서부터 따라가요

| 볼 곳 | 확인하는 방법 | 이런 원인이면 |
|---|---|---|
| 정말 이번에 돌았나 | 로그의 `:test`가 `UP-TO-DATE`, `NO-SOURCE`인지. 결과 파일의 시각 | 지난 결과를 다시 보고 있어요. `--rerun`이면 이 작업만 다시 돌아요 |
| 소스 자리 | `src/test/java` 아래인지, 패키지와 폴더가 맞는지 | 폴더 이름, 모듈을 잘못 고름 |
| 연결 | `useJUnitPlatform()`이 **그 모듈의** 테스트 작업에 있는지 | 새 모듈이나 새 테스트 작업에 빠뜨림 |
| 거르는 것 | `--tests`, `includeTags`, `excludeTags`, 파일 이름 패턴 | 이름을 바꿨는데 필터는 그대로 |
| 엔진과 `@Test` | import가 `org.junit.jupiter.api.Test`인지 | JUnit 4 예제를 붙여 넣음 |

> [!note]- 더 깊이: UP-TO-DATE는 거짓말인가요?
> 아니요. 입력이 그대로면 결과도 그대로라고 보고 건너뛴 거예요. 순수한 함수의 테스트에는 맞는 말이에요. 하지만 **외부 DB나 시각에 기대는 테스트**는 입력이 그대로여도 결과가 바뀔 수 있어요. 그런 테스트를 다시 확인할 때는 `--rerun-tasks`를 붙이거나 그 작업에 `outputs.upToDateWhen { false }`를 둬요.

### 사례 수를 빌드가 지키게 해요

**코드: `count-tests.gradle.kts`**

```kotlin src=count-tests.gradle.kts#guard
// 결과 파일에 적힌 사례를 세요. 10건보다 적으면 초록색으로 끝내지 않아요.
val countTests = tasks.register("countTests") {
    dependsOn("test")
    val results = fileTree(layout.buildDirectory.dir("test-results/test"))
    doLast {
        val cases = results.matching { include("*.xml") }
            .sumOf { Regex("<testcase ").findAll(it.readText()).count() }
        check(cases >= 10) { "테스트 사례가 ${cases}건뿐이에요. 10건이어야 해요" }
    }
}
tasks.named("check") { dependsOn(countTests) }
```

이 작업을 붙이면 여섯 가지가 모두 빨간색이 돼요. 테스트를 늘릴 때 숫자도 올려야 하니 귀찮아요. 모든 모듈에 두지 말고 **빠지면 큰일 나는 테스트**에만 둬요. 이름으로 지키는 방법은 [[TE-10부_성능과_지속적_통합#^te-38|38장]]에서 다뤄요.

### 열 건이 다 돌아도 놓치는 결함이 있어요

![[te-08-4_다섯_결함과_세_검사.svg]]

최대 600원으로 묶는 결함은 여덟 건을 모두 통과해요. 초과 1,801초에 800원이어야 하는데, 여덟 건의 가장 큰 값이 1,201초거든요. 구간을 따로 세어 3,601번 비교하는 테스트가 이것을 잡아요. 여기에도 끝은 있어요. **3,600초를 넘는 입력은 아무도 묻지 않았어요.**

> [!quote]- 실행 기록 원본: 다섯 결함
> 요금 식을 한 번에 하나씩 바꿔 `FeePolicyTest`를 돌렸어요.
> ```bash src=mutants.sh#mutants
> try '그대로'                   ''                                         same
> try 'M1 600초를 두 구간으로'   's|(overSeconds - 1) / 600|overSeconds / 600|'
> try 'M2 채운 구간만 셈'        's|(1 + (overSeconds - 1) / 600)|(overSeconds / 600)|'
> try 'M3 1초까지 무료'          's|overSeconds == 0|overSeconds <= 1|'
> try 'M4 최소 200원'            's|== 0) return 0|== 0) return 200|'
> try 'M5 최대 600원'            's|return 200 \* \(.*\);|return Math.min(600, 200 * \1);|'
> ```
> ```text out=unit/08-mutants
> 그대로 | 여덟 건 중 실패: 없음 | 3,601번 비교의 첫 실패: 없음
> M1 600초를 두 구간으로 | 여덟 건 중 실패: 600 1200 | 3,601번 비교의 첫 실패: 600
> M2 채운 구간만 셈 | 여덟 건 중 실패: 1 599 601 1199 1201 | 3,601번 비교의 첫 실패: 1
> M3 1초까지 무료 | 여덟 건 중 실패: 1 | 3,601번 비교의 첫 실패: 1
> M4 최소 200원 | 여덟 건 중 실패: 0 | 3,601번 비교의 첫 실패: 0
> M5 최대 600원 | 여덟 건 중 실패: 없음 | 3,601번 비교의 첫 실패: 1801
> ```

### 테스트를 시험해요: 표가 잘못돼도 눈치채나요?

`@CsvSource`의 글자도 틀릴 수 있어요. 세 가지 실수를 넣어 봤어요.

| 표에 적은 것 | 받는 쪽 | 결과 |
|---|---|---|
| `"600, 200, 999"` | 칸 둘 | **통과.** 남는 칸은 버려요 |
| `"600"` | 칸 둘 | 실패. `No ParameterResolver registered for parameter [long won]` |
| `"600, 2OO"` (영문자 O) | `long` | 실패. `Failed to convert String "2OO" to type long` |

아래 둘은 **설정 오류**예요. 요금이 틀렸다는 뜻이 아니에요. 칸이 남는 실수까지 잡으려면 JUnit 설정 `junit.jupiter.params.argumentCountValidation`을 `strict`로 둬요.

> [!quote]- 코드와 실행 기록 원본: CsvPitfalls.java
> ```java src=CsvPitfalls#pitfalls
> @ParameterizedTest(name = "칸이 남음: {0}초")
> @CsvSource("600, 200, 999")                 // 셋째 칸은 받을 곳이 없어요
> void extraColumn(long seconds, long won) { assertEquals(won, FeePolicy.price(seconds)); }
> 
> @ParameterizedTest(name = "칸이 모자람: {0}초")
> @CsvSource("600")
> void missingColumn(long seconds, long won) { assertEquals(won, FeePolicy.price(seconds)); }
> 
> @ParameterizedTest(name = "숫자가 아님: {0}초")
> @CsvSource("600, 2OO")                      // 0이 아니라 영문자 O예요
> void letterO(long seconds, long won) { assertEquals(won, FeePolicy.price(seconds)); }
> ```
> ```text out=unit/08-csv
> ✕ missingColumn(long, long) > 칸이 모자람: "600"초
>     ParameterResolutionException: No ParameterResolver registered for parameter [long won] in method [void study.ch08.CsvPitfalls.missingColumn(long,long)].
> ✕ letterO(long, long) > 숫자가 아님: "600"초
>     ParameterResolutionException: Error converting parameter at index 1: Failed to convert String "2OO" to type long
> ✓ extraColumn(long, long) > 칸이 남음: "600"초
> 발견 3, 성공 1, 실패 2, 건너뜀 0
> 종료 코드 1
> ```

### 무엇을 고를까요

| 같은 규칙을 여러 값으로 | 사례 수 | 하나가 틀리면 | 고를 때 |
|---|---|---|---|
| `@Test` 여러 개 | 값마다 1건 | 나머지는 계속 돌아요 | 값마다 이야기가 다를 때 |
| `@ParameterizedTest` | 값마다 1건 | 나머지는 계속 돌아요 | 같은 규칙, 값만 다를 때 |
| 반복문 하나 | 모두 합쳐 1건 | 거기서 멈춰요 | 수천 개를 따로 센 정답과 대조할 때 |

> [!note]- 실험 카드: 사라진 테스트 찾기
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 사례 10건이 실행되고 모두 통과 |
> | 잘못될 경우 | 결함을 잡는 테스트가 돌지 않은 채 배포해요 |
> | 실행 범위 | Gradle 빌드와 JUnit. 제품 코드는 요금 함수 하나 |
> | 준비와 행동 | `fee-lab`을 베껴 한 군데만 바꾸고 `test`를 실행해요 |
> | 기대값의 출처 | 표의 여덟 줄과 메서드 둘을 직접 센 10 |
> | 오류 신호 | 결과 파일의 `<testcase>` 수 |
> | 놓칠 수 있는 위험 | 수는 맞는데 검증이 빈 테스트([[TE-1부_테스트가_알려_주는_것#^te-01|01장]]) |
> | 다음 확인 | CI에서 필수 테스트가 빠졌는지 [[TE-10부_성능과_지속적_통합#^te-38|38장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 테스트는 소스 폴더, 빌드 작업, JUnit Platform, 엔진을 차례로 지나야 실행되고, 어느 하나가 끊기면 사라져요.
2. 빌드가 초록색인 것은 실패가 없었다는 뜻일 뿐이라서, 결과 파일의 사례 수와 실행 시각을 함께 봐요.
3. 메서드 수, 사례 수, 비교 횟수는 다르며, 보고서의 숫자는 사례 수예요.

**직접 바꿔 볼 과제**: `fee-lab`의 `@CsvSource`에 `"1801, 800"`을 더하고 `./gradlew test`를 실행하세요. 사례 수가 몇이 되나요? 그다음 요금 식을 최대 600원으로 바꾸면 몇 건이 실패하나요?

**면접 질문**: "로컬에서는 테스트가 도는데 CI에서는 0건입니다. 어떻게 찾겠습니까?" → [[TE_면접_질문#^iv-08|면접 질문 08]]

문제 풀기는 [[TE_연습문제#^ex-08|연습문제 08]].

**다음 장으로 넘어갈 기준**: 지금 쓰는 프로젝트에서 결과 XML을 열어 사례 수를 말하고, 그 수가 맞는지 확인할 방법을 하나 댈 수 있으면 넘어가요.

### 출처

- [JUnit 6.0.3 개요](https://docs.junit.org/6.0.3/overview.html): Platform, Jupiter, Vintage의 역할.
- [JUnit 6.0.3 매개변수 테스트](https://docs.junit.org/6.0.3/writing-tests/parameterized-classes-and-tests.html): 글자를 자료형으로 바꾸기, 남는 인자 무시, 따옴표 표시.
- [Gradle 9 업그레이드 안내](https://docs.gradle.org/current/userguide/upgrading_major_version_9.html): 테스트를 하나도 못 찾으면 실패하는 변경.
- [IntelliJ IDEA: Gradle 테스트](https://www.jetbrains.com/help/idea/work-with-tests-in-gradle.html): 기본 실행기와 바꾸는 방법.
- 직접 실행: `_실습/unit/fee-lab`, `_실습/unit/zero/`([[TE_검증_기록과_참고자료#^a02|A02]], [[TE_검증_기록과_참고자료#^a03|A03]]). **증거의 수준**: Gradle 8.14.3과 9.4.1, JUnit 6.0.3에서 확인했어요. IDE는 실행하지 않았어요.

---

## 09장. 하나씩 돌리면 되는데 같이 돌리면 왜 깨질까? ^te-09

### 먼저 답부터

**앞의 테스트가 남긴 것을 뒤의 테스트가 보기 때문이에요. 테스트마다 자기 데이터를 새로 만들면 순서도, 함께 도는 것도 상관없어져요.**

![[te-09-1_순서마다_다른_범인.svg]]

- 실패한 테스트가 범인이 아닐 수 있어요. **먼저 지나간 테스트**를 보세요.
- 순서를 고정하면 증상이 숨을 뿐이에요. **함께 쓰는 것**을 끊어야 해요.
- 순서에 안전해도 **동시에 도는 것**에는 안전하지 않을 수 있어요.

### 어떤 일이 있었나요

> 원장 테스트를 하나씩 눌러 보면 셋 다 초록색이에요. 그런데 클래스를 통째로 돌리면 하나가 빨간색이 돼요. 테스트를 하나 더 넣었더니 이번에는 **다른 테스트**가 빨간색이 됐어요. 고친 것도 없는데요.

이 장을 마치면 테스트 사이에서 새는 것을 네 자리(정적 필드, 파일, 포트, 설정)에서 찾아 끊을 수 있어요. [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-08|08장]]의 실행 방법을 알면 돼요.

### 지킬 약속: 어떤 순서로 돌려도 결과가 같아요

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 원장 테스트 셋 |
| 처음 상태 | 테스트마다 **빈 원장** |
| 일어나는 일 | 하나씩, 순서를 섞어서, 동시에 실행해요 |
| 기대 결과 | 세 방법 모두 셋 다 통과 |
| 있으면 안 되는 일 | 먼저 돈 테스트에 따라 결과가 바뀌는 것 |

### 정적 필드는 테스트가 끝나도 남아요

#### 실행 직전: 이 셋은 몇 가지 순서에서 모두 통과할까요?

순서는 여섯 가지예요. 하나씩 돌리면 모두 통과하는 테스트예요.

**코드: 원장 하나를 셋이 함께 써요**

```java src=SharedLedgerTests#shared
class SharedLedgerTests {
    // 세 테스트가 같이 써요
    static final List<Integer> LEDGER = new ArrayList<>();

    @Test void 처음에는_비어_있다() {
        assertEquals(0, LEDGER.size());
    }
    @Test void 한_구간을_적으면_한_건이다() {
        LEDGER.add(200);
        assertEquals(1, LEDGER.size());
    }
    @Test void 두_구간을_적으면_합계가_400원이다() {
        LEDGER.add(200);
        LEDGER.add(200);
        assertEquals(400, LEDGER.stream().mapToInt(won -> won).sum());
    }
}
```

#### 실행 직후: 모두 통과하는 순서는 없어요

첫 화면의 표가 순서 세 가지의 결과예요. 아무도 원장을 비우지 않으니, 뒤에 오는 테스트는 앞에서 적은 것을 보게 돼요.

> [!quote]- 실행 기록 원본: 하나씩, 그리고 순서 세 가지
> 하나씩 실행했어요.
> ```text out=unit/09-alone
> ✓ 처음에는_비어_있다
> ✓ 한_구간을_적으면_한_건이다
> ✓ 두_구간을_적으면_합계가_400원이다
> ```
> 순서를 섞는 시드를 바꿔 가며 셋을 함께 실행했어요. 표의 순서 가, 나, 다가 차례로 시드 3, 7, 5예요.
> ```text out=unit/09-orders
> 시드 3
> ✓ 처음에는_비어_있다
> ✓ 두_구간을_적으면_합계가_400원이다
> ✕ 한_구간을_적으면_한_건이다
> 시드 7
> ✓ 처음에는_비어_있다
> ✓ 한_구간을_적으면_한_건이다
> ✕ 두_구간을_적으면_합계가_400원이다
> 시드 5
> ✓ 두_구간을_적으면_합계가_400원이다
> ✕ 처음에는_비어_있다
> ✕ 한_구간을_적으면_한_건이다
> ```

**고치는 데는 단어 하나면 돼요.** `static`을 지우면 테스트마다 새 원장을 써요.

```java src=OwnLedgerTest#own
class OwnLedgerTest {
    final List<Integer> ledger = new ArrayList<>();  // static을 뺐을 뿐이에요
```

**정확히 말하면** JUnit은 기본으로 정해진, 그러나 **일부러 알아보기 어렵게 만든** 순서로 메서드를 실행해요. 순서에 기대지 말라는 뜻이에요. `@Order`로 순서를 고정하면 빨간색은 사라지지만, 하나만 골라 돌리거나 새 테스트를 끼우는 순간 다시 깨져요.

순서를 섞으려면 이렇게 적어요. 시드를 적어 두면 같은 순서를 다시 만들 수 있어요.

```properties
junit.jupiter.testmethod.order.default = org.junit.jupiter.api.MethodOrderer$Random
junit.jupiter.execution.order.random.seed = 7
```

`src/test/resources/junit-platform.properties`에 넣어요. `7`은 원하는 수로 바꾸고, 줄째로 지우면 실행할 때마다 달라져요.

### JUnit은 테스트마다 객체를 새로 만들어요

![[te-09-2_객체는_테스트마다_새로.svg]]

그래서 `static`이 없는 필드는 저절로 깨끗해요. `static` 필드는 클래스에 하나뿐이라 모든 객체가 함께 써요.

| 자리 | 언제 도나요 | 두면 좋은 것 | 조심할 것 |
|---|---|---|---|
| `@BeforeEach` | 테스트마다 앞에서 | 새 데이터, 새 객체 | 모든 테스트에 필요하지 않은 준비를 쌓지 않아요 |
| `@AfterEach` | 테스트마다 뒤에서. **실패해도** 돌아요 | 켠 서버 끄기, 바꾼 설정 되돌리기 | 다음 테스트의 준비를 여기서 하지 않아요 |
| `@BeforeAll` | 클래스에서 한 번 | 서버나 DB처럼 켜는 데 오래 걸리는 것 | 바뀌는 데이터를 넣지 않아요 |
| `@Nested` | 안쪽 묶음의 테스트 앞에서, 바깥 준비 **다음에** | "반납한 뒤에는"처럼 상황을 겹쳐 쌓을 때 | 세 겹이 넘으면 준비를 읽기 어려워요 |

> [!quote]- 코드와 실행 기록 원본: LifecycleTest.java
> ```java src=LifecycleTest#life
> static int made;
> final int me = ++made;                       // 객체가 만들어질 때마다 1씩 커져요
> 
> @BeforeAll  static void once()  { say("BeforeAll   서버처럼 비싼 것을 한 번 켜요"); }
> @BeforeEach void fresh()        { say("  BeforeEach  객체 " + me); }
> @AfterEach  void clean()        { say("  AfterEach   객체 " + me); }
> @AfterAll   static void close() { say("AfterAll    켠 것을 한 번 꺼요"); }
> 
> @Test void a() { say("    테스트 a   객체 " + me); }
> @Test void b() { say("    테스트 b   객체 " + me); }
> 
> @Nested class 안쪽_묶음 {
>     @BeforeEach void more() { say("  BeforeEach  안쪽 준비. 바깥 준비가 끝난 뒤예요"); }
>     @Test void c() { say("    테스트 c   객체 " + me); }
> }
> ```
> ```text out=unit/09-life
> BeforeAll   서버처럼 비싼 것을 한 번 켜요
>   BeforeEach  객체 1
>     테스트 a   객체 1
>   AfterEach   객체 1
> ✓ a
>   BeforeEach  객체 2
>     테스트 b   객체 2
>   AfterEach   객체 2
> ✓ b
>   BeforeEach  객체 3
>   BeforeEach  안쪽 준비. 바깥 준비가 끝난 뒤예요
>     테스트 c   객체 3
>   AfterEach   객체 3
> ✓ 안쪽_묶음 > c
> AfterAll    켠 것을 한 번 꺼요
> 발견 3, 성공 3, 실패 0, 건너뜀 0
> ```

> [!note]- 더 깊이: 객체를 한 번만 만들게 할 수도 있나요?
> `@TestInstance(Lifecycle.PER_CLASS)`를 붙이면 클래스마다 객체를 하나만 만들어요. `@BeforeAll`을 `static` 없이 쓸 수 있어 편하지만, 모든 필드가 함께 쓰는 것이 돼요. 바뀌는 필드가 있다면 `@BeforeEach`에서 새로 만들어야 해요.

### 파일은 어제의 실행도 기억해요

![[te-09-3_어제의_파일.svg]]

정적 필드는 프로그램이 끝나면 사라지지만 파일과 DB는 남아요. 그래서 **내 컴퓨터에서만** 실패하거나, **서버에서 두 번째 빌드부터** 실패해요.

| 고정된 자리 | 이 테스트만의 자리 |
|---|---|
| `Path.of(…, "receipt.csv")` | `@TempDir Path folder` |

```java src=ReceiptTempDirTest#temp
@Test void 영수증_한_장을_쓰면_한_줄이다(@TempDir Path folder) throws IOException {
    Path file = folder.resolve("receipt.csv");  // 이 테스트만의 새 폴더

    Receipts.append(file, "R1,200");

    assertEquals(1, Files.readAllLines(file).size());
}  // 끝나면 폴더째 지워요
```

> [!quote]- 코드와 실행 기록 원본: ReceiptFileTests.java
> ```java src=ReceiptFileTests#fixed
> @Test void 영수증_한_장을_쓰면_한_줄이다() throws IOException {
>     Path file = Path.of(System.getProperty("java.io.tmpdir"), "receipt.csv");
> 
>     Receipts.append(file, "R1,200");
> 
>     assertEquals(1, Files.readAllLines(file).size());
> }
> ```
> ```text out=unit/09-file
> [1번째 실행]
> ✓ 영수증_한_장을_쓰면_한_줄이다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> [2번째 실행]
> ✕ 영수증_한_장을_쓰면_한_줄이다
>     AssertionFailedError: expected: <1> but was: <2>
>     at ReceiptFileTests.java:18
> 발견 1, 성공 0, 실패 1, 건너뜀 0
> ```

### 끄지 않은 서버는 다음 테스트를 넘어뜨려요

`@BeforeEach`에서 18080번 포트로 서버를 켜고 끄는 것을 잊었어요.

```text out=unit/09-port
✓ a_상태_확인
✕ b_요금_조회
    BindException: Address already in use
    at FixedPortTests.java:18
발견 2, 성공 1, 실패 1, 건너뜀 0
종료 코드 1
```

켠 채로 둔 테스트는 **통과하고**, 그다음 테스트가 준비하다 실패해요. 두 가지를 함께 고쳐요. 끝나면 끄고, 포트 번호로 **0**을 줘서 비어 있는 포트를 받아요.

```java src=AnyPortTest#port
HttpServer server;

@BeforeEach void start() throws IOException {
    // 0은 "빈 포트를 골라 줘요"
    server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    server.start();
}

@AfterEach void stop() { server.stop(0); }
```

**포트**는 한 컴퓨터 안에서 프로그램을 구별하는 번호예요. 번호를 고정하면 다른 빌드가 같은 번호를 쓰는 날 실패해요.

### 되돌려 놓아도 동시에 돌면 깨져요

![[te-09-4_되돌려도_겹치면.svg]]

바꾼 설정을 `finally`에서 되돌리면 어떤 순서로도 통과해요. 하지만 **병렬 실행**(parallel execution)을 켜면 되돌리기 전의 값을 옆 테스트가 읽어요.

```text out=unit/09-parallel
✕ 낮에는_한_구간이_200원이다
✓ 심야에는_한_구간이_300원이다
    AssertionFailedError: expected: <200> but was: <300>
    at PriceSwitchTests.java:32
발견 2, 성공 1, 실패 1, 건너뜀 0
종료 코드 1
```

> [!quote]- 코드 원본: PriceSwitchTests.java
> 둘이 겹치는 순간을 `CountDownLatch`로 일부러 만들었어요. 그래서 병렬이면 늘 실패해요. 실제 코드에서는 가끔만 실패해서 더 찾기 어려워요.
> ```java src=PriceSwitchTests#parallel
> @Test void 심야에는_한_구간이_300원이다() throws Exception {
>     price = 300;
>     try {
>         raised.countDown();
>         asked.await(1, SECONDS);
>         assertEquals(300, price);
>     } finally {
>         price = 200;                                        // 되돌려 놓아요
>     }
> }
> 
> @Test void 낮에는_한_구간이_200원이다() throws Exception {
>     raised.await(1, SECONDS);  // 상대가 바꾼 뒤에 물어요
>     int seen = price;
>     asked.countDown();
>     assertEquals(200, seen);
> }
> ```
> 병렬을 끄면 둘 다 통과해요.
> ```text out=unit/09-parallel-off
> ✓ 낮에는_한_구간이_200원이다
> ✓ 심야에는_한_구간이_300원이다
> 발견 2, 성공 2, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

고치는 순서는 이래요. 먼저 **요금을 인자로 넘겨서** 함께 쓰는 설정을 없애요. 없앨 수 없으면 `@ResourceLock("price")`를 두 테스트에 붙여, 같은 이름끼리는 겹치지 않게 해요.

**정확히 말하면** JUnit의 병렬 실행은 기본으로 꺼져 있어요. `junit.jupiter.execution.parallel.enabled=true`로 켜고, `junit.jupiter.execution.parallel.mode.default=concurrent`까지 줘야 메서드들이 실제로 겹쳐요. Gradle의 `maxParallelForks`는 다른 것이에요. JVM을 여러 개 띄우므로 정적 필드는 나뉘지만, **파일, 포트, DB는 여전히 함께 써요.**

### 중요한 값만 적는 데이터 빌더

![[te-09-5_저장소는_함께_대여는_따로.svg]]

함께 쓰는 DB를 매번 비우는 것은 느려요. 겹치지 않는 대여를 만들면 비우지 않아도 돼요.

```java src=OwnDataTest#own
@Test void 정각에_반납하면_한_구간만_적는다() {
    Rental rental = aRental().returnedAfterFree(600).build();

    charge(rental);

    // 전체 건수가 아니라 내 대여만 봐요
    assertEquals(200, SHARED.get(rental.id()));
}
```

이런 도우미를 **테스트 데이터 빌더**(test data builder)라고 해요. 이 테스트에 중요한 값은 `600` 하나뿐이고, 그것만 눈에 보여요. 전체 건수를 세는 검증(`count() == 1`)을 쓰면 옆 테스트의 데이터가 끼어들 때 다시 깨져요.

> [!quote]- 코드 원본: RentalBuilder.java
> 부를 때마다 새 번호를 써요. 시작 시각은 고정했어요. 오늘 날짜를 쓰면 내일 다른 답이 나와요([[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-11|11장]]).
> ```java src=RentalBuilder#builder
> public class RentalBuilder {
>     private static final AtomicLong NEXT = new AtomicLong();
>     private final String id = "R" + NEXT.incrementAndGet();     // 겹치지 않아요
>     private final Instant startedAt = Instant.parse("2026-05-18T00:00:37Z");
>     private Instant returnedAt;
> 
>     public static RentalBuilder aRental() { return new RentalBuilder(); }
> 
>     public RentalBuilder returnedAfterFree(long seconds) {
>         returnedAt = startedAt.plus(Duration.ofMinutes(60)).plusSeconds(seconds);
>         return this;
>     }
> 
>     public Rental build() { return new Rental(id, "U1", startedAt, Duration.ofMinutes(60), returnedAt); }
> }
> ```

고친 테스트와 자물쇠를 건 테스트를, 순서를 섞고 동시에 돌렸어요.

```text out=unit/09-fixed
OwnLedgerTest: 발견 3, 성공 3, 실패 0, 건너뜀 0
ReceiptTempDirTest: 발견 1, 성공 1, 실패 0, 건너뜀 0
AnyPortTest: 발견 2, 성공 2, 실패 0, 건너뜀 0
OwnDataTest: 발견 2, 성공 2, 실패 0, 건너뜀 0
PriceLockTest: 발견 2, 성공 2, 실패 0, 건너뜀 0
```

### 테스트를 시험해요: 섞어 돌려서 숨은 의존을 찾아요

순서 의존은 평소에 초록색이라 찾기 어려워요. 하루에 한 번은 시드를 바꿔 섞어 돌리고, 실패하면 **시드를 적어요.** 실패한 테스트를 혼자 돌려서 통과하면 앞의 테스트를 반씩 줄여 가며 함께 돌려요. 둘만 남으면 둘이 함께 쓰는 것을 찾아요.

### 무엇을 고를까요

| 방법 | 순서에 안전 | 동시에 안전 | 비용 | 고를 때 |
|---|---|---|---|---|
| 테스트마다 새 객체 | 네 | 네 | 거의 없음 | 메모리의 데이터는 늘 |
| 겹치지 않는 키로 자기 데이터 | 네 | 네 | 전체를 세는 검증을 못 써요 | 함께 쓰는 DB, 저장소 |
| 앞에서 모두 비우기 | 네 | **아니요** | 비우는 시간 | 병렬을 쓰지 않는 DB 테스트([[TE-6부_저장소와_트랜잭션_테스트#^te-21\|21장]]) |
| 잠가서 겹치지 않게 | 네 | 네 | 그만큼 느려요 | 없앨 수 없는 전역 설정 |
| `@Order`로 순서 고정 | **숨길 뿐** | 아니요 | 하나만 돌릴 수 없어요 | 단계가 이어지는 여정 하나를 나눠 적을 때만 |

> [!note]- 실험 카드: 원장을 함께 쓴 세 테스트
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 하나씩, 섞어서, 동시에 돌려도 결과가 같아요 |
> | 잘못될 경우 | 멀쩡한 코드를 의심하거나, 진짜 실패를 "원래 그래"라며 넘겨요 |
> | 실행 범위 | 한 JVM. 메모리, 임시 파일, 로컬 포트 |
> | 준비와 행동 | 시드 3, 5, 7로 순서를 바꾸고, 병렬을 켜요 |
> | 기대값의 출처 | 하나씩 돌린 결과 |
> | 오류 신호 | 시드에 따라 실패한 테스트의 이름이 바뀜 |
> | 놓칠 수 있는 위험 | 시드 셋이 모든 순서는 아니에요. 다른 클래스와의 순서도 있어요 |
> | 다음 확인 | DB 데이터 정리 [[TE-6부_저장소와_트랜잭션_테스트#^te-21|21장]], 가끔 실패하는 테스트 조사 [[TE-9부_테스트가_결함을_찾아내는_능력#^te-35|35장]] |

### 스스로 확인하기

**핵심 세 문장**

1. JUnit은 테스트마다 객체를 새로 만들지만 정적 필드, 파일, 포트, 전역 설정은 함께 써서 앞 테스트의 흔적이 새요.
2. 실행 순서를 고정하는 것은 증상을 숨기는 것이고, 테스트마다 자기 데이터를 만드는 것이 고치는 거예요.
3. 바꾼 값을 되돌려 놓으면 순서에는 안전하지만, 동시에 실행하면 되돌리기 전의 값이 보일 수 있어요.

**직접 바꿔 볼 과제**: `SharedLedgerTests`에 `@BeforeEach void clear() { LEDGER.clear(); }`를 더하고 시드 세 개로 돌려 보세요. 모두 통과하나요? 그다음 병렬을 켜고 여러 번 돌리면 무엇이 위험한지 적으세요.

**면접 질문**: "테스트가 전체로 돌릴 때만 실패합니다. 어떻게 원인을 찾습니까?" → [[TE_면접_질문#^iv-09|면접 질문 09]]

문제 풀기는 [[TE_연습문제#^ex-09|연습문제 09]].

**다음 장으로 넘어갈 기준**: 자기 프로젝트의 테스트에서 `static` 필드, 고정된 경로, 고정된 포트를 하나 찾아 어떻게 끊을지 말할 수 있으면 넘어가요.

### 출처

- [JUnit 6.0.3 실행 순서](https://docs.junit.org/6.0.3/writing-tests/test-execution-order.html): 정해져 있지만 일부러 알아보기 어렵게 한 기본 순서, `MethodOrderer.Random`.
- [JUnit 6.0.3 테스트 객체의 수명](https://docs.junit.org/6.0.3/writing-tests/test-instance-lifecycle.html), [병렬 실행](https://docs.junit.org/6.0.3/writing-tests/parallel-execution.html), [`@TempDir`](https://docs.junit.org/6.0.3/writing-tests/built-in-extensions.html).
- [Gradle: Java 테스트](https://docs.gradle.org/current/userguide/java_testing.html): `maxParallelForks`로 JVM을 여러 개 띄우기.
- 직접 실행: `_실습/unit/study-lab`의 `study.ch09`. **증거의 수준**: 한 JVM, 로컬 포트와 임시 파일.

---

## 10장. 실패 메시지를 보면 원인이 바로 보일까? ^te-10

### 먼저 답부터

**검증문이 물은 만큼만 보여요. "참인가?"를 물으면 틀렸다는 것만, 내용을 물으면 무엇이 더 있는지까지 말해 줘요.**

![[te-10-1_메시지_셋.svg]]

- 실패 메시지는 **코드를 열지 않은 사람**이 읽는 보고서예요.
- 예외 테스트는 **어디서 난 예외인지**까지 확인해야 해요.
- 돈은 단위를 정하고 정확히 비교해요. 오차를 봐주면 1원이 새요.

### 어떤 일이 있었나요

> 새벽에 빌드가 실패했어요. 메시지는 `expected: <true> but was: <false>` 한 줄이에요. 무엇이 참이어야 했는지 몰라서 코드를 열고, 로그를 더 찍고, 다시 돌렸어요. 한편 "환불 한도를 넘으면 거절한다"는 테스트는 늘 초록색이었는데, 알고 보니 **한도 규칙이 코드에 아예 없었어요.**

이 장을 마치면 메시지만 보고 원인을 좁히는 검증을 쓰고, 엉뚱한 예외로 통과하는 테스트를 고칠 수 있어요. 검증문([[TE-1부_테스트가_알려_주는_것#^te-01|01장]])을 알면 돼요.

### 지킬 약속: 실패가 이유를 말해요

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 같은 구간이 두 번 적힌 원장, 받은 600원보다 많은 800원 환불 요청 |
| 처음 상태 | 원장의 정답은 1구간과 2구간이 한 건씩 |
| 일어나는 일 | 같은 결함을 여러 검증문으로 물어요 |
| 기대 결과 | 메시지에 **무엇이, 얼마나** 다른지 나와요 |
| 있으면 안 되는 일 | 규칙을 빼도 초록색인 예외 테스트 |

### 물은 것만 메시지에 나와요

첫 화면의 세 검증은 모두 "1구간이 두 번 적힌" 원장을 봐요.

**코드: 같은 결함을 묻는 세 가지 방법**

```java src=MessageTests#vague
@Test void 참인지만_물어요() {
    assertTrue(LEDGER.size() == 2);
}
@Test void 개수를_비교해요() {
    assertEquals(2, LEDGER.size(), "원장 건수");
}
@Test void 내용을_비교해요() {
    assertThat(LEDGER).extracting(Charge::block, Charge::won)
            .containsExactly(tuple(1, 200L), tuple(2, 200L));
}
```

> [!quote]- 실행 기록 원본: 메시지 셋
> ```text out=unit/10-message
> ✕ 개수를_비교해요
>     AssertionFailedError: 원장 건수 ==> expected: <2> but was: <3>
>     at MessageTests.java:22
> ✕ 내용을_비교해요
>     AssertionFailedError: Expecting actual:
>       [(1, 200L), (1, 200L), (2, 200L)]
>     to contain exactly (and in same order):
>       [(1, 200L), (2, 200L)]
>     but some elements were not expected:
>       [(1, 200L)]
>     at MessageTests.java:26
> ✕ 참인지만_물어요
>     AssertionFailedError: expected: <true> but was: <false>
>     at MessageTests.java:19
> 발견 3, 성공 0, 실패 3, 건너뜀 0
> 종료 코드 1
> ```

마지막 것은 **AssertJ**예요. 기대와 실제를 문장처럼 이어 적는 검증 도구이고, `testImplementation("org.assertj:assertj-core:3.27.7")` 한 줄로 더해요. `extracting`은 객체에서 볼 칸만 뽑고, `tuple`은 그 칸들의 묶음이에요.

| 도구 | 편한 자리 | 조심할 것 |
|---|---|---|
| JUnit의 `assertEquals` | 값 하나 | 기대값이 **앞**이에요. 바꾸면 메시지가 거꾸로 나와요 |
| AssertJ의 `assertThat` | 목록, 객체의 여러 칸 | `assertThat(실제)`에서 끝나면 **아무것도 검사하지 않아요.** 뒤에 `isEqualTo` 같은 것이 와야 해요 |

### 예외를 넓게 잡으면 규칙이 없어도 통과해요

#### 실행 직전: 환불 한도 규칙을 지워도 초록색인 테스트는 무엇일까요?

받은 돈은 600원인데 800원을 돌려달라고 해요. 규칙대로라면 `RefundRejected`가 나야 해요.

**코드: 넓게 잡은 두 테스트**

```java src=WideCatchTests#wide
@Test void 예외_종류를_넓게_잡아요() {
    Rental forgotten = null;  // 준비를 빠뜨렸어요
    assertThrows(RuntimeException.class,
            () -> RefundUnderTest.accept(forgotten, 600, 800));
}

@Test void 준비하다_난_예외로_통과해요() {
    assertThrows(IllegalArgumentException.class, () -> {
        Rental rental = rental(" ");  // 여기서 이미 터져요
        RefundUnderTest.accept(rental, 600, 800);
    });
}
```

#### 실행 직후: 둘 다 규칙이 없어도 초록색이에요

![[te-10-2_규칙을_빼도_초록.svg]]

두 테스트를 통과시킨 예외는 한도 규칙에서 나오지 않았어요.

![[te-10-3_예외가_난_자리.svg]]

**고친 코드: 준비는 밖에서, 종류는 좁게, 이유까지**

```java src=WideCatchTests#narrow
@Test void 받은_돈보다_많이_요청하면_거절한다() {
    Rental rental = rental("R1");  // 준비는 람다 밖에서

    RefundRejected e = assertThrows(RefundRejected.class,
            () -> RefundUnderTest.accept(rental, 600, 800));  // 한 번만 불러요

    assertEquals("OVER_CHARGED", e.code);  // 이유까지 확인해요
    assertEquals("R1", e.rentalId);
}
```

`assertThrows`는 잡은 예외를 돌려줘요. 그 안의 값으로 **왜 거절됐는지**를 확인해요. 규칙을 지우면 이제 이렇게 말해 줘요.

```text
Expected study.refund.RefundRejected to be thrown, but nothing was thrown.
```

> [!quote]- 코드와 실행 기록 원본: 규칙이 있을 때와 뺐을 때
> 검사받는 코드예요. 거절한 이유를 글이 아니라 `code`라는 값으로 들고 있어요.
> ```java src=refund/Refund#refund
> public static long accept(Rental rental, long charged, long won) {
>     if (won > charged) throw new RefundRejected("OVER_CHARGED", rental.id(), charged, won);
>     return charged - won;
> }
> ```
> `./show study.ch10.WideCatchTests`
> ```text out=unit/10-wide-on
> ✓ 예외_종류를_넓게_잡아요
> ✓ 준비하다_난_예외로_통과해요
> ✓ 받은_돈보다_많이_요청하면_거절한다
> 발견 3, 성공 3, 실패 0, 건너뜀 0
> 종료 코드 0
> ```
> `./show study.ch10.WideCatchTests -Drule=off`
> ```text out=unit/10-wide-off
> ✓ 예외_종류를_넓게_잡아요
> ✓ 준비하다_난_예외로_통과해요
> ✕ 받은_돈보다_많이_요청하면_거절한다
>     AssertionFailedError: Expected study.refund.RefundRejected to be thrown, but nothing was thrown.
>     at WideCatchTests.java:34
> 발견 3, 성공 2, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

**정확히 말하면** `assertThrows(X.class, …)`는 X와 **그 자식** 예외를 모두 받아요. `RuntimeException`을 적으면 `NullPointerException`도 통과해요. 꼭 그 종류여야 하면 `assertThrowsExactly`를 써요. 예외의 **글**은 자주 바뀌니 전체를 비교하지 말고, 코드나 대여 번호처럼 약속한 칸을 비교해요.

### 목록은 무엇을 약속했는지에 맞춰 물어요

![[te-10-4_목록_검증_다섯.svg]]

`containsOnly`는 이름과 달리 **중복을 알아채지 못해요.** "이 밖의 것은 없다"는 뜻이지 "한 번씩만 있다"는 뜻이 아니에요. 원장에서는 이 차이가 곧 돈이에요.

| 약속 | 쓸 것 |
|---|---|
| 순서까지 정해져 있다(최신순 목록) | `containsExactly` |
| 순서는 상관없고, 빠짐과 중복이 없어야 한다 | `containsExactlyInAnyOrder` |
| 다른 것이 섞여 있어도 된다 | `contains` |

**정확히 말하면** SQL에 `ORDER BY`가 없으면 결과의 순서는 약속되지 않아요. 순서까지 비교하면 오늘은 통과하고 어느 날 실패해요. 순서가 약속이 아닌데 `containsExactly`를 쓰는 것도 잘못된 테스트예요.

> [!quote]- 코드와 실행 기록 원본: CollectionTests.java
> ```java src=CollectionTests#lists
> @Test void contains()                    { assertThat(ACTUAL).contains(1, 2); }
> @Test void containsOnly()                { assertThat(ACTUAL).containsOnly(1, 2); }
> @Test void containsExactlyInAnyOrder()   { assertThat(ACTUAL).containsExactlyInAnyOrder(1, 2); }
> @Test void containsExactly()             { assertThat(ACTUAL).containsExactly(1, 2); }
> @Test void hasSize()                     { assertThat(ACTUAL).hasSize(2); }
> ```
> ```text out=unit/10-lists
> 실제 [1,2]: ✓ containsOnly ✓ containsExactlyInAnyOrder ✓ containsExactly ✓ contains ✓ hasSize
> 실제 [2,1]: ✓ containsOnly ✓ containsExactlyInAnyOrder ✕ containsExactly ✓ contains ✓ hasSize
> 실제 [1,1,2]: ✓ containsOnly ✕ containsExactlyInAnyOrder ✕ containsExactly ✓ contains ✕ hasSize
> 실제 [1,2,3]: ✕ containsOnly ✕ containsExactlyInAnyOrder ✕ containsExactly ✓ contains ✕ hasSize
> 실제 [1]: ✕ containsOnly ✕ containsExactlyInAnyOrder ✕ containsExactly ✕ contains ✕ hasSize
> ```

### 돈은 단위를 정하고 정확히 비교해요

![[te-10-5_돈을_비교하는_네_가지.svg]]

- `double`은 0.1을 정확히 담지 못해요. 0.1과 0.2를 더하면 `0.30000000000000004`예요.
- `BigDecimal`의 `equals`는 **자릿수**까지 같아야 해요. 크기만 보려면 `isEqualByComparingTo`를 써요.

원화처럼 쪼개지지 않는 돈은 이 책의 요금처럼 **`long`에 원 단위로** 담아요. 1센트 단위가 있는 돈은 센트로 세거나 `BigDecimal`을 쓰고, 어디서 반올림하는지를 정해서 그 자리를 따로 시험해요. 이름에도 단위를 적어요. `won`과 `cents`를 더하는 실수는 `amount`라는 이름 뒤에 숨어요.

오차를 주는 비교는 온도나 거리처럼 **재는 값**에 써요. 세는 값에는 쓰지 않아요.

> [!quote]- 코드와 실행 기록 원본: MoneyTests.java
> ```java src=MoneyTests#money
> @Test void 소수를_double로_더하면() {
>     assertEquals(0.3, 0.1 + 0.2);
> }
> @Test void 자릿수가_다른_BigDecimal을_equals로() {
>     assertEquals(new BigDecimal("200"), new BigDecimal("200.00"));
> }
> @Test void 자릿수가_다른_BigDecimal을_크기로() {
>     assertThat(new BigDecimal("200.00")).isEqualByComparingTo("200");
> }
> @Test void 오차를_1까지_봐주면() {
>     assertThat(199.0).isCloseTo(200.0, within(1.0));  // 1원이 모자란데 통과해요
> }
> ```
> ```text out=unit/10-money
> ✕ 자릿수가_다른_BigDecimal을_equals로
>     AssertionFailedError: expected: <200> but was: <200.00>
>     at MoneyTests.java:17
> ✕ 소수를_double로_더하면
>     AssertionFailedError: expected: <0.3> but was: <0.30000000000000004>
>     at MoneyTests.java:14
> ✓ 오차를_1까지_봐주면
> ✓ 자릿수가_다른_BigDecimal을_크기로
> 발견 4, 성공 2, 실패 2, 건너뜀 0
> 종료 코드 1
> ```

### 관련된 결과는 한꺼번에 물어요

반납 뒤에는 상태, 금액, 부과 건수를 봐요. 하나씩 물으면 처음 틀린 곳에서 멈춰요.

| 방법 | 메시지에 나온 것 |
|---|---|
| `assertEquals` 세 줄 | 금액만. 부과가 두 건인 것은 모른 채 끝나요 |
| `assertAll` | 금액 400원, 부과 2건. **두 번 적어서 두 배**라는 것이 보여요 |

> [!quote]- 코드와 실행 기록 원본: SeveralResultsTests.java
> ```java src=SeveralResultsTests#several
> @Test void 하나씩_물어요() {
>     assertEquals("RETURNED", ACTUAL.state(), "상태");
>     assertEquals(200, ACTUAL.won(), "금액");
>     assertEquals(1, ACTUAL.charges(), "부과 건수");  // 여기까지 오지 못해요
> }
> @Test void 한꺼번에_물어요() {
>     assertAll("반납 결과",
>             () -> assertEquals("RETURNED", ACTUAL.state(), "상태"),
>             () -> assertEquals(200, ACTUAL.won(), "금액"),
>             () -> assertEquals(1, ACTUAL.charges(), "부과 건수"));
> }
> ```
> ```text out=unit/10-several
> ✕ 한꺼번에_물어요
>     MultipleFailuresError: 반납 결과 (2 failures)
>     	org.opentest4j.AssertionFailedError: 금액 ==> expected: <200> but was: <400>
>     	org.opentest4j.AssertionFailedError: 부과 건수 ==> expected: <1> but was: <2>
>     at SeveralResultsTests.java:19
> ✕ 하나씩_물어요
>     AssertionFailedError: 금액 ==> expected: <200> but was: <400>
>     at SeveralResultsTests.java:15
> 발견 2, 성공 0, 실패 2, 건너뜀 0
> 종료 코드 1
> ```

검증문이 여러 개인 것은 문제가 아니에요. **한 행동의 결과**라면 한 테스트에 함께 둬요. 두 행동을 이어 붙인 테스트는 나눠요. 앞의 행동이 실패하면 뒤의 행동은 확인하지 못하니까요.

### 테스트를 시험해요: 실패하는 메시지를 읽어 보세요

새 테스트를 쓰면 기대값을 일부러 틀리게 바꿔 한 번 실패시켜요. 메시지에서 세 가지를 찾아요. **무엇을 비교했나, 기대는, 실제는.** 하나라도 없으면 다음 사람은 코드를 열어야 해요. 예외 테스트는 규칙을 지워서 실패시켜요. 지워도 초록색이면 다른 예외를 잡고 있는 거예요.

### 무엇을 고를까요

| 상황 | 고를 것 | 고르지 않는 이유 |
|---|---|---|
| 값 하나, 외부 도구 없이 | `assertEquals(기대, 실제, "무엇")` | `assertTrue(a == b)`는 값을 숨겨요 |
| 객체의 여러 칸 | AssertJ `extracting`, 또는 record끼리 비교 | 긴 `toString` 비교는 칸 하나가 늘면 모두 깨져요 |
| 관련된 결과 여럿 | `assertAll`이나 AssertJ `assertSoftly` | 뒤의 검증이 앞의 성공에 기대면 쓰지 않아요 |
| 예외 | 좁은 종류와 약속한 칸 | 메시지 글 전체 비교는 문구를 고칠 때마다 깨져요 |

> [!note]- 실험 카드: 규칙을 지워도 통과한 예외 테스트
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 받은 돈보다 많이 돌려주지 않아요 |
> | 잘못될 경우 | 600원을 받고 800원을 돌려줘요 |
> | 실행 범위 | 환불 함수 하나 |
> | 준비와 행동 | 규칙이 있는 구현과 없는 구현에 같은 테스트 셋을 돌려요 |
> | 기대값의 출처 | "800은 600보다 크다"는 약속 |
> | 오류 신호 | `Expected RefundRejected to be thrown, but nothing was thrown` |
> | 놓칠 수 있는 위험 | 정각(600원 환불)의 허용, 두 번 나눠 요청해서 한도를 넘는 경우 |
> | 다음 확인 | HTTP 오류 응답으로 바뀌는지 [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-17|17장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 실패 메시지는 검증문이 물은 만큼만 알려주므로 참과 거짓이 아니라 값과 내용을 비교해요.
2. 예외 테스트는 준비를 람다 밖에 두고, 좁은 종류와 거절 이유까지 확인해야 엉뚱한 예외로 통과하지 않아요.
3. 목록은 순서·중복·빠짐 중 무엇이 약속인지에 맞춰 검증문을 고르고, 돈은 단위를 정해 오차 없이 비교해요.

**직접 바꿔 볼 과제**: 규칙의 `won > charged`를 `won >= charged`로 바꾸면 이 장의 테스트 중 무엇이 실패하나요? 하나도 없다면 어떤 값을 넣은 테스트를 더해야 하나요?

**면접 질문**: "예외가 발생하는지 검증하는 테스트에서 자주 하는 실수는 무엇입니까?" → [[TE_면접_질문#^iv-10|면접 질문 10]]

문제 풀기는 [[TE_연습문제#^ex-10|연습문제 10]].

**다음 장으로 넘어갈 기준**: 기존 테스트의 `assertTrue`나 넓은 `assertThrows`를 하나 골라, 고친 뒤 규칙을 지워 실패하는 것까지 보면 넘어가요.

### 출처

- [JUnit 6.0.3 검증문](https://docs.junit.org/6.0.3/writing-tests/assertions.html), [예외 다루기](https://docs.junit.org/6.0.3/writing-tests/exception-handling.html): `assertThrows`와 `assertThrowsExactly`의 차이.
- [AssertJ 문서](https://assertj.github.io/doc/): 목록 검증, `extracting`, soft assertion.
- [Java 21 BigDecimal](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/math/BigDecimal.html#equals(java.lang.Object)): `equals`가 자릿수까지 비교.
- 직접 실행: `study.ch10`. **증거의 수준**: 한 JVM. JUnit 6.0.3과 AssertJ 3.27.7의 실제 메시지예요.

---

## 11장. 정해진 시간과 임의 값을 어떻게 통제할까? ^te-11

### 먼저 답부터

**코드가 "지금"과 "아무 값"을 스스로 꺼내지 않고 밖에서 받게 해요. 그러면 테스트가 시계를 멈추고 같은 값을 다시 뽑을 수 있어요.**

![[te-11-1_멈춘_시계로_묻기.svg]]

- 시각은 **순간**(`Instant`)으로 계산하고, 사람이 읽을 때만 시간대를 붙여요.
- 임의 값은 **시드를 적어 둬야** 실패를 다시 만날 수 있어요.
- 시계는 하나가 아니에요. 테스트의 시계를 멈춰도 DB의 시계는 가요.

### 어떤 일이 있었나요

> 요금 테스트가 내 노트북에서는 통과하고 서버에서는 실패해요. 노트북은 한국 시간, 서버는 UTC예요. 또 다른 테스트는 한 달에 한 번쯤 실패하는데, 다시 돌리면 통과해요. 임의의 초를 뽑아 넣는 테스트였고 **무엇을 뽑았는지는 남아 있지 않았어요.**

이 장을 마치면 시계와 시드를 밖에서 넣고, 그 통제가 닿지 않는 곳(다른 스레드, DB)을 말할 수 있어요. 요금 규칙([[TE-1부_테스트가_알려_주는_것#^te-00|00장]])을 알면 돼요.

### 지킬 약속: 언제 어디서 돌려도 같은 요금이에요

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 한국 시간 2026-05-18 09:00:37에 시작한 60분 대여, 계산하는 시각, 알려진 반납 시각 |
| 처음 상태 | 무료가 끝나는 때는 10:00:37 |
| 일어나는 일 | 시계를 여러 시각에 멈춰 두고 요금을 물어요 |
| 기대 결과 | 반납을 알면 **계산 시각과 반납 시각 중 이른 쪽**까지, 모르면 계산 시각까지 |
| 있으면 안 되는 일 | 컴퓨터의 시간대나 실행한 시각에 따라 요금이 바뀌는 것 |

### "지금"을 밖에서 받아요

**코드: 시계를 받는 요금 계산**

```java src=UsageFee#fee
/** 대여 한 건의 지금 요금. "지금"은 밖에서 받은 시계에게 물어요. */
public class UsageFee {
    private final Clock clock;

    public UsageFee(Clock clock) { this.clock = clock; }

    public long overSeconds(Rental rental) {
        Instant now = clock.instant();
        Instant returned = rental.returnedAt();
        // 둘 중 이른 쪽
        Instant end = returned != null && returned.isBefore(now) ? returned : now;
        return Math.max(0, Duration.between(rental.freeUntil(), end).toSeconds());
    }

    public long won(Rental rental) { return FeePolicy.price(overSeconds(rental)); }
}
```

`Clock`은 자바에 들어 있는 **시계 자리**예요. 운영에서는 `Clock.systemUTC()`를, 테스트에서는 `Clock.fixed(…)`로 멈춘 시계를 넣어요. 이렇게 필요한 것을 밖에서 넣어 주는 것을 **의존성 주입**(dependency injection)이라고 해요.

**코드: 일곱 시각을 표로 물어요**

```java src=UsageFeeTest#seven
@ParameterizedTest(name = "{0}에 계산, 반납 {1}: 초과 {2}초, {3}원",
        quoteTextArguments = false)
@CsvSource(nullValues = "모름", value = {
        "10:00:36, 모름, 0, 0",
        "10:00:37, 모름, 0, 0",
        "10:00:38, 모름, 1, 200",
        "10:10:37, 모름, 600, 200",
        "10:10:38, 모름, 601, 400",
        "10:31:00, 모름, 1823, 800",
        "10:31:00, 10:15:37, 900, 400"
})
void 정해진_시각의_요금(String now, String returned, long over, long won) {
    Clock clock = Clock.fixed(at(now), ZoneOffset.UTC);  // 이 시각에 멈춘 시계
    Rental rental = rental(returned == null ? null : at(returned));

    assertEquals(over, new UsageFee(clock).overSeconds(rental));
    assertEquals(won, new UsageFee(clock).won(rental));
}
```

> [!quote]- 실행 기록 원본: 일곱 줄과 나머지 둘
> ```text out=unit/11-fee
> ✓ 정해진_시각의_요금(String, String, long, long) > 10:00:36에 계산, 반납 null: 초과 0초, 0원
> ✓ 정해진_시각의_요금(String, String, long, long) > 10:00:37에 계산, 반납 null: 초과 0초, 0원
> ✓ 정해진_시각의_요금(String, String, long, long) > 10:00:38에 계산, 반납 null: 초과 1초, 200원
> ✓ 정해진_시각의_요금(String, String, long, long) > 10:10:37에 계산, 반납 null: 초과 600초, 200원
> ✓ 정해진_시각의_요금(String, String, long, long) > 10:10:38에 계산, 반납 null: 초과 601초, 400원
> ✓ 정해진_시각의_요금(String, String, long, long) > 10:31:00에 계산, 반납 null: 초과 1823초, 800원
> ✓ 정해진_시각의_요금(String, String, long, long) > 10:31:00에 계산, 반납 10:15:37: 초과 900초, 400원
> ✓ 시작보다_이른_반납은_거절한다
> ✓ 한국_시간으로_적어도_UTC로_적어도_같은_순간이다
> 발견 9, 성공 9, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

10:31:00이 두 번 나와요. 반납을 모르면 1,823초로 800원, 10:15:37 반납을 알면 900초로 400원이에요. **시각이 아니라 아는 사실이 답을 바꿔요.** 이 차이가 나중에 보정 이야기가 돼요([[TE-11부_통합_프로젝트와_설계_면접#^te-41|41장]]).

### 벽시계 숫자끼리 빼면 시간대가 사라져요

#### 실행 직전: 이 테스트는 UTC 컴퓨터에서 얼마를 낼까요?

무료가 끝나고 600초가 지난 순간이에요. 한국 시간으로 맞춘 노트북에서는 200원이 나와요.

**코드: 컴퓨터의 시간대로 바꿔서 빼요**

```java src=WallClockTests#zone
static long won(LocalDateTime startedAt, Instant now) {
    // 컴퓨터의 시간대
    LocalDateTime local = LocalDateTime.ofInstant(now, ZoneId.systemDefault());
    long over = Duration.between(startedAt.plusMinutes(60), local).toSeconds();
    return FeePolicy.price(Math.max(0, over));
}

@Test void 무료가_끝나고_600초면_200원이다() {
    // 한국 시각
    LocalDateTime startedAt = LocalDateTime.parse("2026-05-18T09:00:37");
    Instant now = Instant.parse("2026-05-18T01:10:37Z");  // 한국 10:10:37

    assertEquals(200, won(startedAt, now));
}
```

#### 실행 직후: 같은 순간인데 200원과 0원이에요

![[te-11-2_같은_순간_두_표기.svg]]

> [!quote]- 실행 기록 원본: 시간대만 바꿔 실행
> ```text out=unit/11-zone
> [컴퓨터의 시간대가 Asia/Seoul]
> ✓ 무료가_끝나고_600초면_200원이다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> [컴퓨터의 시간대가 UTC]
> ✕ 무료가_끝나고_600초면_200원이다
>     AssertionFailedError: expected: <200> but was: <0>
>     at WallClockTests.java:23
> 발견 1, 성공 0, 실패 1, 건너뜀 0
> ```

`LocalDateTime`은 벽에 걸린 시계의 숫자예요. 어느 나라 벽인지는 적혀 있지 않아요. `Instant`는 세계 어디서나 같은 **순간**이에요. `10:00:37+09:00`과 `01:00:37Z`는 같은 순간의 두 표기예요. `Z`는 UTC라는 뜻이에요.

```java src=UsageFeeTest#same
@Test void 한국_시간으로_적어도_UTC로_적어도_같은_순간이다() {
    Instant seoul = OffsetDateTime.parse("2026-05-18T10:00:37+09:00").toInstant();
    Instant utc = Instant.parse("2026-05-18T01:00:37Z");

    assertEquals(utc, seoul);
    Clock inUtc = Clock.fixed(utc, ZoneOffset.UTC);
    Clock inSeoul = Clock.fixed(seoul, ZoneId.of("Asia/Seoul"));
    assertEquals(new UsageFee(inUtc).won(rental(null)),
            new UsageFee(inSeoul).won(rental(null)));
}
```

| 자료형 | 담는 것 | 쓸 자리 |
|---|---|---|
| `Instant` | 순간 하나 | 저장, 비교, 빼기 |
| `ZonedDateTime`, `ZoneId` | 순간과 지역 규칙 | "매일 아침 9시"처럼 지역의 시각이 약속일 때 |
| `LocalDateTime` | 벽시계 숫자 | 시간대를 따로 아는 자리에서만 |

**정확히 말하면** 테스트에서 `TimeZone.setDefault(…)`로 컴퓨터의 시간대를 바꾸는 방법은 JVM 전체에 영향을 줘요. 동시에 도는 다른 테스트가 깨질 수 있어요([[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-09|09장]]). 시간대는 바꾸지 말고 인자로 넘겨요. 여러 시간대에서 돌려 보고 싶으면 `-Duser.timezone=UTC`로 **프로세스를 따로** 띄워요.

### 임의 값에는 시드를 붙여 둬요

![[te-11-4_시드가_있으면_다시_만나요.svg]]

**코드: 뽑은 값과 시드를 메시지에 남겨요**

```java src=SeedTests#seed
@Test void 임의의_초_다섯_개() {
    long seed = Long.getLong("seed", System.nanoTime());
    Random random = new Random(seed);
    for (int i = 0; i < 5; i++) {
        long over = random.nextLong(2400);
        assertEquals(FeePolicy.price(over), capped(over),
                "seed=" + seed + " over=" + over);
    }
}
```

**시드**(seed)는 임의 값을 만드는 시작 숫자예요. 시드가 같으면 뽑히는 값도 차례도 같아요. 실패 메시지에 `seed=7 over=2220`이 남으니, `-Dseed=7`로 다시 돌리고 `2220`은 고정된 예로 옮겨 적어요.

> [!quote]- 실행 기록 원본: seed=7
> ```text out=unit/11-seed
> ✕ 임의의_초_다섯_개
>     AssertionFailedError: seed=7 over=2220 ==> expected: <800> but was: <600>
>     at SeedTests.java:20
> 발견 1, 성공 0, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

ID도 같은 방법으로 다뤄요. `UUID.randomUUID()`를 코드 안에서 부르면 테스트는 결과의 ID를 미리 알 수 없어요. `Supplier<String> ids`를 받아 두면 테스트에서 `() -> "R1"`을 넣을 수 있어요. 다만 값이 중요하지 않다면 "비어 있지 않다"만 확인하고 두는 편이 단순해요.

### 코루틴의 가상 시계는 자기 안에서만 가요

Kotlin의 `runTest`는 `delay(10분)`을 **기다리지 않고** 건너뛰어요. 진짜 시간이 아니라 테스트 안의 **가상 시간**(virtual time)을 앞으로 돌리기 때문이에요.

**코드: 10분 뒤의 안내**

```kotlin src=VirtualTimeTest#virtual
@Test
fun `10분 뒤의 안내를 기다리지 않고 확인한다`() = runTest {
    val sent = mutableListOf<String>()
    // 가상 시계를 함께 쓰는 디스패처
    val waiting = StandardTestDispatcher(testScheduler)
    launch { ReturnReminder(waiting, sent::add).remind("R1") }

    // 정각의 일은 아직 하지 않아요
    advanceTimeBy(10.minutes); assertEquals(0, sent.size)
    runCurrent();              assertEquals(listOf("R1 반납 시간이에요"), sent)
}
```

`ReturnReminder`는 기다릴 자리(`CoroutineDispatcher`)를 밖에서 받아요. **디스패처**(dispatcher)는 코루틴을 어느 스레드에서 돌릴지 정하는 것이에요. 코드 안에서 `Dispatchers.IO`를 직접 쓰면 가상 시계가 닿지 않아요.

![[te-11-3_멈춘_시계가_닿는_곳.svg]]

```text out=unit/11-virtual
delay(10분): 가상 600,000 ms, 실제 0.1초 미만
Dispatchers.Default에서 delay(300): 가상 0 ms, 실제 0.3초
Thread.sleep(300): 가상 0 ms, 실제 0.3초
delay(10분) 동안 시스템 시계는 0초 갔어요
✓ 가상 시간이 닿는 곳과 닿지 않는 곳
✓ 10분 뒤의 안내를 기다리지 않고 확인한다
발견 2, 성공 2, 실패 0, 건너뜀 0
```

> [!quote]- 코드 원본: ReturnReminder.kt, 재는 코드
> ```kotlin src=ReturnReminder#reminder
> /** 10분을 기다렸다가 반납 안내를 보내요. 어느 스레드에서 기다릴지는 밖에서 받아요. */
> class ReturnReminder(private val waiting: CoroutineDispatcher, private val send: (String) -> Unit) {
>     suspend fun remind(rentalId: String) = withContext(waiting) {
>         delay(10.minutes)
>         send("$rentalId 반납 시간이에요")
>     }
> }
> ```
> ```kotlin src=VirtualTimeTest#measure
> @Test
> fun `가상 시간이 닿는 곳과 닿지 않는 곳`() = runTest {
>     report("delay(10분)") { delay(10.minutes) }
>     report("Dispatchers.Default에서 delay(300)") { withContext(Dispatchers.Default) { delay(300) } }
>     report("Thread.sleep(300)") { Thread.sleep(300) }
>     val before = System.currentTimeMillis()
>     delay(10.minutes)
>     println("delay(10분) 동안 시스템 시계는 ${(System.currentTimeMillis() - before) / 1000}초 갔어요")
> }
> ```

**정확히 말하면** `advanceTimeBy(10.minutes)`는 정확히 10분에 예약된 일은 **아직 실행하지 않아요.** 그래서 `runCurrent()`로 그 순간의 일을 실행하기 전후를 나눠 확인했어요. 가상 시간은 스레드가 겹치는 문제를 찾아 주지 않아요. 한 스레드에서 차례로 돌거든요.

### DB는 자기 시계로 적어요

테스트의 시계를 2026-05-18로 멈추고 한 줄을 저장했어요. 앱이 넣은 시각과 DB가 넣은 시각을 비교해요.

```sql src=db-clock.sql#clock
CREATE TABLE charge (
  rental_id  VARCHAR(20) PRIMARY KEY,
  charged_at DATETIME NOT NULL,  -- 앱이 시계에게 물어 넣어요
  -- DB가 자기 시계로 넣어요
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);
INSERT INTO charge (rental_id, charged_at) VALUES ('R1', '2026-05-18 01:00:37');
SELECT charged_at, created_at, charged_at = created_at AS same FROM charge;
```

MySQL 8.4가 돌려준 결과예요.

```text out=unit/11-db-clock
+---------------------+---------------------+------+
| charged_at          | created_at          | same |
+---------------------+---------------------+------+
| 2026-05-18 01:00:37 | 2026-12-23 18:08:07 |    0 |
+---------------------+---------------------+------+
```

앱의 시계는 멈췄지만 DB의 `CURRENT_TIMESTAMP`는 **실제로 실행한 날**을 적었어요. "60분이 지난 대여"를 SQL의 `NOW()`로 찾는 코드는 시계를 주입해도 통제되지 않아요.

기준 시각을 **파라미터로 넘기는** SQL(`WHERE free_until < :now`)로 바꾸면 테스트가 정한 시각이 끝까지 가요. 여러 서버의 시계가 조금씩 다를 때 DB 시각 하나로 맞추려는 설계도 있어요. 그때는 DB 시각을 읽어 오는 쪽을 테스트에서 바꿔 끼워요.

### 테스트를 시험해요: 시계를 1초 움직여 보세요

`Clock.fixed`에 넣은 시각을 1초 뒤로 옮겨 10:10:37을 10:10:38로 바꾸면 200원이 400원이 돼야 해요. 그대로라면 코드가 주입한 시계 대신 `Instant.now()`를 어딘가에서 부르고 있는 거예요. 제품 코드에서 `now()`를 인자 없이 부르는 곳을 검색해 보는 것도 빠른 방법이에요.

### 무엇을 고를까요

| 방법 | 통제하는 것 | 통제하지 못하는 것 | 고를 때 |
|---|---|---|---|
| `Clock` 주입 | 그 시계에 묻는 코드 | 라이브러리와 DB의 시각 | 시각으로 판단하는 규칙의 기본 |
| 시각을 인자로 | 그 함수 전체 | 없음 | 계산만 하는 순수 함수 |
| `Instant.now()`를 가로채기(Mockito 정적 모의) | 그 스레드의 호출 | 다른 스레드 | 고칠 수 없는 옛 코드에 잠깐([[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-15\|15장]]) |
| `runTest`와 테스트 디스패처 | `delay`, `withTimeout` | `Thread.sleep`, 다른 디스패처 | 코루틴의 대기와 만료 |
| 실제로 기다리기 | 없음 | | 마지막 수단. 짧은 한도와 함께([[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-30\|30장]]) |

> [!note]- 실험 카드: 멈춘 시계의 일곱 시각
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 요금은 순간의 차이로만 정해져요 |
> | 잘못될 경우 | 서버를 옮기거나 시간대가 다르면 요금이 바뀌어요 |
> | 실행 범위 | 시간 계산과 요금 함수. DB 시각은 따로 MySQL 8.4에서 |
> | 준비와 행동 | 시계를 일곱 자리에 멈추고, 시간대만 바꿔 다시 실행해요 |
> | 기대값의 출처 | 지시된 일곱 줄의 표. 초과 초를 손으로 뺐어요 |
> | 오류 신호 | 기대 200, 실제 0 |
> | 놓칠 수 있는 위험 | 서버마다 시계가 다른 것, 서머타임이 있는 지역 |
> | 다음 확인 | 시간과 저장을 잇고 늦게 온 반납까지 [[TE-11부_통합_프로젝트와_설계_면접#^te-41|41장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 시각과 임의 값을 밖에서 받게 하면 테스트가 시계를 멈추고 같은 시드로 실패를 다시 만들 수 있어요.
2. 계산은 `Instant`로 하고 시간대는 보여줄 때만 붙여야, 컴퓨터의 설정이 바뀌어도 같은 답이 나와요.
3. 주입한 시계와 가상 시간은 그것에 묻는 코드에만 닿고, 다른 디스패처·`Thread.sleep`·DB의 시계는 따로 가요.

**직접 바꿔 볼 과제**: `UsageFeeTest`의 표에 "10:15:37에 반납했는데 10:10:00에 계산한" 줄을 더하세요. 반납 시각이 계산 시각보다 뒤예요. 이 함수는 얼마를 내나요? 그것이 옳은지, 아니면 거절해야 하는지 질문을 하나 적으세요.

**면접 질문**: "현재 시각에 의존하는 로직을 어떻게 테스트합니까?" → [[TE_면접_질문#^iv-11|면접 질문 11]]

문제 풀기는 [[TE_연습문제#^ex-11|연습문제 11]].

**다음 장으로 넘어갈 기준**: 제품 코드의 `now()`나 `random` 하나를 골라 밖에서 받게 바꾸고, 그래도 통제되지 않는 시계를 하나 말할 수 있으면 넘어가요.

### 출처

- [Java 21 Clock](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/time/Clock.html), [Instant](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/time/Instant.html).
- [kotlinx-coroutines-test](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-test/): `runTest`의 가상 시간, `advanceTimeBy`와 `runCurrent`, 디스패처 주입.
- [MySQL 8.4 날짜와 시간 함수](https://dev.mysql.com/doc/refman/8.4/en/date-and-time-functions.html): `CURRENT_TIMESTAMP`.
- 일곱 시각의 규칙은 이 책의 학습용 약속이에요([[TE_검증_기록과_참고자료#^a04|A04]]).
- 직접 실행: `study.ch11`, `_실습/unit/db-clock`. **증거의 수준**: 한 JVM, MySQL 8.4 컨테이너 하나.
