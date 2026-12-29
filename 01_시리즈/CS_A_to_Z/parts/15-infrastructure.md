---
title: 15. 인프라 및 클라우드
part: "15"
tags: [cs]
aliases: [인프라, 클라우드, Linux, 가상 머신, VM, VPC, 서브넷, 컨테이너, 네임스페이스, cgroup, Kubernetes, 쿠버네티스, Pod, Deployment, Service, 프로브, HPA, 오토스케일링, 점진 배포, 롤백, IaC, CI/CD, GitOps, 커넥션 예산]
checked: 2026-12-23
env: JDK 25, PostgreSQL 18, Kubernetes 1.37 (k3s, 노드 하나)
---

# 15 · 인프라 및 클라우드: Pod가 늘어나면 처리량도 같은 비율로 늘어날까요?

**서로 부딪히지 않는 일만, 다음 천장까지만 늘어요. 그리고 늘린 만큼 DB 연결도 늘어서 장애의 원인이 될 수 있어요.**

![Pod 1개와 8개의 초당 처리량. 서로 부딪히지 않는 일은 220건에서 1,056건으로 늘고, 같은 행을 고치는 일은 275건에서 225건으로 줄어든 막대그래프](assets/cs15_늘려도_다른_결과.svg)

- Pod는 지금의 천장이 Pod일 때만 도움이 돼요.
- Pod 수에 풀 상한을 곱한 것은 허락된 최대예요. 지금 쓰는 양이 아니에요.
- 컨테이너는 보이는 것과 쓰는 양을 제한한 프로세스예요.

**읽고 나면 할 수 있는 것**

- 컨테이너가 작은 VM이 아니라 **격리된 프로세스**임을 명령으로 확인할 수 있어요.
- 노드, Pod, Deployment, Service가 각각 무엇을 책임지는지 말할 수 있어요.
- 살아 있음 확인과 준비 확인을 헷갈렸을 때 생기는 사고를 설명할 수 있어요.
- Pod 수, 풀 상한, 배포 중 추가 Pod로 DB 연결의 최대치를 계산하고 예산을 짤 수 있어요.
- HPA를 켜기 전에 "늘리면 정말 나아지는가"를 확인할 수 있어요.

**이동** [← 14 시스템 아키텍처](14-architecture.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [16 대규모 시스템 설계 →](16-system-design.md)

## 이 파트의 목차

> [!note]- 펼치면 항목과 소절로 바로 갈 수 있어요
> - [01 정의와 등장 배경: 내 컴퓨터에서는 됐는데요](#^p15-s01)
> - [02 선수 지식](#^p15-s02)
> - [03 기초 개념: 컨테이너는 작은 컴퓨터일까요?](#^p15-s03)
>   - [3.1 VM은 커널이 저마다, 컨테이너는 하나를 함께 써요](#^p15-s03-1) · 물리 서버·VM·클라우드 인스턴스
>   - [3.2 장애가 나면 안의 프로세스부터 봐요](#^p15-s03-2) · Linux에서 관찰하기
>   - [3.3 컨테이너는 세 가지를 씌운 프로세스예요](#^p15-s03-3) · 이미지·네임스페이스·자원 제한
>   - [3.4 공개와 비공개는 라우팅의 차이예요](#^p15-s03-4) · 가상 네트워크·서브넷·라우팅
> - [04 핵심 개념: Pod를 지우면 누가 다시 켤까요?](#^p15-s04)
>   - [4.1 바라는 상태를 적으면 여러 부품이 맞춰 가요](#^p15-s04-1) · Kubernetes의 구성 요소
>   - [4.2 Service는 바뀌는 Pod의 바뀌지 않는 이름이에요](#^p15-s04-2) · Deployment·Service·외부 진입점
>   - [4.3 살아 있음과 준비는 실패했을 때 하는 일이 달라요](#^p15-s04-3) · 프로브
>   - [4.4 요청량은 자리, 제한은 벽이에요](#^p15-s04-4) · 요청량과 제한
>   - [4.5 HPA는 천천히 오르는 부하에 맞아요](#^p15-s04-5) · HPA와 노드 증설
>   - [4.6 GitOps는 적어 둔 대로 클러스터가 스스로 맞춰요](#^p15-s04-6) · IaC·CI/CD·GitOps
> - [05 내부 동작 원리: Pod를 8개로 늘리면 DB 연결은 몇 개가 될까요?](#^p15-s05)
>   - [5.1 배포는 글을 적는 일이고, 각자가 보고 일해요](#^p15-s05-1) · 배포 선언이 Pod가 되기까지
>   - [5.2 허락된 최대는 Pod 수 곱하기 풀 상한이에요 (완료 과제)](#^p15-s05-2) · Pod 3개에서 8개, 연결 수 계산
>   - [5.3 배포 중에는 옛것과 새것이 함께 연결을 쥐어요](#^p15-s05-3) · 점진 배포와 종료
> - [06 심화 개념: 늘리기 전에 무엇을 물어야 할까요?](#^p15-s06)
>   - [6.1 풀 상한은 DB의 몫을 나눠서 정해요 (완료 과제)](#^p15-s06-1) · 연결 예산 나누기
>   - [6.2 천장은 하나를 없애면 옮겨 가요](#^p15-s06-2) · 천장은 옮겨 다녀요
>   - [6.3 흩어 놓아야 셋이 따로 고장 나요](#^p15-s06-3) · 노드와 영역이 사라질 때
> - [07 대안과 트레이드오프](#^p15-s07)
> - [08 코드와 실습](#^p15-s08)
> - [09 실무 적용](#^p15-s09)
> - [10 장애와 해결: 늘렸더니 더 느려졌어요](#^p15-s10)
> - [11 다른 CS 분야와의 연결](#^p15-s11)
> - [12 흔한 오해](#^p15-s12)
> - [13 면접과 꼬리 질문](#^p15-s13)
> - [14 복습 문제와 해설](#^p15-s14)
> - [15 핵심 요약과 근거](#^p15-s15)

<a id="^p15-s01"></a>

## 01 정의와 등장 배경: 내 컴퓨터에서는 됐는데요 ^p15-s01

### 앱을 늘렸는데 DB가 비명을 질러요

![저녁에 응답이 느려져 Pod를 3개에서 8개로 늘리자, 늘어난 연결을 DB가 거절해 응답이 더 느려진 흐름](assets/cs15_늘리자_거절한_DB.svg)

저녁 여섯 시, 요청이 평소의 세 배로 몰려 Pod를 늘렸어요. 응답은 더 느려졌고 로그에는 이런 말이 찍혔어요. 이 파트를 마치면 이 장면을 처음부터 끝까지 설명할 수 있어요.

**DB의 기록: 남은 연결 자리는 관리자용뿐이에요**

```text
FATAL:  remaining connection slots are reserved for roles with the SUPERUSER attribute
```

### 불편을 하나 없앨 때마다 새로운 일이 생겼어요

**인프라(infrastructure)는** 프로그램이 돌아가는 바탕이에요. 컴퓨터, 네트워크, 저장 공간, 그리고 그것을 켜고 끄고 고치는 방법까지예요. 바탕을 다루는 방식은 불편을 하나씩 없애며 바뀌었어요.

| 방식 | 없앤 불편 | 새로 생긴 일 |
|---|---|---|
| 물리 서버 한 대에 프로그램 하나 | (출발점) | 사는 데 몇 주, 대부분의 시간 동안 놀아요 |
| 가상 머신(VM) | 한 대를 여러 대처럼 나눠 써요 | 저마다 운영체제를 하나씩 돌봐야 해요 |
| 클라우드 | 몇 분 만에 빌리고 돌려줘요 | 빌린 것을 잊으면 돈이 나가요. 요금과 권한도 관리해요 |
| 컨테이너 | "내 컴퓨터에서는 됐는데요"를 줄여요 | 컨테이너가 수백 개가 되면 사람이 못 돌봐요 |
| Kubernetes | 원하는 상태를 적어 두면 맞춰 줘요 | Kubernetes 자체를 배우고 돌봐야 해요 |

![하루 중 아침과 낮에는 컴퓨터 세 대, 저녁에만 여덟 대, 밤에는 두 대를 쓰는 예시 막대그래프](assets/cs15_붐빌_때만_빌리기.svg)

**클라우드(cloud)는** "남의 컴퓨터"만으로는 모자란 말이에요. 미국 표준기술연구소의 정의는 **함께 쓰는 자원 묶음을, 필요할 때 네트워크로, 적은 관리 노력만으로 빠르게 빌리고 돌려주는 방식**이에요([NIST SP 800-145](https://csrc.nist.gov/pubs/sp/800/145/final)). 그래서 저녁에만 여덟 대를 쓰는 일이 가능해져요. (그림의 대수는 예로 든 값이에요.)

> [!important]
> 아래로 갈수록 좋은 방식인 것이 아니에요. 서버 두 대와 하루 한 번 배포면 충분한 팀에게 Kubernetes는 없앤 불편보다 새로 생긴 일이 더 커요. 고르는 기준은 [대안과 트레이드오프](#^p15-s07)에 있어요.

<a id="^p15-s02"></a>

## 02 선수 지식 ^p15-s02

| 필요한 것 | 짧은 복습 | 돌아갈 곳 |
|---|---|---|
| 프로세스 | 실행 중인 프로그램. 저마다 주소 공간이 따로예요 | [03번 3.2 프로세스와 스레드](03-operating-systems.md#^p03-s03-2) |
| IP와 서브넷 | `10.42.0.0/24`는 앞 24자리가 같은 주소 묶음이에요 | [06번 3.3 IP·CIDR·라우팅](06-networking.md#^p06-s03-3) |
| 로드밸런서 | 여러 서버 앞에서 요청을 나눠 주는 것 | [06번 6.2 프록시와 로드밸런서](06-networking.md#^p06-s06-2) |
| 커넥션 풀 | DB 연결을 미리 열어 두고 돌려 쓰는 것 | [07번 6.4 커넥션 풀](07-databases.md#^p07-s06-4) |
| 락 | 같은 행을 고치려면 앞사람이 끝나기를 기다려요 | [07번 6.2 락과 데드락](07-databases.md#^p07-s06-2) |
| 멱등 키 | 같은 요청을 다시 보내도 승인은 하나 | [13번 4.5 재시도·백오프·지터와 멱등성](13-distributed-systems.md#^p13-s04-5) |

**진단 질문.** 막히면 오른쪽 칸으로 먼저 다녀오세요.

- 프로세스를 죽이면 그 메모리에 있던 것은 어떻게 되나요?
- 커넥션 풀의 최대가 20이면, 요청 30개가 동시에 왔을 때 무슨 일이 일어나나요?
- 두 요청이 같은 행을 `UPDATE`하면 서버가 몇 대든 왜 한 줄로 서나요?

같은 행이 한 줄로 서는 이유가 이 파트의 첫 질문에 대한 답의 절반이에요.

<a id="^p15-s03"></a>

## 03 기초 개념: 컨테이너는 작은 컴퓨터일까요? ^p15-s03

**아니요. 보이는 것과 쓰는 양을 제한한 보통 프로세스예요.**

![sleep 프로세스 하나가 컨테이너 안에서는 1번, 밖의 호스트에서는 6502번으로 보이고 커널은 하나인 그림](assets/cs15_안과_밖의_같은_프로세스.svg)

- VM은 커널이 저마다 있고, 컨테이너는 호스트의 커널을 함께 써요.
- 컨테이너 안의 파일은 컨테이너와 함께 사라져요.
- 연결이 안 되면 이름, 길, 문, 귀 순서로 봐요.

<a id="^p15-s03-1"></a>

### 3.1 VM은 커널이 저마다, 컨테이너는 하나를 함께 써요 ^p15-s03-1

![VM 둘은 각자의 커널 위에서 앱이 돌고, 컨테이너 둘은 커널 하나를 함께 쓰는 비교](assets/cs15_커널의_수.svg)

**물리 서버(physical server)는** 손으로 만질 수 있는 컴퓨터예요. **가상 머신(virtual machine, VM)은** 그 위에서 **하이퍼바이저(hypervisor)라는** 프로그램이 만들어 낸, 진짜처럼 보이는 컴퓨터예요. VM마다 자기 운영체제 커널이 돌아요. **클라우드 인스턴스(instance)는** 클라우드에서 시간 단위로 빌리는 컴퓨터예요. 대부분 VM이고, 물리 서버를 통째로 빌려주는 상품도 있어요.

**그래서 컨테이너는 가볍고 빨리 켜지지만, 커널에 큰 구멍이 나면 함께 위험해요.** VM은 무겁지만 벽이 더 두꺼워요.

| | VM | 컨테이너 |
|---|---|---|
| 정체 | 가짜 하드웨어 위의 진짜 운영체제 | 진짜 커널 위의 격리된 프로세스 |
| 커널 | 저마다 하나 | 호스트와 함께 |
| 켜지는 시간 | 보통 수십 초 이상 | 보통 1초 안팎 + 앱이 켜지는 시간 |
| 한 대에 | 보통 수십 개까지 | 보통 수백 개까지 |

켜지는 시간과 개수는 감을 잡기 위한 어림이에요. 기계와 앱에 따라 크게 달라져요.

<a id="^p15-s03-2"></a>

### 3.2 장애가 나면 안의 프로세스부터 봐요 ^p15-s03-2

![프로세스가 누구인지는 ps, 누구의 권한인지는 id, 무엇을 열고 있는지는 fd 폴더, 누구와 이야기하는지는 ss로 보는 그림](assets/cs15_네_방향에서_보기.svg)

서버의 대부분은 Linux예요. Kubernetes를 써도 그 안에서 도는 것은 프로세스예요.

| 질문 | 명령 | 무엇을 읽나 |
|---|---|---|
| 누가 돌고 있나 | `ps -eo pid,user,%cpu,rss,etime,args` | 번호, 주인, CPU, 실제 메모리(KB), 켜진 지 얼마나 |
| 누구의 권한인가 | `id`, `ls -l 파일` | 사용자 번호, 읽기(r)·쓰기(w)·실행(x) |
| 무엇을 열고 있나 | `ls -l /proc/<PID>/fd` | 열린 파일과 소켓. 이 수가 계속 늘면 새고 있는 거예요 |
| 누구와 이야기하나 | `ss -tanp` | 연결의 상태와 상대 주소, 그 연결의 주인 |
| 한도는 | `cat /proc/<PID>/limits` | 열 수 있는 파일의 최대 수 등 |
| 무슨 말을 남겼나 | `journalctl -u 서비스`, 컨테이너는 `docker logs` | 표준 출력과 오류 |

`<PID>`는 첫 명령에서 찾은 프로세스 번호로 바꿔요. 다른 사용자의 프로세스를 보려면 관리자 권한이 필요할 수 있어요.

**앱은 관리자가 아닌 사용자로 돌려요.** 권한은 사용자 번호(UID)로 판단하고, 0번이 관리자(root)예요. 앱이 뚫려도 할 수 있는 일이 줄어들어요. 이 파트의 실습 이미지도 10001번으로 돌아요.

<a id="^p15-s03-3"></a>

### 3.3 컨테이너는 세 가지를 씌운 프로세스예요 ^p15-s03-3

![이미지는 시작할 파일을, 네임스페이스는 보이는 것을, 제어 그룹은 쓰는 양을 정해 보통 프로세스를 컨테이너로 만드는 그림](assets/cs15_씌운_세_가지.svg)

| 씌운 것 | 하는 일 | 없으면 |
|---|---|---|
| **이미지(image)** | 프로그램과 필요한 파일을 층으로 묶은 것. 어디서나 같은 파일로 시작해요 | "내 컴퓨터에서는 됐는데요" |
| **네임스페이스(namespace)** | **보이는 것**을 나눠요. 프로세스 번호, 네트워크, 파일 시스템 | 남의 프로세스가 보이고 포트가 겹쳐요 |
| **제어 그룹(cgroup)** | **쓰는 양**을 막아요. CPU, 메모리 | 한 앱이 서버의 메모리를 다 써요 |

`sleep`만 하는 컨테이너를 켜고 안과 밖에서 확인했어요.

> [!quote]- 명령과 실제 출력 전체: 컨테이너의 정체 확인하기
> ```bash title="labs/15/container.sh"
> #!/usr/bin/env bash
> # 컨테이너가 가상 머신이 아니라 "가려진 프로세스"라는 것을 Linux 도구로 확인해요. 끝나면 실습용 컨테이너를 지워요.
> set -uo pipefail
> IMG=eclipse-temurin:25-jdk; N=ns15
> trap 'docker rm -f $N ${N}-mem >/dev/null 2>&1' EXIT; docker rm -f $N ${N}-mem >/dev/null 2>&1
> docker run -d --name $N --memory 256m --cpus 1.5 --user 10001 $IMG sleep 300 >/dev/null; sleep 1
> echo "[안에서 본 프로세스] 자기가 1번"
> docker exec $N ps -o pid,user,comm | sed 's/^/  /'
> echo "[밖(호스트)에서 본 같은 프로세스]"
> P=$(docker inspect -f '{{.State.Pid}}' $N)
> ps -o pid,uid,comm -p "$P" 2>/dev/null | sed 's/^/  /' || echo "  이 컴퓨터에서는 호스트의 프로세스를 볼 수 없어요 (Docker Desktop은 숨은 VM 안에 있어요)"
> echo "[커널은 하나] 안 $(docker exec $N uname -r) / 밖 $(uname -r)"
> echo "[따로 가진 이름 공간] 번호가 다르면 다른 세상"
> for n in pid net mnt uts; do echo "  $n: 안 $(docker exec $N readlink /proc/self/ns/$n)  밖 $(readlink /proc/self/ns/$n)"; done
> echo "[JVM이 본 자원] 제한: 메모리 256MB, CPU 1.5개"
> docker exec $N java -XshowSettings:system -version 2>&1 | grep -E "Effective CPU|Memory Limit|CPU Quota" | sed 's/^/  /'
> echo "[메모리 제한을 넘기면]"
> docker run --name ${N}-mem --memory 64m --memory-swap 64m postgres:18 bash -c 'x=$(head -c 200m /dev/zero | tr "\0" "a"); echo 살아남음' ; echo "  종료 코드 $(docker inspect -f '{{.State.ExitCode}}, OOMKilled={{.State.OOMKilled}}' ${N}-mem)"
> echo "[이미지의 층]"
> docker history --format '{{.Size}}\t{{.CreatedBy}}' $IMG | awk -F'\t' '$1!="0B"{print "  "$1"  "substr($2,1,70)}'
> ```
>
> ```text title="labs/15/container.out"
> [안에서 본 프로세스] 자기가 1번
>       PID USER     COMMAND
>         1 10001    sleep
>         7 10001    ps
> [밖(호스트)에서 본 같은 프로세스]
>     PID   UID COMMAND
>    6502 10001 sleep
> [커널은 하나] 안 6.18.44-fc-v5705 / 밖 6.18.44-fc-v5705
> [따로 가진 이름 공간] 번호가 다르면 다른 세상
>   pid: 안 pid:[4026532412]  밖 pid:[4026531836]
>   net: 안 net:[4026532413]  밖 net:[4026531833]
>   mnt: 안 mnt:[4026532409]  밖 mnt:[4026531832]
>   uts: 안 uts:[4026532410]  밖 uts:[4026531838]
> [JVM이 본 자원] 제한: 메모리 256MB, CPU 1.5개
>       Effective CPU Count: 2
>       CPU Quota: 150000us
>       Memory Limit: 256.00M
> [메모리 제한을 넘기면]
>   종료 코드 137, OOMKilled=true
> [이미지의 층]
>   12.3kB  COPY --chmod=755 entrypoint.sh /__cacert_ent…
>   4.1kB  RUN /bin/sh -c set -eux;     echo "Verifying…
>   265MB  RUN /bin/sh -c set -eux;     ARCH="$(dpkg --…
>   54.5MB  RUN /bin/sh -c set -eux;     apt-get update;…
>   12.3kB  umoci raw add-layer --image /home/buildd/roc…
>   117MB  umoci raw add-layer --image /home/buildd/roc…
> ```

- **안에서는 바깥 프로세스가 아예 안 보여요.** 프로세스 번호, 네트워크, 파일 시스템, 컴퓨터 이름의 이름 공간 번호가 안팎에서 모두 달랐어요.
- **커널 버전은 안팎이 같아요.** VM이었다면 다를 수 있어요.
- **JVM은 제한을 알아봐요.** CPU 1.5개 제한을 2개로 올려 잡고, 메모리는 256MB로 봐요. 힙과 스레드의 기본값이 여기서 정해져요.
- **메모리를 넘기면 바로 죽어요.** 종료 코드 `137 = 128 + 9`, 9번 신호(강제 종료)예요. 앱의 로그에는 아무것도 안 남을 수 있어요.

> [!warning]
> 컨테이너 안의 파일은 컨테이너와 함께 사라져요. 정확히는 새 컨테이너가 이미지의 처음 상태에서 시작해요. 승인 기록을 컨테이너 안 파일에 두면 재시작할 때 잃어요. 남아야 하는 것은 DB나 따로 붙인 볼륨에 둬요.

<a id="^p15-s03-4"></a>

### 3.4 공개와 비공개는 라우팅의 차이예요 ^p15-s03-4

![인터넷에서 공개 서브넷의 로드밸런서로 들어와 비공개 서브넷의 앱과 DB로 이어지고, 인터넷에서 DB로 바로 가는 길은 없는 그림](assets/cs15_바로_올_길이_없는_DB.svg)

클라우드에서는 네트워크도 빌려요. 이름은 회사마다 다르니 AWS의 말로 볼게요.

- **가상 네트워크(VPC)는** 내 계정만의 네트워크예요. 다른 고객의 것과 논리적으로 떨어져 있고, 주소 범위를 직접 정해요(예: `10.0.0.0/16`).
- **서브넷(subnet)은** 그 안의 주소 묶음이에요(예: `10.0.1.0/24`). 서버는 서브넷 안에 놓여요.
- **라우팅 표(route table)는** "이 주소로 가는 것은 저리로"라는 규칙이에요. 서브넷마다 하나를 써요([AWS VPC 문서](https://docs.aws.amazon.com/vpc/latest/userguide/how-it-works.html)).
- **보안 그룹이나 방화벽 규칙은** 누가 어느 포트로 들어올 수 있는지 정해요. 라우팅은 **길이 있는가**, 방화벽은 **지나가도 되는가**예요.

공개 서브넷과 비공개 서브넷은 서브넷의 종류가 아니라 **라우팅 표의 차이**예요. 인터넷으로 바로 나가는 길이 있으면 공개, 없으면 비공개예요.

그래서 비밀번호가 새도 인터넷에서 DB에 바로 접속할 수는 없어요. 비밀번호를 지키는 일을 대신하지는 않지만 벽이 하나 더 생겨요. 앱이 바깥의 결제 회사를 불러야 하면 주소를 바꿔 내보내는 NAT를 거쳐요([06번 4.1 DHCP와 NAT](06-networking.md#^p06-s04-1)).

![이름이 주소로 바뀌는지, 길이 있는지, 방화벽을 지나는지, 상대가 듣고 있는지 순서로 확인하는 그림](assets/cs15_이름_길_문_귀.svg)

상대가 듣고 있는지는 `ss -ltn`으로 봐요. 바로 거절되면 보통 "귀"의 문제고, 한참 뒤 시간 초과면 "길"이나 "문"을 먼저 의심해요.

<a id="^p15-s04"></a>

## 04 핵심 개념: Pod를 지우면 누가 다시 켤까요? ^p15-s04

**아무도 명령하지 않아요. 적어 둔 수보다 모자란 것을 본 컨트롤러가 새로 만들어요.**

![Pod가 셋이어야 한다고 적혀 있는데 하나를 지워 둘이 되면, 컨트롤러가 비교해 5.9초 뒤 새 이름의 Pod를 더해 셋을 맞추는 그림](assets/cs15_적어_둔_수와_비교.svg)

- Kubernetes에는 명령이 아니라 바라는 상태를 적어요.
- 살아 있음 확인은 다시 켤지를, 준비 확인은 요청을 보낼지를 정해요.
- CPU는 넘으면 느려지고, 메모리는 넘으면 죽어요.

<a id="^p15-s04-1"></a>

### 4.1 바라는 상태를 적으면 여러 부품이 맞춰 가요 ^p15-s04-1

![컨트롤 플레인에는 API 서버와 etcd와 컨트롤러와 스케줄러가 있고, 노드에는 kubelet과 컨테이너 런타임과 Pod가 있는 그림](assets/cs15_정하는_쪽과_돌리는_쪽.svg)

**Kubernetes는** 여러 서버에 컨테이너를 놓고, 돌보고, 연결하는 시스템이에요. "Pod 하나를 더 켜라"가 아니라 "대여 Pod는 셋이어야 한다"라고 적어요. "보일러를 켜라"가 아니라 "22도"라고 맞추는 온도 조절기와 비슷해요.

**온도 조절기와 다른 점**은, 끝내 맞추지 못할 수도 있다는 거예요. 자리가 없으면 Pod는 기다리는 상태로 남고, 사람이 봐야 해요.

| 부품 | 하는 일 |
|---|---|
| **API 서버** | 모든 읽기와 쓰기가 지나는 문이에요 |
| **etcd** | 바라는 상태와 지금 상태를 적어 두는 저장소예요. 여러 대가 합의해서 지켜요([13번 6.2 Raft로 보는 합의](13-distributed-systems.md#^p13-s06-2)) |
| **컨트롤러** | 바라는 것과 지금을 견주어 차이를 줄이는 일을 되풀이해요 |
| **스케줄러** | 자리가 정해지지 않은 Pod를 알맞은 노드에 배정해요 |
| **kubelet** | 노드마다 하나. 배정된 Pod를 실제로 켜고 건강을 확인해요 |
| **컨테이너 런타임** | 컨테이너를 실제로 만드는 프로그램이에요 |

앞의 넷이 **컨트롤 플레인(control plane)이고**, kubelet과 런타임은 노드마다 돌아요([Kubernetes 구성 요소](https://kubernetes.io/docs/concepts/overview/components/)). **노드(node)는** Pod가 실제로 놓이는 서버예요. 물리 서버일 수도 VM일 수도 있어요.

**컨트롤 플레인이 잠깐 멈춰도 이미 도는 Pod는 계속 돌아요.** 대신 그동안 죽은 노드의 Pod를 옮기거나 새로 배포하지는 못해요.

<a id="^p15-s04-2"></a>

### 4.2 Service는 바뀌는 Pod의 바뀌지 않는 이름이에요 ^p15-s04-2

![바깥의 요청이 진입점을 거쳐 rental이라는 Service로 오고, Service가 Pod 셋 중 하나로 보내며, Deployment가 Pod의 수를 지키는 그림](assets/cs15_바뀌지_않는_이름.svg)

**Pod는** Kubernetes가 배치하는 가장 작은 단위예요. 컨테이너 하나 이상이 같은 주소와 이름 공간을 나눠 써요. 이 교재에서는 Pod 하나에 앱 컨테이너 하나를 둬요. Pod는 **고쳐 쓰지 않고 갈아 끼워요.** 새 Pod는 이름도 주소도 달라서, 개수를 지켜 주는 것과 바뀌는 주소를 감춰 주는 것이 필요해요.

| 것 | 답하는 질문 | 돌멩이 서비스의 예 |
|---|---|---|
| **Deployment** | 어떤 Pod가 몇 개여야 하나요? 새 버전으로 어떻게 바꾸나요? | 대여 앱 v1, 3개 |
| **Service** | 이 Pod들을 어떤 **고정된 주소와 이름**으로 부르나요? | `rental`이라는 이름 하나 |
| **외부 진입점** | 클러스터 밖의 요청이 어떻게 들어오나요? | `https://api.pebble.example/…` |

**Service는 서버가 아니에요.** 요청을 받아 넘기는 프로그램이 따로 떠 있는 것이 아니라, 노드마다 깔린 **네트워크 규칙**이에요. 실습 클러스터에서 직접 꺼내 봤어요.

![노드의 네트워크 규칙. 첫 규칙은 1/3, 다음 규칙은 남은 2/3의 절반인 1/3, 마지막은 나머지 1/3을 Pod에 보내는 표](assets/cs15_셋이_같은_확률.svg)

> [!quote]- 명령과 실제 출력 전체: Service의 정체
> ```bash title="labs/15/lab.sh"
> #!/usr/bin/env bash
> # ./lab.sh heal|net|conn|surge|scale|roll|stuck|limit|hpa   cluster.sh up으로 띄운 실습 클러스터에서만 실행해요
> set -euo pipefail
> cd "$(dirname "$0")"
> k() { docker exec k15 kubectl "$@"; }
> pods() { k get pods -l app=rental --no-headers -o custom-columns=N:.metadata.name,S:.status.phase,R:.status.containerStatuses[0].ready 2>/dev/null; }
> db() { docker exec k15-pg psql -U postgres -d lab -Atc "$1"; }
> conns() { db "select count(*) from pg_stat_activity where usename = 'app'"; }
> busy() { db "select count(*) from pg_stat_activity where usename = 'app' and state = 'active'"; }
> scale() { k scale deployment/rental --replicas="$1" >/dev/null; k rollout status deployment/rental --timeout=60s >/dev/null
>           until [ "$(pods | wc -l)" = "$1" ]; do sleep 0.5; done; }
> reset() { docker exec -i k15 kubectl replace --force -f - < app.yaml >/dev/null; k rollout status deployment/rental --timeout=60s >/dev/null; }
> noprobe() { k patch deployment rental --type=json -p '[{"op":"remove","path":"/spec/template/spec/containers/0/readinessProbe"}]' >/dev/null; }
> load() { java Load.java "http://127.0.0.1:30080$1" "$2" "$3"; }
>
> case "$1" in
> heal)
>   echo "[Pod 하나를 지우면]"; victim=$(pods | head -1 | cut -d' ' -f1)
>   echo "  지우기 전: $(pods | wc -l)개"; k delete pod "$victim" --wait=false >/dev/null; t=$(date +%s%N)
>   until [ "$(pods | grep -v "$victim" | grep -c true)" = 3 ]; do sleep 0.2; done
>   echo "  $(( ($(date +%s%N) - t) / 1000000 ))ms 뒤 준비된 Pod가 다시 3개. 새 이름: $(k get pods -l app=rental --sort-by=.metadata.creationTimestamp -o name | tail -1)";;
> net)
>   echo "[Service 주소와 그 뒤의 Pod 주소]"; echo "  Service: $(k get svc rental -o jsonpath='{.spec.clusterIP}:{.spec.ports[0].port}')"
>   echo "  준비된 Pod: $(k get endpointslice -l kubernetes.io/service-name=rental -o jsonpath='{range .items[0].endpoints[*]}{.addresses[0]} {end}')"
>   echo "[노드의 네트워크 규칙]  Service 주소로 가는 연결을 Pod 하나로 바꿔 보내요"
>   docker exec k15 iptables-save -t nat | grep -E 'KUBE-SVC.*rental' | grep -oE '(--probability [0-9.]+ )?-j KUBE-SEP.*' | sed -E 's/-j KUBE-SEP.*/→ Pod/; s/^/  /'
>   echo "[클러스터 안의 이름 풀이]"; docker exec k15 nslookup rental.default.svc.cluster.local "$(k get svc -n kube-system kube-dns -o jsonpath='{.spec.clusterIP}')" | grep -A1 'Name:' | sed 's/^/  /';;
> conn)
>   scale 3; sleep 2; echo "[Pod 3개, 풀 상한 20]  설정상 최대 60.  실제 열린 연결 $(conns)개, 그중 일하는 연결 $(busy)개"
>   k scale deployment/rental --replicas=8 >/dev/null; sleep 14
>   echo "[Pod 8개, 풀 상한 20]  설정상 최대 160. 실제 열린 연결 $(conns)개, 그중 일하는 연결 $(busy)개"
>   echo "  DB의 한도 $(db 'show max_connections')개, 그중 관리자용 $(db 'show superuser_reserved_connections')개"
>   echo "  DB가 거절한 기록 $(docker logs --since 16s k15-pg 2>&1 | grep -c FATAL)번: $(docker logs --since 16s k15-pg 2>&1 | grep -m1 -o 'FATAL:.*')"
>   echo "  준비된 Pod는 $(pods | grep -c true)개. 앱의 준비 확인이 DB를 보지 않아서 모두 준비됨으로 보여요"
>   scale 3;;
> surge)
>   k set env deployment/rental POOL_MAX=5 >/dev/null; k rollout status deployment/rental --timeout=60s >/dev/null; scale 8; sleep 3
>   echo "[Pod 8개, 풀 상한 5]  배포 전 연결 $(conns)개"
>   k set env deployment/rental VERSION=v2 >/dev/null; most=0; when=
>   for i in $(seq 40); do n=$(conns); if [ "$n" -gt "$most" ]; then most=$n; when=$(k get pods -l app=rental --no-headers | awk '{print $3}' | sort | uniq -c | awk '{printf "%s %s개  ", $2, $1}'); fi; sleep 0.4; done
>   k rollout status deployment/rental --timeout=60s >/dev/null
>   echo "  배포 중 가장 많았던 연결 ${most}개 (그때의 Pod: $when)"; sleep 7; echo "  배포가 끝난 뒤 연결 $(conns)개"
>   k set env deployment/rental POOL_MAX=20 >/dev/null; scale 3;;
> scale)
>   k scale deployment/rental --replicas=1 >/dev/null; k set env deployment/rental POOL_MAX=5 >/dev/null; k rollout status deployment/rental --timeout=60s >/dev/null
>   echo "[Pod마다 풀 5개, 손님 200명]"
>   for n in 1 2 4 8; do scale $n; sleep 2
>     echo "  Pod $n개  부딪히지 않는 일: $(load /approve 200 4 | sed 's/, p99.*//')"; echo "           같은 행을 고치는 일: $(load '/approve?hot' 200 4 | sed 's/, p99.*//')"; done
>   k set env deployment/rental POOL_MAX=20 >/dev/null; scale 3;;
> roll)
>   scale 3
>   echo "[준비 확인과 우아한 종료가 있을 때]"; load /approve 20 22 > /tmp/k15a & sleep 2
>   k set env deployment/rental VERSION=v2 >/dev/null; k rollout status deployment/rental --timeout=60s >/dev/null; wait $!; echo "  $(cat /tmp/k15a)"
>   noprobe
>   k set env deployment/rental GRACEFUL=false >/dev/null; k rollout status deployment/rental --timeout=60s >/dev/null; sleep 5
>   echo "[둘 다 없을 때]"; load /approve 20 22 > /tmp/k15b & sleep 2
>   k set env deployment/rental VERSION=v3 >/dev/null; k rollout status deployment/rental --timeout=60s >/dev/null; wait $!; echo "  $(cat /tmp/k15b)"
>   rm -f /tmp/k15a /tmp/k15b; reset;;
> stuck)
>   reset; echo "[켜지지 않는 버전을 배포: 준비 확인이 있을 때]"; k set env deployment/rental WARMUP_MS=9999999 >/dev/null
>   k rollout status deployment/rental --timeout=8s 2>&1 | grep -v Warn | tail -1 | sed 's/^/  /' || true
>   k get pods -l app=rental --no-headers | awk '{print "  "$1"  준비 "$2"  "$3}'
>   echo "  손님의 결과: $(load /version 5 2)"; k rollout undo deployment/rental 2>/dev/null | sed 's/^/  /'
>   k rollout status deployment/rental --timeout=60s >/dev/null; noprobe; k rollout status deployment/rental --timeout=60s >/dev/null
>   echo "[켜지지 않는 버전을 배포: 준비 확인이 없을 때]"; k set env deployment/rental WARMUP_MS=9999999 >/dev/null
>   k rollout status deployment/rental --timeout=20s | tail -1 | sed 's/^/  /'; sleep 7
>   k get pods -l app=rental --no-headers | awk '{print "  "$1"  준비 "$2"  "$3}'
>   echo "  손님의 결과: $(load /version 5 2)"; reset;;
> limit)
>   echo "[CPU 100개를 요청]"; k run big --image=cs-rental:1 --image-pull-policy=Never --overrides='{"spec":{"containers":[{"name":"big","image":"cs-rental:1","imagePullPolicy":"Never","resources":{"requests":{"cpu":"100"}}}]}}' >/dev/null; sleep 3
>   echo "  상태: $(k get pod big -o jsonpath='{.status.phase}')"; echo "  이유: $(k get events --field-selector involvedObject.name=big -o jsonpath='{.items[0].message}' | sed 's| preemption.*||')"; k delete pod big --wait=false >/dev/null
>   echo "[메모리 한도 40Mi로 JVM 켜기]"; k run small --image=cs-rental:1 --restart=Never --overrides='{"spec":{"containers":[{"name":"small","image":"cs-rental:1","imagePullPolicy":"Never","command":["java","-Xms200m","-XX:+AlwaysPreTouch","-version"],"resources":{"limits":{"memory":"40Mi"}}}]}}' >/dev/null; sleep 5
>   echo "  $(k get pod small -o jsonpath='{.status.containerStatuses[0].state.terminated.reason}, 종료 코드 {.status.containerStatuses[0].state.terminated.exitCode}')"; k delete pod small --wait=false >/dev/null;;
> hpa)
>   reset; scale 1; k autoscale deployment/rental --cpu=50% --min=1 --max=6 >/dev/null
>   echo "[CPU 사용률 목표 50%, Pod 1~6개]"; load /version 100 62 > /tmp/k15h & t=$(date +%s)
>   for i in 1 2 3 4 5 6 7 8 9 10 11 12; do sleep 5; echo "  $(( $(date +%s) - t ))초: $(k get hpa rental --no-headers | awk '{print $3" "$4"  Pod "$7"개"}')"; done
>   wait; rm -f /tmp/k15h; k delete hpa rental >/dev/null; scale 3;;
> esac
> ```
>
> ```text title="labs/15/net.out"
> [Service 주소와 그 뒤의 Pod 주소]
>   Service: 10.43.33.109:80
>   준비된 Pod: 10.42.0.71 10.42.0.72 10.42.0.77
> [노드의 네트워크 규칙]  Service 주소로 가는 연결을 Pod 하나로 바꿔 보내요
>   --probability 0.33333333349 → Pod
>   --probability 0.50000000000 → Pod
>   → Pod
> [클러스터 안의 이름 풀이]
>   Name:	rental.default.svc.cluster.local
>   Address: 10.43.33.109
> ```

`10.43.33.109`라는 주소를 가진 컴퓨터는 어디에도 없어요. 규칙은 위에서부터 만나고, 다음 규칙의 확률은 `2/3 × 1/2 = 1/3`이에요.

**규칙은 요청이 아니라 연결마다 Pod를 골라요.** 연결을 오래 붙잡고 여러 요청을 보내면(HTTP keep-alive, HTTP/2) 새로 늘린 Pod로는 요청이 잘 안 가요. 이 방식은 설정에 따라 다르고, 여기서는 실습에 쓴 k3s의 기본 방식(iptables)을 본 거예요.

**바깥에서 들어오는 길은 세 가지예요.**

- **NodePort**: 모든 노드의 정해진 포트를 열어요. 실습처럼 간단할 때 써요.
- **LoadBalancer**: 클라우드의 로드밸런서를 붙여요.
- **Ingress와 Gateway**: 주소의 경로나 이름에 따라 여러 Service로 나눠 보내요. Kubernetes 프로젝트는 새로 시작한다면 **Gateway**를 권하고, Ingress API는 더 늘리지 않고 얼려 두었어요([Ingress 문서](https://kubernetes.io/docs/concepts/services-networking/ingress/)). 없앨 계획은 없다고도 적혀 있어요.

<a id="^p15-s04-3"></a>

### 4.3 살아 있음과 준비는 실패했을 때 하는 일이 달라요 ^p15-s04-3

![시작 확인과 살아 있음 확인이 실패하면 컨테이너를 다시 켜고, 준비 확인이 실패하면 요청만 보내지 않는 비교](assets/cs15_실패했을_때_하는_일.svg)

**프로브(probe)는** kubelet이 Pod에게 정기적으로 묻는 질문이에요. 셋은 질문도, "아니요"일 때 하는 일도 달라요([프로브 문서](https://kubernetes.io/docs/concepts/workloads/pods/probes/)).

| 프로브 | 질문 | 실패하면 |
|---|---|---|
| **시작(startup)** | 다 켜졌나요? | 컨테이너를 다시 켜요. 성공할 때까지 다른 두 프로브는 쉬어요 |
| **살아 있음(liveness)** | 다시 켜야만 나을 상태인가요? | **컨테이너를 다시 켜요** |
| **준비(readiness)** | 지금 요청을 받을 수 있나요? | **요청만 안 보내요.** Pod는 그대로 둬요 |

![살아 있음 확인에 DB 접속을 넣으면 DB가 10초 느려질 때 모든 Pod가 실패로 답하고 함께 다시 켜져 앱이 0개가 되는 흐름](assets/cs15_모두_함께_다시_켜짐.svg)

**살아 있음 확인에 DB 접속을 넣지 마세요.** 가장 흔한 사고예요. DB가 느린 것은 앱을 다시 켜서 나을 병이 아니에요. 공식 문서도 잘못 만든 살아 있음 확인이 장애를 번지게 한다고 경고해요.

**준비 확인에 DB를 넣을지는 판단이에요.** 넣으면 DB가 느릴 때 모든 Pod가 한꺼번에 빠져서 손님은 앱의 친절한 오류 대신 연결 실패를 만나요. 안 넣으면 DB에 연결하지 못하는 Pod도 요청을 받아요. 이 교재의 앱은 넣지 않고, 대신 연결 실패를 지표로 세서 알림을 걸어요. 모든 Pod가 함께 쓰는 것은 한 Pod를 빼도 나아지지 않기 때문이에요. 반대로 **그 Pod만의 준비**(캐시 데우기, 설정 읽기)는 준비 확인에 넣어요.

<a id="^p15-s04-4"></a>

### 4.4 요청량은 자리, 제한은 벽이에요 ^p15-s04-4

![노드의 메모리 막대에서 요청량 160Mi만큼 자리를 잡아 두고, 실제 사용은 제한 256Mi 벽까지만 갈 수 있는 그림](assets/cs15_자리와_벽.svg)

그림은 실습 앱의 설정이에요. 실제 사용은 요청량을 넘을 수 있지만 제한은 못 넘어요.

- **요청량(request)은** 자리를 **잡아 두는 양**이에요. 스케줄러는 이 값만 보고 노드를 골라요. 실제로 얼마나 쓰는지는 안 봐요.
- **제한(limit)은** 그 이상 **못 쓰게 막는 양**이에요.

**넘겼을 때는 자원마다 달라요**([자원 관리 문서](https://kubernetes.io/docs/concepts/configuration/manage-resources-containers/)).

| | CPU | 메모리 |
|---|---|---|
| 제한을 넘으면 | **느려져요.** 정해진 시간 조각을 다 쓰면 다음 조각까지 멈춰요 | **죽어요.** 메모리는 나중에 돌려받을 수 없어서예요 |
| 보이는 모습 | 평균 CPU는 낮은데 p99만 높아요 | 종료 코드 137, `OOMKilled` |
| 요청량을 너무 작게 적으면 | 노드가 바쁠 때 뒤로 밀려요 | 노드의 메모리가 모자랄 때 먼저 쫓겨날 수 있어요 |

![CPU 100개를 요청한 Pod는 Pending에 머물고, 메모리 40Mi 제한에 200MB 힙을 채운 JVM은 137로 끝난 결과](assets/cs15_자리가_없거나_넘치면.svg)

> [!quote]- 실제 출력 전체: 너무 큰 요청량과 너무 작은 제한
> ```text title="labs/15/limit.out"
> [CPU 100개를 요청]
>   상태: Pending
>   이유: 0/1 nodes are available: 1 Insufficient cpu.
> [메모리 한도 40Mi로 JVM 켜기]
>   OOMKilled, 종료 코드 137
> ```

너무 큰 요청량은 오류로 끝나지 않고 **영원히 기다려요.** 그래서 놓치기 쉬워요. 메모리 실험은 40Mi만 쓰게 하고 200MB 힙을 미리 채우게 한 거예요.

> [!tip]
> JVM의 메모리는 힙만이 아니에요. 스레드 스택, 클래스 정보, JIT가 만든 코드도 있어요([03번 6.3 메모리 부족과 OOM](03-operating-systems.md#^p03-s06-3)). 제한을 힙의 최대와 똑같이 두면 힙이 남아도 137로 죽어요. 힙을 제한의 일부(예: `-XX:MaxRAMPercentage=70`)로 두고 실제 사용량을 보며 맞춰요. 70은 출발점이지 정답이 아니에요.

<a id="^p15-s04-5"></a>

### 4.5 HPA는 천천히 오르는 부하에 맞아요 ^p15-s04-5

![부하를 준 뒤 Pod 수의 변화. 42초까지 1개, 47초에 4개, 63초에 6개가 된 계단 그래프](assets/cs15_늘어나기까지.svg)

**수평 Pod 자동 확장(Horizontal Pod Autoscaler, HPA)은** 지표를 보고 Pod의 수를 바꾸는 컨트롤러예요([HPA 문서](https://kubernetes.io/docs/concepts/workloads/autoscaling/horizontal-pod-autoscale/)).

**계산식**

```text
바라는 Pod 수 = 올림( 지금 Pod 수 × 지금 지표 ÷ 목표 지표 )
```

**CPU 사용률의 분모는 노드의 CPU가 아니라 그 Pod의 요청량이에요.** 요청량이 100m(0.1개)인데 300m을 쓰면 300%예요. 목표가 50%이고 Pod가 2개, 지금 평균이 90%면 `올림(2 × 90 ÷ 50) = 4`예요.

> [!quote]- 실제 출력 전체: 목표 50%, Pod 1개에서 6개까지
> ```text title="labs/15/hpa.out"
> [CPU 사용률 목표 50%, Pod 1~6개]
>   5초: cpu: <unknown>/50%  Pod 1개
>   10초: cpu: <unknown>/50%  Pod 1개
>   16초: cpu: <unknown>/50%  Pod 1개
>   21초: cpu: <unknown>/50%  Pod 1개
>   26초: cpu: <unknown>/50%  Pod 1개
>   31초: cpu: 614%/50%  Pod 1개
>   36초: cpu: 614%/50%  Pod 1개
>   42초: cpu: 614%/50%  Pod 1개
>   47초: cpu: 223%/50%  Pod 4개
>   52초: cpu: 223%/50%  Pod 4개
>   58초: cpu: 223%/50%  Pod 4개
>   63초: cpu: 147%/50%  Pod 6개
> ```

**늦는 이유는 시간이 여러 번 더해져서예요.** 지표를 모으고, 15초마다 계산하고, Pod를 켜고, 앱이 준비되는 시간이요.

**한 번에 늘리는 수에도 한도가 있어요.** 지표가 614%라 계산은 `올림(1 × 614 ÷ 50) = 13`이고 최대치는 6개인데 4개를 거쳤어요. 따로 정하지 않으면 한 번에 **지금의 두 배와 4개 중 큰 쪽까지만** 늘려요([1.37 소스의 `calculateScaleUpLimit`](https://github.com/kubernetes/kubernetes/blob/v1.37.0/pkg/controller/podautoscaler/horizontal.go)). 잘못된 지표 하나로 갑자기 수백 개를 켜지 않게 하는 장치예요.

**줄일 때는 더 조심스러워요.** 기본으로 최근 300초 동안의 계산 중 가장 큰 값을 써서, 잠깐 한가하다고 바로 지우지 않아요.

그래서 정각에 몰리는 요청에는 늦어요. 몰릴 시각을 알면 미리 늘려 둬요.

**노드 증설은 또 다른 층이에요.** HPA가 Pod를 늘렸는데 놓을 노드가 없으면 Pod는 `Pending`이 돼요. 이때 노드 자동 확장 도구가 노드를 새로 빌려요([노드 자동 확장 문서](https://kubernetes.io/docs/concepts/cluster-administration/node-autoscaling/)). 서버를 켜는 시간이 또 더해지니 보통 몇 분을 잡아요. 순서는 **부하 증가 → 지표 → Pod 추가 → 자리 없음 → 노드 추가 → 이미지 받기 → 준비 완료**예요.

> [!warning]
> **HPA는 병목이 어디인지 몰라요.** DB가 느려서 응답이 늦어질 때 앱의 CPU는 오히려 낮아질 수 있어요(모두 기다리는 중이니까요). 그러면 HPA는 아무것도 안 하거나 Pod를 줄여요. 반대로 요청 수를 지표로 삼으면 DB가 병목인데 Pod만 늘려서 DB를 더 세게 두드려요.

<a id="^p15-s04-6"></a>

### 4.6 GitOps는 적어 둔 대로 클러스터가 스스로 맞춰요 ^p15-s04-6

![CI가 클러스터에 직접 배포하면 관리자 열쇠를 밖에 줘야 하지만, GitOps는 클러스터 안의 도구가 저장소를 보고 가져와 계속 맞추는 비교](assets/cs15_클러스터가_가져가요.svg)

| | 답하는 질문 | 예 |
|---|---|---|
| **코드형 인프라(IaC)** | 바탕을 어떻게 **다시 똑같이** 만드나요? | 네트워크, DB, 클러스터를 Terraform 파일로 적어요 |
| **CI** | 이 변경을 합쳐도 되나요? | 빌드, 테스트, 검사([10번 5.3 CI가 하는 일](10-software-engineering.md#^p10-s05-3)) |
| **CD** | 합친 것을 어떻게 사용자에게 내보내나요? | 이미지를 만들고 배포해요 |
| **GitOps** | 지금 도는 것이 **적어 둔 것과 같은가요?** | 클러스터 안의 도구가 저장소를 보고 계속 맞춰요 |

**코드형 인프라(infrastructure as code)는** 화면을 눌러 만들던 것을 파일로 적는 방법이에요. Terraform이라면 쓰기, 계획, 적용의 세 단계예요. **계획을 꼭 읽어요.** 무엇을 만들고, 바꾸고, **지울지** 적용 전에 보여 줘요([Terraform 소개](https://developer.hashicorp.com/terraform/intro)). 계획에 DB를 "지우고 다시 만든다"가 있는데 읽지 않고 승인하면 데이터가 사라져요.

**GitOps는** 네 가지 원칙이에요. 바라는 상태를 **선언**으로 적고, **버전이 남고 바뀌지 않게** 두고, 도구가 **스스로 가져가고**, **계속 맞춰요**([OpenGitOps 원칙](https://github.com/open-gitops/documents/blob/main/PRINCIPLES.md)). 그래서 누가 손으로 바꾼 것도 되돌아와요. 새벽 장애 때 손으로 늘린 Pod가 몇 분 뒤 원래대로 돌아가서 놀라는 일도 그래서 생겨요.

<a id="^p15-s05"></a>

## 05 내부 동작 원리: Pod를 8개로 늘리면 DB 연결은 몇 개가 될까요? ^p15-s05

**160개까지 허락되지만, 실제로는 DB가 받아 주는 97개에서 멈췄어요. 요청이 없어서 일하는 것은 0개였고요.**

![Pod 8개, 풀 상한 20일 때 설정상 최대 연결은 160개, 실제 열린 연결은 97개, 일하는 연결은 0개인 막대그래프](assets/cs15_세_가지_연결_수.svg)

- `kubectl apply`의 성공은 적어 뒀다는 뜻이에요. 앱이 떴는지는 따로 확인해요.
- 배포 중에는 추가 Pod와 끝나는 중인 Pod가 함께 연결을 쥐어요.
- 준비 확인이 없으면 켜지지 않는 버전도 "성공"이라고 나와요.

<a id="^p15-s05-1"></a>

### 5.1 배포는 글을 적는 일이고, 각자가 보고 일해요 ^p15-s05-1

![배포 선언을 적으면 Deployment 컨트롤러, ReplicaSet 컨트롤러, 스케줄러, kubelet이 차례로 기록을 보고 일하고 준비되면 요청이 오는 순서](assets/cs15_적힌_것을_보고.svg)

`kubectl apply -f app.yaml`은 앱을 켜는 명령이 아니라 선언을 적어 두는 명령이에요.

| 누가 | 무엇을 봤나 | 무엇을 하나 |
|---|---|---|
| API 서버 | 내가 보낸 선언 | 검사하고 etcd에 적어요. 여기서 명령은 이미 "성공"이에요 |
| Deployment 컨트롤러 | 새 Deployment가 있네 | 이 버전의 **ReplicaSet**을 만들어요 |
| ReplicaSet 컨트롤러 | 3개여야 하는데 0개네 | Pod 셋을 **적어요.** 아직 도는 것은 없어요 |
| 스케줄러 | 노드가 안 정해진 Pod가 있네 | 요청량이 들어갈 노드를 골라 이름을 적어요 |
| 그 노드의 kubelet | 내 노드의 Pod네 | 이미지를 받고 컨테이너를 켜요 |
| kubelet | 준비 확인이 성공했네 | "준비됨"이라고 적어요 |
| EndpointSlice 컨트롤러와 노드들 | 준비된 Pod의 주소가 늘었네 | Service의 규칙에 주소를 더해요. **이제 요청이 와요** |

**`kubectl apply`가 성공해도 앱이 떴다는 뜻이 아니에요.** 떴는지는 `kubectl rollout status`로 확인해요. 배포 자동화에서 이 확인을 빠뜨리면 "배포 성공"이라고 알리고 앱은 하나도 안 떠 있는 일이 생겨요.

> [!quote]- 실제 출력 전체: Pod 하나를 지우면
> ```text title="labs/15/heal.out"
> [Pod 하나를 지우면]
>   지우기 전: 3개
>   5858ms 뒤 준비된 Pod가 다시 3개. 새 이름: pod/rental-747dd69896-2xlrz
> ```

**지운 Pod는 되살아난 것이 아니라 새로 만들어져요.** 이름이 다르고, 메모리에 있던 것은 없어요. 5.9초 중 3초는 앱이 켜지는 시간으로 넣어 둔 기다림이에요.

<a id="^p15-s05-2"></a>

### 5.2 허락된 최대는 Pod 수 곱하기 풀 상한이에요 (완료 과제) ^p15-s05-2

![Pod 3개에 풀 상한 20을 곱하면 60으로 DB가 받아 주는 97 안이지만, 8개면 160으로 넘는 비교](assets/cs15_곱해서_나온_최대.svg)

Pod 하나에 앱 인스턴스 하나, 인스턴스 하나에 DB 풀 하나, 풀의 상한은 20이에요.

**계산식**

```text
설정상 최대 연결 수 = Pod 수 × Pod마다 앱 인스턴스 × 앱마다 풀 × 풀의 상한
  Pod 3개:  3 × 1 × 1 × 20 =  60
  Pod 8개:  8 × 1 × 1 × 20 = 160      (100개가 더 열릴 수 있어요)
```

**그런데 네 가지 수를 나눠서 봐야 해요.**

| 이름 | 뜻 | 어떻게 아나요 |
|---|---|---|
| **설정상 최대** | 앱들이 열 수 있도록 허락된 수 | 계산. 60, 160 |
| **열린 연결** | 지금 실제로 맺어진 수 | DB의 `pg_stat_activity`를 세요 |
| **일하는 연결** | 지금 쿼리를 돌리는 수 | 같은 표에서 `state = 'active'` |
| **DB가 받아 주는 수** | 서버의 한도에서 남겨 둔 자리를 뺀 것 | `max_connections` 등 |

실제 클러스터와 PostgreSQL에서, 요청은 하나도 안 보내고 연결만 셌어요.

> [!quote]- 실제 출력 전체: Pod 3개와 8개의 연결 수
> ```text title="labs/15/conn.out"
> [Pod 3개, 풀 상한 20]  설정상 최대 60.  실제 열린 연결 60개, 그중 일하는 연결 0개
> [Pod 8개, 풀 상한 20]  설정상 최대 160. 실제 열린 연결 97개, 그중 일하는 연결 0개
>   DB의 한도 100개, 그중 관리자용 3개
>   DB가 거절한 기록 53번: FATAL:  remaining connection slots are reserved for roles with the SUPERUSER attribute
>   준비된 Pod는 8개. 앱의 준비 확인이 DB를 보지 않아서 모두 준비됨으로 보여요
> ```

**놀고 있어도 연결은 열려 있어요.** Pod 3개일 때도 60개가 모두 열려 있고 일하는 것은 0개였어요. HikariCP는 따로 정하지 않으면 상한까지 열어 두려고 해요([HikariCP 설명](https://github.com/brettwooldridge/HikariCP)). 다른 풀이나 설정이라면 열린 수가 더 적을 수 있어요.

**97개에서 멈춘 것은** PostgreSQL의 기본 한도 100개 중 3개를 관리자를 위해 남겨 두기 때문이에요. 나머지 시도는 거절됐어요.

**그런데도 Pod 8개가 모두 "준비됨"이에요.** 이 앱의 준비 확인은 DB를 보지 않거든요. 화면은 초록인데 어떤 Pod는 풀이 비어 있어요.

> [!important]
> 거절된 것은 앱만이 아니에요. 한도는 DB **전체**의 것이라 통계 프로그램, 관리 도구, 배포 때 표를 바꾸는 작업도 함께 자리를 잃어요. 관리자용 3자리가 있어서 관리자는 들어가 볼 수 있어요. 앱을 관리자 계정으로 돌리면 이 마지막 자리까지 써 버려서, 장애 때 들어가 볼 수도 없어요. 실제로 이 실습을 처음에 관리자 계정으로 만들었더니 연결 수를 세는 명령까지 거절당했어요.

**DB의 한도를 1,000으로 올려도 풀리지 않아요.** 연결마다 DB에 프로세스와 메모리가 들고, CPU가 8개인 DB가 쿼리 160개를 함께 돌린다고 빨라지지 않아요. 한도를 올리는 것은 문을 넓히는 일이지 방을 넓히는 일이 아니에요. 대신 나눠 쓰는 계산은 [연결 예산](#^p15-s06-1)에 있어요.

<a id="^p15-s05-3"></a>

### 5.3 배포 중에는 옛것과 새것이 함께 연결을 쥐어요 ^p15-s05-3

![Pod 8개, 풀 상한 5의 연결 수. 배포 전 40개, 배포 중 가장 많을 때 65개, 배포 뒤 40개](assets/cs15_배포_중의_연결.svg)

**점진 배포(rolling update)는** 새 버전의 Pod를 조금씩 늘리고 옛것을 조금씩 줄이는 방법이에요. 두 값이 속도를 정하고, 기본은 둘 다 25%예요([점진 배포 문서](https://kubernetes.io/docs/tasks/run-application/update-deployment-rolling/)).

- **`maxSurge`**: 배포 중에 **더** 만들 수 있는 수. 소수는 올려요
- **`maxUnavailable`**: 배포 중에 **모자라도** 되는 수. 소수는 내려요

Pod 8개면 `8 × 0.25 = 2`라서 최대 10개, 준비된 것은 최소 6개예요. 3개면 `0.75`를 올려 1개 더, 내려 0개 부족이에요. 그래서 넷까지 늘고 셋 아래로는 안 내려가요.

**연결은 최대 10개분보다 더 많을 수 있어요.** 끝나는 중인 Pod는 이 10개에 안 들어가요. 공식 문서도 끝나는 중인 Pod를 세지 않으니 예상보다 많은 Pod와 자원을 쓸 수 있다고 적었어요([Deployment 문서](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/)).

> [!quote]- 실제 출력 전체: 풀 상한 5로 배포할 때의 연결 수
> ```text title="labs/15/surge.out"
> [Pod 8개, 풀 상한 5]  배포 전 연결 40개
>   배포 중 가장 많았던 연결 65개 (그때의 Pod: Running 9개  Terminating 4개  )
>   배포가 끝난 뒤 연결 40개
> ```

그림은 풀 상한을 5로 낮추고 잰 결과라 `13 × 5 = 65`예요. 끝나는 중인 앱은 받은 일을 마치느라 풀을 아직 쥐고 있어요.

![kubelet이 Pod에 끝내라는 신호를 보낸 뒤에도 노드들의 규칙에서 주소가 빠지기 전까지 요청이 오고, Pod가 받은 일을 마친 뒤 끝나는 순서](assets/cs15_끝나는_중에도_오는_요청.svg)

**Pod를 지우면 종료 신호와 주소를 빼는 일이 함께 시작돼요**([Pod 종료 문서](https://kubernetes.io/docs/concepts/workloads/pods/pod-termination/)). 
앱이 TERM을 받자마자 꺼지면, 주소가 아직 안 빠진 노드들이 **없는 Pod로 요청을 보내요.** 그래서 끝낼 때는 "잠깐 계속 받고 → 받은 일을 마치고 → 연결을 돌려주고 → 끝나요"가 맞아요. 이것을 **우아한 종료(graceful shutdown)라고** 해요. 기한은 기본 30초이고, 넘으면 강제로 꺼져요.

**코드: 잠깐 계속 받고, 마치고, 돌려주고 끝내기**

```java title="labs/15/Rental.java#shutdown"
if (env("GRACEFUL", "true").equals("true")) Runtime.getRuntime().addShutdownHook(new Thread(() -> {
    ready = false;                                                       // 새 손님을 그만 보내 달라고 알려요
    try { Thread.sleep(5000); } catch (InterruptedException e) { return; }  // 알림이 퍼질 때까지 계속 받아요
    s.stop(5);                                                           // 받은 일은 끝내고
    pool.close();                                                        // 연결을 돌려줘요
}));
```

요청을 계속 보내며 새 버전으로 바꿔 봤어요.

![배포하며 보낸 요청 중 실패한 수. 준비 확인과 우아한 종료가 있으면 0건, 둘 다 없으면 56건](assets/cs15_배포하며_실패한_요청.svg)

> [!quote]- 실제 출력 전체: 요청을 보내며 배포하기
> ```text title="labs/15/roll.out"
> [준비 확인과 우아한 종료가 있을 때]
>   초당 752건, 중앙값 22ms, p99 39ms, 결과 {201=16573}
> [둘 다 없을 때]
>   초당 611건, 중앙값 22ms, p99 40ms, 결과 {201=13480, SocketException=36, SocketTimeoutException=20}
> ```

사용자에게는 "배포할 때마다 가끔 오류가 나요"로 보여요. 이 실패 중에는 **DB에 승인이 이미 저장된 뒤 끊긴 것**이 섞여 있을 수 있어요. 그래서 우아한 종료를 해도 멱등 키는 여전히 필요해요. 우아한 종료는 실패를 줄이고, 멱등 키는 실패했을 때 두 번 처리되지 않게 해요.

![준비 확인이 있으면 새 Pod가 준비되지 않아 배포가 멈추고 옛 Pod 셋이 계속 일해 실패가 없지만, 없으면 끝까지 바뀌어 요청 430건이 모두 실패한 비교](assets/cs15_켜지지_않는_버전.svg)

> [!quote]- 실제 출력 전체: 켜지지 않는 버전을 배포하기
> ```text title="labs/15/stuck.out"
> [켜지지 않는 버전을 배포: 준비 확인이 있을 때]
>   error: timed out waiting for the condition
>   rental-6c6c595cfc-2knlg  준비 0/1  Running
>   rental-747dd69896-8754n  준비 1/1  Running
>   rental-747dd69896-94dsz  준비 1/1  Running
>   rental-747dd69896-fnncr  준비 1/1  Running
>   손님의 결과: 초당 1,256건, 중앙값 3ms, p99 13ms, 결과 {200=2512}
>   deployment.apps/rental rolled back
> [켜지지 않는 버전을 배포: 준비 확인이 없을 때]
>   deployment "rental" successfully rolled out
>   rental-b559797cd-bv6v2  준비 1/1  Running
>   rental-b559797cd-lbvgm  준비 1/1  Running
>   rental-b559797cd-z8j4k  준비 1/1  Running
>   손님의 결과: 초당 0건, 중앙값 0ms, p99 0ms, 결과 {SocketException=430}
> ```

**준비 확인이 없으면 Kubernetes는 "프로세스가 떴으니 됐다"고 보고 끝까지 바꿔요.** 화면에는 `successfully rolled out`이라고 나와요.

**`kubectl rollout undo`로 되돌아가는 것은 Pod뿐이에요.** 기본 10개까지 남겨 둔 옛 ReplicaSet을 다시 늘리는 거예요. 이미 바꾼 DB 표와 이미 저장된 데이터는 그대로예요. 그래서 표를 바꿀 때는 옛 버전과 새 버전이 함께 돌 수 있게 해야 해요([10번 5.4 호환성을 지키는 변경](10-software-engineering.md#^p10-s05-4)).

<a id="^p15-s06"></a>

## 06 심화 개념: 늘리기 전에 무엇을 물어야 할까요? ^p15-s06

**지금의 천장이 Pod인지요. DB나 같은 행이 천장이면 Pod를 늘려도 나아지지 않아요.**

![천장이 앱의 CPU나 DB 풀이면 Pod를 늘려 나아지고, DB의 CPU나 같은 행의 락이나 바깥 서비스면 늘려도 나아지지 않는 구분](assets/cs15_천장이_어디인가.svg)

- 풀 상한은 DB가 줄 수 있는 연결을 최악의 Pod 수로 나눠 정해요.
- 천장을 하나 없애면 다음 천장이 나와요.
- Pod 셋이 한 노드에 있으면 함께 죽어요.

<a id="^p15-s06-1"></a>

### 6.1 풀 상한은 DB의 몫을 나눠서 정해요 (완료 과제) ^p15-s06-1

![연결 100개 중 관리자 3, 통계 10, 여유 7을 떼면 앱의 몫은 80이고, 최악의 Pod 16개로 나누면 풀 상한은 5인 그림](assets/cs15_연결_예산.svg)

| 항목 | 연결 | 근거 |
|---|---|---|
| DB의 한도 | 100 | `max_connections` |
| 관리자용 | −3 | `superuser_reserved_connections` |
| 통계 프로그램 | −10 | 다른 클라이언트(이 교재의 가정) |
| 배포 때 표 변경, 관제, 사람 | −7 | 여유분(가정) |
| **대여 앱이 쓸 수 있는 것** | **80** | |

**나누는 수는 평소의 8개가 아니라 가장 많을 때의 Pod 수예요.**

**최악의 Pod 수**

```text
평소                          8개
배포 중 추가까지(maxSurge)   10개
끝나는 중인 것까지           16개   (옛것 8개가 모두 끝나는 중인데 새것 8개가 다 뜬 때)
```

배포 한 번에 옛것은 8개, 새것도 8개를 넘지 않으니 아무리 겹쳐도 16개예요.

**5개로도 모자라지 않아요.** 필요한 연결은 초당 요청 × 연결을 쥐는 시간이에요([07번 6.4 커넥션 풀](07-databases.md#^p07-s06-4)). 승인 한 건이 연결을 20ms 쥔다면 5개로 초당 약 250건을 처리해요. Pod 8개면 이론상 2,000건이에요. 풀이 모자란 것이 아니라 **연결을 오래 쥐는 것**이 문제인 때가 더 많아요. 결제 회사를 부르는 2초 동안 연결을 쥐고 있으면 5개로는 초당 2.5건이에요.

**DB 쪽에서 본 상한도 있어요.** HikariCP 문서가 소개하는 출발점은 `코어 수 × 2 + 디스크 수`예요([풀 크기 설명](https://github.com/brettwooldridge/HikariCP/wiki/About-Pool-Sizing)). 코어 8개에 디스크 하나면 17개예요. **동시에 일하는 연결**이 그 근처일 때 가장 많이 처리한다는 경험식이고, 저장 장치가 다르면 달라져요. 160개가 놀지 않고 모두 일하려 들면 DB 안에서 줄만 길어져요.

Pod가 아주 많아서 하나에 2\~3개도 못 줄 정도면 **연결을 모아 주는 중간 서버**(PgBouncer 같은 풀러)를 DB 앞에 둬요. 그 대신 세션에 기대는 기능을 못 쓰는 방식이 있고, 돌볼 것이 하나 늘어요.

<a id="^p15-s06-2"></a>

### 6.2 천장은 하나를 없애면 옮겨 가요 ^p15-s06-2

![Pod 1, 2, 4, 8개의 초당 처리량. 부딪히지 않는 일은 220, 452, 814, 1,056건, 같은 행을 고치는 일은 275, 266, 249, 225건](assets/cs15_꺾이는_천장.svg)

Pod마다 풀 5개, 손님 200명이 쉬지 않고 요청했어요. 서로 부딪히지 않는 20ms짜리 일과 **모두가 같은 지역 합계 행**을 고치는 일을 견줬어요.

**코드: 같은 행을 고치는 일과 부딪히지 않는 일**

```java title="labs/15/Rental.java#work"
s.createContext("/approve", ex -> {
    boolean hot = "hot".equals(ex.getRequestURI().getQuery());
    try (Connection db = pool.getConnection(); Statement q = db.createStatement()) {
        if (hot) {                                                       // 모두가 같은 합계 행을 고쳐요
            db.setAutoCommit(false);
            q.executeUpdate("update region_total set held = held + 1 where tenant_id = 'A'");
            q.execute("select pg_sleep(0.002)");
            db.commit();
        } else q.execute("select pg_sleep(0.02)");                       // 서로 부딪히지 않는 일
        answer(ex, 201, "R");
    } catch (SQLException e) { answer(ex, 503, e.getMessage()); }
});
```

> [!quote]- 실제 출력 전체: Pod 1, 2, 4, 8개의 처리량
> ```text title="labs/15/scale.out"
> [Pod마다 풀 5개, 손님 200명]
>   Pod 1개  부딪히지 않는 일: 초당 220건, 중앙값 862ms
>            같은 행을 고치는 일: 초당 275건, 중앙값 699ms
>   Pod 2개  부딪히지 않는 일: 초당 452건, 중앙값 352ms
>            같은 행을 고치는 일: 초당 266건, 중앙값 647ms
>   Pod 4개  부딪히지 않는 일: 초당 814건, 중앙값 112ms
>            같은 행을 고치는 일: 초당 249건, 중앙값 695ms
>   Pod 8개  부딪히지 않는 일: 초당 1,056건, 중앙값 47ms
>            같은 행을 고치는 일: 초당 225건, 중앙값 712ms
> ```

| Pod | 부딪히지 않는 일 | 같은 행을 고치는 일 |
|---|---|---|
| 2개 | 2.1배 | 1.0배 |
| 4개 | 3.7배 | 0.9배 |
| 8개 | 4.8배 | 0.8배 |

**부딪히지 않는 일의 첫 천장은 DB 풀이에요.** Pod 1개의 이론적 최대는 `연결 5개 ÷ 0.020초 = 초당 250건`이에요. 실제는 220건이었어요. Pod를 늘리면 풀도 늘어서 4개까지는 거의 비례해요. 8개에서는 2,000건이 되어야 하는데 1,056건에서 꺾였어요. 이 실험은 부하를 만드는 프로그램, 앱, DB, Kubernetes가 모두 CPU 4개짜리 컴퓨터 한 대에 있어서 **CPU가 새 천장**이 됐다고 봐요. 따로 재 보지는 않은 추정이에요.

**같은 행을 고치는 일의 천장은 그 행의 락이에요.** 한 번에 한 트랜잭션만 고칠 수 있고, 한 번에 3\~4ms 걸리면 서버가 몇 대든 초당 300건쯤이 끝이에요. Pod를 늘리면 줄 서는 사람만 늘고, 줄을 관리하는 비용 때문에 조금 줄어들기까지 해요. 이것은 [11번 6.4 암달의 법칙](11-concurrency.md#^p11-s06-4)의 "나눌 수 없는 부분"이에요.

**천장마다 보이는 것이 달라요.**

| 천장 | 무엇이 보이나 | Pod를 늘리면 |
|---|---|---|
| 앱의 CPU | 앱 CPU가 요청량이나 제한에 닿음 | 도움이 돼요 |
| 앱의 DB 풀 | 풀에서 기다리는 시간이 김, DB는 한가함 | 도움이 돼요(풀을 늘리는 것이 더 싸요) |
| DB의 CPU나 디스크 | DB가 바쁨, 앱은 한가함 | **더 나빠져요** |
| 같은 행의 락 | DB도 앱도 한가한데 느림, 락 대기가 많음 | 소용없거나 나빠져요 |
| 바깥 서비스 | 그쪽 호출 시간이 김 | 상대를 더 세게 두드려요 |

DB, 같은 행, 바깥 서비스가 천장이면 Pod로 못 고쳐요. 쿼리를 고치거나, 읽기를 나누거나, 부딪히는 행을 없애야 해요. 지역 합계 행은 매번 고치지 말고 **이벤트를 모아 나중에 더하면** 사라지는 천장이에요([14번 4.2 이벤트 기반 아키텍처](14-architecture.md#^p14-s04-2)). 자전거 B17의 행은 다르죠. 그 줄은 없애면 안 되는 줄이에요. 다행히 자전거마다 행이 달라서 서로 부딪히지 않아요.

<a id="^p15-s06-3"></a>

### 6.3 흩어 놓아야 셋이 따로 고장 나요 ^p15-s06-3

![Pod 셋이 한 노드에 있으면 노드가 죽을 때 모두 사라지고, 세 노드에 흩어 놓으면 둘이 남는 비교](assets/cs15_한_노드에_모이면.svg)

| 함께 죽는 범위 | 무엇이 사라지나 | 대비 |
|---|---|---|
| 컨테이너 | 프로세스 하나의 메모리 | 자동으로 다시 켜요 |
| 노드 | 그 위의 모든 Pod | Pod를 여러 노드에 흩어 놓아요 |
| 영역(availability zone) | 데이터센터 한 묶음 | 노드를 여러 영역에, DB의 예비를 다른 영역에 |
| 지역(region) | 도시 하나 | 비싸고 어려워요. [16번 4.7 가용성과 복구 목표](16-system-design.md#^p16-s04-7)에서 필요한지 따져요 |

**Kubernetes는 가능하면 흩어 놓지만 보장은 아니에요.** 꼭 필요하면 흩어 놓으라는 조건을 적어요. 그리고 이 표의 대비는 **상태가 없는 앱**의 이야기예요. DB는 옮기면 데이터도 옮겨야 해서 다른 문제예요([13번 4.2 복제와 일관성 모델](13-distributed-systems.md#^p13-s04-2)).

**죽은 노드의 Pod를 옮기는 데도 시간이 걸려요.** 노드와 연락이 끊기면 기본으로 300초를 기다린 뒤 옮겨요([테인트와 톨러레이션 문서](https://kubernetes.io/docs/concepts/scheduling-eviction/taint-and-toleration/)). 노드가 하나뿐인 실습에서는 확인하지 못했어요. 그동안은 **남은 Pod가 전부를 감당**해야 해요. 노드 셋에 나눠 놓았다면 평소 부하는 용량의 2/3를 넘지 않아야 하나를 잃어도 버텨요.

<a id="^p15-s07"></a>

## 07 대안과 트레이드오프 ^p15-s07

![앱이 적고 배포가 드물면 VM, 앱이 몇 개고 인프라 담당이 없으면 관리형 컨테이너 서비스, 앱과 팀이 여럿이면 관리형 Kubernetes를 고르는 순서](assets/cs15_늘_때_옮기기.svg)

**돌릴 곳은 앱과 팀의 수로 골라요.** 돌멩이 서비스의 앱은 둘(대여, 통계), 개발자는 다섯이라고 해 볼게요.

| 선택지 | 잘 맞을 때 | 얻는 것 | 치르는 것 |
|---|---|---|---|
| VM 두 대에 직접 | 앱이 적고 배포가 드물 때 | 이해하기 쉬워요. 고장 나도 볼 것이 적어요 | 배포, 재시작, 확장을 직접 만들어요 |
| 관리형 컨테이너 서비스 | 앱이 몇 개, 인프라 담당이 없을 때 | 노드를 돌보지 않아요. 자동 확장이 있어요 | 회사마다 방식이 달라요. 세밀한 조절이 어려워요 |
| 관리형 Kubernetes | 앱과 팀이 여럿, 배포가 잦을 때 | 어디서나 같은 방식, 넓은 도구 | 배우는 비용, 버전 올리기, 노드 비용 |
| Kubernetes를 직접 설치 | 규정이나 특별한 장비 때문에 꼭 필요할 때 | 모두 내 뜻대로 | 컨트롤 플레인과 etcd까지 내가 책임져요 |

이 조건이라면 **관리형 컨테이너 서비스**에서 시작하겠어요. 앱 둘에 Kubernetes를 배우고 돌보는 사람을 두기 어려워요. 앱이 열 개를 넘거나, 팀마다 배포 방식이 갈라지거나, 두 클라우드를 함께 써야 하면 관리형 Kubernetes로 옮겨요. 이것은 이 가정에 대한 판단이에요.

**서버를 늘리기 전에 일을 줄일 수 있는지 봐요.**

| 방법 | 장점 | 한계 |
|---|---|---|
| 수직 확장(더 큰 서버) | 코드가 그대로, 연결 수도 그대로 | 가장 큰 서버가 끝이에요. 바꿀 때 잠깐 멈출 수 있어요 |
| 수평 확장(더 많은 Pod) | 하나가 죽어도 돼요. 천장이 높아요 | 상태를 밖에 둬야 하고 연결이 늘어요 |
| 일을 줄이기(쿼리, 캐시, 배치) | 가장 싸고 효과가 클 때가 많아요 | 찾는 데 측정이 필요해요 |

**메모리 제한은 걸고, CPU 제한은 재 보고 정해요.** 한 앱이 메모리를 새게 하면 노드 전체가 위험하니까요. CPU 제한은 의견이 갈려요. 걸면 남는 CPU가 있어도 못 써서 p99가 나빠질 수 있고, 안 걸면 한 앱이 노드를 독차지할 수 있어요. 요청량을 정직하게 적는 것이 먼저예요. 요청량은 바쁠 때의 몫을 정해 줘요.

<a id="^p15-s08"></a>

## 08 코드와 실습 ^p15-s08

모든 실습은 내 컴퓨터의 Docker 안에서만 돌아요. 노드 하나짜리 진짜 Kubernetes(k3s)를 컨테이너로 띄워요. 노드가 하나라서 노드 장애와 노드 증설은 볼 수 없어요.

**준비물.** Docker, JDK 25, 그리고 `labs/15/lib/`에 jar 넷이에요. Windows라면 WSL의 터미널에서 해요.

```bash
cd labs/15 && mkdir -p lib && cd lib
M=https://repo1.maven.org/maven2
curl -sSLO $M/com/zaxxer/HikariCP/7.1.0/HikariCP-7.1.0.jar                   # DB 연결 풀
curl -sSLO $M/org/postgresql/postgresql/42.7.15/postgresql-42.7.15.jar       # PostgreSQL 드라이버
curl -sSLO $M/org/slf4j/slf4j-api/2.0.20/slf4j-api-2.0.20.jar                # HikariCP가 쓰는 로그 창구
curl -sSLO $M/org/slf4j/slf4j-nop/2.0.20/slf4j-nop-2.0.20.jar                # 로그를 버리는 구현
cd .. && ./cluster.sh up
```

| 실습 | 명령 | 확인하는 것 |
|---|---|---|
| 컨테이너의 정체 | `./container.sh` | 안과 밖에서 본 같은 프로세스, 자원 제한 |
| 클러스터 켜기 | `./cluster.sh up` | 노드 하나, PostgreSQL, 대여 앱 Pod 3개 |
| 되살리기 | `./lab.sh heal` | Pod를 지우면 새 이름으로 다시 3개 |
| Service의 정체 | `./lab.sh net` | 네트워크 규칙과 확률 |
| 연결 수 | `./lab.sh conn` | 60 → 160, DB의 거절 |
| 배포 중 연결 | `./lab.sh surge` | 끝나는 중인 Pod의 연결 |
| 처리량 | `./lab.sh scale` | 비례하는 일과 안 하는 일 |
| 무중단 배포 | `./lab.sh roll` | 준비 확인과 우아한 종료의 효과 |
| 실패한 배포 | `./lab.sh stuck` | 멈추는 배포와 끝까지 가는 배포, 되돌리기 |
| 자원 | `./lab.sh limit` | `Pending`과 137 |
| 자동 확장 | `./lab.sh hpa` | 늘어나기까지 걸리는 시간 |
| 정리 | `./cluster.sh down` | 이 실습이 만든 것만 지워요 |

실습마다 1\~2분 걸려요. 처음 켤 때는 이미지를 내려받느라 더 걸려요.

**배포 선언에서는 주석이 달린 줄을 봐요.**

> [!quote]- 배포 선언 전체: Deployment와 Service
> ```yaml title="labs/15/app.yaml"
> apiVersion: apps/v1
> kind: Deployment
> metadata:
>   name: rental
> spec:
>   replicas: 3                                  # 바라는 Pod의 수
>   selector:
>     matchLabels: {app: rental}
>   strategy:
>     rollingUpdate: {maxSurge: 25%, maxUnavailable: 25%}      # 기본값이에요
>   template:
>     metadata:
>       labels: {app: rental}
>     spec:
>       terminationGracePeriodSeconds: 30        # 기본값. 이만큼 지나면 강제로 꺼요
>       containers:
>       - name: rental
>         image: cs-rental:1
>         imagePullPolicy: Never                 # 노드에 넣어 둔 이미지만 써요. 실제로는 저장소에서 받아요
>         ports: [{containerPort: 8080}]
>         env:
>         - {name: VERSION, value: v1}
>         - {name: POOL_MAX, value: "20"}
>         - {name: DB_URL, valueFrom: {configMapKeyRef: {name: db, key: url}}}
>         - {name: DB_PASSWORD, valueFrom: {secretKeyRef: {name: db, key: password}}}
>         resources:
>           requests: {cpu: 100m, memory: 160Mi} # 자리를 잡아 두는 양
>           limits: {memory: 256Mi}              # 넘으면 꺼지는 양
>         readinessProbe:                        # 실패하면 손님을 안 보내요
>           httpGet: {path: /ready, port: 8080}
>           periodSeconds: 2
>         livenessProbe:                         # 실패하면 다시 켜요. 그래서 DB는 확인하지 않아요
>           httpGet: {path: /live, port: 8080}
>           periodSeconds: 10
>           failureThreshold: 3
>           initialDelaySeconds: 10
> ---
> apiVersion: v1
> kind: Service
> metadata:
>   name: rental
> spec:
>   type: NodePort
>   selector: {app: rental}
>   ports: [{port: 80, targetPort: 8080, nodePort: 30080}]
> ```

만드는 층과 실행하는 층을 나누면 컴파일러가 실행 이미지에 들어가지 않아 작아지고 공격당할 것도 줄어요.

**Dockerfile: 만드는 층과 실행하는 층 나누기**

```dockerfile title="labs/15/Dockerfile"
# 만드는 층과 실행하는 층을 나눠요. 실행 이미지에는 컴파일러가 없어요
FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY lib/ lib/
COPY Rental.java .
RUN javac -cp 'lib/*' -d classes Rental.java

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /src/lib lib/
COPY --from=build /src/classes classes/
# root가 아닌 사용자로 실행해요
USER 10001
ENTRYPOINT ["java", "-cp", "classes:lib/*", "Rental"]
```

**변형 과제**

- `app.yaml`에서 `POOL_MAX`를 5로 바꾸고 `conn`을 다시 돌려 보세요. Pod 8개일 때 열린 연결은 몇 개여야 하나요? 먼저 예상하고 확인해요.
- `livenessProbe`의 경로를 없는 주소(`/nothing`)로 바꾸면 어떻게 될까요? `kubectl get pods`의 `RESTARTS` 칸을 봐요.
- `terminationGracePeriodSeconds`를 2로 바꾸고 `roll`을 돌려 보세요. 앱의 5초 기다림보다 짧으면 무엇이 달라지나요?

`kubectl`은 `docker exec k15 kubectl …`로 쓰면 따로 설치하지 않아도 돼요.

<a id="^p15-s09"></a>

## 09 실무 적용 ^p15-s09

**배포하기 전 점검표**

- [ ] 이미지에 정확한 버전이 붙어 있나요? `latest`는 어제와 오늘이 다른 것일 수 있어요
- [ ] 관리자가 아닌 사용자로 도나요? 비밀번호는 이미지가 아니라 비밀 저장소에 있나요?([12번 6.3 비밀 관리와 키 교체](12-security.md#^p12-s06-3))
- [ ] 준비 확인이 **정말 준비됐을 때만** 성공하나요?
- [ ] 살아 있음 확인에 DB나 다른 서비스가 들어 있지 않나요?
- [ ] TERM을 받으면 받은 일을 마치고 끝나나요? 그 시간이 기한보다 짧나요?
- [ ] 메모리 제한이 힙 최대보다 넉넉히 큰가요?
- [ ] `가장 많을 때의 Pod 수 × 풀 상한`이 DB가 앱에게 준 몫 안인가요?
- [ ] 표를 바꾸는 배포라면 옛 버전이 새 표에서도 도나요?

**Spring Boot라면** 살아 있음과 준비 확인 주소, 우아한 종료 설정이 이미 있어요. 실습에서 손으로 만든 것을 설정으로 켜는 셈이에요. 켜기만 하고 확인하지 않으면 안 돼요. 배포 중에 요청을 보내 보는 무중단 배포 실습(`./lab.sh roll`)을 스테이징에서 그대로 해 보세요.

**숫자는 이 순서로 정해요**

1. 부하 실험으로 Pod 하나가 버티는 양을 재요.
2. 그때의 CPU와 메모리로 요청량을 정해요.
3. 가장 바쁠 때의 요청 ÷ Pod 하나의 양으로 개수를 정하고, 하나를 잃어도 되게 더해요.
4. 그 개수로 연결 예산을 다시 계산해요.
5. 마지막에 HPA를 켜고 **최대치를 연결 예산이 버티는 수로** 막아요. HPA의 최대는 DB를 지키는 안전장치이기도 해요.

<a id="^p15-s10"></a>

## 10 장애와 해결: 늘렸더니 더 느려졌어요 ^p15-s10

**증상.** 18:05에 HPA가 대여 앱을 3개에서 8개로 늘렸어요. 18:06부터 `/approve`의 오류가 0.1%에서 12%로 오르고, 통계 화면은 아예 안 열려요. Pod는 8개 모두 `Running`, 준비됨이에요. (연습을 위해 꾸민 사례예요. 오류 문장은 실습에서 나온 것이에요.)

**원인 후보**

| 후보 | 맞다면 보일 것 | 확인 |
|---|---|---|
| 새 버전의 버그 | 새 Pod에서만 오류, 배포 기록 | 배포 시각, Pod별 오류율. **이번에는 배포가 없었어요** |
| DB 연결 한도 | "remaining connection slots", 오래된 Pod는 대체로 정상 | DB 로그, `pg_stat_activity` 세기 |
| 노드의 자원 부족 | `Pending`이나 쫓겨난 Pod | `kubectl get events` |
| DB의 CPU 포화 | 오류보다 지연이 먼저 | DB의 CPU, 느린 쿼리 |

**SQL: 누가 몇 개를 쥐고 있고, 몇 개가 일하는지 세기**

```sql
-- 누가 몇 개를 쥐고 있고, 그중 몇 개가 일하나요?
SELECT usename, application_name, count(*) AS open,
       count(*) FILTER (WHERE state = 'active') AS busy
FROM pg_stat_activity GROUP BY 1, 2 ORDER BY open DESC;
```

![DB의 앱용 연결 97개 중 9개만 일하고 88개는 놀면서 자리를 차지한 막대](assets/cs15_놀면서_차지한_자리.svg)

**놀고 있는 연결이 자리를 다 차지한 거예요.** DB의 CPU는 20%라서 CPU 포화가 아니고, Pod가 모두 `Running`이라 노드의 자원 부족도 아니에요.

**긴급 완화.** Pod를 4개로 되돌리고 HPA의 최대를 4로 내려요(`4 × 20 = 80 < 97`). HPA를 그대로 두면 다시 8개로 늘려요. 이때 들어온 요청은 느려질 수 있으니 [11번 6.3 비동기 작업과 역압](11-concurrency.md#^p11-s06-3)에서 본 것처럼 기다리는 줄의 길이도 짧게 막아요. DB의 `max_connections`를 올리는 것은 **다시 시작해야 적용되니** 저녁 여섯 시에 할 일이 아니에요.

**근본 해결.** [연결 예산](#^p15-s06-1)으로 풀 상한을 5로 정해요. 통계 프로그램에는 따로 연결 한도를 줘서(`ALTER ROLE stats CONNECTION LIMIT 10`) 서로의 자리를 뺏지 못하게 해요. HPA의 최대를 예산에서 거꾸로 계산해요.

**재검증.** 스테이징에서 Pod를 최대로 늘린 상태로 **배포까지 겹쳐** 연결 수의 최댓값을 재요. 연결 수가 한도의 80%를 넘으면 알리는 경보를 걸고, 일부러 넘겨서 정말 울리는지 확인해요.

**배운 것.** 자동 확장은 설정 한 줄이지만, 그 한 줄은 DB의 연결 예산을 바꾸는 결정이에요.

<a id="^p15-s11"></a>

## 11 다른 CS 분야와의 연결 ^p15-s11

- **운영체제**: 컨테이너는 프로세스예요. 네임스페이스는 보이는 것을, cgroup은 쓰는 양을 나눠요.
- **네트워크**: Service는 주소를 바꿔치기하는 규칙이에요. NAT에서 본 그 기술이에요.
- **확률**: 1/3, 1/2, 나머지로 세 Pod를 공평하게 골라요([01번의 조건부 확률](01-foundations.md#^p01-s06-3)).
- **동시성**: Pod를 늘리는 것은 스레드를 늘리는 것과 같은 한계를 만나요. 나눌 수 없는 부분이 끝을 정해요.
- **분산 시스템**: Kubernetes 자체가 분산 시스템이에요. etcd는 합의로 바라는 상태를 지키고, 컨트롤러는 되풀이해도 괜찮게(멱등하게) 만들어져 있어요.

**"B17이 확보됐다"를 두 층에서 보기.** 데이터베이스에서는 한 행이 `HELD`이고 승인 `R1`이 있다는 뜻이에요. 인프라에서는 **그 사실이 어느 Pod의 메모리에도 기대지 않는다**는 뜻이에요. 승인한 Pod가 1초 뒤에 지워져도, 다음 요청이 처음 보는 Pod로 가도 답은 같아야 해요. Pod를 마음 놓고 지울 수 있는 것은 진실이 Pod 밖에 있기 때문이에요.

<a id="^p15-s12"></a>

## 12 흔한 오해 ^p15-s12

**"Pod를 두 배로 늘리면 두 배를 처리해요."**
- 그럴듯한 이유: 앱의 CPU가 천장일 때는 정말 그래요.
- 반례: 같은 행을 고치는 일은 Pod 8개에서 오히려 0.8배였어요.
- 정확한 표현: 천장이 Pod에 있을 때, 다음 천장까지만 늘어요.

**"풀 상한이 20이고 Pod가 8개니 DB는 지금 160개를 쓰고 있어요."**
- 그럴듯한 이유: 곱셈이 맞아요.
- 반례: 실습에서 열린 것은 97개, 일하는 것은 0개였어요.
- 정확한 표현: 160은 설정상 최대예요. 열린 수와 일하는 수는 DB에서 따로 세요.

**"컨테이너는 가벼운 VM이에요."**
- 그럴듯한 이유: 둘 다 앱을 떼어 놓고, 쓰는 느낌이 비슷해요.
- 반례: 컨테이너 안의 1번 프로세스는 밖에서 6502번으로 보이고 커널도 같아요.
- 정확한 표현: 컨테이너는 보이는 것과 쓰는 양을 제한한 프로세스예요.

**"배포가 성공했다고 나왔으니 앱은 정상이에요."**
- 그럴듯한 이유: `successfully rolled out`이라고 나와요.
- 반례: 준비 확인이 없을 때 그 문장이 나온 뒤 요청 430건이 모두 실패했어요.
- 정확한 표현: Kubernetes는 내가 정한 확인만큼만 알아요.

**"Kubernetes를 쓰면 장애가 자동으로 복구돼요."**
- 그럴듯한 이유: 죽은 Pod가 6초 만에 새로 생겼어요.
- 반례: 켜지지 않는 버전, 연결 한도, 느린 쿼리는 Pod를 몇 번 갈아도 그대로예요.
- 정확한 표현: **개수를 지키는 일**을 자동으로 해요. 원인을 고치지는 않아요.

<a id="^p15-s13"></a>

## 13 면접과 꼬리 질문 ^p15-s13

### Q15-01 살아 있음 확인과 준비 확인 (개념형)

살아 있음 확인(liveness)과 준비 확인(readiness)은 무엇이 다른가요? DB 접속 확인을 어디에 넣겠어요, 아니면 넣지 않겠어요?

> [!success]- 30초 답변
> 두 확인은 실패했을 때 하는 일이 다릅니다. 살아 있음 확인이 실패하면 컨테이너를 다시 켜고, 준비 확인이 실패하면 요청만 보내지 않습니다. 그래서 살아 있음 확인에는 다시 켜야만 낫는 상태만 넣습니다. DB 접속은 넣지 않습니다. DB가 느릴 때 모든 Pod가 함께 재시작되어 장애가 커지기 때문입니다. 준비 확인에도 모든 Pod가 함께 쓰는 DB는 신중해야 합니다. 한 Pod를 빼도 나아지지 않고 모두가 한꺼번에 빠질 수 있어서, 저는 지표와 알림으로 다루겠습니다.

이어서 물을 만한 질문이에요.

- 켜지는 데 90초 걸리는 앱은 어떻게 하나요?
- 준비 확인이 실패하면 진행 중이던 요청은요?

심화 설명과 채점 기준은 [문제집의 Q15-01](../INTERVIEW.md#^q15-01)에 있어요.

### Q15-02 Pod 3개에서 8개, 연결은 몇 개 (추적형)

Pod마다 앱 하나, 앱마다 DB 풀 하나, 풀 상한은 20이에요. Pod가 3개에서 8개로 늘면 DB 연결은 몇 개가 되나요? PostgreSQL의 `max_connections`가 100이면 무슨 일이 일어나나요? 배포가 겹치면요?

> [!success]- 30초 답변
> 설정상 최대는 60개에서 160개가 됩니다. 이것은 허용된 최대치이고, 지금 열린 수와 일하는 수는 DB에서 따로 확인해야 합니다. 한도가 100이면 관리자용 3자리를 뺀 97개쯤에서 새 연결이 거절되고, 통계 같은 다른 프로그램도 함께 거절됩니다. 배포가 겹치면 기본 설정으로 Pod가 10개까지 늘고, 끝나는 중인 Pod도 연결을 쥐고 있어서 최악에는 16개분, 320개까지 봐야 합니다. 그래서 풀 상한은 DB가 앱에 줄 수 있는 연결을 최대 Pod 수로 나눠 정합니다.

이어서 물을 만한 질문이에요.

- `max_connections`를 500으로 올리면요?
- 풀 상한 5로 처리량이 충분한가요?

심화 설명과 채점 기준은 [문제집의 Q15-02](../INTERVIEW.md#^q15-02)에 있어요.

### Q15-03 배포할 때마다 오류가 조금씩 나요 (장애·설계형)

하루 다섯 번 배포하는데, 배포할 때마다 30초쯤 요청의 0.4%가 연결 끊김으로 실패해요. Pod는 늘 3개 이상 준비돼 있어요. 원인을 어떻게 좁히고 무엇을 바꾸겠어요? 사용자가 실패를 보고 다시 누르면 승인이 두 번 될 수 있나요?

> [!success]- 30초 답변
> 끝나는 Pod로 요청이 계속 가고 있을 가능성이 큽니다. Pod를 지우면 종료 신호와 주소를 빼는 일이 함께 시작되어, 앱이 신호를 받자마자 꺼지면 아직 그 주소를 아는 노드가 없는 Pod로 요청을 보냅니다. 실패한 요청의 시각과 Pod 이름을 종료 시각과 겹쳐 확인하겠습니다. 맞다면 신호를 받은 뒤 잠깐 계속 받고, 받은 일을 마치고, 연결을 돌려준 뒤 끝나게 바꿉니다. 끊긴 요청 중에는 이미 저장된 것도 있을 수 있으니, 같은 멱등 키로 다시 보내면 원래 승인을 돌려주게 되어 있는지도 확인합니다.

이어서 물을 만한 질문이에요.

- 클라이언트가 자동으로 다시 보내면 안 고쳐도 되나요?
- 고쳤는지 어떻게 확인하나요?

심화 설명과 채점 기준은 [문제집의 Q15-03](../INTERVIEW.md#^q15-03)에 있어요.

<a id="^p15-s14"></a>

## 14 복습 문제와 해설 ^p15-s14

답을 먼저 적어 본 뒤에 풀이를 펼쳐요.

**1. 계산.** Pod 6개, 풀 상한 15, `maxSurge`와 `maxUnavailable`은 25%예요. 평소와 배포 중의 설정상 최대 연결을 구하세요. 끝나는 중인 Pod가 모두 아직 연결을 쥔 가장 나쁜 때는요?

> [!success]- 풀이
> 평소 `6 × 15 = 90`. `6 × 0.25 = 1.5`를 올려 추가 2개, `8 × 15 = 120`. 가장 나쁜 때는 새것 6개와 끝나는 중인 옛것 6개로 `12 × 15 = 180`. 90만 보고 한도를 100으로 두면 평소에는 멀쩡하고 배포할 때만 오류가 나요.

**2. HPA.** Pod 4개, CPU 요청량 200m, 지금 Pod마다 평균 300m을 써요. 목표가 60%면 몇 개가 되나요?

> [!success]- 풀이
> 사용률은 요청량에 대한 비율이라 `300 ÷ 200 = 150%`. `올림(4 × 150 ÷ 60) = 10`. 노드의 CPU 전체에 대한 비율로 계산했다면 분모를 잘못 고른 거예요.

**3. 읽기.** `kubectl get pods`에 `CrashLoopBackOff`, 이전 컨테이너의 종료 코드는 137, 앱 로그는 중간에 뚝 끊겨 있어요. 무엇을 의심하고 무엇으로 확인하나요?

> [!success]- 풀이
> 메모리 제한을 넘어 강제로 꺼진 것을 가장 먼저 의심해요. `kubectl describe pod`에서 `OOMKilled`인지 봐요. 137은 9번 신호로 죽었다는 뜻일 뿐이라, 종료 기한을 넘겨 강제로 꺼진 것일 수도 있어요. 그래서 **이유** 칸을 확인해요. 맞다면 힙 최대와 제한의 차이, 메모리가 계속 느는지를 봐요. 제한만 올리면 새는 것이 늦게 터질 뿐일 수 있어요.

**4. 판단.** 팀원이 살아 있음 확인에 `SELECT 1`을 넣자고 해요. "DB가 안 되면 앱도 쓸모없잖아요." 어떻게 답하겠어요?

> [!success]- 풀이
> "앱을 다시 켜면 DB가 낫나요?"라고 물어요. 아니라면 다시 켜는 것은 해가 돼요. DB가 잠깐 느릴 때 모든 Pod가 함께 다시 켜지고, 켜지면서 연결을 한꺼번에 열어 DB를 또 두드려요. DB 상태는 지표와 알림으로 보고, 앱은 짧은 시간 제한과 분명한 오류로 답해요.

**5. 설계.** DB의 한도는 200, 관리자용 3, 다른 프로그램이 47을 써요. HPA의 최대를 20으로 하고 싶어요. 풀 상한은 얼마여야 하나요? 그 값으로 초당 1,200건을 처리하려면 승인 한 건이 연결을 얼마나 오래 쥐어도 되나요?

> [!success]- 풀이
> `200 − 3 − 47 = 150`. HPA 최대 20개에서 배포가 겹쳐 옛것이 모두 끝나는 중이면 40개예요. `150 ÷ 40 = 3.75`라서 **3**이에요. 평소 20개에서 연결은 60개, 초당 1,200건이면 한 건당 `60 ÷ 1,200 = 0.05초`, 50ms까지 쥘 수 있어요. 이것은 빈틈없이 돌 때의 값이라 실제로는 그 절반쯤을 목표로 잡아요([17번 4.2 사용률과 대기 시간](17-performance.md#^p17-s04-2)). 더 오래 쥐어야 한다면 Pod의 최대를 줄이거나 풀러를 둬요.

<a id="^p15-s15"></a>

## 15 핵심 요약과 근거 ^p15-s15

**내 말로 설명할 수 있어야 할 문장**

- 컨테이너는 보이는 것과 쓰는 양을 제한한 프로세스예요.
- Kubernetes에는 명령이 아니라 바라는 상태를 적어요. 각자가 그것을 보고 자기 일을 해요.
- Service는 서버가 아니라 연결마다 Pod를 골라 주는 규칙이에요.
- 살아 있음 확인은 다시 켤지를, 준비 확인은 요청을 보낼지를 정해요.
- 요청량은 자리를 잡는 양, 제한은 막는 양이에요. CPU는 느려지고 메모리는 죽어요.
- Pod 3개에서 8개면 설정상 최대 연결은 60에서 160이에요. 열린 수, 일하는 수, DB의 한도와 구분해요.
- 배포 중에는 추가 Pod와 끝나는 중인 Pod가 함께 연결을 쥐어요.
- Pod는 지금의 천장이 Pod일 때만 도움이 돼요.

**확인한 자료** (모두 2026-12-23에 확인)

| 자료 | 뒷받침하는 내용 |
|---|---|
| [NIST SP 800-145](https://csrc.nist.gov/pubs/sp/800/145/final) | 클라우드의 정의 |
| [AWS VPC 동작](https://docs.aws.amazon.com/vpc/latest/userguide/how-it-works.html) | VPC, 서브넷, 라우팅 표, NAT |
| [Kubernetes 구성 요소](https://kubernetes.io/docs/concepts/overview/components/) | 컨트롤 플레인과 노드의 부품 |
| [프로브](https://kubernetes.io/docs/concepts/workloads/pods/probes/) | 세 프로브의 뜻, 살아 있음 확인의 위험 |
| [자원 관리](https://kubernetes.io/docs/concepts/configuration/manage-resources-containers/) | 요청량은 스케줄링, 제한은 CPU 조절과 메모리 종료 |
| [HPA](https://kubernetes.io/docs/concepts/workloads/autoscaling/horizontal-pod-autoscale/) | 계산식, 15초 주기, 줄일 때 300초 |
| [HPA 소스 1.37](https://github.com/kubernetes/kubernetes/blob/v1.37.0/pkg/controller/podautoscaler/horizontal.go) | 한 번에 늘리는 한도: 두 배와 4개 중 큰 쪽 |
| [테인트와 톨러레이션](https://kubernetes.io/docs/concepts/scheduling-eviction/taint-and-toleration/) | 노드와 연락이 끊긴 뒤 기본 300초 |
| [점진 배포](https://kubernetes.io/docs/tasks/run-application/update-deployment-rolling/), [Deployment](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/) | 25% 기본값, 끝나는 중인 Pod는 세지 않음, 되돌리기 |
| [Pod 종료](https://kubernetes.io/docs/concepts/workloads/pods/pod-termination/) | TERM, 기한 30초, KILL |
| [Ingress](https://kubernetes.io/docs/concepts/services-networking/ingress/) | Gateway 권장, Ingress API 동결 |
| [HikariCP](https://github.com/brettwooldridge/HikariCP), [풀 크기](https://github.com/brettwooldridge/HikariCP/wiki/About-Pool-Sizing) | 놀 때도 상한까지 여는 기본값, 출발점 공식 |
| [Terraform](https://developer.hashicorp.com/terraform/intro), [OpenGitOps](https://github.com/open-gitops/documents/blob/main/PRINCIPLES.md) | 계획과 적용, GitOps의 네 원칙 |

**직접 확인한 것.** 표시한 출력은 모두 노드 하나짜리 k3s 1.37과 PostgreSQL 18에서 실행한 결과예요. 처리량과 시간은 CPU 4개짜리 컴퓨터 한 대의 값이라 다른 곳에서는 달라요. 비율과 방향을 보세요. **확인하지 않은 것.** 노드가 죽었을 때 옮겨지는 시간, 노드 자동 증설, 실제 클라우드의 네트워크와 로드밸런서, PgBouncer, CPU 제한이 p99에 주는 영향이에요. 대안과 트레이드오프의 선택은 이 책의 가정에 대한 판단이에요.

**다음 파트로 이어지는 질문.** 대여 승인은 Pod를 늘려도 한 자전거의 줄을 못 없애요. 그런데 지도 조회는 승인보다 수십 배 많아요. 둘을 같은 방법으로 키워야 할까요? [16번 대규모 시스템 설계](16-system-design.md#^p16-s01)로 이어져요.

**이동** [← 14 시스템 아키텍처](14-architecture.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [16 대규모 시스템 설계 →](16-system-design.md)
