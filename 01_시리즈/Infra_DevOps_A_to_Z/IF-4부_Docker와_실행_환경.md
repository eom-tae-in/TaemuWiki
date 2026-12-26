---
tags: [infra, java, spring]
---
# 4부. Docker와 실행 환경 ^part-04

이전: [[IF-3부_코드를_실행_가능한_산출물로_만든다|3부]] · [[IF_학습_로드맵|학습 로드맵]] · 다음: [[IF-5부_AWS_네트워크와_클라우드_자원|5부]]

> [!abstract] 4부에서 할 수 있게 되는 일
> 이미지와 컨테이너의 차이를 **프로세스와 파일로** 보여 줄 수 있어요. 다시 빌드가 빠르고 비밀이 안 남는 Dockerfile을 써요. 컨테이너끼리 부르는 주소를 틀리지 않고, 다시 만들어도 남아야 할 것을 남겨요. 그리고 통합 프로젝트의 앱, DB, 앞문을 명령 하나로 켜요.

![[if-p4_이번_부에서_다룰_곳.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[IF-4부_Docker와_실행_환경#^if-12\|12장]] | 이미지는 파일이고 컨테이너는 실행 상태라는 말을 어떻게 확인할까? | 컨테이너를 호스트의 프로세스로 찾아내요 |
| [[IF-4부_Docker와_실행_환경#^if-13\|13장]] | Dockerfile을 어떻게 작고 검증 가능하게 만들까? | 층의 순서를 정하고 크기와 비밀을 확인해요 |
| [[IF-4부_Docker와_실행_환경#^if-14\|14장]] | 컨테이너끼리는 어떤 주소로 통신할까? | 안의 포트와 밖의 포트, 파일의 수명을 갈라요 |
| [[IF-4부_Docker와_실행_환경#^if-15\|15장]] | Compose로 시작했는데 왜 DB가 아직 준비되지 않았을까? | 켜짐과 준비됨을 나눠 기다려요 |

> [!note] 이번 부의 실험
> Docker 29.10.2와 Compose 5.8.1로 모두 진짜 돌렸어요. 실험이 만든 컨테이너, 볼륨, 네트워크는 이름에 `if-`를 붙이고 **그것만** 지워요. `docker system prune`처럼 컴퓨터 전체를 치우는 명령은 쓰지 않아요. 다른 일의 이미지와 볼륨까지 지우거든요.

---

## 12장. 이미지는 파일이고 컨테이너는 실행 상태라는 말을 어떻게 확인할까? ^if-12

**먼저 알면 좋은 것**: [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-01|01장]]의 다섯 겹, [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-03|03장]]의 신호와 메모리의 몫 · 이전 [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-11|11장]] · 다음 [[IF-4부_Docker와_실행_환경#^if-13|13장]]

### 먼저 답부터

**이미지는 읽기만 하는 파일 층을 쌓아 둔 것이고, 컨테이너는 그 위에 얇은 쓰기 층을 얹고 켠 프로세스예요. 가상 컴퓨터가 아니라 호스트의 커널에서 도는, 가려지고 제한된 프로세스예요.**

![[if-12-1_이미지와_컨테이너.svg]]

- 이미지 하나로 컨테이너를 여러 개 켜요. 한쪽에 쓴 파일은 다른 쪽에 안 보여요.
- 호스트에서 `ps`를 치면 컨테이너 안의 자바가 **그대로 보여요.**
- 종료 신호는 컨테이너의 첫 프로세스에게만 가요. 그래서 켜는 명령을 적는 방법이 중요해요.

### 먼저 예상해 보세요

> 컨테이너 안에서 자바의 프로세스 번호는 1이에요. 같은 순간 호스트에서 보면 몇 번일까요? 아예 안 보일까요?

### 이미지는 층(레이어)으로 쌓은 파일이에요

[[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-08|08장]]에서 만든 JAR를 자바가 든 이미지 위에 얹었어요. Dockerfile의 줄마다 층이 하나씩 쌓여요.

```dockerfile src=lab08/demo/Dockerfile
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --chown=10001:10001 target/ride-api.jar /app/ride-api.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java","-XX:MaxRAMPercentage=50","-jar","/app/ride-api.jar"]
```

```text out=scripts/12-image lines=1-10
[이미지에 담긴 층]
  0B      ENTRYPOINT ["java" "-XX:MaxRAMPercentage=50" "-jar" "/app/
  0B      EXPOSE 8080/tcp
  0B      USER 10001:10001
  24.5MB  COPY --chown=10001:10001 target/ride-api.jar /app/ride-api
  8.19kB  WORKDIR /app
  0B      ENTRYPOINT ["/__cacert_entrypoint.sh"]
  12.3kB  COPY --chmod=755 entrypoint.sh /__cacert_entrypoint.sh # b
  12.3kB  /bin/sh -c set -eux;     echo "Verifying install ...";
  166MB   /bin/sh -c set -eux;     ARCH="$(dpkg --print-architecture
```

크기가 0인 줄은 파일을 안 바꾸고 **적어 두기만** 해요. 켤 때 쓸 명령, 사용자 같은 거예요. 파일을 바꾼 줄은 `COPY`의 24.5MB와 자바의 166MB예요.

담은 JAR가 시험한 그 JAR인지도 확인했어요. 해시가 같으면 같은 파일이에요.

```text out=scripts/12-image lines=12-14
[호스트의 JAR와 이미지 안의 JAR]
  49cdd19ec214869f  호스트
  49cdd19ec214869f  이미지 안
```

### 컨테이너는 그 위에 쓰기 층을 얹고 켠 프로세스예요

같은 이미지로 둘을 켜고, 한쪽에만 파일을 만들었어요.

```bash src=12-image.sh#two
docker run -d --name $a -e RELEASE_ID=r1 $I > /dev/null
docker run -d --name $b -e RELEASE_ID=r2 -e MAP_ENABLED=false $I > /dev/null
docker exec $a sh -c 'echo 메모 > /tmp/note'        # a에만 파일을 만들어요
```

```text out=scripts/12-image lines=16-22
[이미지 하나, 컨테이너 둘]
  a: 이미지 2378e3b4839b, /tmp/note 메모
  b: 이미지 2378e3b4839b, /tmp/note 없음

[a가 이미지와 달라진 파일]
  C /tmp
  A /tmp/note
```

이미지는 같은데 `/tmp/note`는 a에만 있어요. 아래의 `A`는 이미지에 없던 파일이 **더해졌다**는 뜻이에요. 톰캣이 만든 임시 폴더도 보여요. 이 층은 컨테이너를 지우면 함께 사라져요([[IF-4부_Docker와_실행_환경#^if-14|14장]]).

### 호스트에서 보면 그냥 프로세스예요

```text out=scripts/12-image lines=27-30
[같은 프로세스, 번호 두 개]
  컨테이너 안에서: PID 1 = java -XX:MaxRAMPercentage=50 -jar /app/ride-api.
  호스트에서:      PID 21909 = java -XX:MaxRAMPercentage=50 -jar /app/ride-api.
  /proc/21909/status의 NSpid: 21909 1
```

같은 프로세스에 번호가 둘이에요. 안에서는 1번, 호스트에서는 보통의 번호예요. 이렇게 **보이는 것을 나누는** 커널의 기능이 **이름공간**(namespace, 네임스페이스)이에요.

![[if-12-2_따로_보이게_하고_한도를_둬요.svg]]

```text out=scripts/12-image lines=32-40
[무엇이 나뉘어 있나]
  이름공간  호스트  a     b
  pid       1836    2469  2577
  net       1833    2470  2578
  mnt       1832    2466  2574
  uts       1838    2467  2575
  ipc       1839    2468  2576
  user      1837    1837  1837
  커널: 호스트 6.18.44-fc-v5705, a 6.18.44-fc-v5705
```

숫자가 다르면 따로 본다는 뜻이에요. a와 b는 PID, 네트워크, 파일을 저마다 갖고 있어요. 그런데 `user`는 셋이 같아요. 기본 설정에서는 **사용자 번호를 나누지 않아요.** 컨테이너 안의 root(0번)는 호스트에서도 0번이에요. 그래서 이 책의 이미지는 10001번으로 돌아요. 커널의 버전도 똑같아요.

### 한도는 커널이 지켜요

얼마나 쓸 수 있는지는 **cgroup**이 정해요. 메모리 한도를 넘으면 어떻게 되는지는 [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-11|11장]]에서 봤어요. CPU는 죽이지 않고 **멈춰 세워요.** CPU를 0.3초 쓰는 일을 한도만 바꿔 시켰어요.

```text out=scripts/12-cgroup lines=1-8
한도         nproc  켜질 때까지  CPU 0.3초짜리 일  멈춰 세운 횟수
한도 없음    4      5초          310ms             0
--cpus 1     4      9초          301ms             95
--cpus 0.25  4      41초         1193ms            483

  자바가 아는 CPU 수, 한도 없음: 자동 → 4개
  자바가 아는 CPU 수, --cpus 1: 자동 → 1개
  자바가 아는 CPU 수, --cpus 0.25: 자동 → 1개
```

같은 앱이 켜지는 데 5초가 아니라 **41초**가 걸렸어요. `--cpus 0.25`는 0.1초마다 0.025초만 쓰게 한다는 뜻이에요. 다 쓰면 다음 0.1초까지 기다려요. 0.3초짜리 일이 1초를 넘겨요. 일은 그대로인데 **느려지기만** 해서 로그에는 아무 말도 없어요.

**정확히 말하면** `nproc`은 한도를 몰라요. 넷이라고 답해요. 자바는 cgroup을 읽어 하나라고 알아요. 스레드 수를 `nproc`으로 정하는 프로그램은 한도보다 많은 스레드를 만들어 서로 멈춰 세워요.

```mermaid
flowchart LR
    A["docker run"] --> B["이미지의 층을<br>겹쳐 폴더로"]
    B --> C["이름공간을<br>나눔"]
    C --> D["cgroup에<br>한도를 적음"]
    D --> E["사용자를 바꾸고<br>java를 켬"]
```

### 일부러 깨 봐요: 켜는 명령을 글자로 적었어요

켜는 명령은 두 가지로 적을 수 있어요. 겉보기에는 같아요.

```bash src=12-pid1.sh#forms
cat > exec.df <<D
FROM $I
ENTRYPOINT ["java","-jar","/app/labapp.jar"]
D
cat > shell.df <<D
FROM $I
ENTRYPOINT java -jar /app/labapp.jar; echo "끝"
D
```

2초짜리 요청을 처리하는 도중에 `docker stop`을 했어요. 6초까지 기다리게 했고요.

```text out=scripts/12-pid1 lines=1-3
ENTRYPOINT            PID 1  하던 요청(2초)  그동안 새 요청  종료 코드  docker stop에 걸린 시간
["java", …] (배열)    java   200             거절            143        1.7초
java … ; echo (글자)  sh     200             200             137        6.2초
```

![[if-12-3_신호가_닿는_길.svg]]

글자로 적으면 Docker가 `sh`를 먼저 켜고 그 안에서 자바를 켜요. 신호는 `sh`만 받고 자바는 몰라요. 그래서 6초 내내 새 요청까지 받다가 **강제로** 끝났어요. 하던 요청이 200이었던 것은 6초보다 짧아서 생긴 운이에요.

명령을 하나만 글자로 적으면 더 헷갈려요. 이미지에 든 `sh`에 따라 결과가 달라요. `sleep 20`을 글자로 적어 켜고 1번의 이름을 봤어요.

```text out=scripts/12-pid1 lines=7-9
[명령을 하나만 글자로 적으면 PID 1은 이미지의 sh가 정해요]
  eclipse-temurin:21-jre  sh
  eclipse-temurin:21-jre-alpine  sleep
```

우분투 바탕의 `sh`는 1번으로 남아요. 알파인의 `sh`는 스스로 그 명령으로 바뀌어요. 바탕 이미지를 바꾸는 날 종료가 달라질 수 있으니 **운에 맡기지 않고** 배열이나 `exec`로 적어요.

**고친 뒤**: 배열로 적어요. 자바가 1번이 되어 신호를 받고 1.7초 만에 143으로 나갔어요. 켜기 전에 할 일이 있어 스크립트를 써야 하면 마지막 줄을 `exec java …`로 적어요. 그러면 셸이 자바로 **바뀌어요.**

**그래도 남는 위험**: 1번 프로세스는 자기가 처리하기로 한 신호만 받아요. 자바는 TERM(`SIGTERM`)을 처리하지만 처리하지 않는 프로그램은 무시해요. 그런 때는 `docker run --init`으로 작은 첫 프로세스를 넣어요.

### 무엇을 고를까요

| 방법 | 나누는 것 | 켜는 시간 | 이럴 때 |
|---|---|---|---|
| 프로세스 그대로 | 거의 없음 | 바로 | 한 컴퓨터에 앱 하나 ([[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-03\|03장]]) |
| **컨테이너** | 파일, 네트워크, 한도. 커널은 함께 | 바로 | 앱마다 필요한 것이 다를 때 |
| 가상 컴퓨터(VM) | 커널까지 따로 | 수십 초 | 서로 못 믿는 사람들의 코드를 함께 돌릴 때 |

컨테이너는 벽이 얇아요. 커널에 구멍이 있으면 넘어갈 수 있어요. 못 믿는 코드를 돌린다면 VM을 함께 써요.

> [!example] 실무에서 만나면
> 컨테이너가 자꾸 죽으면 지우기 **전에** 이 네 줄을 봐요.
> ```bash
> docker inspect -f '{{.State.ExitCode}} {{.State.OOMKilled}} {{.State.Error}}' ride
> docker logs --tail 50 ride
> docker inspect -f '{{.Config.Entrypoint}} {{.Config.Cmd}} {{.Config.User}}' ride
> docker top ride  # 안에서 무엇이 도나. 1번이 sh이면 신호를 의심해요
> ```
> 지우고 다시 만들면 종료 코드와 쓰기 층의 파일이 함께 사라져요.

### 일곱 질문으로 정리하면

| 질문 | 컨테이너 |
|---|---|
| **왜 필요한가** | 앱이 기대는 자바와 파일까지 한 묶음으로 옮기려고 |
| **푸는 문제** | 컴퓨터마다 다른 환경, 한 컴퓨터에서 서로 부딪히는 앱 |
| **안에서 하는 일** | 층을 겹쳐 파일을 보여 주고, 이름공간으로 가리고, cgroup으로 제한해요 |
| **없으면 생기는 일** | 앱마다 설치 문서를 따라 하고, 문서가 낡아요 |
| **쓸 때와 안 쓸 때** | 옮겨 다니는 앱에 좋아요. 장비를 직접 다루는 프로그램에는 손이 많이 가요 |
| **대안과 대가** | VM. 벽은 두껍고, 켜는 시간과 메모리가 더 들어요 |
| **고장 나면** | 종료 코드, `OOMKilled`, 첫 프로세스를 지우기 전에 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 이미지는 읽기만 하는 층, 컨테이너는 쓰기 층을 얹고 켠 프로세스예요.
2. 이름공간은 보이는 것을, cgroup은 쓰는 양을 정해요.
3. 켜는 명령은 배열로 적어 앱이 1번이 되게 해요.

**직접 풀어 보기**: 컨테이너에 들어가 설정 파일을 고치고 `docker restart`를 했더니 고친 것이 남아 있었어요. 다음 날 배포한 뒤에는 사라졌어요. 왜 그럴까요? 이어서 [[IF_연습문제#^ex-12|연습문제 12]]. 해설은 [[IF_연습문제_해설#^sol-12|해설 12]].

**면접 질문**: "컨테이너와 가상 머신은 어떻게 다릅니까?" [[IF_면접_질문#^iv-12|면접 질문 12]]

- 꼬리 질문: `docker stop`을 하면 항상 10초가 걸립니다. 무엇을 의심합니까?

**다음 장으로**: 이미지는 층이 쌓인 파일이에요. 그러면 층을 어떤 순서로 쌓느냐에 따라 무엇이 달라질까요?

### 출처

- 층과 쓰기 층: [Docker, Storage drivers](https://docs.docker.com/engine/storage/drivers/)
- 이름공간과 cgroup: [namespaces(7)](https://man7.org/linux/man-pages/man7/namespaces.7.html), [cgroups(7)](https://man7.org/linux/man-pages/man7/cgroups.7.html)
- `ENTRYPOINT`의 두 가지 모양과 신호: [Dockerfile reference](https://docs.docker.com/reference/dockerfile/#entrypoint), CPU와 메모리의 한도: [Resource constraints](https://docs.docker.com/engine/containers/resource_constraints/)
- 실행한 것: `scripts/12-image`, `scripts/12-pid1`, `scripts/12-cgroup`. 관련 실습: [[IF_검증_기록과_참고자료#^c02|C02]], [[IF_검증_기록과_참고자료#^c06|C06]]. **증거의 수준**: 리눅스 한 대에서 진짜로 켰어요. Mac과 윈도우의 Docker는 작은 리눅스 VM 안에서 돌아서 호스트의 `ps`에 안 보여요. 확인한 날 2026-12-24.

---

## 13장. Dockerfile을 어떻게 작고 검증 가능하게 만들까? ^if-13

**먼저 알면 좋은 것**: [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-08|08장]]의 파일 해시, [[IF-4부_Docker와_실행_환경#^if-12|12장]]의 이미지와 층 · 이전 [[IF-4부_Docker와_실행_환경#^if-12|12장]] · 다음 [[IF-4부_Docker와_실행_환경#^if-14|14장]]

### 먼저 답부터

**잘 안 바뀌는 것을 위에, 자주 바뀌는 것을 아래에 적어요. 만드는 도구는 첫 단계에 두고 결과만 새 이미지로 옮겨요. 배포할 때는 옮겨 붙일 수 있는 태그가 아니라 내용에서 나온 digest로 가리켜요.**

![[if-13-1_자주_바뀌는_것을_아래에.svg]]

- 층 하나가 바뀌면 **그 뒤의 층은 모두** 다시 만들어요.
- 층에서 파일을 지워도 아래층에는 그대로 남아요. 비밀은 처음부터 넣지 않아요.
- `COPY . .`은 폴더의 모든 것을 담아요. `.env`와 DB 백업까지요.

### 먼저 예상해 보세요

> 라이브러리는 그대로 두고 소스 한 줄만 고쳤어요. Dockerfile 하나는 다시 빌드하는 데 11초, 다른 하나는 6초가 걸려요. 두 파일의 내용은 거의 같아요. 무엇이 다를까요?

### 순서만 바꿔도 다시 하는 일이 줄어요

처음 쓰기 쉬운 모양은 이거예요.

```dockerfile src=one.Dockerfile
FROM maven:3.9.11-eclipse-temurin-21
WORKDIR /src
COPY . .
RUN mvn -B -ntp package -DskipTests
CMD ["java","-jar","target/ride-api.jar"]
```

소스가 한 글자만 바뀌어도 `COPY . .`의 층이 달라져요. 그 뒤의 라이브러리 받기까지 처음부터 다시 해요. 라이브러리 목록(`pom.xml`)을 **먼저** 복사하면 달라져요.

```dockerfile src=two.Dockerfile
FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline
COPY src ./src
RUN mvn -B -ntp package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build --chown=10001:10001 /src/target/ride-api.jar /app/ride-api.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java","-XX:MaxRAMPercentage=50","-jar","/app/ride-api.jar"]
```

```text out=scripts/13-cache lines=1-3
Dockerfile             처음  소스 한 줄을 고친 뒤  다시 쓴 층  옮기는 크기
한 단계, 모두 복사     10초  11초                  1           323MB
두 단계, pom.xml 먼저  13초  6초                   4           138MB
```

```text out=scripts/13-cache lines=5-12
[고친 뒤 두 단계 빌드의 기록]
  다시 씀   [빌드 2/6] WORKDIR /src
  다시 씀   [빌드 3/6] COPY pom.xml .
  다시 씀   [빌드 4/6] RUN mvn -B -ntp dependency:go-offline
  새로 함   [빌드 5/6] COPY src ./src
  새로 함   [빌드 6/6] RUN mvn -B -ntp package -DskipTests
  다시 씀   [실행 2/3] WORKDIR /app
  새로 함   [실행 3/3] COPY --from=빌드 /src/target/ride-api.jar /app/ride-api.jar
```

모두 복사한 쪽은 한 줄을 고쳐도 **처음만큼** 걸려요. 두 단계 쪽은 `pom.xml`이 그대로니까 라이브러리를 받은 층을 다시 썼어요. 소스 아래만 새로 했고요. 라이브러리는 이 컴퓨터 안의 작은 저장소에서 받게 했으니, 인터넷에서 받는 진짜 CI에서는 차이가 **더 커요.**

### 만드는 단계와 내보내는 단계를 나눠요

![[if-13-2_만드는_방과_내보내는_방.svg]]

`FROM`이 두 번 나와요. 앞 단계에서 만든 JAR만 `COPY --from=build`로 가져오고, Maven과 소스와 JDK는 버려요. 이것을 **다단계 빌드**라고 해요. 이미지가 작으면 노드가 빨리 받아서 켜지고, 보안 구멍을 고칠 꾸러미도 줄어요.

![[if-13-4_바탕_이미지의_크기.svg]]

```text out=scripts/13-context lines=10-14
[바탕 이미지의 크기]
  eclipse-temurin:21-jdk                     230MB  JDK                셸 있음
  eclipse-temurin:21-jre                     121MB  JRE, 우분투        셸 있음
  eclipse-temurin:21-jre-alpine              78MB   JRE, 알파인(musl)  셸 있음
  gcr.io/distroless/java21-debian12:nonroot  63MB   JRE, 셸 없음       셸 없음
```

셸이 없는 이미지(distroless)는 작고 안전한 대신 `docker exec`로 들어가 볼 수가 없어요. 알파인은 C 라이브러리가 달라서(musl) 일부 네이티브 라이브러리가 안 돌 수 있어요. 처음에는 **우분투 JRE**로 시작하고, 필요할 때 줄여요.

### 이미지 안에서 빌드할까, 밖에서 만든 JAR를 담을까

| 방법 | 좋은 점 | 조심할 점 | 이 책에서 |
|---|---|---|---|
| CI가 만든 JAR를 담기 | **시험한 그 파일**이 들어가요 | CI의 자바와 도구를 맞춰야 해요 | 통합 프로젝트 |
| 다단계로 안에서 빌드 | 어디서나 같은 도구로 만들어요 | 시험을 어디서 돌릴지 정해야 해요 | 이 장의 비교 |

어느 쪽이든 "시험한 것과 내보내는 것이 같은 바이트인가"에 답할 수 있어야 해요.

### 보내는 폴더부터 줄여요

`docker build .`의 점은 **이 폴더를 통째로** 빌드에 보낸다는 뜻이에요. 이 묶음을 빌드 컨텍스트라고 해요.

```bash src=13-context.sh#context lines=1-4
mkdir ctx; cp -r "$LAB08/demo/target" ctx/
head -c 60M /dev/zero > ctx/dump.sql; echo 'token=NOT-A-REAL-TOKEN' > ctx/.env
printf 'FROM busybox:1.37\nCOPY . /all\n' > ctx/Dockerfile
cp -r ctx ctx-some; printf '*\n!target/ride-api.jar\n' > ctx-some/.dockerignore
```

```text out=scripts/13-context lines=1-4
[COPY . . 이 담는 것]
.dockerignore  보낸 크기  이미지에 들어간 것
없음           87.49MB    .env Dockerfile dump.sql target
있음           24.53MB    /all/target/ride-api.jar
```

아무 말도 안 적었더니 60MB짜리 DB 백업과 `.env`가 이미지에 들어갔어요. 이 책의 앱은 **모두 막고 필요한 것만** 여는 방식으로 적어요.

```text
*
!Dockerfile
!target/
target/*
!target/ride-api.jar
```

### 태그는 이름표, digest는 내용이에요

`eclipse-temurin:21-jre`는 오늘과 다음 달에 다른 이미지일 수 있어요. 보안 수정이 나오면 같은 이름표를 새 이미지에 옮겨 붙여요. **digest**는 내용에서 계산한 값이라 옮길 수 없어요.

```text out=scripts/13-context lines=16-21
[같은 태그, CPU마다 다른 이미지]
  linux/amd64  sha256:aefbdc418c9b…
  linux/arm64  sha256:a537de6c822c…
  linux/ppc64le  sha256:610b28b12af9…
  linux/s390x  sha256:eacbbf718ddd…
  이 컴퓨터(x86_64)에서 arm64 이미지를 켜면: exec format error
```

그리고 태그 하나에 **CPU의 종류(아키텍처)마다 다른 이미지**가 들어 있어요. 내 노트북(애플 실리콘)은 arm64, 서버는 amd64인 일이 흔해요. 다른 CPU의 이미지를 켜면 마지막 줄처럼 `exec format error`가 나요. 이 오류를 보면 코드가 아니라 CPU를 의심해요([[IF-10부_CI와_소프트웨어_공급망#^if-38|38장]]).

**정확히 말하면** digest로 못 박으면 보안 수정도 저절로 안 들어와요. 그래서 "못 박기"와 "자주 올리기"는 한 묶음이에요. 도구가 새 digest로 바꾸는 PR을 만들고 시험이 통과하면 합쳐요.

### 켜기 전에 읽어서 찾는 검사도 있어요

```dockerfile src=bad.Dockerfile
FROM eclipse-temurin:latest
COPY . /app
RUN apt-get update && apt-get install curl
RUN cd /app
EXPOSE 80800
CMD java -jar /app/target/ride-api.jar
```

```text out=scripts/13-lint lines=1-11
[나쁜 Dockerfile에 hadolint]
  1번째 줄 DL3007: Using latest is prone to errors if the image will ever update. Pin t…
  3번째 줄 DL3014: Use the `-y` switch to avoid manual input `apt-get -y install <packa…
  3번째 줄 DL3009: Delete the apt lists (/var/lib/apt/lists) after installing something
  3번째 줄 DL3015: Avoid additional packages by specifying `--no-install-recommends`
  3번째 줄 DL3008: Pin versions in apt get install. Instead of `apt-get install <packag…
  4번째 줄 DL3003: Use WORKDIR to switch to a directory
  4번째 줄 SC2164: Use 'cd ... || exit' or 'cd ... || return' in case cd fails.
  5번째 줄 DL3011: Valid UNIX ports range from 0 to 65535
  6번째 줄 DL3025: Use arguments JSON notation for CMD and ENTRYPOINT arguments
  종료 코드 1
```

**hadolint**는 Dockerfile을 켜 보지 않고 읽기만 해요. 넷째 줄의 `RUN cd /app`은 그 줄 안에서만 폴더를 옮겨서 아무 뜻이 없다는 것까지 알려 줘요. 이 책의 Dockerfile 셋은 지적이 0건이에요.

### 일부러 깨 봐요: 열쇠를 넣었다가 지웠어요

사내 저장소에 들어갈 열쇠가 필요해서 이렇게 적었어요. 마지막에 지웠으니 괜찮아 보여요.

```dockerfile
FROM busybox:1.37
COPY key /key
RUN rm /key
```

```text out=scripts/13-context lines=6-8
[지운 비밀 파일]
  컨테이너 안에서: ls: /key: No such file or directory
  층에서 꺼내면:  NOT-A-REAL-KEY
```

![[if-13-3_지워도_남는_층.svg]]

켜서 보면 없어요. 그런데 이미지를 파일로 풀면 **아래층에 그대로** 있어요. 이미지를 받을 수 있는 사람은 누구나 꺼낼 수 있어요.

**고친 뒤**: 빌드할 때만 보이고 층에 안 남는 방법을 써요.

```dockerfile
RUN --mount=type=secret,id=repo-key  cat /run/secrets/repo-key | ./download.sh
```

**그래도 남는 위험**: 이미 올린 이미지는 되돌릴 수 없어요. 그 열쇠는 **새로 만들고 옛것을 못 쓰게** 해요. 이미지를 지우는 것으로는 부족해요. 누가 이미 받았을 수 있어요.

### 무엇을 고를까요

| 만드는 방법 | 좋은 점 | 치르는 값 | 이럴 때 |
|---|---|---|---|
| **Dockerfile** | 무엇이 들어가는지 줄마다 보여요 | 층과 사용자를 직접 챙겨요 | 배우는 중, 특별한 꾸러미가 필요할 때 |
| 빌드팩 (`spring-boot:build-image`) | Dockerfile이 없어요. 층도 알아서 나눠요 | 안을 바꾸기 어렵고 첫 빌드가 느려요 | 비슷한 스프링 앱이 많은 팀 |
| Jib | Docker 없이 Maven이 바로 이미지를 만들어요 | 자바 앱만 돼요 | CI에 Docker를 두기 싫을 때 |

> [!example] 실무에서 만나면
> 이미지를 올리기 전에 이 다섯 가지를 확인해요.
> ```bash
> hadolint Dockerfile
> # 큰 층이 어디인가, 비밀이 보이나
> docker history ride-api:build-001
> # root가 아닌가
> docker run --rm --entrypoint id ride-api:build-001
> docker run --rm --entrypoint sha256sum ride-api:build-001 /app/ride-api.jar
> # digest와 CPU 종류
> docker buildx imagetools inspect eclipse-temurin:21-jre
> ```
> 이미지의 해시가 [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-08|08장]]의 배포 기록에 적은 JAR의 해시와 같으면 이어진 거예요.

### 일곱 질문으로 정리하면

| 질문 | Dockerfile |
|---|---|
| **왜 필요한가** | 이미지를 만드는 순서를 코드로 남기려고 |
| **푸는 문제** | 손으로 만든 서버를 아무도 다시 못 만드는 것 |
| **안에서 하는 일** | 줄마다 층을 만들고, 입력이 같으면 전에 만든 층을 다시 써요 |
| **없으면 생기는 일** | 컨테이너에 들어가 고친 것을 저장하고, 무엇이 들었는지 잊어요 |
| **쓸 때와 안 쓸 때** | 배포할 이미지. 잠깐 볼 도구는 남이 만든 이미지로 충분해요 |
| **대안과 대가** | 빌드팩과 Jib. 편하고, 안을 덜 보게 돼요 |
| **고장 나면** | 어느 층에서 멈췄는지 보고, 그 앞의 층까지로 켜서 들여다봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 자주 바뀌는 것을 아래에 적어요. 위가 바뀌면 아래는 모두 다시 해요.
2. 지운 파일도 층에 남아요. 비밀은 처음부터 넣지 않아요.
3. 배포는 digest로 가리켜요.

**직접 풀어 보기**: `RUN apt-get update`와 `RUN apt-get install -y curl`을 두 줄로 나눠 적었어요. 석 달 뒤 설치할 꾸러미를 하나 더했더니 "찾을 수 없다"며 깨져요. 왜 그럴까요? 이어서 [[IF_연습문제#^ex-13|연습문제 13]]. 해설은 [[IF_연습문제_해설#^sol-13|해설 13]].

**면접 질문**: "이미지 크기를 줄이는 방법과, 줄이면 무엇이 좋은지 말씀해 주세요." [[IF_면접_질문#^iv-13|면접 질문 13]]

- 꼬리 질문: 실수로 비밀번호가 든 이미지를 올렸습니다. 이미지를 지우면 됩니까?

**다음 장으로**: 이미지를 켰어요. 이제 앱이 DB를 불러야 해요. 둘 다 컨테이너인데 `localhost`로 부르면 왜 안 될까요?

### 출처

- 층의 순서와 다시 쓰기: [Docker, Build cache](https://docs.docker.com/build/cache/), 단계 나누기: [Multi-stage builds](https://docs.docker.com/build/building/multi-stage/)
- 비밀을 넘기는 방법: [Build secrets](https://docs.docker.com/build/building/secrets/), digest로 못 박기: [Building best practices](https://docs.docker.com/build/building/best-practices/#pin-base-image-versions)
- 보내는 폴더와 `.dockerignore`: [Build context](https://docs.docker.com/build/concepts/context/), 스프링의 이미지 만들기: [Spring Boot 4.1, Container Images](https://docs.spring.io/spring-boot/4.1/reference/packaging/container-images/index.html)
- 실행한 것: `scripts/13-cache`, `scripts/13-context`, `scripts/13-lint`. 관련 실습: [[IF_검증_기록과_참고자료#^c01|C01]], [[IF_검증_기록과_참고자료#^c02|C02]]. **증거의 수준**: 진짜로 빌드했어요. 시간은 이 컴퓨터의 값이에요. 크기는 `docker save`로 잰 압축된 크기예요. 빌드팩과 Jib은 돌려 보지 않았어요. 확인한 날 2026-12-24.

---

## 14장. 컨테이너끼리는 어떤 주소로 통신할까? ^if-14

**먼저 알면 좋은 것**: [[IF-2부_요청이_사용자에게_돌아오는_길#^if-04|04장]]의 바인딩과 주소 변환, [[IF-4부_Docker와_실행_환경#^if-12|12장]]의 칸막이 · 이전 [[IF-4부_Docker와_실행_환경#^if-13|13장]] · 다음 [[IF-4부_Docker와_실행_환경#^if-15|15장]]

### 먼저 답부터

**같은 네트워크의 컨테이너는 이름과 안의 포트로 서로 불러요. 호스트에 연 포트는 바깥에서 들어오는 문이라 옆 컨테이너에게는 아무 뜻이 없어요. 그리고 `localhost`는 언제나 그 컨테이너 자신이에요.**

![[if-14-1_안의_포트와_밖의_포트.svg]]

- `-p 18080:8080`에서 앞이 호스트의 포트, 뒤가 컨테이너 안의 포트예요.
- 앱이 컨테이너 안에서 `127.0.0.1`에 열면 `-p`를 해도 못 들어가요.
- 컨테이너를 다시 만들어도 남아야 하는 것은 볼륨에 둬요.

### 먼저 예상해 보세요

> 앱 컨테이너의 설정에 `DB_URL=jdbc:postgresql://localhost:5432/moduta`라고 적었어요. 내 노트북에서 앱을 바로 켤 때는 됐어요. 컨테이너로 켜면 어떻게 될까요?

### 부르는 곳에 따라 주소가 달라요

앱 하나를 `ride`라는 이름으로 켜고, 호스트의 포트 하나를 안의 8080에 이었어요. 그리고 여러 곳에서 불렀어요.

```bash src=14-net.sh#run
docker run -d --name $N-ride --network $N --network-alias ride \
           -p 127.0.0.1:$P1:8080 $I > /dev/null
docker run -d --name $N-self --network $N --network-alias self \
           -p 127.0.0.1:$P2:8080 $I --server.address=127.0.0.1 > /dev/null
docker run -d --name $N-old $I > /dev/null     # 이름을 안 준 기본 네트워크
```

```text out=scripts/14-net lines=1-9
어디서                    부른 주소                      결과
옆 컨테이너               ride:8080                      r1 A:B17 AVAILABLE v7
옆 컨테이너               ride:(호스트 포트)             Connection refused
옆 컨테이너               localhost:8080                 Connection refused
호스트                    localhost:(호스트 포트)        r1 A:B17 AVAILABLE v7
호스트                    ride:8080                      Could not resolve host: ride
기본 네트워크의 컨테이너  ride:8080                      bad address 'ride:8080'
옆 컨테이너               self:8080 (127.0.0.1에 연 앱)  Connection refused
호스트                    localhost:(self의 포트)        Recv failure: Connection reset by peer
```

- 옆 컨테이너는 `ride:8080`만 돼요. 호스트의 포트로 부르면 거절이에요.
- 옆 컨테이너의 `localhost`에는 아무도 없어요. **자기 자신**이니까요. 예상 문제의 답이 이거예요.
- 호스트는 `ride`라는 이름을 몰라요. 이름은 컨테이너의 네트워크 안에서만 통해요.

이름은 누가 알려 줄까요? 컨테이너 안을 보면 이름 서버가 `127.0.0.11`이에요. Docker가 넣어 둔 작은 이름 서버예요. Compose에서는 **서비스 이름**이 곧 이 이름이에요.

```text out=scripts/14-net lines=11-14
[컨테이너 안의 이름 서버와 주소]
  nameserver 127.0.0.11
  172.19.0.2
  docker port: 8080/tcp -> 127.0.0.1:18080
```

**정확히 말하면** 이름으로 부르는 것은 **직접 만든 네트워크**에서만 돼요. 아무것도 안 정하면 들어가는 기본 네트워크에서는 이름이 안 통해요. 표에서 `bad address`가 나온 줄이 그것이에요. Compose는 프로젝트마다 네트워크를 만들어 주니 이름이 돼요.

### 밖의 포트만 바꾸면 안에서는 아무 일도 없어요

18080을 다른 사람이 쓰고 있어서 18081로 바꿨어요.

```bash src=14-net.sh#move
P3=$(free_port)              # 포트는 켤 때 정해요. 바꾸려면 새로 만들어요
docker rm -fv $N-ride > /dev/null
docker run -d --name $N-ride --network $N --network-alias ride \
           -p 127.0.0.1:$P3:8080 $I > /dev/null
```

```text out=scripts/14-net lines=16-19
[호스트 포트만 18080에서 18081로]
  새 포트: r1 A:B17 AVAILABLE v7
  옛 포트: Failed to connect to 127.0.0.1 port 18080 after 0 ms: Couldn't connect to server
  옆 컨테이너가 부르는 주소는 그대로 ride:8080: r1 A:B17 AVAILABLE v7
```

앱의 설정도 이미지도 안 바꿨고, 옆 컨테이너가 부르는 주소도 그대로예요. 다만 포트는 **켤 때** 정하는 것이라 컨테이너를 새로 만들어야 했어요.

여는 주소도 골라요. `-p 18080:8080`이라고만 적으면 호스트의 **모든 주소**에 열려요. 같은 와이파이의 누구나 들어와요. 내 컴퓨터에서만 볼 것이라면 `127.0.0.1:18080:8080`으로 적어요. 이 책의 실습은 모두 그렇게 했어요.

### 파일은 둔 곳에 따라 사는 시간이 달라요

같은 파일을 네 곳에 두고, 재시작하고 지우고 다시 만들어 봤어요.

```bash src=14-files.sh#run lines=1-3
make() { docker run -d --name $N --entrypoint sleep --user 0 --tmpfs /memory \
           -v $N:/volume -v "$TMP/host:/host" $I infinity > /dev/null; }
make; for d in /app /memory /volume /host; do docker exec $N sh -c "echo 있음 > $d/note"; done
```

```text out=scripts/14-files lines=1-5
한 일             쓰기 층  tmpfs   볼륨    호스트 폴더
쓴 직후           있음     있음    있음    있음
컨테이너 재시작   있음     사라짐  있음    있음
지우고 다시 만듦  사라짐   사라짐  있음    있음
볼륨까지 지움     사라짐   사라짐  사라짐  있음
```

![[if-14-2_언제_사라지나.svg]]

| 둘 곳 | 무엇인가 | 여기에 둘 것 |
|---|---|---|
| 쓰기 층 | 컨테이너의 얇은 층 | 아무것도. 사라져도 되는 것만 |
| **tmpfs** | 메모리에만 있는 폴더 | 임시 파일, 풀어 쓴 비밀값 |
| **볼륨** | Docker가 관리하는 폴더 | DB의 자료처럼 남아야 하는 것 |
| 호스트 폴더 (바인드 마운트) | 내 컴퓨터의 폴더를 그대로 | 개발 중인 소스, 읽기만 할 설정 |

```mermaid
flowchart TD
    A{"다시 만들어도<br>있어야 하나?"} -->|아니요| B{"비밀이거나<br>잠깐 쓰나?"}
    B -->|예| C["tmpfs"]
    B -->|아니요| D["쓰기 층.<br>되도록 안 써요"]
    A -->|예| E{"내가 직접<br>고칠 파일인가?"}
    E -->|예| F["호스트 폴더.<br>읽기 전용으로"]
    E -->|아니요| G["볼륨"]
```

볼륨은 **백업이 아니에요.** 실수로 지운 줄, 잘못 바꾼 표는 볼륨에서도 사라져요. 백업은 [[IF-14부_보안과_데이터_복구#^if-54|54장]]에서 따로 다뤄요.

### 쓸 수 있는 곳을 줄이면 덜 위험해요

```text out=scripts/14-files lines=7-10
어디에 쓰나  그냥               --read-only            --read-only와 tmpfs /tmp
/app         Permission denied  Read-only file system  Read-only file system
/tmp         써짐               Read-only file system  써짐
/data        Permission denied  Permission denied      Permission denied
```

![[if-14-3_쓸_곳만_열어요.svg]]

`--read-only`로 켜면 앱이 실수로든 공격으로든 자기 프로그램을 못 바꿔요. 톰캣에는 임시 폴더가 필요하니 `/tmp`만 메모리로 열어 줘요. 이 책의 Compose 파일이 이 모양이에요.

### 일부러 깨 봐요: 볼륨을 붙였는데 못 써요

위 표의 `/data` 줄을 보세요. 볼륨인데도 `Permission denied`예요. 켜는 옵션을 어떻게 바꿔도 그래요.

```text out=scripts/14-files lines=12-14
[안에서 누구로 도나]
  uid=10001(10001) gid=10001(10001) groups=10001(10001)
  /data의 주인: 0:0 drwxr-xr-x
```

앱은 10001번 사용자로 도는데, 볼륨의 폴더는 0번(root)의 것이에요. root로 도는 다른 컨테이너가 처음 만들었거든요. 노트북에서 root로 시험하면 안 보이다가 운영에서 나타나요.

**고친 뒤**: 볼륨을 처음 쓰기 전에 주인을 맞춰요. 이미지 안에 그 폴더를 앱 사용자의 것으로 만들어 두면, **비어 있는** 볼륨을 붙일 때 주인까지 따라와요. 이미 만든 볼륨은 한 번만 고쳐요.

```bash
docker run --rm -v ride-data:/data busybox:1.37 chown -R 10001:10001 /data
```

**그래도 남는 위험**: 귀찮다고 앱을 root로 켜거나 `chmod 777`을 하면 다음 사람은 까닭을 몰라요. 쿠버네티스에서는 `fsGroup`이 같은 일을 해요([[IF-8부_트래픽_설정_데이터와_상태_검사#^if-30|30장]]).

### 무엇을 고를까요

| 네트워크 | 이름으로 부르기 | 밖에서 들어오기 | 이럴 때 |
|---|---|---|---|
| **직접 만든 브리지** | 돼요 | `-p`로 연 것만 | 거의 언제나. Compose의 기본 |
| 기본 브리지 | 안 돼요 | `-p`로 연 것만 | 혼자 도는 컨테이너 |
| `host` | 호스트와 같아요 | 앱이 연 포트가 그대로 | 포트를 아주 많이 쓸 때. 가림막이 없어요 |
| `none` | 안 돼요 | 못 들어와요 | 계산만 하는 못 믿을 코드 |

> [!example] 실무에서 만나면
> "컨테이너끼리 안 붙어요"는 이 순서로 봐요.
> ```bash
> docker network inspect if-moduta_default -f '{{range .Containers}}{{.Name}} {{end}}'
> # 이름이 풀리나
> docker compose exec api-r1 getent hosts db
> # 문이 열렸나
> docker compose exec api-r1 curl -sv telnet://db:5432 --max-time 2
> # 받은 쪽은 뭐라고 하나
> docker compose logs --tail 20 db
> ```
> 이름이 안 풀리면 네트워크가 다른 것이고, 거절이면 앱이 아직 안 켜졌거나 `127.0.0.1`에 연 것이에요. [[IF-2부_요청이_사용자에게_돌아오는_길#^if-04|04장]]의 "막힌 자리마다 다른 말"과 똑같아요.

### 일곱 질문으로 정리하면

| 질문 | 컨테이너 네트워크와 볼륨 |
|---|---|
| **왜 필요한가** | 컨테이너는 언제든 지우고 다시 만드니까 |
| **푸는 문제** | 만들 때마다 바뀌는 IP, 지우면 사라지는 자료 |
| **안에서 하는 일** | 이름 서버가 이름을 지금의 IP로 바꾸고, 볼륨은 컨테이너 밖에 자료를 둬요 |
| **없으면 생기는 일** | IP를 설정에 적고 다시 켤 때마다 고쳐요 |
| **쓸 때와 안 쓸 때** | 여럿이 이야기할 때. 상태가 없는 앱에는 볼륨을 붙이지 않아요 |
| **대안과 대가** | 호스트 네트워크. 빠르고 단순하지만 포트가 부딪혀요 |
| **고장 나면** | 이름, 문, 앱의 순서로 봐요. 파일은 어디에 마운트됐는지부터 |

### 스스로 확인하기

**핵심 세 문장**

1. 옆 컨테이너는 이름과 안의 포트로, 호스트는 연 포트로 불러요.
2. `localhost`는 부르는 컨테이너 자신이에요.
3. 남아야 할 것은 볼륨에 두고, 볼륨의 주인을 앱 사용자와 맞춰요.

**직접 풀어 보기**: `docker run -p 5432:5432 postgres:17`로 켠 DB에 어느 날 모르는 접속이 쌓였어요. 켠 사람은 "내 노트북에서만 쓰려고 했다"고 해요. 무엇을 바꿔야 할까요? 이어서 [[IF_연습문제#^ex-14|연습문제 14]]. 해설은 [[IF_연습문제_해설#^sol-14|해설 14]].

**면접 질문**: "컨테이너 안의 애플리케이션이 로컬 DB에 연결하지 못합니다. 원인을 어떻게 찾으시겠습니까?" [[IF_면접_질문#^iv-14|면접 질문 14]]

- 꼬리 질문: DB를 컨테이너로 운영해도 됩니까?

**다음 장으로**: 이름도 맞고 네트워크도 같아요. 그런데 처음 켤 때만 앱이 "연결 거절"로 죽어요. 두 번째에는 잘 돼요. 무엇이 다를까요?

### 출처

- 직접 만든 네트워크와 이름: [Docker, Bridge network driver](https://docs.docker.com/engine/network/drivers/bridge/), 안에 든 이름 서버: [Networking overview](https://docs.docker.com/engine/network/)
- 볼륨, 바인드 마운트, tmpfs: [Docker, Storage](https://docs.docker.com/engine/storage/), [tmpfs mounts](https://docs.docker.com/engine/storage/tmpfs/)
- 실행한 것: `scripts/14-net`, `scripts/14-files`. 관련 실습: [[IF_검증_기록과_참고자료#^c03|C03]], [[IF_검증_기록과_참고자료#^c04|C04]], [[IF_검증_기록과_참고자료#^c05|C05]]. **증거의 수준**: 진짜로 켜고 지웠어요. 포트 번호는 빈 것을 골라 쓰고 글에는 18080과 18081로 적었어요. 이미지 안 폴더의 주인이 빈 볼륨에 따라오는 것은 문서로 확인했어요. 확인한 날 2026-12-25.

---

## 15장. Compose로 시작했는데 왜 DB가 아직 준비되지 않았을까? ^if-15

**먼저 알면 좋은 것**: [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-00|00장]]의 준비 검사, [[IF-4부_Docker와_실행_환경#^if-14|14장]]의 서비스 이름과 볼륨 · 이전 [[IF-4부_Docker와_실행_환경#^if-14|14장]] · 다음 [[IF-5부_AWS_네트워크와_클라우드_자원#^if-16|16장]]

### 먼저 답부터

**`depends_on`만 적으면 Compose는 DB의 프로세스가 켜지기만 기다려요. 받을 준비가 됐는지는 건강 검사로 따로 물어야 해요. 그리고 돌다가 DB가 사라지는 일은 어떤 순서로도 못 막으니, 앱이 다시 이어질 줄 알아야 해요.**

![[if-15-1_켜짐과_준비됨.svg]]

- 켜짐, 받을 준비, 표가 만들어짐은 **세 가지 다른 때**예요.
- 건강 검사도 틀릴 수 있어요. 앱이 들어가는 **그 길로** 물어요.
- `down`은 볼륨을 남기고 `down -v`는 DB까지 지워요.

### 먼저 예상해 보세요

> DB의 건강 검사로 `pg_isready -U moduta`를 넣고 `service_healthy`를 기다리게 했어요. 공식 문서에도 나오는 방법이에요. 그런데 첫 자료를 넣느라 6초가 걸리는 DB에서는 여전히 "연결 거절"이 나요. 왜일까요?

### 켜진 것과 받을 수 있는 것은 달라요

DB가 처음 켜지면 폴더를 만들고 첫 자료를 넣어요. 그동안은 네트워크로 온 손님을 안 받아요. 이 시간을 6초로 늘리고, 표를 만드는 작업(`migrate`)을 네 가지로 기다리게 했어요.

```yaml src=ch15/ready.yaml
services:
  db:
    image: postgres:17
    environment:
      POSTGRES_USER: moduta
      POSTGRES_PASSWORD: lab-only
    volumes:                               # 처음 켤 때 준비가 6초 걸리게 해요
      - ./slow.sh:/docker-entrypoint-initdb.d/slow.sh:ro
    healthcheck: { test: "${CHECK:-true}", interval: 1s, retries: 30 }
  migrate:
    image: lab/moduta:dev
    environment:
      APP_ROLE: migrate
      DB_URL: jdbc:postgresql://db:5432/moduta
      DB_USER: moduta
      DB_PASSWORD: lab-only
      DB_RETRIES: "${RETRIES:-0}"
    depends_on:
      db: { condition: "${WAIT:-service_started}" }
```

```text out=scripts/15-ready
기다린 조건                          종료 코드  끝난 때  기록
시작 순서만 (started)                1          3초 뒤   Connection to db:5432 refused
소켓으로 묻는 검사 (pg_isready)      1          4초 뒤   Connection to db:5432 refused
네트워크로 묻는 검사 (-h 127.0.0.1)  0          10초 뒤  이번에 적용한 것 2개, 지금 버전 2
순서만, 앱이 열 번 다시 시도         0          11초 뒤  이번에 적용한 것 2개, 지금 버전 2
```

- **순서만** 지키면 바로 거절당해요.
- **소켓으로 묻는** `pg_isready`는 틀린 답을 줘요. 첫 자료를 넣는 동안 PostgreSQL은 같은 컴퓨터 안의 소켓으로만 잠깐 켜져 있어요. 검사는 거기로 물어 "준비됐다"고 하고, 앱은 네트워크로 들어가다 거절당해요.
- **네트워크로 묻는** 검사(`-h 127.0.0.1`)는 맞았어요. 앱이 들어가는 길과 같으니까요.
- 앱이 **스스로 다시 시도**(재시도)해도 돼요. 검사가 없어도 견뎌요.

**정확히 말하면** 소켓으로 묻는 검사가 틀리는 것은 볼륨이 비어 있는 **첫 번째 켜기** 때뿐이에요. 두 번째부터는 첫 자료를 안 넣으니 잘 돼요. 그래서 "가끔 CI에서만 깨지는" 문제가 돼요.

### 표를 만드는 일은 따로 한 번만 해요

통합 프로젝트의 Compose는 세 단계를 나눠 적었어요.

```mermaid
flowchart LR
    A["db<br>켜짐"] -->|service_healthy| B["migrate<br>표를 만들고 끝남"]
    B -->|service_completed_<br>successfully| C["api, worker"]
    C --> D["edge<br>앞문"]
```

```yaml src=capstone/compose.yaml#order
migrate:                    # 표를 만들고 끝나요
  <<: *app
  environment:
    <<: *db
    APP_ROLE: migrate
    FLYWAY_LOCATIONS: classpath:db/migration,classpath:db/lab
  depends_on:
    db: { condition: service_healthy }
api-r1:
  <<: *app
  environment:
    <<: *db
    APP_ROLE: api
    RELEASE_ID: r1
    MAP_ENABLED: "true"
    AI_URL: http://ai:8080
    LAB_FAULTS: "${LAB_FAULTS:-false}"
  depends_on:
    migrate: { condition: service_completed_successfully }
```

`migrate`는 종료 코드 0으로 **끝나야** 하는 작업이에요. 앱이 켜질 때마다 표를 바꾸면 여러 개가 동시에 켜질 때 서로 부딪히고, 표를 바꿀 권한을 앱에 늘 줘야 해요. 나눠 두면 [[IF-12부_중단을_줄이는_배포와_복구#^if-46|46장]]의 쿠버네티스 Job으로 그대로 옮겨 가요.

### 값은 켜는 순간에 채워 넣어요

Compose 파일의 `${EDGE_PORT:-18090}`은 셸의 값이 있으면 그것을, 없으면 18090을 써요. **변수 치환**이라고 해요. 꼭 있어야 하는 값은 `:?`로 적어요. 빠지면 켜지지 않아요.

```text out=scripts/15-data lines=1-2
[값이 빠지면]
  required variable PW is missing a value: 비밀번호를 정해 주세요
```

마지막에 어떤 값이 쓰이는지는 `docker compose config`가 보여 줘요. 비밀값도 함께 보이니 그대로 붙여 넣지 마세요.

### 무엇이 남고 무엇이 사라지나

```text out=scripts/15-data lines=4-8
한 일                      rides의 줄 수
처음                       1
down 뒤에 up               1
이름만 바꿔 한 벌 더 (-p)  표가 없어요
down -v 뒤에 up            표가 없어요
```

![[if-15-2_무엇이_남나.svg]]

셋째 줄은 같은 파일을 **프로젝트 이름만 바꿔**(`-p`) 한 벌 더 켠 것이에요. 네트워크와 볼륨이 따로라 자료가 안 보여요. 이름을 안 정하면 폴더 이름이 쓰여요. 그래서 폴더를 옮기거나 이름을 바꾸면 "DB가 비었어요!"가 돼요. 이 책은 파일 맨 위에 `name:`을 적어 뒀어요.

### 돌다가 DB가 사라지면

순서는 처음 한 번뿐이에요. 돌고 있는 앱에 0.2초마다 물으면서 DB를 멈췄다 켰어요.

```text out=scripts/15-outage
  0초부터 물었어요. 2초에 DB를 멈추고 10초에 다시 켰어요
  실패: 2초부터 9초까지, 코드 [500], 하나에 가장 오래 2.0초
  DB가 없는 동안 준비 검사: 200
  마지막 실패 뒤 성공: 56번. 앱은 다시 켜지 않았어요
  api의 다시 시작 횟수: 0
```

앱은 안 죽었어요. 그동안의 요청은 연결 자리를 2초 기다리다 500이 됐고, DB가 돌아오자 저절로 나았어요. 기다리는 시간을 정하지 않았다면 요청마다 30초씩 매달려 앱까지 멈췄을 거예요([[IF-9부_용량_오토스케일링과_EKS#^if-32|32장]]).

준비 검사는 내내 200이었어요. 일부러 DB를 준비 검사에 **안 넣었어요.** 넣으면 DB가 잠깐 흔들릴 때 모든 앱이 한꺼번에 앞문에서 빠져요. 이 판단은 [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-31|31장]]에서 다시 따져요.

### 일부러 깨 봐요: 비밀번호를 바꿨는데 안 바뀌어요

`.env`의 `POSTGRES_PASSWORD`를 `first`에서 `second`로 고치고 `up`을 다시 했어요. 컨테이너도 새로 만들어졌어요.

```text out=scripts/15-data lines=10-12
[POSTGRES_PASSWORD를 first에서 second로 바꾸고 다시 만든 뒤]
  first로:  들어감
  second로: password authentication failed
```

옛 비밀번호로만 들어가져요. 이 값은 **빈 볼륨을 처음 채울 때만** 읽어요. 비밀번호는 이미 DB 안에 저장됐어요.

**고친 뒤**: DB 안에서 바꾸고 앱의 설정을 맞춰요.

```sql
alter role moduta with password '새 비밀번호';
```

"그냥 `down -v` 하면 돼요"라는 답을 인터넷에서 자주 봐요. 맞아요. **자료를 다 지우니까** 새 비밀번호로 처음부터 만들어져요. 내 컴퓨터의 시험용 DB가 아니라면 하면 안 돼요.

**그래도 남는 위험**: 앱과 DB의 비밀번호를 같은 순간에 바꿀 수는 없어요. 잠깐 둘 다 되게 하는 방법은 [[IF-14부_보안과_데이터_복구#^if-53|53장]]에서 해 봐요.

### 무엇을 고를까요

| 기다리는 방법 | 처음 켤 때 | 돌다가 끊길 때 | 이럴 때 |
|---|---|---|---|
| 순서만 (`depends_on: [db]`) | 못 막아요 | 못 막아요 | 기다릴 것이 없을 때 |
| 건강 검사 (`service_healthy`) | 막아요 | 못 막아요 | 내 컴퓨터와 CI |
| **앱의 다시 시도** | 막아요 | 막아요 | **언제나.** 운영에는 Compose가 없어요 |

둘 다 해요. 건강 검사는 켜는 과정을 깔끔하게 하고, 다시 시도는 운영에서 앱을 살려요. 다시 시도에는 **끝**을 정해요. 영원히 다시 하면 틀린 주소로도 켜진 것처럼 보여요.

> [!example] 실무에서 만나면
> 통합 프로젝트를 켜고 확인하고 끄는 명령이에요. `_실습/capstone`에서 쳐요.
> ```bash
> ./cap build                      # 시험 네 개를 통과해야 이미지를 만들어요
> ./cap up                         # 이용자의 주소가 열릴 때까지 기다려요
> ./cap dc ps -a                   # migrate는 Exited (0)이 정상이에요
> python3 accept.py compose base   # 정상 기준을 확인해요
> ./cap down                       # 이 프로젝트의 볼륨까지 지워요
> ```
> 회사의 Compose 파일을 받으면 `name`, `volumes`, 바깥에 연 `ports` 세 곳을 먼저 읽으세요.

### 일곱 질문으로 정리하면

| 질문 | Docker Compose |
|---|---|
| **왜 필요한가** | 여러 컨테이너를 켜는 긴 명령을 외우지 않으려고 |
| **푸는 문제** | 새 동료가 하루 걸리던 개발 환경을 명령 하나로 |
| **안에서 하는 일** | 파일을 읽어 네트워크, 볼륨, 컨테이너를 만들고 다른 점만 다시 만들어요 |
| **없으면 생기는 일** | 켜는 순서와 옵션이 사람마다 달라요 |
| **쓸 때와 안 쓸 때** | 컴퓨터 한 대. 여러 대에 나눠 돌리고 죽으면 옮기는 일은 못 해요 |
| **대안과 대가** | 쿠버네티스. 여러 대를 다루지만 배울 것이 훨씬 많아요([[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-24\|24장]]) |
| **고장 나면** | `ps -a`로 끝난 것을 찾고, `logs`를 보고, `config`로 채워진 값을 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 켜짐, 준비됨, 표가 만들어짐은 서로 다른 때예요.
2. 건강 검사는 앱이 들어가는 길로 물어요.
3. `down -v`는 DB를 지워요. 무엇을 지우는지 읽고 쳐요.

**직접 풀어 보기**: CI에서 열 번에 한 번쯤 첫 시험만 "연결 거절"로 깨져요. 누가 `sleep 10`을 넣자고 해요. 무엇이 나을까요? 이어서 [[IF_연습문제#^ex-15|연습문제 15]]. 해설은 [[IF_연습문제_해설#^sol-15|해설 15]].

**면접 질문**: "애플리케이션이 DB보다 먼저 시작되어 실패합니다. 어떻게 해결하시겠습니까?" [[IF_면접_질문#^iv-15|면접 질문 15]]

- 꼬리 질문: 운영 중에 DB가 30초 동안 끊기면 애플리케이션은 어떻게 동작해야 합니까?

**다음 장으로**: 컴퓨터 한 대에서는 이제 다 돼요. 이용자가 늘고, 한 대가 고장 나도 멈추면 안 된다면 여러 대가 필요해요. 그 컴퓨터를 어디서 빌리고, 어떤 네트워크에 둘까요?

### 출처

- 기다리는 조건 셋과 "준비를 기다리지 않는다": [Docker, Control startup order in Compose](https://docs.docker.com/compose/how-tos/startup-order/)
- 값 채워 넣기: [Compose, Interpolation](https://docs.docker.com/reference/compose-file/interpolation/)
- `POSTGRES_PASSWORD`를 언제 읽나, 첫 자료를 넣는 동안의 임시 서버: [postgres 공식 이미지 설명](https://hub.docker.com/_/postgres)
- 실행한 것: `scripts/15-ready`, `scripts/15-data`, `scripts/15-outage`. 관련 실습: [[IF_검증_기록과_참고자료#^c01|C01]], [[IF_검증_기록과_참고자료#^c05|C05]]. **증거의 수준**: 진짜 PostgreSQL 17.12와 통합 프로젝트의 앱으로 돌렸어요. 첫 자료를 넣는 6초는 일부러 늘린 시간이에요. 확인한 날 2026-12-25.

---
