---
tags: [infra, java, spring]
---
# 3부. 코드를 실행 가능한 산출물로 만든다 ^part-03

이전: [[IF-2부_요청이_사용자에게_돌아오는_길|2부]] · [[IF_학습_로드맵|학습 로드맵]] · 다음: [[IF-4부_Docker와_실행_환경|4부]]

> [!abstract] 3부에서 할 수 있게 되는 일
> "지금 돌고 있는 것이 어느 소스인가요?"에 **번호 셋**으로 답해요. 내 컴퓨터에서만 되는 빌드의 까닭을 다섯 가지 가운데서 찾아요. 같은 JAR가 다른 답을 하는 까닭을 설정의 순서로 설명하고, 시험이 통과한 뒤에도 남는 위험을 말해요.

![[if-p3_이번_부에서_다룰_곳.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-08\|08장]] | Git 커밋 하나에서 무엇이 만들어질까? | 커밋, JAR의 해시, 실행본을 한 줄로 이어요 |
| [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-09\|09장]] | 로컬에서는 빌드되는데 CI에서 왜 깨질까? | 소스 말고 빌드에 들어가는 다섯 가지를 견줘요 |
| [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-10\|10장]] | 같은 JAR로 다른 결과가 나오는 이유는? | 어느 설정이 이겼는지 실제 답으로 확인해요 |
| [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-11\|11장]] | 테스트가 통과하면 배포해도 될까? | 시험마다 증명하는 범위와 남는 위험을 갈라요 |

> [!note] 이번 부의 실험
> 자바 21.0.13과 Maven 3.9.11, Gradle로 진짜 빌드했어요. 사내 저장소는 내 컴퓨터에 띄운 HTTPS 서버로 흉내 냈고, 인증서도 그 자리에서 만들었어요. 회사의 저장소와 진짜 CI는 쓰지 않았어요. GitHub Actions는 [[IF-10부_CI와_소프트웨어_공급망#^if-36|36장]]에서 다뤄요.

---

## 08장. Git 커밋 하나에서 무엇이 만들어질까? ^if-08

**먼저 알면 좋은 것**: [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-00|00장]]의 같은 JAR, 두 설정 · 이전 [[IF-2부_요청이_사용자에게_돌아오는_길#^if-07|07장]] · 다음 [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-09|09장]]

### 먼저 답부터

**커밋은 소스의 이름이고, 해시는 파일의 이름이고, 실행본은 파일에 설정을 더한 것이에요. 셋을 이어 적어 두어야 "무엇을 배포했나"에 답할 수 있어요.**

![[if-08-1_커밋에서_실행본까지.svg]]

- 같은 커밋을 두 번 빌드하면 **다른 파일**이 나올 수 있어요.
- 태그는 옮겨 붙일 수 있는 이름표예요. 커밋 번호는 옮길 수 없어요.
- 가지 둘이 저마다 통과해도, 합친 결과는 **다시** 검사해야 해요.

### 먼저 예상해 보세요

> 같은 커밋을 같은 컴퓨터에서 3초 간격으로 두 번 빌드했어요. 소스도 자바도 라이브러리도 같아요. 두 JAR의 해시는 같을까요?

### 커밋 번호는 내용에서 나온 이름이에요

**커밋**은 그 순간의 파일 전체와 앞선 커밋, 만든 사람과 시각, 메시지를 묶은 기록이에요. 이 묶음에서 계산한 값이 `git log`에 보이는 번호예요. 내용이 한 글자라도 다르면 번호가 달라요.

| 이름 | 가리키는 것 | 움직이나 |
|---|---|---|
| 커밋 번호 | 그 순간의 소스 전체 | 안 움직여요 |
| **가지** (branch, 브랜치) | 어떤 줄기의 마지막 커밋 | 커밋할 때마다 움직여요 |
| **태그** (tag) | 붙여 둔 커밋 하나 | 보통 안 움직이지만 **옮길 수 있어요** |

```text out=scripts/08-build lines=22-25
[이름표는 움직일 수 있어요]
  v1.0.0이 가리키는 커밋: 54224f4
  누군가 v1.0.0을 다시 붙인 뒤: bc6f5a4
  먼저 받아 간 폴더 a의 v1.0.0: 54224f4
```

![[if-08-3_이름표는_옮겨_붙어요.svg]]

그래서 배포 기록에는 태그만 적지 않고 **커밋 번호**를 함께 적어요. 이미지의 태그도 똑같아요. [[IF-4부_Docker와_실행_환경#^if-13|13장]]에서 다시 봐요.

### 같은 커밋에서 다른 파일이 나왔어요

커밋 하나를 폴더 네 곳에 받아 저마다 빌드했어요. 앞의 둘은 그냥, 뒤의 둘은 시각을 고정했어요.

```text out=scripts/08-build lines=6-12
[커밋 54224f4 하나를 네 곳에서 빌드]
  a의 테스트: Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
폴더  빌드 방법                  JAR의 SHA-256 앞 12자
a     그냥                       60a5c674a4dd
b     그냥, 3초 뒤               d30a6b7c9c38
c     시각을 커밋 시각으로 고정  20bf9d1c42c1
d     시각을 고정, 3초 뒤        20bf9d1c42c1
```

![[if-08-2_같은_커밋_네_번.svg]]

무엇이 달랐는지 두 JAR를 열어 견줬어요. JAR는 파일을 묶은 zip이라서 안을 볼 수 있어요.

```python src=08-build.sh#diff lines=3-8
import sys, zipfile
x, y = (zipfile.ZipFile(f) for f in sys.argv[1:])
same = [n for n in x.namelist() if x.read(n) == y.read(n)]
late = [n for n in same if x.getinfo(n).date_time != y.getinfo(n).date_time]
print(f'  들어 있는 파일 {len(x.namelist())}개 가운데 내용이 같은 것 {len(same)}개')
print(f'  내용은 같은데 적힌 시각만 다른 것 {len(late)}개. 예: {late[-1]}')
```

```text out=scripts/08-build lines=14-16
[a와 b는 무엇이 다른가]
  들어 있는 파일 183개 가운데 내용이 같은 것 183개
  내용은 같은데 적힌 시각만 다른 것 15개. 예: BOOT-INF/layers.idx
```

내용은 모두 같고 **적힌 시각**만 달라요. 시각을 정해 주면 언제 빌드해도 같은 바이트가 나와요.

```bash
T=$(git show -s --format=%cI HEAD)             # 커밋한 시각
mvn -B clean verify -Dproject.build.outputTimestamp="$T"
```

**정확히 말하면** 이것으로 끝은 아니에요. Maven 문서는 자바의 **큰 버전**이 다르거나 줄바꿈이 다른 운영체제에서 빌드하면 결과가 달라진다고 해요. 해시가 다르면 "틀렸다"가 아니라 "무엇이 달랐나"를 물어야 해요.

### 빌드가 만드는 것은 하나가 아니에요

| 들어가는 것 | 나오는 것 | 어디에 쓰나 |
|---|---|---|
| 소스, 설정 파일 | `ride-api.jar.original` | 우리 코드만 든 작은 JAR |
| 라이브러리 49개 | `ride-api.jar` | **실행하는 파일.** 라이브러리까지 들어 있어요 |
| 시험 코드 | 시험 결과 기록 | CI가 통과를 판단해요 |

Maven이 먼저 작은 JAR를 만들고, 스프링 부트의 도구가 라이브러리를 넣어 다시 싸요. 배포할 것은 뒤의 것이에요.

```text out=scripts/08-build lines=27-34
[JAR 안]
  META-INF/MANIFEST.MF
  org/springframework/boot/loader/launch/JarLauncher.class
  BOOT-INF/classes/lab/RideApp.class
  BOOT-INF/classes/application.properties
  BOOT-INF/lib/ 아래의 라이브러리 49개
  ride-api.jar 23945KB
  ride-api.jar.original 4KB
```

### 따로 통과한 둘을 합치면 깨질 수 있어요

한 사람은 메서드 이름을 `of`에서 `total`로 고쳤고, 다른 사람은 옛 이름을 부르는 새 파일을 만들었어요.

```bash src=08-merge.sh#merge lines=1-7
git switch -q -c rename                      # 가지 1: 메서드 이름을 고쳐요
sed -i 's/of(/total(/g' Fee.java; at 09:10 commit -qam "of를 total로"; A=$(check)
git switch -q main; git switch -q -c receipt # 가지 2: 옛 이름으로 새 파일을 만들어요
echo 'class Receipt { String text() { return "요금 " + Fee.of(10); } }' > Receipt.java
git add .; at 09:20 commit -q -m "영수증"; B=$(check)
git switch -q main; at 09:30 merge -q --no-ff rename -m "rename 병합"
at 09:40 merge -q --no-ff receipt -m "receipt 병합"; code=$?; C=$(check)
```

```text out=scripts/08-merge lines=1-7
[가지마다 따로 검사]
  rename:  컴파일 성공, 2000원
  receipt: 컴파일 성공, 2000원

[main에 둘 다 병합한 뒤]
  git merge 종료 코드 0, 충돌한 파일 0개
  검사: 컴파일 실패: cannot find symbol, symbol: method of(int)
```

Git은 **같은 자리**를 서로 다르게 고쳤을 때 충돌이라고 해요. 다른 파일이니 조용히 합쳤어요. 뜻이 부딪힌 것은 컴파일러만 알아요.

```mermaid
flowchart LR
    A["요금 계산"] --> B["rename<br>따로 검사: 통과"]
    A --> C["receipt<br>따로 검사: 통과"]
    B --> D["main에 병합<br>검사: 실패"]
    C --> D
```

그래서 CI는 가지를 따로 보는 대신 **합친 결과**를 검사해요. GitHub Actions의 `pull_request`는 기본으로 합쳐 본 커밋을 검사해요([[IF-10부_CI와_소프트웨어_공급망#^if-37|37장]]).

### 일부러 깨 봐요: 커밋하지 않은 수정이 섞였어요

급한 김에 소스 한 줄을 고치고, 커밋하지 않은 채 빌드해서 올렸어요. 다음 날 "지금 돌고 있는 커밋이 뭐예요?"라고 묻자 `git rev-parse`는 아무 일 없다는 듯 답했어요.

```text out=scripts/08-build lines=18-20
[커밋하지 않은 수정이 섞이면]
  git이 말하는 커밋: 54224f4, JAR: 5d162fb14a13. c와 커밋은 같고 JAR는 달라요
  git describe --dirty: v1.0.0-dirty
```

커밋 번호는 같은데 파일은 달라요. 문제가 생기면 저장소의 소스를 아무리 읽어도 까닭을 못 찾아요.

**고친 뒤**: 배포할 파일은 **깨끗하게 받은 폴더**에서만 만들어요. CI가 그 일을 해요. 손으로 만들 때는 `git status --porcelain`이 비었는지 보고, `git describe --dirty`의 `-dirty`를 버전에 남겨요.

**그래도 남는 위험**: 깨끗한 폴더라도 라이브러리와 자바가 다르면 다른 파일이 나와요. 다음 장에서 봐요.

### 무엇을 고를까요

병합하는 방법에 따라 `main`에 남는 커밋이 달라져요. 셋 모두 **파일의 내용은 같아요.**

```text out=scripts/08-merge lines=22-24
리뷰한 커밋  8e6ac79  파일 내용(tree) 21c1290
병합 커밋    79d9062  파일 내용(tree) 21c1290
스쿼시 커밋  1490840  파일 내용(tree) 21c1290
```

| 방법 | main에 남는 것 | 좋은 점 | 치르는 값 |
|---|---|---|---|
| 병합 커밋 | 가지의 커밋 모두와 합친 커밋 | 리뷰한 커밋 번호가 그대로 있어요 | 기록이 복잡해요 |
| **스쿼시** | 새 커밋 하나 | 한 변경이 한 줄. 되돌리기 쉬워요 | 리뷰한 번호가 main에 없어요 |
| 리베이스 | 커밋들을 새로 옮겨 쓴 것 | 한 줄로 이어져요 | 번호가 모두 바뀌어요 |

팀이 작고 변경이 작으면 스쿼시가 편해요. 대신 PR 번호를 커밋 메시지에 남겨 리뷰로 돌아갈 길을 만들어요.

> [!example] 실무에서 만나면
> 배포한 파일에서 거꾸로 소스를 찾을 수 있어야 해요. 빌드할 때 이 네 줄을 남겨요.
> ```bash
> git rev-parse HEAD                                 # 전체 커밋 번호
> git status --porcelain                             # 비어 있어야 해요
> sha256sum target/ride-api.jar                      # 파일의 이름
> java -version 2>&1 | head -1; mvn -version | head -1
> ```
> 코드 리뷰에서는 "이 변경을 **되돌리려면** 무엇을 하나"를 꼭 물어보세요. DB나 바깥 약속을 바꾸면 커밋만 되돌려서는 돌아가지 않아요.

### 일곱 질문으로 정리하면

| 질문 | 커밋과 산출물의 이름 |
|---|---|
| **왜 필요한가** | 사고가 났을 때 돌고 있는 코드를 바로 읽으려고 |
| **푸는 문제** | "어느 버전이에요?"의 답이 사람마다 다른 것을 없애요 |
| **안에서 하는 일** | 내용에서 계산한 값을 이름으로 써요. 내용이 바뀌면 이름도 바뀌어요 |
| **없으면 생기는 일** | 되돌릴 곳을 몰라 어림으로 다시 빌드해요 |
| **쓸 때와 안 쓸 때** | 배포하는 모든 것. 혼자 돌려 보는 것에는 과해요 |
| **대안과 대가** | 날짜 이름(`build-1224`). 읽기 쉽지만 내용을 증명하지 못해요 |
| **고장 나면** | 기록과 실제가 어긋나요. 돌고 있는 파일의 해시를 직접 재요 |

### 스스로 확인하기

**핵심 세 문장**

1. 커밋은 소스의 이름, 해시는 파일의 이름이에요. 둘 다 적어요.
2. 태그와 가지는 움직여요. 커밋 번호와 해시는 안 움직여요.
3. 가지에서 통과한 것이 아니라 **합친 뒤에** 통과한 것을 배포해요.

**직접 풀어 보기**: 배포 기록에 `v2.3.1`만 적혀 있어요. 그런데 그 태그가 지난주에 한 번 옮겨졌대요. 지금 돌고 있는 JAR가 어느 커밋인지 어떻게 알아낼까요? 이어서 [[IF_연습문제#^ex-08|연습문제 08]]. 해설은 [[IF_연습문제_해설#^sol-08|해설 08]].

**면접 질문**: "같은 커밋을 다시 빌드했더니 JAR의 해시가 다릅니다. 문제가 있는 것입니까?" [[IF_면접_질문#^iv-08|면접 질문 08]]

- 꼬리 질문: 그렇다면 스테이징에서 시험한 뒤 운영용으로 다시 빌드해도 괜찮습니까?

**다음 장으로**: 내 컴퓨터에서는 빌드가 됐어요. 그런데 동료의 컴퓨터와 CI에서는 깨져요. 소스는 똑같은데 무엇이 다를까요?

### 출처

- 커밋, 가지, 태그의 뜻: [Git, gitglossary](https://git-scm.com/docs/gitglossary), 태그를 옮길 때의 주의: [git-tag](https://git-scm.com/docs/git-tag)
- 같은 바이트를 다시 만드는 조건: [Maven, Configuring for Reproducible Builds](https://maven.apache.org/guides/mini/guide-reproducible-builds.html)
- 다시 싸는 단계: [Spring Boot 4.1, Packaging Executable Archives](https://docs.spring.io/spring-boot/4.1/maven-plugin/packaging.html)
- 실행한 것: `scripts/08-build`, `scripts/08-merge`. 관련 실습: [[IF_검증_기록과_참고자료#^a01|A01]], [[IF_검증_기록과_참고자료#^a05|A05]]. **증거의 수준**: 한 컴퓨터에서 진짜로 빌드하고 병합했어요. 다른 운영체제와 다른 자바 버전 사이의 비교는 문서로만 확인했어요. 확인한 날 2026-12-24.

---

## 09장. 로컬에서는 빌드되는데 CI에서 왜 깨질까? ^if-09

**먼저 알면 좋은 것**: [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-08|08장]]의 빌드의 입력과 출력, [[IF-2부_요청이_사용자에게_돌아오는_길#^if-05|05장]]의 인증서 · 이전 [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-08|08장]] · 다음 [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-10|10장]]

### 먼저 답부터

**빌드에는 소스 말고도 자바, 빌드 도구, 라이브러리 저장소, 믿는 인증 기관, 로캘과 시간대가 들어가요. 내 컴퓨터에는 그것이 몇 달에 걸쳐 쌓여 있고, CI는 매번 빈손으로 시작해요. 차이는 거기서 나와요.**

![[if-09-1_소스_말고_들어가는_것.svg]]

- CI가 까다로운 것이 아니라 **정직한** 거예요. 새로 온 동료의 컴퓨터도 똑같이 깨져요.
- 캐시는 빨라지려고 써요. 캐시가 있어야만 되는 빌드는 이미 고장 난 빌드예요.
- 도구의 버전도 저장소에 함께 넣어요. Maven Wrapper와 Gradle Wrapper가 그 일을 해요.

### 먼저 예상해 보세요

> 우리 소스와 `pom.xml`은 월요일부터 한 글자도 안 바뀌었어요. 그런데 화요일에 빌드한 앱은 요금을 2,000원이 아니라 2,200원으로 계산해요. 누가 무엇을 바꿨을까요?

### 자바가 있어도 컴파일러는 없을 수 있어요

**JDK**는 자바를 만들고 돌리는 도구 모음이고, **JRE**는 돌리기만 하는 묶음이에요. 실행용 이미지에는 대개 JRE만 넣어요. 거기서 빌드해 봤어요.

```text out=scripts/09-ci lines=1-4
[자바 21 JRE: 실행 도구만 있어요]
  OpenJDK Runtime Environment Temurin-21.0.13.1+2 (build 21.0.13.1+2-LTS)
  javac 없음
  No compiler is provided in this environment. Perhaps you are running on a JRE rather than a JDK?
```

![[if-09-2_JDK와_JRE.svg]]

버전도 봐야 해요. **JDK**는 컴파일러까지 든 자바이고 **JRE**는 실행만 하는 런타임이라, 빌드에는 JDK가 있어야 해요. 자바 21로 컴파일한 파일을 자바 17에서 돌리면 이렇게 돼요.

```text out=scripts/09-ci lines=6-8
[자바 17에서 실행]
  21로 컴파일:           UnsupportedClassVersionError, class file version 65.0 up to 61.0
  --release 17로 컴파일: 안녕 17
```

`class file version 65.0`은 자바 21이 만든 파일이라는 뜻이고, `up to 61.0`은 자바 17이 읽을 수 있는 끝이에요. **빌드한 자바보다 낮은 자바에서는 못 돌려요.** 낮은 쪽에서도 돌려야 하면 `--release 17`로 컴파일해요. Maven에서는 `maven.compiler.release`예요.

내가 확인한 `java`와 Maven이 쓰는 자바가 다를 수도 있어요. Maven은 `JAVA_HOME`을 따라요. 그래서 `java -version`이 아니라 `mvn -version`의 `Java version` 줄을 봐요.

### 이름 하나를 대면 그 앞의 일이 모두 돌아요

Maven에는 정해진 순서가 있어요. 이것을 **생명주기**라고 해요. 어느 단계를 부르면 그 앞의 단계가 차례로 모두 돌아요.

```text out=scripts/09-order lines=1-9
[Maven: 이름을 대면 그 앞의 단계가 모두 돌아요]
  mvn compile
    resources:resources → compiler:compile
  mvn test
    resources:resources → compiler:compile → resources:test →
      compiler:test → surefire:test
  mvn package
    resources:resources → compiler:compile → resources:test →
      compiler:test → surefire:test → jar:jar → spring-boot:repackage
```

```mermaid
flowchart LR
    A["compile<br>컴파일"] --> B["test<br>단위 시험"]
    B --> C["package<br>JAR 만들기"]
    C --> D["verify<br>통합 시험과 검사"]
```

`verify` 뒤에 `install`(내 컴퓨터의 저장소에 넣기)과 `deploy`(회사 저장소에 올리기)가 더 있어요. CI에서는 보통 **`verify`까지** 해요. `test`까지만 하면 JAR를 만드는 단계의 실수를 놓쳐요.

Gradle은 정해진 줄 대신 **작업의 그래프**를 그려요. 부른 작업이 기대는 작업부터 돌고, 입력이 안 바뀐 작업은 건너뛰어요.

```text out=scripts/09-order lines=11-19
[Gradle: 작업이 기대는 작업부터 돌아요]
  gradle build --dry-run
    compileJava → processResources → classes → jar → assemble →
      compileTestJava → processTestResources → testClasses → test →
      check → build
  gradle build (두 번째)
    > Task :compileJava UP-TO-DATE
    > Task :jar UP-TO-DATE
    2 actionable tasks: 2 up-to-date
```

| 견줄 것 | Maven | Gradle |
|---|---|---|
| 설정 파일 | `pom.xml`. 정해진 틀을 채워요 | `build.gradle.kts`. 코드로 적어요 |
| 도는 순서 | 정해진 단계 | 작업이 기대는 관계 |
| 안 바뀐 것 | 대체로 다시 해요 | `UP-TO-DATE`로 건너뛰어요 |
| 좋은 때 | 누구나 읽는 평범한 빌드 | 모듈이 많고 빌드 시간이 아까울 때 |

### 도구의 버전도 저장소에 넣어요

내 컴퓨터의 Gradle은 8.14.3이에요. 저장소에는 9.2.1을 쓰라고 적었어요. `./gradlew`로 부르면 적힌 것을 받아서 써요.

```text out=scripts/09-gradle lines=7-13
[gradle-wrapper.properties]
  distributionSha256Sum=72f44c9f8ebc…
  distributionUrl=https\://services.gradle.org/distributions/gradle-9.2.1-bin.zip

[누가 도나]
  gradle     Gradle 8.14.3  (이 컴퓨터에 깔린 것)
  ./gradlew  Gradle 9.2.1  (저장소에 적힌 것)
```

- `gradlew`(리눅스, Mac)와 `gradlew.bat`(윈도우), `gradle/wrapper/` 아래의 두 파일을 **모두 커밋해요.**
- `distributionSha256Sum`에 해시를 적으면 받은 파일이 바뀌었을 때 멈춰요. 해시 하나를 일부러 고쳐 봤어요.

```text out=scripts/09-gradle lines=15-17
[받은 파일의 해시가 적힌 것과 다르면]
  종료 코드 1
  Verification of Gradle distribution failed!
```

이 해시는 Gradle의 공식 배포 페이지에 적힌 것을 옮겨야 뜻이 있어요. Maven에도 같은 일을 하는 Maven Wrapper(`mvnw`)가 있어요.

### 캐시가 비면 진짜 상태가 보여요

사내 저장소를 흉내 낸 HTTPS 서버를 띄우고, 캐시를 비우고 채워 가며 빌드했어요.

```text out=scripts/09-repo lines=8-11
[믿는 CA 목록에 넣은 뒤]
  빈 캐시로 빌드:     종료 코드 0, 11초, 받은 파일 479개, 72MB
  채워진 캐시로 빌드: 종료 코드 0, 2초, 받은 파일 0개
  빈 캐시, 오프라인:  종료 코드 1, Cannot access company in offline mode
```

![[if-09-3_캐시는_속도만.svg]]

빈 캐시로는 파일 479개를 새로 받아요. 이때 저장소에서 사라진 라이브러리(의존성), 막힌 주소, 틀린 비밀번호가 드러나요. 내 컴퓨터에서는 석 달 전에 받아 둔 파일이 가려 주던 것들이에요.

**정확히 말하면** CI의 캐시도 같은 함정이 있어요. 그래서 캐시의 열쇠에 `pom.xml`의 해시를 넣고, 가끔 캐시 없이 빌드해 봐요([[IF-10부_CI와_소프트웨어_공급망#^if-37|37장]]).

### PKIX 오류는 인증서를 모른다는 말이에요

회사 저장소나 프록시는 회사가 만든 인증 기관의 인증서를 쓰곤 해요. `curl`은 되는데 Maven만 깨져요.

```text out=scripts/09-repo lines=1-6
[사내 CA를 모르는 자바]
  curl --cacert ca.crt: 200
  mvn: 종료 코드 1
  PKIX path building failed:
  sun.security.provider.certpath.SunCertPathBuilderException:
  unable to find valid certification path to requested target
```

자바는 운영체제가 아니라 **자기만의 목록**(`cacerts`)을 봐요. `curl`이 된다고 자바도 되는 것이 아니에요. 회사의 인증 기관을 자바의 목록에 넣어 주면 돼요.

```bash
keytool -importcert -alias company -file company-ca.crt \
  -keystore trust.p12 -storepass changeit
export MAVEN_OPTS="-Djavax.net.ssl.trustStore=$PWD/trust.p12"
```

검사를 끄는 설정으로 넘기지 마세요. 누구든 저장소인 척하고 **바뀐 라이브러리**를 건넬 수 있게 돼요. 인증서의 사슬은 [[IF-2부_요청이_사용자에게_돌아오는_길#^if-05|05장]]에서 봤어요.

### 한글과 날짜도 컴퓨터마다 달라요

```text out=scripts/09-ci lines=10-14
[같은 클래스, 다른 환경]
환경                  기본 문자 집합  stdout          한글 이름 파일        오늘 날짜   "I"를 소문자로
LC_ALL=C.UTF-8, 서울  UTF-8           UTF-8           찾음                  2026-12-25  i
LC_ALL=POSIX, UTC     UTF-8           ANSI_X3.4-1968  InvalidPathException  2026-12-24  i
터키어 로캘           UTF-8           UTF-8           찾음                  2026-12-24  ı
```

같은 클래스를 환경만 바꿔 돌렸어요. 로캘이 `POSIX`인 곳에서는 **한글 이름의 파일을 못 열어요.** 시간대가 UTC면 새벽의 "오늘"이 하루 전이에요. 터키어 로캘에서는 `I`를 소문자로 바꾸면 점 없는 `ı`가 나와요.

자바 18부터 파일을 읽는 기본 문자 집합은 어디서나 UTF-8이에요. 하지만 `System.out`과 파일 이름은 여전히 로캘을 따라요. CI와 컨테이너에는 `LC_ALL=C.UTF-8`을 적고, 날짜를 만드는 코드에는 시간대를 직접 넘겨요.

### 일부러 깨 봐요: 버전을 범위로 적었어요

편하려고 `pom.xml`에 이렇게 적었어요.

```xml
<version>[1.0,2.0)</version>   <!-- 1.0 이상 2.0 미만 가운데 가장 새것 -->
```

월요일과 화요일 사이에 다른 팀이 `fee 1.1`을 저장소에 올렸어요. 요율이 바뀐 버전이었어요.

![[if-09-4_범위로_적은_버전.svg]]

```text out=scripts/09-repo lines=13-16
[버전을 범위로 적은 pom.xml, 같은 소스]
  월요일의 빌드: JAR 안에 fee-1.0.jar, 10분 요금 2000원
  화요일의 빌드: JAR 안에 fee-1.1.jar, 10분 요금 2200원
  버전을 1.0으로 못 박은 화요일: JAR 안에 fee-1.0.jar
```

우리는 아무것도 안 바꿨는데 요금이 바뀌었어요. 되돌리려고 어제의 커밋을 다시 빌드해도 **1.1이 들어가요.**

**고친 뒤**: 버전을 하나로 못 박았어요. 화요일에도 `fee-1.0.jar`가 들어갔어요. 새 버전은 버전을 올리는 PR로 받아요. 그러면 시험이 먼저 돌아요.

**그래도 남는 위험**: 우리가 적은 라이브러리가 데려오는 라이브러리도 있어요. `mvn dependency:tree`로 보고, 전체 목록은 SBOM으로 남겨요([[IF-10부_CI와_소프트웨어_공급망#^if-39|39장]]).

### 무엇을 고를까요

| 방법 | 맞춰 주는 것 | 못 맞추는 것 | 이럴 때 |
|---|---|---|---|
| Wrapper | 빌드 도구의 버전 | 자바, 로캘, 인증서 | **언제나.** 값이 거의 없어요 |
| 툴체인 설정 | 컴파일에 쓰는 자바 | 도구가 도는 자바 | 자바 버전이 여럿인 회사 |
| 컨테이너 안에서 빌드 | 자바, 도구, 로캘을 한 번에 | 회사 네트워크와 인증서 | CI와 내 컴퓨터를 같게 하고 싶을 때 |

처음에는 Wrapper와 CI의 `setup-java`면 충분해요. 컨테이너 안의 빌드는 [[IF-4부_Docker와_실행_환경#^if-13|13장]]에서 만들어요.

> [!example] 실무에서 만나면
> CI에서만 깨지면 고치기 전에 두 곳에서 **같은 명령**을 돌려 견줘요.
> ```bash
> # 도구, 자바, 로캘, 운영체제가 한 번에 나와요
> mvn -version
> # 두 곳의 파일을 diff로 견줘요
> mvn -B dependency:tree > tree.txt
> # 어느 저장소를 보나 (비밀번호는 가리고 공유)
> mvn -B help:effective-settings
> # 내 컴퓨터에서 빈 캐시로
> mvn -B -Dmaven.repo.local="$(mktemp -d)" verify
> ```
> 마지막 명령이 내 컴퓨터에서 깨지면 CI의 문제가 아니에요.

### 일곱 질문으로 정리하면

| 질문 | 어디서나 같은 빌드 |
|---|---|
| **왜 필요한가** | 만든 사람이 없어도 다시 만들 수 있으려고 |
| **푸는 문제** | 컴퓨터마다 다른 결과, 특정인만 배포할 수 있는 상태 |
| **안에서 하는 일** | 자바, 도구, 라이브러리의 버전을 저장소에 적고 빈손에서 시작해요 |
| **없으면 생기는 일** | 급한 수정이 있는 날 빌드부터 고쳐요 |
| **쓸 때와 안 쓸 때** | 배포하는 모든 코드. 한 번 쓰고 버릴 실험에는 안 해도 돼요 |
| **대안과 대가** | 한 대의 빌드 서버를 정성껏 가꾸기. 그 서버가 죽으면 끝이에요 |
| **고장 나면** | 소스보다 먼저 자바, 저장소, 인증서, 로캘을 견줘요 |

### 스스로 확인하기

**핵심 세 문장**

1. CI에서만 깨지면 소스 말고 들어간 다섯 가지를 견줘요.
2. 캐시 없이도 되는 빌드만 진짜 되는 빌드예요.
3. 라이브러리의 버전은 범위가 아니라 하나로 적어요.

**직접 풀어 보기**: CI에서 `invalid target release: 21`이 나왔어요. `java -version`은 21이라고 해요. 무엇을 먼저 볼까요? 이어서 [[IF_연습문제#^ex-09|연습문제 09]]. 해설은 [[IF_연습문제_해설#^sol-09|해설 09]].

**면접 질문**: "제 컴퓨터에서는 되는데 CI에서는 빌드가 실패합니다. 어떻게 접근하시겠습니까?" [[IF_면접_질문#^iv-09|면접 질문 09]]

- 꼬리 질문: CI의 캐시를 지웠더니 성공했습니다. 그것으로 끝내도 됩니까?

**다음 장으로**: 이제 어디서나 같은 JAR가 나와요. 그런데 같은 JAR가 여기서는 200, 저기서는 503을 말해요. 소스에도 파일에도 차이가 없다면 어디를 봐야 할까요?

### 출처

- 단계와 순서, `verify`를 권하는 까닭: [Maven, Introduction to the Build Lifecycle](https://maven.apache.org/guides/introduction/introduction-to-the-lifecycle.html)
- Wrapper가 하는 일과 해시 검사: [Gradle, Gradle Wrapper](https://docs.gradle.org/current/userguide/gradle_wrapper.html)
- 기본 문자 집합과 `System.out`의 예외: [JEP 400](https://openjdk.org/jeps/400)
- `--release`의 뜻: [Java 21, javac](https://docs.oracle.com/en/java/javase/21/docs/specs/man/javac.html)
- 실행한 것: `scripts/09-ci`, `scripts/09-order`, `scripts/09-gradle`, `scripts/09-repo`. 관련 실습: [[IF_검증_기록과_참고자료#^a01|A01]], [[IF_검증_기록과_참고자료#^a05|A05]]. **증거의 수준**: 진짜 Maven과 Gradle, 자바 17과 21의 공식 이미지로 돌렸어요. 저장소와 인증 기관은 이 컴퓨터에 만든 흉내예요. 윈도우와 Mac은 돌려 보지 못했어요. 확인한 날 2026-12-24.

---

## 10장. 같은 JAR로 다른 결과가 나오는 이유는? ^if-10

**먼저 알면 좋은 것**: [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-02|02장]]의 환경 변수, [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-08|08장]]의 JAR 해시 · 이전 [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-09|09장]] · 다음 [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-11|11장]]

### 먼저 답부터

**앱은 JAR 안의 설정만 읽지 않아요. 바깥의 파일, 환경 변수, 명령줄이 차례로 덮어써요. 같은 파일이 다른 답을 하면 코드가 아니라 누가 마지막에 덮어썼는지를 봐요.**

![[if-10-1_위에_덮는_종이.svg]]

- 설정을 밖에 두니까 **시험한 그 파일**을 그대로 운영에 올릴 수 있어요.
- 값의 오타는 앱을 못 켜게 해서 바로 알아요. **이름의 오타는 조용히 지나가요.**
- 어느 값이 이겼는지는 설정 파일이 아니라 **앱의 답**으로 확인해요.

### 먼저 예상해 보세요

> 장애가 나서 지도 기능을 급히 끄려고 `MAP_ENABLE=false`를 넣고 다시 켰어요. 앱은 오류 없이 잘 켜졌고 준비 검사도 통과했어요. 지도는 꺼졌을까요?

### 설정을 밖에 두는 까닭은 파일을 하나로 지키려는 거예요

주소, 비밀번호, 기능을 켜고 끄는 값은 환경마다 달라요. 이것을 JAR 안에 넣으면 환경마다 JAR를 따로 만들어야 해요. 그러면 [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-08|08장]]에서 본 것처럼 **시험한 파일과 배포한 파일이 달라져요.**

이 책의 앱은 두 값을 밖에서 받아요.

```properties src=lab08/application.properties lines=8-9
lab.release=${RELEASE_ID:r1}
lab.map-enabled=${MAP_ENABLED:true}
```

`${RELEASE_ID:r1}`은 "`RELEASE_ID`라는 값을 쓰고, 없으면 `r1`"이라는 뜻이에요. 콜론 뒤가 기본값이에요.

### 여러 곳에 적으면 정해진 우선순위로 덮어요

`lab.release`를 여러 곳에 저마다 다르게 적고, 하나씩 더해 가며 앱에 물었어요.

```bash
LAB_RELEASE=환경변수 java -Dlab.release=자바속성 -jar ride-api.jar --lab.release=명령줄
curl -s localhost:8080/api/bikes/B17  # 이긴 값이 답의 맨 앞에 나와요
```

```text out=scripts/10-config lines=2-10
아무것도 안 적음(JAR 안의 기본값)  r1 A:B17 AVAILABLE v7
실행 폴더의 config/ 파일           config-dir A:B17 AVAILABLE v7
  + 환경 변수 LAB_RELEASE          환경변수 A:B17 AVAILABLE v7
  + -Dlab.release                  자바속성 A:B17 AVAILABLE v7
  + 명령줄 --lab.release           명령줄 A:B17 AVAILABLE v7

프로필 prod (JAR 안의 파일)  prod-in-jar A:B17 AVAILABLE v7
  + JAR 밖의 공통 파일       beside-jar A:B17 AVAILABLE v7
프로필 prod (JAR 밖의 파일)  prod A:B17 AVAILABLE v7
```

위 다섯 줄은 하나씩 더할 때마다 새로 더한 쪽이 이겼어요. 명령줄이 모두를 이겨요. **프로필**은 `application-prod.properties`처럼 환경의 이름을 붙인 파일이에요. 켜면 공통 파일 위에 덮여요.

**정확히 말하면** 스프링 부트의 순서는 열다섯 단계예요. 자주 만나는 것만 낮은 쪽부터 적으면 이래요.

| 순서 | 어디에 | 누가 주로 적나 |
|---|---|---|
| 낮음 | JAR 안의 `application.properties` | 개발자, 기본값 |
| ↑ | JAR 안의 `application-prod.properties` | 개발자, 환경별 값 |
| ↑ | JAR 밖의 같은 파일들 | 운영 담당자, ConfigMap 파일([[IF-8부_트래픽_설정_데이터와_상태_검사#^if-30\|30장]]) |
| ↑ | 환경 변수 | 컨테이너, 쿠버네티스 |
| ↑ | `-D` 자바 속성 | 실행 스크립트 |
| 높음 | `--` 명령줄 인자(실행 인자) | 급한 실험 |

`beside-jar`가 나온 줄을 다시 보세요. JAR **밖**의 공통 파일이 JAR **안**의 프로필 파일을 이겼어요. 프로필만 믿다가 놓치는 자리예요.

### 이름을 바꿔 적는 규칙이 있어요

환경 변수의 이름에는 점과 붙임표를 못 써요. 그래서 스프링 부트가 정한 규칙대로 바꿔요.

![[if-10-3_이름을_바꾸는_규칙.svg]]

문서의 규칙으로는 `LAB_MAPENABLED`예요. 해 보니 `LAB_MAP_ENABLED`도 통했지만, 문서에 적힌 쪽을 써요. 헷갈리지 않으려면 이 책의 앱처럼 `${MAP_ENABLED:true}`로 **받을 이름을 직접** 정해요.

### 값의 오타는 시끄럽고 이름의 오타는 조용해요

```text out=scripts/10-config lines=13-19
MAP_ENABLED를 안 줌             r1 A:B17 AVAILABLE v7
MAP_ENABLED=false               r1 MAP_UNAVAILABLE
MAP_ENABLE=false (이름을 틀림)  r1 A:B17 AVAILABLE v7
MAP_ENABLED=flase (값을 틀림)   켜지지 않음: Invalid boolean value [flase]
LAB_MAPENABLED=false            r1 MAP_UNAVAILABLE
LAB_MAP_ENABLED=false           r1 MAP_UNAVAILABLE
기본값을 없애고, 안 줌          켜지지 않음: Could not resolve placeholder 'MAP_ENABLED'
```

![[if-10-2_틀린_값과_틀린_이름.svg]]

`flase`는 참도 거짓도 아니라서 앱이 켜지다 멈춰요. 반가운 실패예요. 배포가 멈추고 옛것이 계속 일하거든요. 그런데 `MAP_ENABLE`은 앱이 모르는 이름이에요. 아무도 안 읽으니 오류도 없고, 지도는 **기본값대로 켜져** 있어요.

```mermaid
flowchart TD
    A["앱을 켜요"] --> B{"그 이름의<br>값이 있나?"}
    B -->|있어요| C{"형식에<br>맞나?"}
    C -->|맞아요| D["그 값으로 켜져요"]
    C -->|틀려요| E["안 켜져요"]
    B -->|없어요| F{"기본값이<br>있나?"}
    F -->|있어요| G["조용히<br>기본값으로 켜져요"]
    F -->|없어요| E
```

### 일부러 깨 봐요: 껐다고 믿은 지도

자전거 지도에 쓰는 외부 서비스가 느려져서 지도를 끄기로 했어요. `MAP_ENABLE=false`로 배포했고, 배포는 성공했고, 앱도 멀쩡했어요. 10분이 지나도 느린 요청이 줄지 않았어요.

준비 검사는 앱이 켜졌는지만 봐요. **설정이 먹혔는지**는 아무도 안 봤어요.

**고친 뒤**: 세 가지를 바꿨어요. 꼭 있어야 하는 값은 기본값을 없애서 빠지면 안 켜지게 해요. 위의 마지막 줄이 그 결과예요. 켜질 때 주요 설정을 **비밀값을 빼고** 로그에 한 줄 남겨요. 그리고 배포 뒤에 바뀌었어야 할 답을 직접 불러 봐요.

**그래도 남는 위험**: 기본값을 모두 없애면 새 설정을 더할 때마다 모든 환경을 함께 고쳐야 해요. 하나라도 빠지면 배포가 멈춰요. 없으면 **위험한 값**만 그렇게 하고, 나머지는 안전한 기본값을 둬요.

### 무엇을 고를까요

| 적는 곳 | 좋은 점 | 조심할 점 | 이럴 때 |
|---|---|---|---|
| JAR 안의 파일 | 코드와 함께 리뷰해요 | 바꾸려면 다시 빌드해요 | 환경마다 같은 기본값 |
| 환경 변수 | 어디서나 되고 단순해요 | 바꾸면 다시 켜야 해요. 자식 프로세스도 봐요 | 주소, 기능 스위치 |
| 바깥 파일 | 길고 복잡한 값, 비밀값 파일 | 파일이 바뀌어도 앱은 저절로 다시 안 읽어요 | 쿠버네티스의 마운트 |
| 명령줄 | 가장 세요 | `ps`에 그대로 보여요 | 내 컴퓨터의 실험 |

비밀번호는 명령줄에 적지 않아요. 같은 컴퓨터의 누구나 `ps`로 볼 수 있어요([[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-02|02장]]). 비밀값을 넘기는 방법은 [[IF-14부_보안과_데이터_복구#^if-53|53장]]에서 견줘요.

> [!example] 실무에서 만나면
> 두 환경의 답이 다르면 설정을 다 출력하지 말고 **그 값 하나**를 확인해요.
> ```bash
> # 먼저 진짜 답
> curl -s localhost:8080/api/bikes/B17
> tr '\0' '\n' < /proc/$PID/environ | grep -E '^(MAP_ENABLED|RELEASE_ID)='
> # 실행 폴더에 남은 옛 파일
> ls -l config/ application*.properties 2>/dev/null
> ```
> 실행 폴더에 누가 두고 간 `application.properties`가 범인인 일이 많아요. 전체 환경 변수를 채팅에 붙이지 마세요. 비밀값이 섞여 있어요.

### 일곱 질문으로 정리하면

| 질문 | 바깥에 둔 설정 |
|---|---|
| **왜 필요한가** | 시험한 파일 하나를 모든 환경에서 쓰려고 |
| **푸는 문제** | 환경마다 따로 빌드하는 일, 코드 속의 비밀번호 |
| **안에서 하는 일** | 여러 곳의 값을 정해진 순서로 덮어 하나를 골라요 |
| **없으면 생기는 일** | 주소 하나를 바꾸려고 다시 빌드하고 다시 시험해요 |
| **쓸 때와 안 쓸 때** | 환경마다 다른 값. 어디서나 같은 규칙은 코드에 둬요 |
| **대안과 대가** | 설정 서버에서 받아 와요. 켜 둔 채 바꿀 수 있지만 그 서버도 지켜야 해요 |
| **고장 나면** | 이긴 값이 무엇인지 앱의 답으로 보고, 덮은 곳을 위에서부터 찾아요 |

### 스스로 확인하기

**핵심 세 문장**

1. 낮은 쪽부터 JAR 안, JAR 밖, 환경 변수, 자바 속성, 명령줄의 순서로 덮어요.
2. 이름의 오타는 오류를 내지 않아요. 답을 불러 확인해요.
3. 설정이 바뀐 것도 배포예요. 기록하고 되돌릴 수 있어야 해요.

**직접 풀어 보기**: JAR 안의 `application-prod.properties`에 `lab.release=prod`가 있고, 실행 폴더의 `application.properties`에 `lab.release=local`이 있어요. 프로필은 `prod`예요. 답은 무엇일까요? 이어서 [[IF_연습문제#^ex-10|연습문제 10]]. 해설은 [[IF_연습문제_해설#^sol-10|해설 10]].

**면접 질문**: "같은 이미지를 스테이징과 운영에 배포했는데 운영에서만 동작이 다릅니다. 무엇부터 보시겠습니까?" [[IF_면접_질문#^iv-10|면접 질문 10]]

- 꼬리 질문: 환경마다 이미지를 따로 만들면 더 확실하지 않습니까?

**다음 장으로**: 같은 파일을 만들었고 설정도 맞췄어요. 시험도 모두 통과했어요. 그러면 이제 배포해도 될까요?

### 출처

- 덮어쓰는 순서와 환경 변수의 이름 규칙: [Spring Boot 4.1, Externalized Configuration](https://docs.spring.io/spring-boot/4.1/reference/features/external-config.html)
- 프로필: [Spring Boot 4.1, Profiles](https://docs.spring.io/spring-boot/4.1/reference/features/profiles.html)
- 설정을 환경에 두자는 제안: [The Twelve-Factor App, Config](https://12factor.net/config)
- 실행한 것: `scripts/10-config`. 관련 실습: [[IF_검증_기록과_참고자료#^a03|A03]], [[IF_검증_기록과_참고자료#^a04|A04]]. **증거의 수준**: 앱을 열다섯 번 켜서 진짜 답을 받았어요. 프로필 두 줄은 그 파일을 더한 JAR의 사본으로 돌렸어요. 확인한 날 2026-12-24.

---

## 11장. 테스트가 통과하면 배포해도 될까? ^if-11

**먼저 알면 좋은 것**: [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-00|00장]]의 물은 것만 답하는 검사, [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-03|03장]]의 종료 신호와 메모리의 몫 · 이전 [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-10|10장]] · 다음 [[IF-4부_Docker와_실행_환경#^if-12|12장]]

### 먼저 답부터

**시험은 저마다 다른 것을 증명해요. 단위 시험이 통과해도 설정 이름의 오타는 못 잡고, 스모크가 통과해도 여럿이 몰릴 때는 몰라요. 배포 전에는 "무엇이 통과했나"가 아니라 "무엇을 아직 안 봤나"를 적어요.**

![[if-11-1_고장마다_잡는_시험.svg]]

- 고장 하나를 넣을 때마다 **잡는 시험이 달라요.** 하나로 다 잡는 시험은 없어요.
- `-Xmx`는 힙만 정해요. 컨테이너의 한도는 힙 밖까지 합쳐서 재요.
- 끄는 순간도 시험해요. 하던 요청을 끝내고 나가는지 봐요.

### 먼저 예상해 보세요

> 한도가 512MB인 컨테이너에서 자바 앱 둘을 켜요. 하나는 `-Xmx256m`, 하나는 `-Xmx1g`예요. 메모리를 계속 채우면 어느 쪽이 오래 살고, 어느 쪽의 로그에 까닭이 남을까요?

### 시험마다 증명하는 것이 달라요

| 시험 | 무엇을 켜나 | 증명하는 것 | 증명하지 못하는 것 |
|---|---|---|---|
| **단위** | 클래스 하나 | 계산과 갈래가 맞다 | 설정, 조립, 네트워크 |
| **통합** | 앱 전체와 진짜 설정 파일 | 부품이 이어져 HTTP로 답한다 | 배포 환경의 값, 상대의 기대 |
| **계약** | 응답의 모양 | 부르는 쪽이 읽을 수 있다 | 값이 옳은지 |
| **스모크** | 배포된 진짜 앱 | 이 환경에서 핵심 주소가 열린다 | 많은 이용자, 드문 경우 |
| **부하** | 여럿이 한꺼번에 | 이만큼은 견딘다 | 그보다 더 많을 때 |

말로만 하면 와닿지 않아서 고장 다섯 가지를 하나씩 넣고 모두 돌려 봤어요.

| 넣은 고장 | 바꾼 것 |
|---|---|
| 조건을 거꾸로 썼다 | `if (!enabled)`에서 `!`를 지웠어요 |
| 설정 이름의 오타 | `lab.map-enabled`를 `lab.map-enable`로 적었어요 |
| 응답 모양을 바꿨다 | `AVAILABLE`을 `free`로, 우리 시험도 함께 |
| 배포 설정이 틀렸다 | 코드는 그대로, `MAP_ENABLED=false`로 배포했어요 |
| 한 번에 하나만 처리한다 | 메서드에 `synchronized`와 0.1초의 일을 넣었어요 |

```text out=scripts/11-layers lines=1-8
[고장마다 어느 시험이 잡나]
넣은 고장                              단위  통합  계약  스모크  부하(20명)
고장 없음                              통과  통과  통과  통과    통과
조건을 거꾸로 썼다                     잡음  잡음  잡음  잡음    실패
설정 이름의 오타                       통과  잡음  통과  잡음    실패
응답 모양을 바꾸고 우리 시험도 고쳤다  통과  통과  잡음  통과    통과
배포 설정이 틀렸다                     통과  통과  통과  잡음    실패
한 번에 하나만 처리한다                통과  통과  통과  통과    잡음(1915ms)
```

부하 칸의 "실패"는 답부터 200이 아니었다는 뜻이에요. 응답 모양을 바꾼 줄을 보세요. 응답의 글자를 바꾸면서 **우리 시험도 함께** 고쳤어요. 우리 시험은 모두 통과해요. 깨지는 것은 옛 글자를 읽던 휴대전화 앱이에요. 그래서 계약 시험은 기대하는 모양을 **부르는 쪽**이 정해요.

```java src=MapContractTest lines=2-11
class MapContractTest {
    static final String EXPECTS =
        "r\\d+ [AB]:B\\d+ (AVAILABLE|RIDING) v\\d+";

    @Test void phoneAppCanRead() {
        var map = new MapController("r1", true, new SimpleMeterRegistry());
        var body = map.map().getBody();
        assertTrue(body.matches(EXPECTS), body);
    }
}
```

마지막 고장은 `synchronized` 한 단어예요. 한 명씩 부르면 다 맞아요. 스무 명이 한꺼번에 부르면 95번째 백분위가 2초 가까이 걸려요.

```mermaid
flowchart LR
    A["단위<br>몇 초"] --> B["통합, 계약<br>수십 초"]
    B --> C["이미지를 배포"]
    C --> D["스모크<br>배포 직후"]
    D --> E["부하<br>따로, 가끔"]
```

빠르고 싼 것을 앞에 둬요. 앞에서 깨지면 뒤는 돌리지 않아요.

### 힙은 자바가 쓰는 메모리의 일부예요

**힙**은 자바가 객체를 두는 곳이에요. `-Xmx`가 그 크기를 정해요. 그런데 클래스 정보, 기계어로 바꾼 코드, 스레드마다의 스택도 메모리를 써요. 이 힙 밖의 몫을 **네이티브 메모리**라고 해요.

![[if-11-2_힙은_일부예요.svg]]

자바에게 직접 물어볼 수 있어요. 켤 때 `-XX:NativeMemoryTracking=summary`를 주고 `jcmd`로 물어요.

```text out=scripts/11-memory lines=8-18
[-Xmx256m인 앱이 잡은 메모리]
  힙: 39MB
  메타스페이스(클래스 정보): 33MB
  클래스: 6MB
  스레드 스택: 7MB
  기계어로 바꾼 코드: 15MB
  쓰레기 수집기: 0MB
  심벌: 12MB
  공유 클래스: 13MB
  나머지: 13MB
  JVM이 확보한 합계 140MB, 운영체제가 보는 실제 메모리(RSS) 182MB
```

컨테이너 안의 자바는 한도를 읽고 최대 힙을 스스로 정해요. 아무것도 안 적으면 **한도의 4분의 1**이에요.

```text out=scripts/11-memory lines=1-6
[한도 512MB인 컨테이너에서 자바가 고르는 최대 힙]
  아무것도 안 적음         128MB
  -XX:MaxRAMPercentage=75  384MB
  -Xmx256m                 256MB
  한도 512m, CPU 4개에서 고른 수집기: UseSerialGC
  한도 2g, CPU 4개에서 고른 수집기: UseG1GC
```

마지막 두 줄도 봐 두세요. 메모리가 작으면 자바가 **쓰레기 수집기까지 다른 것**으로 골라요. 내 컴퓨터에서 잰 응답 시간이 컨테이너에서 달라지는 까닭 가운데 하나예요.

### 메모리가 모자랄 때 누가 먼저 막나

```text out=scripts/11-memory lines=20-27
[힙을 600MB까지 채워 봐요. 둘 다 컨테이너 한도는 512MB]
  -Xmx256m: 응답 200 200 500 500 500 500 
    컨테이너: 실행 중=true, 종료 코드=0, OOMKilled=false
    앱 로그:  java.lang.OutOfMemoryError: Java heap space] with root cause
  -Xmx1g:   응답 200 200 000 000 000 000 
    컨테이너: 실행 중=false, 종료 코드=137, OOMKilled=true
    앱 로그:  OutOfMemoryError 0건
  한도를 넘긴 뒤 다시 켠 횟수: 0 (재시작 정책 no)
```

![[if-11-3_두_가지_메모리_부족.svg]]

- 힙의 한도가 **작으면** 자바가 먼저 막아요. 그 요청은 500이지만 앱은 살아 있고 로그가 남아요.
- 힙의 한도가 컨테이너보다 **크면** 커널이 먼저 막아요. 앱은 통째로 사라지고, 앱의 로그에는 아무것도 없어요. 종료 코드 137과 `OOMKilled`가 유일한 단서예요.

그래서 힙은 한도의 절반에서 4분의 3 사이에서 시작하고, 나머지 자리를 재 본 뒤 맞춰요. 이 책의 앱은 한도 512MB예요.

### Actuator는 필요한 것만 열어요

**Actuator**는 스프링 부트가 앱의 상태를 보여 주는 주소들이에요. 편하다고 `include=*`로 모두 열면 어떻게 되나 봤어요.

```text out=scripts/11-actuator lines=1-10
주소                  이 책의 설정  include=*  관리 포트를 따로: 업무 포트  관리 포트
/api/bikes/B17        200           200        200                          404
/livez                200           200        200                          404
/readyz               200           200        200                          404
/actuator/health      200           200        404                          200
/actuator/prometheus  200           200        404                          200
/actuator/env         404           200        404                          404
/actuator/heapdump    404           404        404                          404
/actuator/loggers     404           200        404                          404
/actuator/shutdown    404           404        404                          404
```

`env`의 값은 별표로 가려져요. 하지만 이름은 다 보이고, `loggers`는 로그의 수준을 **바꿀 수도** 있어요. 더 큰 것은 `heapdump`예요. 스프링 부트 4.1은 이것을 기본으로 막아요. 일부러 풀어 봤더니 이랬어요.

```text out=scripts/11-actuator lines=12-16
[include=*일 때 env가 보여 주는 값]
  DEMO_PASSWORD = ******

[heapdump를 연 앱에서 받은 파일]
  크기 32MB, 그 안에 비밀값이 그대로 1줄에서 보여요
```

별표로 가린 비밀값이 메모리 덤프에는 **그대로** 있어요. 이 책의 앱은 `health`와 `prometheus` 둘만 열어요. 관리용 포트를 따로 두면 바깥 앞문이 실수로 열어 줄 일도 없어요.

### 끄는 순간도 시험해요

배포할 때마다 옛 앱은 종료 신호를 받아요. 그때 처리 중이던 요청은 어떻게 될까요? 3초짜리 요청을 보내고 0.5초 뒤에 신호를 보냈어요.

```text out=scripts/11-shutdown lines=1-6
보낸 것                           하던 요청  새 요청    코드  끝나기까지
TERM, 기다림, 3초짜리 요청        200        연결 거절  143   2.6초
TERM, 바로 끊음, 3초짜리 요청     끊김       연결 거절  143   0.5초
TERM, 2초만 기다림, 6초짜리 요청  끊김       연결 거절  143   2.2초
KILL, 3초짜리 요청                끊김       연결 거절  137   0.5초
INT(Ctrl+C), 3초짜리 요청         200        연결 거절  130   2.6초
```

![[if-11-4_신호를_받은_뒤.svg]]

기다리는 정상 종료(**graceful shutdown**)는 새 연결을 거절하고 하던 요청을 끝낸 뒤 나가요. 스프링 부트 4.1의 기본이에요. 대신 끝없이 기다리지는 않아요. 셋째 줄처럼 정한 시간을 넘기면 끊어요.

**정확히 말하면** 종료 코드 143은 128에 TERM의 번호 15를 더한 값이고, 137은 KILL의 9를 더한 값이에요([[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-03|03장]]). 143은 **부탁을 듣고 나간 것**이라 배포 중에는 정상이에요. 다시 켜는 것은 앱이 아니라 바깥의 일이에요. systemd, Docker의 재시작 정책, 쿠버네티스가 그 일을 해요.

### 일부러 깨 봐요: 새 연결을 거절하는 앱에 계속 보내면

위의 표에서 "새 요청"은 모두 **연결 거절**이에요. 앱은 예의 바르게 나가고 있는데, 앞문이 아직 그쪽으로 보내면 이용자는 502를 봐요. 앱이 잘해도 생기는 오류예요.

```mermaid
sequenceDiagram
    participant U as 이용자
    participant F as 앞문
    participant A as 옛 앱
    A->>A: TERM을 받고 새 연결을 거절
    U->>F: 새 요청
    F->>A: 아직 목록에 있어서 보냄
    A--xF: 연결 거절
    F-->>U: 502
```

**고친 뒤**: 순서를 바꿔요. 앞문의 목록에서 **먼저 빼고**, 조금 기다렸다가 앱에 신호를 보내요. [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-00|00장]]의 배포 대본도 새 답을 확인한 뒤에 옛 앱을 껐어요. 쿠버네티스에서 이 순서를 맞추는 방법은 [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-31|31장]]에서 실험해요.

**그래도 남는 위험**: 정한 시간보다 오래 걸리는 요청은 끊겨요. 그래서 끊겨도 되게 만들어요. 다시 보내도 한 번만 처리되는 요청 키가 그 일을 해요([[IF-16부_돌멩이_서비스_통합_프로젝트와_기술_면접#^if-62|62장]]).

### 무엇을 고를까요

| 배포 전에 할 것 | 드는 값 | 언제 고르나 |
|---|---|---|
| 단위 + 통합 | 싸요. PR마다 몇 분 | **언제나** |
| 계약 시험 | 부르는 쪽과 약속을 관리해야 해요 | 따로 배포하는 팀이나 앱이 있을 때 |
| 배포 뒤 스모크 | 주소 몇 개. 데이터를 남기지 않게 만들어요 | **언제나.** 가장 적은 값으로 가장 많이 막아요 |
| 부하 시험 | 환경과 데이터가 필요해요 | 행사 앞, 구조를 바꿨을 때 |
| 조금만 먼저 보내기 | 두 버전을 함께 돌려요 | 시험으로 못 찾을 것이 두려울 때([[IF-12부_중단을_줄이는_배포와_복구#^if-45\|45장]]) |

> [!example] 실무에서 만나면
> 배포 전 점검표에 "시험 통과" 한 줄만 두지 말고 이 다섯 줄을 적어요.
> ```bash
> mvn -B verify                                         # 단위, 통합, 계약
> curl -fsS https://ride.example/api/bikes/B17          # 이용자의 길로 스모크
> docker inspect -f '{{.State.ExitCode}} {{.State.OOMKilled}}' ride-api
> jcmd $PID VM.native_memory summary                    # 켤 때 옵션을 준 앱만
> curl -sI https://ride.example/actuator/env | head -1  # 404여야 해요
> ```
> `kill -9`로 끄는 스크립트가 있는지도 찾아보세요. 있으면 배포마다 요청이 끊겨요.

### 일곱 질문으로 정리하면

| 질문 | 배포 전의 시험 |
|---|---|
| **왜 필요한가** | 이용자보다 먼저 틀린 것을 알려고 |
| **푸는 문제** | "내가 볼 때는 됐는데"를 증거로 바꿔요 |
| **안에서 하는 일** | 작은 것부터 큰 것까지, 켜는 범위를 넓혀 가며 물어봐요 |
| **없으면 생기는 일** | 이용자가 시험해 줘요 |
| **쓸 때와 안 쓸 때** | 바뀔 때마다 도는 것은 빨라야 해요. 느린 것은 따로 돌려요 |
| **대안과 대가** | 조금만 내보내고 지켜보기. 그 조금의 이용자는 고장을 겪어요 |
| **고장 나면** | 놓친 고장을 잡을 **가장 싼 시험**을 하나 더해요 |

### 스스로 확인하기

**핵심 세 문장**

1. 시험 통과는 "이 범위에서는 맞다"는 뜻이에요. 안 본 것을 적어요.
2. 컨테이너의 한도는 힙이 아니라 프로세스 전체에 걸려요.
3. 끄는 것도 배포의 일부예요. 목록에서 빼고, 기다리고, 끄기의 순서예요.

**직접 풀어 보기**: 단위와 통합 시험이 모두 통과한 버전을 배포했더니 다른 팀의 정산 프로그램이 멈췄어요. 응답의 `amount`가 숫자에서 글자로 바뀌어 있었어요. 어떤 시험이 있었으면 막았을까요? 이어서 [[IF_연습문제#^ex-11|연습문제 11]]. 해설은 [[IF_연습문제_해설#^sol-11|해설 11]].

**면접 질문**: "테스트 커버리지가 90%입니다. 안심하고 배포해도 됩니까?" [[IF_면접_질문#^iv-11|면접 질문 11]]

- 꼬리 질문: 컨테이너가 137로 종료되는데 애플리케이션 로그에는 아무것도 없습니다. 무엇을 확인합니까?

**다음 장으로**: 파일 하나를 만들고 검사하고 잘 끄는 것까지 했어요. 이제 이 파일을 **자바와 함께** 상자에 담아요. 그 상자의 정체를 다음 부에서 열어 봐요.

### 출처

- 기다리는 종료와 기본값: [Spring Boot 4.1, Graceful Shutdown](https://docs.spring.io/spring-boot/4.1/reference/web/graceful-shutdown.html)
- 열린 주소, 값 가리기, `heapdump`의 기본값: [Spring Boot 4.1, Actuator Endpoints](https://docs.spring.io/spring-boot/4.1/reference/actuator/endpoints.html)
- 최대 힙의 기본 비율(`MaxRAMPercentage`)과 `NativeMemoryTracking`: [Java 21, java 명령](https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html)
- 실행한 것: `scripts/11-layers`, `scripts/11-memory`, `scripts/11-actuator`, `scripts/11-shutdown`. 관련 실습: [[IF_검증_기록과_참고자료#^a02|A02]], [[IF_검증_기록과_참고자료#^a06|A06]]. **증거의 수준**: 진짜 앱과 컨테이너로 돌렸어요. 부하는 스무 명이 한 번씩 부른 작은 것이라 한계를 잰 것이 아니에요. 비밀값은 가짜예요. 확인한 날 2026-12-24.

---
