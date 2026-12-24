---
id: "16-10"
title: Shenandoah·Epsilon과 GC 선택 가이드
part: "[[16-00_메모리와_GC_지도]]"
level: 3
since: "11"
checked_jdk: 25
status: review
prereq: ["[[16-09_ZGC]]", "[[16-08_G1_GC]]", "[[16-06_Serial·Parallel_GC]]"]
aliases: [Shenandoah, 셰넌도어, UseShenandoahGC, 읽기 참조 장벽, load reference barrier, LRB, Brooks pointer, 브룩스 포인터, 퇴화 GC, Degenerated GC, pacing, 할당 속도 조절, Generational Shenandoah, Epsilon, Epsilon GC, UseEpsilonGC, no-op GC, GC 선택, GC 고르기, 어떤 GC를 써야 하나]
tags: [java/gc, level/3, interview]
---

# 16-10. Shenandoah·Epsilon과 GC 선택 가이드

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(16-06\~16-09) Serial·Parallel·CMS·G1·ZGC를 봤어요. 남은 HotSpot GC가 둘 있어요. ZGC와 같은 "동시 압축"을 다른 방법으로 이룬 **Shenandoah**, 그리고 아무것도 치우지 않는 **Epsilon**이에요.
> **이 노트**에서는 둘을 실측으로 보고, 마지막으로 같은 일을 여섯 GC로 돌려 **무엇을 기준으로 고를지** 정리해요. Shenandoah는 멈춤이 0.01\~0.07 ms이면서 ZGC와 달리 **압축 참조를 써서** 객체가 24바이트 그대로였어요. Epsilon은 쓰레기 2 GiB를 할당하는 데 G1보다 **오히려 느렸는데**(905 vs 542 ms), 메모리를 미리 만져 두자(`AlwaysPreTouch`) 250 ms가 됐어요. 그리고 CPU 2개짜리 기계에서 같은 서비스를 돌리자 처리량은 Parallel이 1등(238백만 요청), 멈춤은 ZGC가 1등(최대 0.03 ms)이었지만 ZGC는 할당 지연 112번, Shenandoah는 할당 속도 조절로 6초 중 4.8초를 기다리며 처리량이 G1의 1/4로 떨어졌어요. **동시 GC는 남는 CPU가 있어야 해요.**
> **다음**은 GC를 고르는 일에서 GC와 "협상"하는 도구, 참조의 네 가지 강도예요: [[16-11_참조의_4가지_강도|16-11 참조의 4가지 강도]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **Shenandoah는 읽기 장벽과 객체 헤더의 전달 정보로 표시·옮기기·참조 고치기를 모두 프로그램과 동시에 하는 GC이고, Epsilon은 할당만 하고 절대 치우지 않는 GC예요. GC는 "처리량 · 멈춤 · 메모리" 셋 중 무엇을 가장 아낄지로 고르고, 동시 GC를 고른다면 남는 CPU와 메모리를 함께 준비해야 해요.**

> [!tip] 🏭 자바 공장 비유 — 세 가지 정리 계약
> GC를 고르는 건 정리 업체와 계약하는 일과 같아요.
> - **"한 번에 몰아서, 대신 빨리"**(Serial·Parallel): 공장을 잠깐씩 세우지만, 세운 동안 정리반 전원이 달려들어 끝내요. 전체 생산량은 가장 많아요.
> - **"공장은 거의 안 세우게"**(ZGC·Shenandoah): 정리반이 공장 가동 중에 옆에서 계속 정리해요. 공장이 서는 일은 거의 없지만, 정리반도 작업장 공간(CPU)과 여유 창고(메모리)를 써요. 작업장이 좁으면 정리반이 "물건 들여오는 속도를 줄여 주세요"라고 직원들을 붙잡아요(할당 지연, 속도 조절).
> - **"그 중간"**(G1): 공장을 짧게 세우되 목표 시간을 지켜요. 대부분의 공장에 무난해요.
> - **"정리 안 함"**(Epsilon): 창고가 차면 공장 문을 닫아요. 하루짜리 행사장처럼 끝나면 통째로 버릴 곳에만 써요.
>
> **비유가 깨지는 지점**: 진짜 정리 업체는 계약서만 바꾸면 되지만, JVM의 GC는 **기계에 따라** 성적이 크게 달라요. 같은 GC라도 CPU가 2개냐 32개냐, 메모리 여유가 있냐에 따라 1등과 꼴찌가 바뀌어요(5절 실측). 그래서 "가장 좋은 GC"는 없고, "이 기계와 이 목표에 맞는 GC"만 있어요.

## 2. Shenandoah — 동시 압축의 또 다른 길

Shenandoah는 Red Hat이 만든 GC예요. JDK 12에 실험 기능(JEP 189), 15에 정식 기능(JEP 379)이 됐어요. 목표는 ZGC와 같아요. **표시, 옮기기, 참조 고치기를 모두 프로그램과 동시에.** 실습 ①은 첫 주기를 꺼냈어요(살아 있는 약 100 MiB, 힙 1 GiB).

```text
Pause Init Mark (unload classes) 0.009ms          ← 멈춤 ①
Concurrent marking (unload classes) 31.929ms
Pause Final Mark (unload classes) 0.065ms         ← 멈춤 ②
Concurrent evacuation 9.720ms                     ← 옮기기: 동시
Pause Init Update Refs 0.001ms                    ← 멈춤 ③
Concurrent update references 11.178ms             ← 참조 고치기: 동시
Pause Final Update Refs 0.041ms                   ← 멈춤 ④
```

멈춤 네 번이 모두 0.1 ms 아래였어요. ZGC와 다른 점은 두 가지예요.

| | ZGC | Shenandoah |
|---|---|---|
| 옮긴 객체의 새 주소 | **참조**에 색 비트 + 페이지 밖 전달 표 | **옛 객체의 헤더**(마크 워드)에 전달 주소 |
| 압축 참조(4바이트) | 못 씀 | **씀** |
| 옛 참조 고치기 | 읽힐 때 + 다음 표시 때 | 읽힐 때 + 별도 동시 단계(Update References) |

Shenandoah의 읽기 장벽(LRB, load reference barrier)은 "읽은 객체가 지금 옮기는 중인 영역에 있나?"를 보고, 그렇다면 헤더의 전달 주소를 따라가거나 직접 복사해요. 참조 자체에 색을 칠하지 않으니 압축 참조를 쓸 수 있어요. 실습 ②에서 같은 데이터의 크기를 쟀어요.

```text
G1          Object[1,000만] 39.1 MiB · 객체 하나당 24.0 바이트 · UseCompressedOops=true
Shenandoah  Object[1,000만] 38.3 MiB · 객체 하나당 24.3 바이트 · UseCompressedOops=true
ZGC         Object[1,000만] 76.0 MiB · 객체 하나당 32.5 바이트 · UseCompressedOops=false
```

**핵심 정리** — Shenandoah는 읽기 장벽과 객체 헤더의 전달 주소로 옮기기와 참조 고치기까지 동시에 해요. 실측으로 멈춤 네 번이 모두 0.1 ms 아래였고, ZGC와 달리 압축 참조를 써서 객체가 24바이트 그대로였어요.

## 3. Shenandoah가 따라잡지 못할 때 — 속도 조절과 퇴화 GC

동시 GC는 할당과 경주해요(16-07). Shenandoah는 지는 순간을 세 단계로 대비해요.

1. **할당 속도 조절**(pacing): 동시 GC가 뒤처질 것 같으면, 할당하는 스레드를 조금씩 **기다리게** 해서 할당 속도를 GC 속도에 맞춰요(`ShenandoahPacing`, 기본 켜짐). 멈춤 로그에는 안 보이고 `-Xlog:gc+stats`의 `Pacing`에 누적돼요.
2. **퇴화 GC**(Degenerated GC): 그래도 힙이 차면, 진행 중이던 주기를 **멈춘 채(STW) 마저** 끝내요. 처음부터 다시 하지 않으니 전체 GC보다 짧아요.
3. **전체 GC**: 퇴화 GC로도 안 되면 힙 전체를 압축해요.

실습 ③은 살아 있는 약 100 MiB를 계속 바꾸며 쓰레기를 4초 만들었어요.

```text
힙 200m → 퇴화 GC 8번(가장 긴 것 12.5 ms) · 전체 GC 0번 · 처리  35,823회
힙 256m → 퇴화 GC 7번(가장 긴 것 10.4 ms) · 전체 GC 0번 · 처리  52,020회
힙 1g   → 퇴화 GC 0번                    · 전체 GC 0번 · 처리 113,549회
```

힙이 빠듯하면 퇴화 GC로 10 ms대 멈춤이 생기고, 처리량이 1/3로 줄었어요. 힙을 넉넉히 주자 둘 다 사라졌어요. 동시 GC의 연료는 여유 메모리예요.

**핵심 정리** — Shenandoah는 뒤처지면 ① 할당 속도 조절(스레드를 기다리게) → ② 퇴화 GC(멈춘 채 마저) → ③ 전체 GC로 물러나요. 실측으로 힙 200 MiB에서 퇴화 GC 8번, 1 GiB에서 0번이었어요.

## 4. Epsilon — 치우지 않는 GC

Epsilon(JDK 11, JEP 318, 지금도 실험 기능)은 **할당만 하고 아무것도 회수하지 않는** GC예요. 힙이 차면 그냥 `OutOfMemoryError`로 끝나요. 실습 ④는 쓰레기 2 GiB를 할당했어요.

```text
Epsilon -Xmx3g                   → 2 GiB 할당 905 ms
G1      -Xmx3g                   → 2 GiB 할당 542 ms
Epsilon -Xmx3g + AlwaysPreTouch  → 2 GiB 할당 250 ms
Epsilon -Xmx1g                   → Terminating due to java.lang.OutOfMemoryError: Java heap space
```

GC를 아예 안 하는 Epsilon이 G1보다 **느렸어요**. Epsilon은 2 GiB를 처음부터 끝까지 새 메모리에 써 나가요. OS는 처음 만지는 메모리 페이지마다 실제 메모리를 붙여 주느라(페이지 폴트) 시간을 쓰고, 캐시도 계속 새 주소로 바뀌어요. G1은 같은 Eden 리전 몇 개를 계속 재사용하니 이미 붙은 메모리와 따뜻한 캐시를 써요. 시작할 때 힙 전체를 미리 만져 두면(`-XX:+AlwaysPreTouch`) 250 ms로, 그때서야 가장 빨랐어요. "치우지 않으면 빠르다"보다 "**메모리를 다시 쓰는 것**이 빠르다"가 정확해요.

Epsilon이 쓸모 있는 곳은 JEP 318이 꼽은 대로예요. ① 성능 시험에서 GC의 영향을 빼고 싶을 때, ② "이 코드는 할당을 안 한다"를 확인하는 시험(할당하면 금방 OOM), ③ 힙보다 적게 할당하고 끝나는 아주 짧은 작업, ④ GC 장벽 비용까지 없애고 싶은 측정(16-05의 기준선으로 썼어요).

**핵심 정리** — Epsilon은 할당만 하고 회수하지 않아 힙이 차면 OOM으로 끝나요. 실측으로 G1보다 느렸는데(905 vs 542 ms) 새 메모리를 계속 만지는 비용 때문이었고, 미리 만져 두자 250 ms였어요. 시험·측정·초단기 작업용이에요.

## 5. 같은 일, 여섯 GC — 무엇을 아낄 것인가

실습 ⑤는 "살아 있는 약 300 MiB(매 반복 일부 교체) + 요청마다 생기는 쓰레기"를 6초 동안 여섯 GC로 돌렸어요. `-Xms1g -Xmx1g`, CPU **2개**인 기계예요(3번 중 처리량이 가운데인 실행).

| GC | 처리(백만 요청) | 프로세스 CPU | 멈춤 수 | 멈춤 가운데 | 가장 긴 멈춤 | 지연·퇴화 | 속도 조절 | 최대 RSS |
|---|---|---|---|---|---|---|---|---|
| Serial | 159.5 | 6.00 s | 51 | 53.05 ms | 276.60 ms | 0 | — | 860 MiB |
| **Parallel** | **238.2** | 7.39 s | 83 | 17.58 ms | 319.33 ms | 0 | — | 971 MiB |
| G1 | 172.1 | 8.98 s | 31 | 54.03 ms | 89.08 ms | 0 | — | 1,068 MiB |
| **ZGC** | 100.7 | 9.50 s | 123 | 0.01 ms | **0.03 ms** | **112** | — | 1,213 MiB |
| Shenandoah | 39.0 | 7.13 s | 45 | 0.07 ms | 0.30 ms | 3 | **4.8 s** | 1,088 MiB |
| Shenandoah 세대 | 70.3 | 7.54 s | 97 | 0.05 ms | 539.60 ms | 13 | 3.5 s | 1,172 MiB |

읽는 법이 중요해요.

- **처리량**은 Parallel이 1등(238.2)이었어요. 장벽이 가볍고 동시 GC 스레드가 없으니까요. 대신 가장 긴 멈춤이 319 ms였어요.
- **멈춤**은 ZGC가 1등(가장 긴 것 0.03 ms)이었어요. 하지만 할당 지연이 112번(가장 긴 것 435 ms) 있었고, 처리량은 G1의 60%였어요.
- **Shenandoah**는 멈춤은 짧았지만, 6초 중 **4.8초**를 할당 속도 조절로 기다려서 처리량이 G1의 1/4이었어요.
- **G1**은 어느 하나도 1등이 아니지만 어느 하나도 크게 지지 않았어요. 기본 GC인 이유예요.

이 결과는 **CPU 2개**라는 조건이 크게 좌우했어요. 동시 GC는 프로그램이 도는 동안 **남는 CPU**로 일하는데, CPU 2개에서 동시 GC 스레드는 1개(`Concurrent Workers: 1`)였고 그나마 프로그램과 CPU를 나눠 썼어요. 결국 따라잡지 못해 할당 지연·속도 조절로 프로그램을 붙잡았어요. CPU가 넉넉한 서버라면 ZGC·Shenandoah의 처리량 손해는 훨씬 작아요. 그래서 GC 비교 기사의 숫자는 **그 기계에서만** 맞아요. 자기 환경에서 재 보세요.

빈 프로그램을 띄우는 비용(실습 ⑥)은 거의 같았어요. Serial·Parallel·G1·Epsilon 28\~31 ms·39\~40 MiB, Shenandoah 34 ms·42 MiB, ZGC 49 ms·42 MiB였어요.

**핵심 정리** — CPU 2개 기계에서 같은 일을 돌리자 처리량은 Parallel(238), 멈춤은 ZGC(0.03 ms)가 1등이었지만, 동시 GC들은 남는 CPU가 없어 할당 지연(ZGC 112번)과 속도 조절(Shenandoah 4.8 s)로 처리량을 잃었어요. G1은 모두에서 중간이었어요.

## 6. GC 선택 가이드

지금까지의 실측을 바탕으로 한 출발점이에요. 마지막 판단은 늘 **자기 환경의 측정**이에요.

| 상황 | 출발점 | 근거(실측) |
|---|---|---|
| 잘 모르겠다 / 일반 웹 서비스 | **G1**(기본) | 모든 지표에서 중간, 멈춤 목표 조절 가능(16-08) |
| 배치·분석, 전체 처리 시간이 중요 | **Parallel** | 처리량 1등(238 vs G1 172), 멈춤 길이는 감수 |
| 멈춤이 최우선(거래·게임·실시간 API), CPU·메모리 여유 있음 | **ZGC** | 최대 멈춤 0.02~0.03 ms, 살아 있는 양과 무관(16-09) |
| 멈춤이 최우선인데 참조가 많고 메모리가 빠듯 | **Shenandoah**(배포판 확인) | 압축 참조 사용(24 B), 멈춤 0.1 ms 아래 |
| CPU 1개·메모리 1~2 GB 컨테이너, CLI 도구 | **Serial** | 부가 메모리 0.3 MiB(16-06), CPU 하나에서 효율 |
| 성능 측정 기준선, 할당 없음 검증, 초단기 작업 | **Epsilon** | 장벽·GC 없음, 힙이 차면 OOM |

그리고 GC를 바꾸기 전에 확인할 것들이에요.

1. **GC 로그 첫 줄로 지금 무엇을 쓰는지**(16-06: 작은 컨테이너는 Serial일 수 있어요).
2. **목표를 숫자로**: "p99 응답 50 ms", "배치 30분 안에" 같은 목표 없이 GC를 바꾸면 비교할 수 없어요(16-17).
3. **살아 있는 양을 줄일 수 있는지**: 어떤 GC든 살아 있는 양이 비용이에요(16-03). 옵션보다 효과가 커요.
4. **여유를 줄 수 있는지**: 동시 GC는 남는 CPU와 메모리가 연료예요.

JDK 27(JEP 523)부터는 옵션이 없으면 어떤 기계에서든 G1이에요.

**핵심 정리** — 기본은 G1, 처리량이면 Parallel, 멈춤이면 ZGC(메모리 빠듯하면 Shenandoah), 작은 환경이면 Serial, 측정·시험이면 Epsilon이에요. 고르기 전에 목표를 숫자로 정하고, 살아 있는 양과 여유 자원부터 보세요.

> [!example]- 🔮 예측해 보기: CPU 2개짜리 컨테이너의 API 서버에서 G1의 가장 긴 멈춤이 90 ms라 ZGC로 바꿨어요. 멈춤 그래프는 0.03 ms로 평평해졌는데, 오히려 p99 응답 시간이 나빠졌어요. 왜 그럴까요? (클릭해서 정답 확인)
> **정답**: 동시 GC는 프로그램과 **같은 CPU**를 나눠 써요. CPU 2개에서는 GC가 할당을 따라잡지 못해 **할당 지연**(Allocation Stall)으로 요청 스레드를 붙잡았어요. 실측(같은 조건)에서 ZGC는 할당 지연 112번(가장 긴 것 435 ms), 처리량은 G1의 60%였어요. 멈춤 로그만 보면 좋아진 것처럼 보이지만, 지연은 `Allocation Stall`로 따로 찍혀요.
> **흔한 오답**: "ZGC 멈춤이 짧으니 응답도 빨라야 한다" — 프로그램을 느리게 하는 길은 멈춤만이 아니에요. 속도 조절(Shenandoah)과 할당 지연(ZGC)도 프로그램 스레드를 세워요.
> **더 생각해 보기**: 그럼 이 서버에는? → CPU를 늘릴 수 있으면 ZGC를 유지하며 CPU를 늘리고, 그럴 수 없으면 G1의 `MaxGCPauseMillis`를 낮추는 쪽이 나을 수 있어요(16-08: 목표 10 ms에서 처리량 −23%).

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. Shenandoah: 읽기 장벽(LRB) + 헤더의 전달 주소 → 표시·옮기기·참조 고치기 모두 동시, 멈춤 4번 < 0.1 ms
> 2. ZGC와 달리 압축 참조 사용(24 B vs 32.5 B) · JDK 12 실험 → 15 정식 · 세대 모드 24 실험 → 25 정식
> 3. Shenandoah가 뒤처지면: 할당 속도 조절 → 퇴화 GC(STW로 마저) → 전체 GC
> 4. Epsilon: 회수 안 함 → 힙이 차면 OOM. 새 메모리를 계속 만지는 비용이 있어 G1보다 느릴 수도(905 vs 542 ms)
> 5. CPU 2개 실측: 처리량 Parallel, 멈춤 ZGC, 균형 G1 — 동시 GC는 남는 CPU가 없으면 지연·속도 조절로 처리량 손실
> 6. 고르기: 기본 G1 · 처리량 Parallel · 멈춤 ZGC/Shenandoah · 작으면 Serial · 측정 Epsilon → 목표를 숫자로, 자기 환경에서 측정

## 8. ✅ 스스로 설명해 보기

- [ ] Shenandoah와 ZGC가 "옮긴 객체의 새 주소"를 다루는 방식의 차이를 말할 수 있다
- [ ] Shenandoah의 속도 조절과 퇴화 GC가 무엇인지 설명할 수 있다
- [ ] Epsilon이 쓸모 있는 경우와, Epsilon이 G1보다 느릴 수 있는 이유를 말할 수 있다
- [ ] 동시 GC가 CPU가 적은 환경에서 불리한 이유를 설명할 수 있다
- [ ] 주어진 상황(배치, 실시간 API, 작은 컨테이너)에 맞는 GC를 근거와 함께 고를 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. Shenandoah는 압축 참조를 쓸 수 있어 같은 데이터에서 ZGC보다 힙을 덜 쓸 수 있다
> B. Epsilon은 GC를 하지 않으므로 어떤 프로그램에서든 다른 GC보다 빠르다
> C. Shenandoah의 할당 속도 조절은 멈춤 로그에 Pause로 기록된다
> D. CPU가 적은 환경에서는 동시 GC가 할당을 따라잡지 못해 처리량이 크게 줄 수 있다
> E. Parallel GC는 처리량이 높은 대신 한 번의 멈춤이 길 수 있다
> **정답**: A, D, E
> **해설**: Epsilon은 새 메모리를 계속 만지는 비용 때문에 G1보다 느렸어요(B, 905 vs 542 ms). 속도 조절은 할당하는 스레드를 기다리게 하는 것이라 멈춤이 아니라 `gc+stats`의 `Pacing`에 쌓여요(C, 실측 4.8 s).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> JDK 25, CPU 2개 이상·메모리 2 GB 이상인 기계에서 GC 옵션 조합을 줬을 때 JVM의 반응이에요.
> ```java
> import java.nio.file.*;
> import java.util.*;
>
> public class Quiz {
>     public static void main(String[] args) throws Exception {
>         String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
>         String[][] cases = {
>             { "-XX:+UseZGC", "-XX:+UseG1GC" },
>             { "-XX:-UseG1GC" },
>             { "-XX:+UseEpsilonGC" },
>             { "-XX:+UseShenandoahGC", "-XX:ShenandoahGCMode=generational" },
>         };
>         for (String[] c : cases) {
>             List<String> cmd = new ArrayList<>(List.of(java)); cmd.addAll(List.of(c)); cmd.addAll(List.of("-Xlog:gc", "-version"));
>             Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
>             List<String> out = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked up")).toList();
>             int code = p.waitFor();
>             String first = out.stream().filter(l -> l.contains("Using ") || l.contains("selected") || l.contains("experimental")).findFirst().orElse("?");
>             System.out.println((code == 0 ? "OK  " : "ERR ") + first.replaceAll("^\\[.*?\\]\\[.*?\\]\\[.*?\\] ", "").replace("Error: ", ""));
>         }
>     }
> }
> ```
> **정답**:
> ```text
> ERR Multiple garbage collectors selected
> ERR Garbage collector not selected (default collector explicitly disabled)
> ERR VM option 'UseEpsilonGC' is experimental and must be enabled via -XX:+UnlockExperimentalVMOptions.
> OK  Using Shenandoah
> ```
> **해설**: GC는 하나만 고를 수 있어요(첫째). 서버급 기계에서 기본 GC(G1)를 명시적으로 끄면, JVM은 다른 GC를 대신 고르지 않고 시작을 거부해요(둘째, `gcConfig.cpp`의 `is_no_gc_selected`). Epsilon은 실험 기능이라 `-XX:+UnlockExperimentalVMOptions`가 **먼저** 와야 해요(셋째). 세대별 Shenandoah는 JDK 25에서 정식 기능이라 잠금 해제 없이 돼요(넷째, JEP 521). 세 번 실행해 모두 같았어요. CPU 1개 기계라면 둘째 줄은 `OK  Using Serial`이 돼요(기본이 Serial이라 G1을 꺼도 상관없으니까요).

> [!success] ➡️ 다음 노트
> [[16-11_참조의_4가지_강도|16-11 참조의 4가지 강도]] — GC를 고르는 것 말고, 코드에서 GC와 "이 객체는 메모리가 부족하면 치워도 돼"라고 협상하는 방법이 있어요. Strong·Soft·Weak·Phantom 참조와 ReferenceQueue를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(브룩스 포인터에서 LRB로, Shenandoah의 동작 방식과 휴리스틱, Epsilon의 할당, 측정할 때 주의할 점) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/16-10/` (`GcChoice.java` — ① Shenandoah 한 주기, ② 압축 참조, ③ 퇴화 GC, ④ Epsilon, ⑤ 같은 일 여섯 GC, ⑥ 시작 비용, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/16-10
> javac -d out GcChoice.java && java -Dstdout.encoding=UTF-8 -cp out GcChoice
> java -XX:+UseShenandoahGC -Xmx1g -Xlog:gc+stats -Dstdout.encoding=UTF-8 -cp out GcChoice service | grep -E "Pacing|^[0-9]"
> javac -d quiz/out quiz/Quiz.java && java -cp quiz/out Quiz
> ```
> **변형 과제**
> 1. ⑤를 `-XX:ActiveProcessorCount=1`로 돌려 보세요. 동시 GC들의 처리량이 더 떨어지나요? Serial은 어떤가요?
> 2. ⑤의 Shenandoah에 `-XX:-ShenandoahPacing`을 줘 보세요. 처리량은 늘지만 무엇이 대신 늘어나나요?
> 3. ④의 Epsilon을 `-Xmx3g -Xms128m`(늘어나는 힙)로 돌려 보세요. 로그의 "Consider setting -Xms equal to -Xmx" 경고가 무슨 뜻인지 생각해 보세요.

### 🔬 내부 동작

#### 브룩스 포인터에서 LRB로

초기 Shenandoah(JDK 12)는 모든 객체 앞에 **브룩스 포인터**(Brooks pointer)라는 한 워드를 더 붙여, 평소엔 자기 자신을, 옮긴 뒤엔 새 사본을 가리키게 했어요. 모든 읽기·쓰기가 이 포인터를 거쳐야 해서 장벽이 많고 객체도 컸어요. JDK 13에서 장벽을 **LRB**(load reference barrier, "읽어 온 참조"에만 붙는 장벽)로 바꾸고, 전달 주소를 따로 두지 않고 옮긴 옛 객체의 **마크 워드**에 적도록 바꿔 그 추가 워드를 없앴어요. 실측 객체 크기가 G1과 같은 24바이트였던 이유예요. 16-05의 자기 전달 비트, 16-03의 전체 GC 전달 주소와 같은 자리를 쓰는 셈이에요.

#### 모드와 휴리스틱

- **모드**(`-XX:ShenandoahGCMode`): `satb`(기본, 세대 없음), `generational`(25 정식), `passive`(동시 단계 없이 퇴화·전체 GC만 — 장벽 비용을 재는 진단용). JDK 25에서 옛 `iu` 모드는 `Unknown -XX:ShenandoahGCMode option`으로 거부됐어요(실측).
- **휴리스틱**(`-XX:ShenandoahGCHeuristics`): `adaptive`(기본, 할당 속도와 지난 주기를 보고 시작 시점 결정), `static`(빈 공간 문턱), `compact`(자주 돌려 메모리 최소화), `aggressive`(계속 돌림 — 시험용). 로그 첫머리의 `Trigger: Learning 1 of 5`는 adaptive가 처음 다섯 주기 동안 학습한다는 뜻이에요.
- 세대 모드를 켜면 `Heuristics ergonomically sets -XX:GCTimeRatio=70`처럼 몇 가지 옵션을 스스로 조정해요(실측 로그).

#### Epsilon의 할당

Epsilon은 TLAB(15-15)과 힙 전체에 대한 포인터 밀기만 해요. 장벽도 없어요(16-05 기준선 0.37 ns). 힙이 늘어나도록 설정하면(`-Xms` < `-Xmx`) 그때그때 메모리를 더 붙이는 비용이 생겨서, 시작할 때 "-Xms를 -Xmx와 같게 하라"고 권해요. 그래도 처음 만지는 페이지 비용은 남아서, 실측에서 `AlwaysPreTouch`가 905 → 250 ms의 차이를 만들었어요.

#### 측정할 때 주의할 점

- **기계가 결과를 바꿔요.** CPU 수, 메모리 여유, 컨테이너 제한이 동시 GC의 성적을 크게 바꿔요(5절).
- **멈춤만 보지 마세요.** ZGC의 할당 지연(`Allocation Stall`), Shenandoah의 속도 조절(`gc+stats`의 `Pacing`), 퇴화 GC를 함께 보세요. 프로그램 관점의 지표(처리량, 응답 시간 분포)가 결국 기준이에요.
- **시작 구간을 따로 보세요.** 큰 구조를 막 만드는 구간에서 동시 GC가 가장 고생해요(16-09 실측: 최대 431 ms 할당 지연, 이 노트: 세대별 Shenandoah 퇴화 GC 534 ms가 시작 직후에 났어요).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 11 | Epsilon(실험) | JEP 318 |
| 12 | Shenandoah(실험) | JEP 189 |
| 13 | Shenandoah LRB, 브룩스 포인터 제거 | |
| 15 | Shenandoah 정식 | JEP 379 |
| 24 | 세대별 Shenandoah(실험) | JEP 404 |
| 25 | 세대별 Shenandoah 정식 | JEP 521 |
| 27 | 모든 환경에서 G1이 기본 | JEP 523 |
| 28 (2027-03 예정) | Shenandoah의 기본 모드가 세대별(`generational`)로 바뀜. 세대 없는 모드는 사용 중단 예고가 붙고, 나중에 없앨 계획이에요 | JEP 535 |

Shenandoah는 OpenJDK에 들어 있지만 **Oracle JDK 배포판에는 포함되지 않아요.** Red Hat, Eclipse Temurin, Amazon Corretto, Azul Zulu, 리눅스 배포판의 OpenJDK 등에는 들어 있으니, 쓰려면 배포판을 확인하세요(`java -XX:+UseShenandoahGC -version`).

### 🔁 다른 언어로 치면

- **Go**: GC 선택지가 하나뿐이고, 대신 `GOGC`(얼마나 자주)와 `GOMEMLIMIT`(메모리 상한)로 조절해요. "여러 GC 중 고르기"가 아니라 "한 GC의 손잡이 두 개"예요.
- **C#(.NET)**: 워크스테이션/서버 GC, 동시(백그라운드) 여부를 설정으로 골라요. 자바의 "GC 고르기"와 가장 비슷해요.
- **Python·Swift**: 참조 카운팅이 기본이라 GC 선택 개념이 거의 없어요. 파이썬은 `gc.disable()`로 순환 수거기를 꺼서 Epsilon 비슷한 효과를 내는 경우가 있어요(인스타그램의 사례가 유명해요).

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "멈춤이 짧은 GC가 응답 시간도 좋다"
> **사실**: 실측에서 ZGC는 멈춤이 0.03 ms였지만 할당 지연 112번, Shenandoah는 속도 조절로 6초 중 4.8초를 기다렸어요. CPU가 부족하면 동시 GC가 다른 방식으로 프로그램을 세워요.

> [!bug] 🙅 흔한 오해: "GC를 안 하는 Epsilon이 가장 빠르다"
> **사실**: 실측 Epsilon 905 ms vs G1 542 ms. 새 메모리를 계속 만지는 비용이 GC 비용보다 컸어요. 미리 만져 두면(250 ms) 가장 빨랐지만, 그건 힙이 할당량보다 클 때만 가능해요.

> [!bug] 🙅 흔한 오해: "벤치마크 기사에서 1등한 GC가 우리 서비스에도 1등이다"
> **사실**: CPU 수, 메모리, 살아 있는 양, 할당 속도가 다르면 순위가 바뀌어요. 이 노트의 순위도 CPU 2개짜리 기계의 순위예요. 자기 환경에서 자기 지표로 재세요.

### 🏭 20년차 실무 노트

- **GC를 바꾸는 순서**: ① 지금 GC와 목표를 숫자로 적기 → ② 살아 있는 양·할당 속도 줄이기(코드) → ③ 힙 크기 맞추기 → ④ 그래도 안 되면 GC 바꾸기 → ⑤ 같은 부하로 전후 비교. ④부터 시작하면 대개 ⑤에서 이유를 모른 채 되돌리게 돼요.
- **동시 GC를 쓰려면 CPU 여유를 숫자로.** 평소 CPU 사용률이 70%를 넘는 서비스라면 동시 GC가 쓸 CPU가 없어요. 컨테이너 CPU 제한(쿼터)에 걸리면 GC 스레드도 같이 멈춰요.
- **Epsilon은 운영보다 시험에.** "이 경로는 할당이 없어야 한다"는 성능 시험을 Epsilon + 작은 힙으로 돌리면, 할당이 생기는 순간 OOM으로 바로 드러나요.

> [!danger] 🔥 실무 사고 — GC를 바꾸자 처리량이 반으로 줄었어요
> **증상**: 정산 API 팀이 "최신 GC가 좋다"는 글을 보고 G1에서 Shenandoah로 바꿨어요. 멈춤 그래프는 깔끔해졌는데, 같은 시간에 처리하는 요청 수가 절반으로 줄고 CPU 사용률이 늘 100% 근처였어요. 파드는 CPU 2개였어요.
> **원인**: Shenandoah의 동시 GC 스레드가 프로그램과 CPU 2개를 나눠 쓰면서도 할당 속도를 따라잡지 못했고, 할당 속도 조절이 요청 스레드들을 계속 기다리게 했어요. `-Xlog:gc+stats`의 `Pacing` 누적 시간이 실행 시간과 비슷했어요. 멈춤 그래프만 본 탓에 몇 주 동안 원인을 못 찾았어요.
> **해결**: G1로 되돌리고 `MaxGCPauseMillis`를 100 ms로 맞춰 원래 문제였던 가끔의 200 ms 멈춤을 줄였어요. 멈춤이 정말 중요한 다른 서비스는 CPU를 4개로 늘린 뒤 ZGC로 옮겼어요.
> **교훈**: 동시 GC는 "멈춤을 CPU로 사는" 거래예요. 살 CPU가 없으면 다른 형태의 기다림으로 돌아와요. GC를 바꾸면 멈춤뿐 아니라 처리량·CPU·할당 지연을 함께 비교하세요.

### 🎤 면접 포인트

> [!question]- Q. 서비스에 맞는 GC를 어떻게 고르나요? ZGC와 Shenandoah의 차이는요?
> **답변 뼈대**: 먼저 목표를 정합니다. 배치처럼 전체 처리 시간이 중요하면 처리량이 높은 Parallel, 응답 시간 꼬리가 중요하면 ZGC나 Shenandoah, 특별한 요구가 없으면 균형 잡힌 기본값 G1, CPU 하나짜리 작은 컨테이너나 CLI 도구라면 Serial을 출발점으로 삼습니다. 동시 GC는 멈춤을 CPU와 메모리로 사는 방식이어서 여유 자원이 없으면 할당 지연이나 할당 속도 조절로 처리량이 크게 떨어질 수 있으므로, 반드시 같은 부하로 처리량, CPU, 응답 시간 분포를 함께 측정해 비교합니다. ZGC와 Shenandoah는 둘 다 표시와 재배치를 동시에 하지만, ZGC는 참조에 색 비트를 두는 컬러 포인터를 써서 압축 참조를 쓸 수 없고, Shenandoah는 옮긴 객체의 헤더에 전달 주소를 두는 방식이라 압축 참조를 쓸 수 있습니다.
> **꼬리 질문** → "Epsilon GC는 언제 쓰나요?" → 회수를 전혀 하지 않는 GC로, 성능 측정에서 GC 영향을 빼거나, 할당이 없어야 하는 코드를 검증하거나, 힙보다 적게 할당하고 끝나는 초단기 작업에 씁니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18 x86_64, CPU 2개): `GcChoice.java`(① Shenandoah 멈춤 0.009·0.065·0.001·0.041 ms, 동시 표시 31.9·대피 9.7·참조 갱신 11.2 ms, ② `Object[1,000만]` G1 39.1·Shenandoah 38.3·ZGC 76.0 MiB, 객체 24.0·24.3·32.5 B, ③ 힙 200m·256m·1g → 퇴화 GC 8·7·0번, ④ Epsilon 905 ms · G1 542 ms · Epsilon+AlwaysPreTouch 250 ms · Epsilon 1g OOM, ⑤ 여섯 GC 표(세대별 Shenandoah 가장 긴 멈춤은 시작 직후의 `Pause Degenerated GC (Young) (Outside of Cycle) 534.176ms`, ZGC 할당 지연 가장 긴 것 435.1 ms), ⑥ 시작 시간·RSS), JDK 25에서 `ShenandoahGCMode=iu` → `Unknown -XX:ShenandoahGCMode option`, 퀴즈 2(세 번)
- ⚙️ HotSpot 소스(jdk25u): `gc/shared/gcConfig.cpp`(`select_gc_ergonomically`, 기본 GC를 끈 경우의 오류)
- JEP 189(Shenandoah), JEP 318(Epsilon — 쓰임새 목록), JEP 379, JEP 404, JEP 521, JEP 523
- R. Kennke, "Shenandoah GC in JDK 13" 시리즈(LRB, 전달 포인터 제거) — Red Hat Developer 블로그
