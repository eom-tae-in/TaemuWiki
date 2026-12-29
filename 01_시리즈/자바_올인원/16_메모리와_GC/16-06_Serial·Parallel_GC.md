---
id: "16-06"
title: Serial·Parallel GC
part: "[[16-00_메모리와_GC_지도]]"
level: 3
since: "1.3"
checked_jdk: 25
status: review
prereq: ["[[16-05_GC_핵심_메커니즘]]", "[[16-04_세대별_GC]]"]
aliases: [Serial GC, 시리얼 GC, Parallel GC, 패러렐 GC, 병렬 GC, Throughput GC, 처리량 GC, UseSerialGC, UseParallelGC, ParallelGCThreads, GCTimeRatio, UseAdaptiveSizePolicy, 서버급 기계, server class machine, 기본 GC 선택, GC ergonomics, PS Scavenge, PS MarkSweep, DefNew, Parallel Old]
tags: [java/gc, level/3, interview]
---

# 16-06. Serial·Parallel GC — 혼자 치우기, 여럿이 치우기

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(16-03\~16-05) 복사·마크-컴팩트, 세대, 세이프포인트와 카드 테이블을 봤어요. 이 재료를 가장 단순하게 조립한 GC가 Serial과 Parallel이에요. 모든 일을 프로그램을 멈춘 채(STW) 하고, 차이는 **GC 스레드가 하나냐 여럿이냐**뿐이에요.
> **이 노트**에서는 먼저 JDK 25가 옵션 없이 어떤 GC를 고르는지 봐요. **CPU가 1개면 G1이 아니라 Serial**이었어요. Parallel의 GC 스레드 수 공식(8개까지는 CPU 수, 그 위로는 5/8씩)을 CPU 1\~64개로 확인했어요. 같은 일을 시켜 보니 전체 GC는 Parallel이 스레드 1 → 2개에서 206.8 → 99.8 ms로 거의 절반이 됐지만, 한 줄로 이어진 연결 리스트에서는 202.9 → 161.0 ms로 덜 줄었어요. Parallel이 처리량 목표에 맞춰 Eden을 24 → 263 MiB로 스스로 키우는 것과, GC 자료구조에 쓰는 네이티브 메모리(Serial 0.3 MiB vs Parallel 22.4 MiB vs G1 38.3 MiB)도 쟀어요.
> **다음**은 처음으로 "프로그램과 동시에" 치우려 했던 GC, 이제는 사라진 CMS예요: [[16-07_CMS_사라진_GC에서_배우는_것|16-07 CMS — 사라진 GC에서 배우는 것]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **Serial GC는 GC 스레드 하나가, Parallel GC는 여러 GC 스레드가 프로그램을 멈춘 채 젊은 세대는 복사로, 늙은 세대는 마크-컴팩트로 치우는 가장 단순한 세대별 GC예요. Serial은 메모리가 작고 CPU가 적은 곳에, Parallel은 멈춤보다 전체 처리량이 중요한 곳에 맞아요.**

> [!tip] 🏭 자바 공장 비유 — 정리반 한 명, 정리반 여럿
> 정리 시간이 되면 공장 전체가 멈춰요(STW). **Serial**은 정리반원 한 명이 입고장(젊은 세대)과 장기 창고(늙은 세대)를 혼자 치워요. 사람이 하나라 정리반 대기실(GC 자료구조)도 작아요. **Parallel**은 정리반원 여러 명이 구역을 나눠 동시에 치워요. 정리 시간이 짧아지는 대신 대기실과 구역 배정표가 필요해요. 그리고 Parallel 반장은 "하루 일과 중 정리 시간이 1%를 넘지 않게"라는 목표를 받아서, 입고장 크기를 스스로 늘렸다 줄였다 해요.
>
> **비유가 깨지는 지점**: 사람을 늘린다고 늘 빨라지지 않아요. 치울 물건이 한 줄로 이어져 있어서 "이걸 봐야 다음 걸 알 수 있는" 경우(연결 리스트)에는 여럿이 나눠 가질 수 없어요(실측 1.26배). 또 정리반원 한 명짜리 Parallel은 Serial보다 느렸어요. 여럿이 일할 준비(작업 큐, 나눠 갖기)를 혼자서도 하니까요.

## 2. JDK 25는 옵션 없이 무엇을 고르나

`-XX:+UseXxxGC`를 주지 않으면 JVM이 기계를 보고 GC를 골라요. 실습 ①은 JVM이 보는 CPU 수를 바꿔 가며 고른 GC를 확인했어요.

```text
CPU 1개                         → Serial
CPU 2개                         → G1
CPU 2개 + 서버급 아님으로 취급     → Serial
```

HotSpot은 **서버급 기계**(server class machine)면 G1을, 아니면 Serial을 골라요(`gcConfig.cpp`). 서버급의 기준은 `os.cpp`에 있어요.

- JVM이 쓸 수 있는 CPU가 **2개 이상**이고
- 메모리가 **2 GB − 256 MB = 1,792 MB 이상**이고
- (x86) 하이퍼스레딩이 있으면 "CPU 수 ÷ 코어당 스레드 수"도 2 이상

컨테이너에서는 이 CPU와 메모리가 컨테이너 제한값이에요(JDK 10부터 기본인 컨테이너 인식, `UseContainerSupport`). 그래서 **CPU 1개 또는 메모리 1.75 GB 미만 컨테이너**에서는 아무 말 없이 Serial이 골라져요. 하이퍼스레드 2개짜리 vCPU 2개도 마찬가지예요. "우리는 G1 쓰는데요"라고 믿었는데 GC 로그 첫 줄이 `Using Serial`인 경우가 흔해요. 이 규칙은 JDK 27의 JEP 523에서 바뀌어, **모든 환경에서 G1**이 기본이 됐어요.

**핵심 정리** — JDK 25는 CPU 2개 이상 + 메모리 1,792 MB 이상인 "서버급 기계"에서만 G1을, 아니면 Serial을 골라요. 실측으로 CPU 1개면 Serial이었어요. JDK 27(JEP 523)부터는 늘 G1이에요.

## 3. Serial GC — 혼자서 다 한다

Serial GC는 16-03·16-04의 그림 그대로예요.

| 일 | 방식 | `GarbageCollectorMXBean` 이름 |
|---|---|---|
| 젊은 GC | Eden + Survivor(from) → Survivor(to)/늙은 세대로 **복사**, 체니식 | `Copy` |
| 전체 GC | 힙 전체 **마크-컴팩트** 4단계(16-03) | `MarkSweepCompact` |

GC 로그에서는 이름이 또 달라요. 젊은 세대는 `DefNew`, 늙은 세대는 `Tenured`로 찍혀요.

```text
GC(0) Pause Young (Allocation Failure)
GC(0) DefNew: 8704K(9792K)->1087K(9792K) Eden: 8704K(8704K)->0K(8704K) From: 0K(1088K)->1087K(1088K)
GC(0) Tenured: 1156K(21888K)->2569K(21888K)
```

Eden이 8,704K에서 0으로 비고, 살아남은 것 중 1,087K는 Survivor로, 1,413K는 `Tenured`로 간 한 번의 젊은 GC예요(`-XX:+UseSerialGC -Xmx32m -Xlog:gc*`, 실측). 로그 읽는 법은 16-15에서 봐요.

모든 일을 프로그램 스레드를 멈춘 채, **GC 스레드 하나**가 해요. 단순한 만큼 장점이 분명해요.

- **가장 작은 부가 메모리**: 실습 ⑤에서 빈 프로그램이 GC 자료구조에 쓴 네이티브 메모리는 Serial **0.3 MiB**, Parallel 22.4 MiB, G1 38.3 MiB였어요(NMT `GC` 항목, `-Xmx1g`).
- **CPU 하나에서는 가장 효율적**: 스레드끼리 일을 나누는 비용이 없어요.
- **장벽이 가벼움**: 카드 더럽히기 하나(16-05 실측 0.51 ns).

단점은 멈춤이에요. 전체 GC는 살아 있는 양과 힙 크기에 비례해서 길어지고, 그동안 혼자 일해요. 실측으로 살아 있는 객체 400만 개(약 100 MiB)의 전체 GC가 **135.5 ms**였어요. 힙이 수 GB면 수 초가 돼요.

**핵심 정리** — Serial은 젊은 GC(복사)와 전체 GC(마크-컴팩트)를 GC 스레드 하나로 STW 처리해요. 부가 메모리가 0.3 MiB로 가장 작고 CPU 하나에선 가장 효율적이지만, 큰 힙에서는 멈춤이 길어요.

## 4. Parallel GC — 같은 알고리즘, 여러 스레드

Parallel GC는 알고리즘은 Serial과 같고(젊은 세대 복사 `PS Scavenge`, 전체 GC 마크-컴팩트 `PS MarkSweep`), 그 일을 **여러 GC 스레드가 나눠** 해요. 스레드 수 `ParallelGCThreads`는 CPU 수로 정해요(`workerPolicy.cpp`).

```text
CPU 1 → 1 · CPU 2 → 2 · CPU 4 → 4 · CPU 8 → 8 · CPU 9 → 8 · CPU 16 → 13 · CPU 32 → 23 · CPU 64 → 43
```

8개까지는 CPU 수 그대로, 그 위로는 CPU 하나당 5/8개씩 더해요(`8 + (n − 8) × 5 / 8`). CPU가 아주 많으면 스레드를 늘려도 이득이 줄기 때문이에요. G1도 같은 공식을 써요.

실습 ③은 같은 일을 세 가지로 돌렸어요. 끝까지 사는 객체 400만 개를 먼저 늙은 세대에 넣고, 쓰레기 약 3 GiB를 만든 뒤 `System.gc()`를 세 번 불렀어요(`-Xmx1g -Xmn300m`, 3번 중 가운데).

```text
[배열에 담긴 객체 400만 개 — 나눠 훑기 쉬움]
Serial                   걸린 시간 0.90 s · 젊은 GC 12번(가운데 0.36 ms) · 전체 GC(가운데) 135.5 ms
Parallel (GC 스레드 1개)   걸린 시간 1.25 s · 젊은 GC 13번(가운데 0.56 ms) · 전체 GC(가운데) 206.8 ms
Parallel (GC 스레드 2개)   걸린 시간 0.84 s · 젊은 GC 13번(가운데 0.42 ms) · 전체 GC(가운데)  99.8 ms
[한 줄로 이어진 연결 리스트 400만 칸 — 나눠 훑을 수 없음]
Serial                   걸린 시간 0.87 s · 젊은 GC 12번(가운데 0.30 ms) · 전체 GC(가운데) 119.4 ms
Parallel (GC 스레드 1개)   걸린 시간 1.28 s · 젊은 GC 13번(가운데 0.59 ms) · 전체 GC(가운데) 202.9 ms
Parallel (GC 스레드 2개)   걸린 시간 1.05 s · 젊은 GC 13번(가운데 0.67 ms) · 전체 GC(가운데) 161.0 ms
```

세 가지가 보여요.

1. **스레드를 늘리면 전체 GC가 거의 비례해 짧아져요.** 배열에 담긴 객체는 Parallel 1개 → 2개에서 206.8 → 99.8 ms(2.07배)였어요. 이 기계는 CPU가 2개뿐이라 여기까지지만, CPU 16개 서버라면 13개 스레드가 나눠 해요.
2. **Parallel을 스레드 하나로 쓰면 Serial보다 느려요**(206.8 vs 135.5 ms). 여러 스레드가 일을 나눠 갖기 위한 준비(스레드별 작업 큐, 일 훔치기, 구역 요약)를 혼자서도 하기 때문이에요. CPU가 하나라면 Serial이 맞는 이유예요.
3. **나눌 수 없는 일은 안 빨라져요.** 연결 리스트는 앞 노드를 봐야 다음 노드를 알 수 있어서, 스레드 2개여도 1.26배밖에 안 빨라졌어요(202.9 → 161.0 ms). 거대한 연결 리스트나 깊은 트리 하나가 살아 있으면 병렬 GC의 효과가 줄어요.

**핵심 정리** — Parallel은 Serial과 같은 알고리즘을 `ParallelGCThreads`개(8개까지 CPU 수, 이후 5/8씩) 스레드로 나눠 해요. 실측으로 스레드 1 → 2개에서 전체 GC가 2.07배 빨라졌지만, 연결 리스트는 1.26배였고, 스레드 하나짜리 Parallel은 Serial보다 느렸어요.

## 5. Parallel의 목표 — 처리량, 그리고 스스로 크기 조절

Parallel GC의 별명은 **처리량**(throughput) GC예요. 목표가 "멈춤을 짧게"가 아니라 "전체 시간 중 GC에 쓰는 비율을 작게"예요. 기본 목표는 `-XX:GCTimeRatio=99`, 즉 GC 시간 : 프로그램 시간 = 1 : 99(GC 1%)예요. 이 목표를 맞추려고 `UseAdaptiveSizePolicy`(기본 켜짐)가 GC마다 Eden·Survivor 크기를 바꿔요. 실습 ④는 같은 일에서 Eden 크기가 어떻게 바뀌는지 GC 로그로 따라갔어요(`-Xmx1g`, 시작 크기는 지정 안 함).

```text
기본(GCTimeRatio=99)          Eden 처음  24 MiB → 마지막 263 MiB · 젊은 GC  18번
MaxGCPauseMillis=5            Eden 처음  24 MiB → 마지막 326 MiB · 젊은 GC  42번
UseAdaptiveSizePolicy 끔       Eden 처음  24 MiB → 마지막  24 MiB · 젊은 GC 131번
```

기본에서는 Eden이 24 → 48 → 96 → 192 → 229 … → 262 MiB로 커졌어요. GC 비율이 목표보다 높으니 젊은 GC를 덜 하려고 Eden을 키운 거예요. 자동 조절을 끄자 Eden이 24 MiB에 머물렀고 젊은 GC가 **131번**(7배)이었어요. 멈춤 목표(`MaxGCPauseMillis=5`)를 주면 우선순위가 바뀌어요. 처음에 살아 있는 객체를 복사하느라 5 ms를 넘는 젊은 GC가 나오자 Eden을 24 → 11 MiB로 **줄였다가**, 멈춤이 짧아지자 다시 키웠어요. Parallel에는 멈춤 목표의 기본값이 없어요(G1은 200 ms).

**핵심 정리** — Parallel은 GC 시간 비율(기본 1%)을 목표로 Eden·Survivor 크기를 스스로 조절해요. 실측으로 Eden을 24 → 263 MiB로 키웠고, 조절을 끄면 젊은 GC가 18번 → 131번이었어요. 멈춤 목표를 주면 Eden을 줄이는 쪽으로도 움직여요.

> [!example]- 🔮 예측해 보기: CPU 2개짜리 클라우드 VM(하이퍼스레딩으로 코어 1개 × 스레드 2개)에서 옵션 없이 서버를 띄웠더니, GC 로그 첫 줄이 `Using Serial`이었어요. 메모리는 4 GB로 충분해요. 왜 G1이 아닐까요? (클릭해서 정답 확인)
> **정답**: JDK 25의 서버급 판정은 x86에서 하이퍼스레딩을 고려해 "CPU 수 ÷ 코어당 스레드 수 ≥ 2"도 봐요(`os::is_server_class_machine`). 2 ÷ 2 = 1이라 서버급이 아니고, 그래서 Serial이 골라졌어요. 같은 이유로 CPU 1개 컨테이너, 메모리 1,792 MB 미만 컨테이너도 Serial이에요.
> **흔한 오해**: "JDK 9부터 기본 GC는 G1이다" — 서버급 기계에서만이에요. JDK 27(JEP 523)에 와서야 모든 환경에서 G1이에요.
> **더 생각해 보기**: 작은 컨테이너에서 Serial은 나쁜 선택일까요? → 꼭 그렇진 않아요. CPU가 하나면 Parallel·G1의 여러 스레드가 서로 기다릴 뿐이고, Serial의 부가 메모리는 0.3 MiB예요(G1 38.3 MiB). 다만 힙이 크면 전체 GC의 멈춤이 길어져요. **의도해서** 고르는 게 중요해요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. Serial = 젊은 GC 복사(`Copy`) + 전체 GC 마크-컴팩트(`MarkSweepCompact`), 스레드 하나, 모두 STW
> 2. Parallel = 같은 알고리즘(`PS Scavenge`, `PS MarkSweep`)을 `ParallelGCThreads`개로(8까지 CPU 수, 이후 5/8씩)
> 3. JDK 25 기본: 서버급(CPU ≥ 2, 메모리 ≥ 1,792 MB, HT 고려)이면 G1, 아니면 Serial → JDK 27부터 늘 G1
> 4. 실측: 스레드 1 → 2개 전체 GC 2.07배, 연결 리스트는 1.26배, 스레드 1개 Parallel < Serial
> 5. Parallel 목표 = 처리량(`GCTimeRatio=99`, GC 1%) → Eden 자동 조절(24 → 263 MiB)
> 6. 부가 메모리: Serial 0.3 · Parallel 22.4 · G1 38.3 MiB → 작은 컨테이너·CLI·많은 JVM엔 Serial

## 7. ✅ 스스로 설명해 보기

- [ ] Serial과 Parallel이 같은 점과 다른 점을 한 문장씩 말할 수 있다
- [ ] JDK 25가 Serial을 고르는 조건과 JDK 27의 변화를 설명할 수 있다
- [ ] GC 스레드를 늘려도 빨라지지 않는 경우를 예로 들 수 있다
- [ ] Parallel의 `GCTimeRatio`와 자동 크기 조절이 무엇을 하는지 말할 수 있다
- [ ] Serial이 더 나은 선택인 환경을 두 가지 들 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. Parallel GC는 프로그램과 동시에 늙은 세대를 표시한다
> B. JDK 25에서 CPU가 1개인 컨테이너에 옵션 없이 JVM을 띄우면 Serial GC가 골라진다
> C. Parallel GC를 GC 스레드 1개로 쓰면 Serial GC와 성능이 똑같다
> D. Parallel GC의 기본 목표는 GC에 쓰는 시간 비율을 작게 하는 것이다
> E. 살아 있는 데이터가 하나의 긴 연결 리스트라면 GC 스레드를 늘려도 표시가 그만큼 빨라지지 않는다
> **정답**: B, D, E
> **해설**: Parallel의 모든 일은 STW예요. 여러 스레드가 함께 할 뿐 프로그램과 동시에 하지 않아요(A). 스레드 하나짜리 Parallel은 일을 나누는 준비 비용 때문에 Serial보다 느렸어요(C, 206.8 vs 135.5 ms).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> JDK 25 HotSpot의 규칙을 그대로 옮긴 계산이에요(하이퍼스레딩은 없다고 칠게요).
> ```java
> public class Quiz {
>     static String defaultGc(int cpus, int memMiB) {                  // 서버급 기계 = CPU 2개 이상 + 메모리 2 GB - 256 MB 이상
>         return cpus >= 2 && memMiB >= 2048 - 256 ? "G1" : "Serial";
>     }
>     static int parallelGcThreads(int cpus) {                         // 8개까지는 CPU 수, 그 위로는 5/8씩
>         return cpus <= 8 ? cpus : 8 + (cpus - 8) * 5 / 8;
>     }
>     static int g1ConcThreads(int parallel) { return Math.max((parallel + 2) / 4, 1); }
>
>     public static void main(String[] args) {
>         int[][] machines = { { 1, 8192 }, { 4, 1024 }, { 4, 4096 }, { 12, 16384 }, { 40, 65536 } };
>         for (int[] m : machines) {
>             String gc = defaultGc(m[0], m[1]);
>             int p = parallelGcThreads(m[0]);
>             System.out.println(m[0] + "CPU/" + m[1] + "MiB → " + gc + (gc.equals("G1") ? " " + p + "+" + g1ConcThreads(p) : ""));
>         }
>     }
> }
> ```
> **정답**:
> ```text
> 1CPU/8192MiB → Serial
> 4CPU/1024MiB → Serial
> 4CPU/4096MiB → G1 4+1
> 12CPU/16384MiB → G1 10+3
> 40CPU/65536MiB → G1 28+7
> ```
> **해설**: CPU 1개는 메모리가 넉넉해도, 메모리 1 GB는 CPU가 넉넉해도 서버급이 아니라 Serial이에요. 12개면 `8 + 4 × 5 / 8 = 10`, 40개면 `8 + 32 × 5 / 8 = 28`이에요. G1의 동시 표시 스레드는 `(10 + 2) / 4 = 3`, `(28 + 2) / 4 = 7`이에요. 실제 JVM에서 `-XX:ActiveProcessorCount=12`·`40`으로 `ParallelGCThreads`·`ConcGCThreads`를 찍어 같은 값(10·3, 28·7)을 확인했고, 코드는 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[16-07_CMS_사라진_GC에서_배우는_것|16-07 CMS — 사라진 GC에서 배우는 것]] — 늙은 세대를 프로그램과 동시에 표시하고 쓸던 첫 GC예요. 왜 9에서 폐기 예고되고 14에서 사라졌는지, 그 실패가 G1·ZGC의 설계에 무엇을 남겼는지 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(서버급 판정 코드, 스레드 수 공식, Parallel의 일 나누기와 병렬 압축) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/16-06/` (`SerialParallel.java` — ① 기본 GC 고르기, ② `ParallelGCThreads` 공식, ③ Serial vs Parallel 1·2 스레드(배열/연결 리스트), ④ Parallel의 자동 크기 조절, ⑤ GC 네이티브 메모리, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/16-06
> javac -d out SerialParallel.java && java -Dstdout.encoding=UTF-8 -cp out SerialParallel
> java -Xlog:gc -XX:ActiveProcessorCount=1 -version          # 첫 줄 'Using Serial'
> java -XX:+UseParallelGC -XX:ActiveProcessorCount=16 -XX:+PrintFlagsFinal -version | grep -E "ParallelGCThreads|GCTimeRatio"
> javac -d quiz/out quiz/Quiz.java && java -Dstdout.encoding=UTF-8 -cp quiz/out Quiz
> ```
> **변형 과제**
> 1. ③의 배열 대신 "자식이 2개인 균형 이진 트리"로 객체 400만 개를 만들어 보세요. 스레드 2개의 이득은 배열과 연결 리스트 사이 어디쯤일까요?
> 2. ④에 `-XX:GCTimeRatio=4`(GC 20%까지 허용)를 줘 보세요. Eden이 덜 커지나요?
> 3. `-XX:+UseSerialGC`와 `-XX:+UseG1GC`로 `java -version`만 실행하며 `-XX:NativeMemoryTracking=summary -XX:+UnlockDiagnosticVMOptions -XX:+PrintNMTStatistics`의 Total committed를 비교해 보세요.

### 🔬 내부 동작

#### 서버급 판정과 GC 고르기

`gcConfig.cpp`의 `select_gc_ergonomically()`는 `os::is_server_class_machine()`이 참이면 G1을, 아니면 Serial을 켜요(G1을 빼고 빌드한 JVM이면 Parallel). `os.cpp`의 판정은 "활성 CPU ≥ 2"와 "물리 메모리 ≥ 2 GB − 256 MB"를 보고, CPU가 코어당 여러 논리 스레드를 쓰면 `CPU 수 ÷ 코어당 스레드 수 ≥ 2`를 한 번 더 봐요. 256 MB를 빼 주는 건 "그래픽 카드 등에 메모리가 조금 빠져 보일 수 있어서"라는 주석이 달려 있어요. `-XX:+AlwaysActAsServerClassMachine`/`NeverActAsServerClassMachine`으로 판정을 강제할 수 있어요(실습 ①의 세 번째 줄).

#### 스레드 수 공식과 동적 조절

`workerPolicy.cpp`의 `nof_parallel_worker_threads(5, 8, 8)`이 공식의 출처예요. 주석의 예: CPU 72개면 `8 + (72 − 8) × 5/8 = 48`. 이 값은 **최대** 스레드 수이고, 실제로 GC 때 일하는 스레드 수는 `UseDynamicNumberOfGCThreads`(기본 켜짐)가 힙 크기와 일의 양을 보고 그때그때 줄여요. 작은 젊은 GC에 스레드 13개를 다 깨우면 깨우는 비용이 더 크니까요.

#### Parallel은 일을 어떻게 나누나

- **젊은 GC**: 각 GC 스레드가 루트의 일부와 더러운 카드의 일부를 맡고, 찾은 객체를 자기 작업 큐(스택)에 넣어 복사해요. 큐가 빈 스레드는 남의 큐에서 일을 훔쳐요(work stealing). 큰 배열은 일정 칸씩 잘라 여러 스레드가 나눠요. 연결 리스트는 "다음 노드"가 하나뿐이라 훔칠 일이 생기지 않아요(실측 1.26배).
- **전체 GC**: 힙을 고정 크기 구역으로 나눠 ① 병렬 표시 → ② 요약(summary: 구역마다 살아 있는 양을 세서 각 구역이 어디로 갈지 계산) → ③ 전달 주소 계산 → ④ 참조 고치기 → ⑤ 구역 단위로 병렬 압축해요. 16-03에서 본 `Marking Phase · Summary Phase · Forward · Adjust Pointers · Compaction Phase` 로그 그대로예요. 각 스레드가 "목적지 구역이 비었는지" 확인하며 옮겨요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.3 | HotSpot 기본 VM — 지금의 Serial(젊은 세대 복사 + 늙은 세대 마크-컴팩트) | |
| 1.4.1 | 병렬 젊은 GC(Parallel Scavenge) | |
| 5 | 서버급 기계면 Parallel을 기본으로(GC ergonomics), 처리량·멈춤 목표와 자동 크기 조절 | |
| 5u6 | Parallel Old — 늙은 세대도 병렬 압축 | |
| 7u4 | Parallel Old가 Parallel GC의 기본 늙은 세대 수집기 | |
| 9 | 서버급 기계의 기본이 G1로 | JEP 248 |
| 14 | Parallel Scavenge + Serial Old 조합 폐기(15에서 제거) | JEP 366 |
| 27 | 모든 환경에서 G1이 기본 — 작은 기계의 Serial 자동 선택이 사라짐 | JEP 523 |

### 🔁 다른 언어로 치면

- **C#(.NET)**: "워크스테이션 GC"와 "서버 GC"가 비슷한 갈림이에요. 서버 GC는 CPU마다 힙과 GC 스레드를 둬서 처리량이 높지만 메모리를 더 써요. 컨테이너의 CPU 수에 따라 기본값이 바뀌는 점도 자바와 닮았어요.
- **Go**: GC 스레드 수를 따로 정하지 않고, CPU 시간의 약 25%를 GC에 쓰도록 맞춰요(`GOGC`로 빈도 조절). Parallel의 `GCTimeRatio`와 반대로 "GC가 쓸 CPU 비율"을 정하는 방식이에요.
- **자바스크립트(V8)**: 젊은 세대 청소(scavenger)를 여러 도우미 스레드가 병렬로 해요. Parallel의 젊은 GC와 같은 발상이에요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "Parallel GC는 프로그램과 병렬로(동시에) 돈다"
> **사실**: "병렬"은 GC 스레드 **여러 개가 함께** 일한다는 뜻이에요. 그동안 프로그램은 멈춰 있어요. 프로그램과 **동시에**(concurrent) 도는 건 G1의 동시 표시, ZGC, Shenandoah예요(16-05).

> [!bug] 🙅 흔한 오해: "JDK 9부터는 어디서나 G1이 기본이다"
> **사실**: JDK 9~26은 서버급 기계에서만 G1이에요. CPU 1개 또는 메모리 1,792 MB 미만이면 Serial이에요(실측). JDK 27의 JEP 523부터 모든 환경에서 G1이에요.

> [!bug] 🙅 흔한 오해: "GC 스레드는 많을수록 좋다"
> **사실**: 나눌 수 없는 일(긴 연결 리스트)은 안 빨라지고(실측 1.26배), 스레드 하나짜리 Parallel은 Serial보다 느렸어요. CPU보다 GC 스레드가 많으면 서로 기다리기만 해요. 같은 기계에 JVM을 여러 개 띄운다면 JVM마다 `ParallelGCThreads`를 줄이는 게 나아요.

### 🏭 20년차 실무 노트

- **GC 로그 첫 줄을 확인하세요.** `-Xlog:gc`의 `Using G1` / `Using Serial`이 실제 GC예요. 작은 컨테이너(CPU 1개, 메모리 1 GB 등)로 옮긴 뒤 멈춤이 길어졌다면, GC가 조용히 Serial로 바뀐 게 아닌지부터 보세요. 필요하면 GC를 명시하세요.
- **배치·분석 작업에는 Parallel이 여전히 좋은 선택이에요.** 응답 시간이 아니라 "전체 작업이 몇 분 걸리나"가 중요하면, 동시 GC의 장벽·동시 스레드 비용(16-05)을 내지 않는 Parallel이 끝까지 빠를 때가 많아요. 대신 전체 GC 한 번이 힙 크기에 비례해 길다는 것을 감수해야 해요.
- **CLI 도구·짧게 사는 JVM에는 Serial.** 몇 초 돌고 끝나는 빌드 도구, 배치 스크립트, 서버리스 함수는 GC 자료구조 초기화와 스레드 생성 비용도 아까워요. Serial의 부가 메모리는 0.3 MiB였어요(G1 38.3 MiB).

> [!danger] 🔥 실무 사고 — 컨테이너로 옮기자 결제 API가 1초씩 멈췄어요
> **증상**: VM에서 잘 돌던 결제 API(힙 1.2 GB)를 쿠버네티스로 옮기면서 파드당 CPU 1개, 메모리 1.5 GB로 잡았어요. 평소 응답은 괜찮았는데, 몇 분에 한 번 응답이 1초 가까이 끊겼어요. VM 시절 GC 로그에는 수십 ms짜리 G1 멈춤만 있었어요.
> **원인**: JVM 옵션에 GC를 명시하지 않았어요. CPU 1개·메모리 1.5 GB는 서버급이 아니라서 JDK가 **Serial**을 골랐어요. 늙은 세대가 차면 GC 스레드 하나가 1 GB 가까운 힙을 혼자 마크-컴팩트했고, 그게 1초였어요. 로그 첫 줄에 `Using Serial`이 있었지만 아무도 보지 않았어요.
> **해결**: 파드 CPU를 2개로 올리고 `-XX:+UseG1GC`를 명시했어요. 배포 점검 목록에 "GC 로그 첫 줄의 GC 이름 확인"을 넣었어요.
> **교훈**: 기본값은 **기계를 보고** 정해져요. 기계(컨테이너)가 바뀌면 기본 GC도 바뀔 수 있어요. 중요한 서비스라면 GC와 힙 크기를 명시하고, 실제로 무엇이 골라졌는지 로그로 확인하세요(JDK 27부터는 이 함정 자체가 사라졌어요).

### 🎤 면접 포인트

> [!question]- Q. Serial GC와 Parallel GC의 차이는 무엇이고, 각각 언제 쓰나요?
> **답변 뼈대**: 둘 다 젊은 세대는 복사, 늙은 세대는 마크-컴팩트로 처리하는 세대별 GC이고, 모든 작업을 애플리케이션을 멈춘 상태에서 합니다. Serial은 GC 스레드 하나로, Parallel은 여러 GC 스레드로 작업을 나눠 처리합니다. Parallel은 GC에 쓰는 시간 비율(기본 1%)을 목표로 세대 크기를 자동 조절하는 처리량 지향 GC여서 배치 작업처럼 전체 처리 시간이 중요한 곳에 맞습니다. Serial은 부가 메모리가 가장 작고 CPU 하나에서는 가장 효율적이어서 작은 컨테이너, CLI 도구, 한 서버에 JVM이 많은 환경에 맞습니다. 다만 둘 다 힙이 크면 전체 GC 멈춤이 길어지므로 응답 시간이 중요한 서비스에는 G1이나 ZGC를 씁니다.
> **꼬리 질문** → "옵션 없이 띄우면 어떤 GC가 쓰이나요?" → JDK 9~26은 CPU 2개 이상, 메모리 약 1.8 GB 이상인 서버급 기계면 G1, 아니면 Serial입니다. 그래서 작은 컨테이너에서는 Serial이 될 수 있고, JDK 27부터는 모든 환경에서 G1입니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18 x86_64, CPU 2개(코어당 스레드 1)): `SerialParallel.java`(① `ActiveProcessorCount=1` → Serial, 2 → G1, 2 + `NeverActAsServerClassMachine` → Serial, ② `ParallelGCThreads` 1·2·4·8·8·13·23·43, ③ 배열: Serial 135.5 · Parallel(1) 206.8 · Parallel(2) 99.8 ms, 연결 리스트: 119.4 · 202.9 · 161.0 ms, ④ Eden 24 → 263 MiB(기본) · 24 → 11 → 326 MiB(`MaxGCPauseMillis=5`) · 24 MiB 고정(자동 조절 끔, 젊은 GC 131번), ⑤ NMT GC committed Serial 0.3 · Parallel 22.4 · G1 38.3 · ZGC 0.3 · Shenandoah 4.7 MiB), `-XX:+PrintFlagsFinal`(Parallel `GCTimeRatio=99`·`MaxGCPauseMillis` 미지정, G1 `GCTimeRatio=12`·`MaxGCPauseMillis=200`, `ActiveProcessorCount=12/40`에서 G1 `ParallelGCThreads` 10/28·`ConcGCThreads` 3/7), 퀴즈 2(세 번)
- ⚙️ HotSpot 소스(jdk25u): `runtime/os.cpp`(`is_server_class_machine`: 2 CPU, 2 GB − 256 MB), `cpu/x86/vm_version_x86.hpp`(`logical_processor_count` = 코어당 스레드 수), `gc/shared/gcConfig.cpp`(`select_gc_ergonomically`), `gc/shared/workerPolicy.cpp`(`nof_parallel_worker_threads(5, den, 8)`)
- JEP 248(G1 기본), JEP 366(ParallelScavenge + SerialOld 조합 폐기), JEP 523(JDK 27, 모든 환경에서 G1 기본)
- R. Jones, A. Hosking, E. Moss, *The Garbage Collection Handbook* (2판, 2023) 14장(병렬 GC)
