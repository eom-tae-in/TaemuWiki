---
id: "16-07"
title: CMS — 사라진 GC에서 배우는 것
part: "[[16-00_메모리와_GC_지도]]"
level: 3
since: "1.4.1"
checked_jdk: 25
status: review
prereq: ["[[16-05_GC_핵심_메커니즘]]", "[[16-06_Serial·Parallel_GC]]", "[[16-03_GC_기본_알고리즘]]"]
aliases: [CMS, Concurrent Mark Sweep, CMS GC, UseConcMarkSweepGC, ParNew, concurrent mode failure, promotion failed, 승격 실패, 동시 모드 실패, CMSInitiatingOccupancyFraction, UseCMSInitiatingOccupancyOnly, JEP 291, JEP 363, 단편화, 옮기지 않는 GC]
tags: [java/gc, level/3, interview, history]
---

# 16-07. CMS — 사라진 GC에서 배우는 것

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(16-06) Serial·Parallel은 모든 일을 프로그램을 멈춘 채 했어요. 힙이 커지자 그 멈춤이 수 초가 됐고, "늙은 세대를 프로그램과 **동시에** 치우자"는 첫 시도가 CMS(Concurrent Mark Sweep)였어요. 10년 넘게 응답 시간이 중요한 서비스의 표준이었지만, 9에서 폐기 예고되고 14에서 사라졌어요.
> **이 노트**에서는 지금 JDK에서 CMS를 켜면 어떻게 되는지부터 봐요. JDK 21과 25는 **JVM이 아예 뜨지 않았어요.** 그리고 CMS가 왜 사라졌는지를 세 가지 실패로 재현했어요. ① 옮기지 않으니 생기는 **단편화** — 장난감 늙은 세대에서 쓸기만 하는 방식은 91.6% 찬 상태에서 큰 배열을 못 넣었고, 압축하는 방식은 99.4%까지 버텼어요. ② 동시 주기가 늦으면 생기는 **concurrent mode failure** — 계산으로 시작 문턱 92%가 왜 위험했는지 봐요. ③ 실패하면 **스레드 하나짜리 전체 GC**로 물러났다는 것. 마지막으로 오늘의 G1이 같은 압박에서 어떻게 버티는지(병렬 전체 GC 17.8 ms) 쟀어요.
> **다음**은 CMS의 교훈을 바탕으로 만든, 지금의 기본 GC예요: [[16-08_G1_GC|16-08 G1 GC]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **CMS는 늙은 세대를 프로그램과 동시에 표시하고 쓸어서 멈춤을 줄인 첫 HotSpot GC였지만, 객체를 옮기지 않아 단편화가 쌓였고, 동시 주기가 늦거나 자리가 없으면 스레드 하나짜리 전체 GC로 물러나 오히려 가장 긴 멈춤을 만들었어요. 그 교훈이 G1과 ZGC로 이어졌어요.**

> [!tip] 🏭 자바 공장 비유 — 공장을 돌리면서 장기 창고를 쓸기만 하는 정리반
> Parallel 정리반은 장기 창고를 정리할 때마다 공장을 세웠어요. CMS 정리반은 공장을 세우지 않고, 직원들이 일하는 사이사이 장기 창고를 돌며 안 쓰는 물건을 치우고 그 자리를 **빈자리 명부**에 적어요(동시 쓸기). 공장은 거의 안 멈춰요. 그런데 물건을 **옮기지는 않아요**. 몇 주가 지나면 창고 곳곳에 작은 빈자리만 남고, 큰 기계가 들어오면 놓을 자리가 없어요. 정리반이 다 치우기 전에 창고가 차 버리기도 해요. 그럴 때마다 공장 전체를 세우고 **정리반원 한 명이** 창고 전체를 밀어 붙이는 대청소를 했어요. 평소엔 조용하다가 몇 주에 한 번 공장이 몇 초씩 서는 거예요.
>
> **비유가 깨지는 지점**: 실제 공장의 대청소는 예정된 일이지만, CMS의 대청소는 "자리가 없다"는 순간 **예고 없이** 일어나요. 그리고 언제 일어날지는 창고의 조각난 모양에 달려 있어서, 사용률 숫자만 보고는 예측하기 어려웠어요.

## 2. CMS가 하던 일

CMS는 늙은 세대 전용 수집기였고, 젊은 세대는 병렬 복사 수집기 **ParNew**가 맡았어요. 늙은 세대 한 주기는 이렇게 흘렀어요(JDK 13 소스의 `CollectorState`).

| 단계 | 멈춤? | 하는 일 |
|---|---|---|
| Initial Mark | **STW** | 루트와 젊은 세대에서 늙은 세대로 바로 닿는 객체만 표시 |
| Concurrent Mark | 동시 | 거기서 닿는 늙은 객체를 모두 표시(삼색, 16-05) |
| Precleaning · Abortable Preclean | 동시 | 표시 중 더러워진 카드를 미리 훑어 다음 멈춤을 줄임 |
| Remark (Final Marking) | **STW** | 표시 중 바뀐 참조(카드)를 마저 훑어 표시 완성 |
| Concurrent Sweep | 동시 | 표시 안 된 칸을 **빈 칸 목록**에 올림(옮기지 않음) |
| Reset | 동시 | 다음 주기 준비 |

표시 중 참조 변경은 **증분 갱신** 방식(16-05)으로 처리했어요. 쓰기 장벽이 카드를 더럽히면 Remark에서 그 카드들을 다시 훑었어요. 그래서 동시 표시 중에 참조가 많이 바뀌면 Remark가 길어졌어요. 늙은 세대는 압축하지 않고 **빈 칸 목록**(free list)으로 관리해서, 젊은 GC가 객체를 승격할 때마다 맞는 크기의 빈 칸을 찾아야 했어요. 포인터 밀기(15-15)보다 느려서 ParNew의 젊은 GC도 그만큼 길어졌어요.

**핵심 정리** — CMS는 늙은 세대를 Initial Mark(STW) → 동시 표시 → Remark(STW) → 동시 쓸기로 치웠고, 젊은 세대는 ParNew가 맡았어요. 표시 중 변경은 증분 갱신(카드 + Remark 재훑기)으로, 늙은 세대의 빈 칸은 옮기지 않고 목록으로 관리했어요.

## 3. 지금 JDK에서 CMS를 켜면

실습 ①은 JDK 25와 21에 `-XX:+UseConcMarkSweepGC`를 줬어요.

```text
JDK 25: Unrecognized VM option 'UseConcMarkSweepGC' / Error: Could not create the Java Virtual Machine.
JDK 21: Unrecognized VM option 'UseConcMarkSweepGC' / Error: Could not create the Java Virtual Machine.
```

경고가 아니라 **JVM이 시작하지 않아요.** 옵션이 사라지는 과정은 몇 단계였어요.

| 버전 | `-XX:+UseConcMarkSweepGC`를 주면 | 근거 |
|---|---|---|
| 8 | 동작. 단, DefNew + CMS 같은 드문 조합은 폐기 예고 | JEP 173 |
| 9 | 동작 + "deprecated in version 9.0" 경고. 드문 조합은 제거 | JEP 291, JEP 214 |
| 14 | `Ignoring option UseConcMarkSweepGC; support was removed in 14.0` 경고 후 **기본 GC로 실행** | JEP 363 |
| 15~ | `Unrecognized VM option` — **시작 실패** | JDK 14 `arguments.cpp`의 만료 버전(15) |

JDK 14의 `arguments.cpp`에는 `{ "UseConcMarkSweepGC", undefined, jdk(14), jdk(15) }`처럼 "14에서 쓸모없어짐(obsolete), 15에서 만료(expired)"가 적혀 있어요. 만료된 옵션은 모르는 옵션과 똑같이 취급돼요. JEP 363은 제거 이유를 "JEP 291로 폐기 예고한 뒤 유지보수를 맡겠다는 믿을 만한 기여자가 나타나지 않았고, ZGC·Shenandoah·개선된 G1이 충분히 좋아졌다"고 적었어요.

**핵심 정리** — CMS는 9에서 폐기 예고, 14에서 제거(옵션은 경고 후 무시), 15부터 옵션 자체가 만료돼 JVM이 시작하지 않아요. 실측으로 JDK 21·25 모두 `Unrecognized VM option`이었어요.

## 4. 실패 ① — 옮기지 않으니 단편화가 쌓인다

16-03에서 마크-스윕은 단편화를 남긴다고 했어요. CMS는 늙은 세대를 몇 주씩 쓸기만 했으니, 그 효과가 누적돼요. 실습 ②는 장난감 늙은 세대(2만 칸)에 매 주기 작은 객체 60개(1\~8칸)와 3주기마다 큰 배열 하나(80\~239칸)를 승격하고, 살아 있는 것의 1.7%를 죽였어요. 두 방식에 똑같은 순서를 넣었어요.

```text
쓸기만(CMS식)       : 주기 177에서 228칸 승격 실패 · 사용 91.6% · 빈 칸 합계 1,686칸 · 가장 큰 구멍 225칸 · 구멍 414개
압축(G1·Parallel식) : 주기 321에서 162칸 승격 실패 · 사용 99.4% · 빈 칸 합계 129칸 · 가장 큰 구멍 129칸 · 구멍 1개
```

쓸기만 하는 쪽은 빈 칸이 1,686칸이나 있는데, 그게 구멍 414개로 쪼개져 가장 큰 구멍이 225칸이라 228칸짜리 배열을 못 받았어요. 압축하는 쪽은 빈 칸이 정말 129칸밖에 안 남을 때까지(99.4%) 버텼어요. 장난감이지만, 실제 CMS도 같은 이유로 **늙은 세대 사용률이 70~80%대인데도** 승격에 실패하곤 했어요. 그 순간 로그에 `promotion failed`가 찍히고, CMS는 늙은 세대 전체를 압축하는 전체 GC로 물러났어요.

**핵심 정리** — 옮기지 않는 늙은 세대는 단편화가 쌓여, 빈 칸 합계가 충분한데도 큰 객체를 못 받아요. 장난감 실측으로 쓸기만 하면 91.6%에서, 압축하면 99.4%에서 처음 실패했어요.

## 5. 실패 ② — 동시 주기가 늦으면

동시 GC에는 근본적인 경주가 있어요. GC가 늙은 세대를 표시하고 쓰는 동안에도 젊은 GC는 계속 객체를 승격해요. 동시 주기가 끝나기 전에 늙은 세대가 꽉 차면 더 기다릴 수가 없어요. CMS는 이것을 **concurrent mode failure**라고 불렀어요.

그래서 "언제 시작하나"가 중요했어요. CMS의 기본 시작 문턱은 JDK 13 소스의 공식 `(100 − MinHeapFreeRatio) + CMSTriggerRatio × MinHeapFreeRatio / 100`에 기본값 40, 80을 넣은 **92%예요**. 실습 ③은 이 경주를 계산했어요(늙은 세대 4 GiB, 살아 있는 2 GiB, 동시 표시 속도는 16-05 실측 근사 0.66 GiB/s, 쓸기 2 GiB/s 가정).

```text
시작 문턱 92%:  승격  50 MB/s → 끝날 때  97.9%  · 100 MB/s → 103.9% ✗실패 · 200 MB/s → 115.8% ✗실패 · 400 MB/s → 139.6% ✗실패
시작 문턱 70%:  승격  50 MB/s → 끝날 때  75.4%  · 100 MB/s →  80.8%       · 200 MB/s →  91.6%       · 400 MB/s → 113.3% ✗실패
```

92%에서 시작하면 남은 여유가 8%(약 330 MB)뿐이라, 동시 주기 약 5초 동안 초당 100 MB만 승격돼도 넘쳤어요. 그래서 CMS를 쓰는 곳마다 `-XX:CMSInitiatingOccupancyFraction=70 -XX:+UseCMSInitiatingOccupancyOnly`를 주문처럼 붙였어요. 문턱을 낮추면 안전해지지만, 동시 주기를 더 자주 돌려 CPU를 더 쓰고, 그만큼 힙을 덜 쓰게 돼요. G1은 이 문턱(`InitiatingHeapOccupancyPercent`)을 실행 중에 스스로 맞추는 적응형 IHOP을 기본으로 켜요(16-08).

**핵심 정리** — 동시 GC는 승격 속도와 경주해요. CMS의 기본 시작 문턱 92%는 여유가 너무 적어서, 계산으로 초당 100 MB만 승격돼도 동시 주기 중에 넘쳤어요. 그래서 문턱을 70% 안팎으로 직접 낮추는 게 관행이었어요.

## 6. 실패 ③ — 물러날 곳이 스레드 하나짜리 전체 GC였다

단편화로 승격에 실패하든(`promotion failed`), 동시 주기가 늦든(`concurrent mode failure`), CMS가 물러난 곳은 같았어요. JDK 13의 `CMSCollector::do_compaction_work`는 `GenMarkSweep::invoke_at_safepoint`를 불러요. Serial의 전체 GC와 같은 **스레드 하나짜리 마크-컴팩트**예요. 16-06에서 살아 있는 객체 400만 개의 Serial 전체 GC가 135.5 ms였으니, 수 GB짜리 늙은 세대라면 수 초가 돼요. 평소 멈춤이 수십 ms인 GC가 가끔 수 초를 멈추는 것, 그것도 언제일지 모르는 것이 CMS의 가장 큰 약점이었어요.

오늘의 G1도 따라잡지 못하는 상황이 있어요. 실습 ④는 약 200 MiB를 계속 살려 두면서 그중 일부를 새 객체로 바꾸는(늙은 세대에서 죽고 새로 승격되는) 프로그램을 힙 256 MiB에서 4초 돌렸어요.

```text
G1 기본                  동시 주기 100번 · 대피 실패 168번 · 전체 GC 96번(가운데 17.8 ms)
G1 + 전체 GC 스레드 1개    동시 주기  65번 · 대피 실패 108번 · 전체 GC 62번(가운데 32.2 ms)
```

G1도 힙이 이렇게 빠듯하면 대피 실패(옮길 자리 없음)와 전체 GC로 물러나요. 차이는 G1의 전체 GC가 JDK 10(JEP 307)부터 **병렬**이라는 점이에요. GC 스레드를 1개로 줄이자 전체 GC 한 번이 17.8 → 32.2 ms로 길어졌어요. CMS의 교훈이 그대로 반영된 설계예요.

**핵심 정리** — CMS는 실패하면 스레드 하나짜리 전체 GC(Serial의 마크-컴팩트)로 물러나 수 초씩 멈췄어요. G1도 물러나지만 그 전체 GC가 병렬이라(JEP 307) 실측 17.8 ms, 스레드 1개면 32.2 ms였어요.

> [!example]- 🔮 예측해 보기: JDK 8에서 `-XX:+UseConcMarkSweepGC -XX:CMSInitiatingOccupancyFraction=70`로 돌던 서비스를 JDK 17로 올리면서 JVM 옵션은 그대로 뒀어요. 무슨 일이 생길까요? JDK 14였다면요? (클릭해서 정답 확인)
> **정답**: JDK 17에서는 `Unrecognized VM option 'UseConcMarkSweepGC'`와 함께 **JVM이 시작하지 않아요**(15부터 만료, JDK 21·25 실측 동일). 배포가 바로 실패하니 차라리 발견은 쉬워요. JDK 14였다면 `Ignoring option … support was removed in 14.0` 경고만 찍고 **기본 GC(서버급이면 G1)로 조용히 돌아요**. `CMSInitiatingOccupancyFraction` 같은 CMS 전용 옵션도 같은 길을 걸었어요.
> **흔한 오답**: "모르는 옵션은 경고만 하고 무시된다" — 만료된 `-XX` 옵션은 오타와 똑같이 취급돼 시작이 실패해요. 경고 후 무시는 "쓸모없어짐(obsolete)" 단계의 한두 버전뿐이에요.
> **더 생각해 보기**: 그럼 JDK를 올릴 때 GC 옵션을 어떻게 점검할까요? → 새 JDK에서 `-XX:+PrintFlagsFinal`과 함께 한 번 띄워 보고, 시작 로그의 경고(`deprecated`, `Ignoring option`)를 모두 없애는 것을 업그레이드 체크리스트에 넣으세요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. CMS = 늙은 세대 동시 마크-스윕(Initial Mark STW → 동시 표시 → Remark STW → 동시 쓸기), 젊은 세대는 ParNew
> 2. 옮기지 않음 → 빈 칸 목록 → 단편화(장난감: 91.6%에서 실패 vs 압축 99.4%) → `promotion failed`
> 3. 동시 주기가 늦으면 `concurrent mode failure` — 기본 시작 문턱 92%는 여유가 부족 → 70%로 낮추던 관행
> 4. 실패하면 스레드 하나짜리 전체 GC → 몇 주에 한 번 수 초 멈춤
> 5. 9 폐기 예고(JEP 291) → 14 제거(JEP 363) → 15부터 옵션 만료, JVM 시작 실패(21·25 실측)
> 6. 교훈 → G1: 리전 단위로 조금씩 압축, SATB, 적응형 시작 문턱, 병렬 전체 GC(JEP 307) / ZGC·Shenandoah: 동시 압축

## 8. ✅ 스스로 설명해 보기

- [ ] CMS 한 주기의 단계와 그중 멈추는 단계를 말할 수 있다
- [ ] `promotion failed`와 `concurrent mode failure`의 차이를 설명할 수 있다
- [ ] 옮기지 않는 GC에서 단편화가 왜 시간이 지날수록 나빠지는지 말할 수 있다
- [ ] 동시 GC의 시작 문턱이 너무 높거나 낮으면 각각 무엇이 문제인지 설명할 수 있다
- [ ] CMS의 실패가 G1의 설계에 남긴 것을 두 가지 이상 들 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. CMS는 늙은 세대를 동시에 표시하고 쓸었지만 객체를 옮기지는 않았다
> B. CMS의 모든 단계는 프로그램과 동시에 실행되어 멈춤이 전혀 없었다
> C. concurrent mode failure는 동시 주기가 끝나기 전에 늙은 세대가 가득 찬 상황이다
> D. JDK 17에 `-XX:+UseConcMarkSweepGC`를 주면 경고만 출력하고 G1로 실행된다
> E. G1의 전체 GC가 병렬로 바뀐 것은 CMS처럼 단일 스레드 전체 GC로 물러나는 문제를 줄이기 위해서다
> **정답**: A, C, E
> **해설**: Initial Mark와 Remark는 STW였어요(B). JDK 15부터는 옵션이 만료돼 JVM이 시작하지 않아요(D, JDK 21·25 실측). 경고 후 무시는 JDK 14뿐이에요. G1의 병렬 전체 GC(JEP 307)는 실측 17.8 ms, 스레드 1개면 32.2 ms였어요(E).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> 같은 양의 빈 칸을 "쓸기만 한 늙은 세대(구멍 여러 개)"와 "압축한 늙은 세대(한 덩어리)"에 두고, 같은 순서로 승격해요.
> ```java
> public class Quiz {
>     public static void main(String[] args) {
>         int[] holes = { 5, 3, 8, 2 };          // CMS식: 쓸고 난 뒤의 빈 구멍 크기(주소 순서)
>         int[] promote = { 4, 4, 3, 6, 2 };     // 젊은 GC가 차례로 승격하려는 객체 크기
>
>         StringBuilder ff = new StringBuilder("first-fit:");
>         for (int sz : promote) {
>             int at = -1;
>             for (int i = 0; i < holes.length; i++) if (holes[i] >= sz) { at = i; break; }   // 앞에서부터 처음 맞는 구멍
>             if (at < 0) ff.append(' ').append(sz).append('✗');
>             else { holes[at] -= sz; ff.append(' ').append(sz).append('@').append(at); }
>         }
>         int left = 0; for (int h : holes) left += h;
>         System.out.println(ff + " 남은 " + left);
>
>         int free = 5 + 3 + 8 + 2;              // 압축식: 같은 양의 빈 칸이 한 덩어리
>         StringBuilder cp = new StringBuilder("compact  :");
>         for (int sz : promote) {
>             if (free >= sz) { free -= sz; cp.append(' ').append(sz); }
>             else cp.append(' ').append(sz).append('✗');
>         }
>         System.out.println(cp + " 남은 " + free);
>     }
> }
> ```
> **정답**:
> ```text
> first-fit: 4@0 4@2 3@1 6✗ 2@2 남은 5
> compact  : 4 4 3 6 2✗ 남은 1
> ```
> **해설**: 쓸기만 한 쪽은 첫 4가 구멍 0(5 → 1), 두 번째 4가 구멍 2(8 → 4), 3이 구멍 1(3 → 0)에 들어가요. 이제 구멍이 1·0·4·2라 6칸짜리는 빈 칸 합계 7이 있는데도 실패해요(단편화). 2는 구멍 2(4 → 2)에 들어가 남은 합은 1 + 0 + 2 + 2 = 5예요. 압축한 쪽은 18칸 한 덩어리에서 4·4·3·6을 다 받고 1칸이 남아 마지막 2를 못 받아요. 압축은 **진짜로 공간이 없을 때만** 실패하고, 쓸기만 하는 쪽은 **공간이 있어도 모양 때문에** 실패해요. 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[16-08_G1_GC|16-08 G1 GC]] — CMS의 교훈을 담은 지금의 기본 GC예요. 힙을 리전으로 나눠 쓰레기가 많은 곳부터 복사로 비우고(조금씩 압축), 멈춤 목표에 맞춰 일의 양을 조절하는 구조를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(CMS의 상태 기계, 시작 문턱 공식, 실패 시 전체 GC, 옵션이 사라지는 방식) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/16-07/` (`CmsLessons.java` — ① 지금 JDK의 CMS 옵션, ② 쓸기만 vs 압축 장난감, ③ 동시 주기 경주 계산, ④ 오늘의 G1이 따라잡지 못할 때, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/16-07
> javac -d out CmsLessons.java && java -Dstdout.encoding=UTF-8 -Djdk21=/usr/lib/jvm/java-21-openjdk-amd64 -cp out CmsLessons
> java -XX:+UseConcMarkSweepGC -version          # JDK 15 이상: 시작 실패
> javac -d quiz/out quiz/Quiz.java && java -Dstdout.encoding=UTF-8 -cp quiz/out Quiz
> ```
> **변형 과제**
> 1. ②의 큰 배열 크기를 80\~239칸에서 20\~59칸으로 줄여 보세요. 쓸기만 하는 쪽의 실패 시점이 압축 쪽에 가까워지나요? 단편화가 "큰 객체"와 함께 문제가 되는 이유를 생각해 보세요.
> 2. ②의 `firstFit`을 "가장 잘 맞는 구멍"(best-fit)으로 바꿔 보세요. 실패 시점이 늦어지나요? CMS는 크기별 목록과 큰 조각용 트리를 함께 썼어요.
> 3. ④에서 힙을 `-Xmx512m`으로 늘려 보세요. 대피 실패와 전체 GC가 몇 번으로 줄어드나요? "여유 공간"이 동시 GC의 연료인 이유예요.

### 🔬 내부 동작

#### CMS의 상태 기계와 멈춤

JDK 13의 `concurrentMarkSweepGeneration.hpp`에는 `Resizing, Resetting, Idling, InitialMarking, Marking, Precleaning, AbortablePreclean, FinalMarking, Sweeping` 아홉 상태가 있어요. 이 중 `InitialMarking`과 `FinalMarking`만 세이프포인트에서 돌고(`GCTraceTime … "Pause Initial Mark"`, `"Pause Remark"`), 나머지는 백그라운드 스레드가 프로그램과 함께 돌았어요. Abortable Preclean은 "다음 젊은 GC 직후에 Remark를 하면 젊은 세대가 거의 비어 있어 Remark가 짧다"는 아이디어로, 젊은 GC를 기다리며 카드를 미리 훑다가 정해진 시간이 지나면 그만두는(abort) 단계였어요. `-XX:+CMSScavengeBeforeRemark`는 아예 Remark 직전에 젊은 GC를 강제하는 옵션이었어요.

#### 시작 문턱 공식

`init_initiating_occupancy`의 주석과 코드: 문턱 = `(100 − MinHeapFreeRatio) + CMSTriggerRatio × MinHeapFreeRatio / 100`. 기본값 `MinHeapFreeRatio=40`, `CMSTriggerRatio=80`이면 60 + 32 = **92%예요**. `CMSInitiatingOccupancyFraction`을 주면 그 값을 쓰지만, `UseCMSInitiatingOccupancyOnly`가 없으면 CMS는 사용률 외에 자체 추정(지난 주기들로 계산한 "이쯤 시작해야 안 늦는다")도 시작 기준으로 썼어요. 시작 시점을 예측 가능하게 하려고 두 옵션을 늘 함께 썼어요.

#### 실패하면 어디로

`CMSCollector::do_compaction_work`는 `GenMarkSweep::invoke_at_safepoint`를 불러 젊은 세대와 늙은 세대 전체를 마크-컴팩트했어요. Serial의 전체 GC 코드(16-03의 4단계)와 같은 계열이에요. `-XX:CMSFullGCsBeforeCompaction`(기본 0) 같은 옵션으로 "전체 GC 몇 번에 한 번만 압축하기"를 고를 수 있었지만, 그러면 단편화가 더 쌓였어요.

#### 옵션이 사라지는 방식

`arguments.cpp`의 `special_jvm_flags` 표는 옵션마다 (폐기 예고 버전, 쓸모없어짐 버전, 만료 버전)을 적어요. 폐기 예고 단계에서는 동작 + 경고, 쓸모없어짐 단계에서는 `Ignoring option … support was removed in …` 경고 후 무시, 만료되면 표에서도 빠져 `Unrecognized VM option`으로 시작이 실패해요. CMS는 9 / 14 / 15였어요. 이 표는 버전을 올릴 때 옵션을 점검하는 가장 정확한 자료예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.4.1 | CMS 등장(늙은 세대 동시 마크-스윕) | |
| 5~8 | 응답 시간이 중요한 서비스의 사실상 표준. ParNew + CMS | |
| 8 | 드문 GC 조합(DefNew + CMS, ParNew + SerialOld, 증분 CMS) 폐기 예고 | JEP 173 |
| 9 | 그 조합 제거, CMS 폐기 예고, G1이 기본 GC | JEP 214, JEP 291, JEP 248 |
| 10 | G1 전체 GC 병렬화 | JEP 307 |
| 14 | CMS 제거(옵션은 경고 후 무시) | JEP 363 |
| 15 | CMS 옵션 만료 — 주면 시작 실패 | `arguments.cpp` |

### 🔁 다른 언어로 치면

- **Go**: 지금도 CMS처럼 **옮기지 않는** 동시 마크-스윕이에요. 대신 크기별 칸(size class)으로 미리 나눠 할당해 단편화를 줄이고, 세대도 없어요. "옮기지 않는 대신 할당기를 똑똑하게"라는 다른 길이에요.
- **C#(.NET)**: 백그라운드 GC는 2세대를 동시에 표시하고 쓸지만, 필요하면 압축하는 블로킹 GC로 바꿔요. 큰 객체 힙(LOH)은 기본적으로 압축하지 않아 단편화 문제가 CMS와 닮았어요(옵션으로 한 번 압축 가능).
- **자바스크립트(V8)**: 늙은 세대를 동시에 표시하고 쓸되, 단편화가 심한 페이지만 골라 옮기는(evacuation) 방식을 섞어요. G1의 "골라서 비우기"와 같은 교훈이에요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "CMS는 멈춤이 없는 GC였다"
> **사실**: Initial Mark와 Remark는 STW였고, 젊은 세대(ParNew)도 STW였어요. 가장 긴 멈춤은 실패 시의 단일 스레드 전체 GC였어요. "평소 멈춤이 짧다"가 정확한 표현이에요.

> [!bug] 🙅 흔한 오해: "늙은 세대 사용률이 70%면 아직 30%의 여유가 있다"
> **사실**: 옮기지 않는 GC에서 여유는 **모양**이 중요해요. 장난감에서는 빈 칸이 8.4%(1,686칸)나 있는데 414조각이라 228칸 배열을 못 받았어요. CMS 시절 "사용률이 낮은데 왜 전체 GC가?"의 답은 대부분 단편화였어요.

> [!bug] 🙅 흔한 오해: "지원이 끝난 옵션은 경고만 하고 무시된다"
> **사실**: 만료된 옵션은 시작을 막아요(JDK 21·25 실측). 오래된 기동 스크립트를 그대로 들고 JDK를 올리면 배포가 실패할 수 있어요.

### 🏭 20년차 실무 노트

- **CMS 시절의 옵션 묶음을 그대로 G1로 옮기지 마세요.** `-Xmn`, `SurvivorRatio`, `CMSInitiatingOccupancyFraction` 같은 옵션은 G1에서 의미가 없거나(G1은 `InitiatingHeapOccupancyPercent`), 오히려 G1의 자동 조절을 꺼요(16-08). G1으로 갈 때는 `-Xmx`와 `MaxGCPauseMillis`만 남기고 시작해, 로그를 보며 하나씩 더하세요.
- **"동시 GC의 연료는 여유 메모리"라는 감각을 가지세요.** 동시 GC는 프로그램이 할당하는 동안 치워야 하니, 그동안 쓸 여유가 있어야 해요. CMS든 G1이든 ZGC든 힙이 빠듯하면 결국 STW로 물러나요(실측 ④: 256 MiB에서 G1 전체 GC 96번).
- **업그레이드 체크리스트에 "시작 경고 0개"를 넣으세요.** `deprecated`, `Ignoring option` 경고는 다음 버전에서 시작 실패가 될 예고장이에요.

> [!danger] 🔥 실무 사고 — 월요일 아침마다 8초씩 멈췄어요
> **증상**: 주문 조회 서버(CMS, 힙 12 GB)가 평일 내내 멀쩡하다가, 트래픽이 몰리는 월요일 오전에 8초 가까이 응답이 끊기는 일이 몇 주에 한 번 생겼어요. GC 로그의 평소 멈춤은 ParNew 수십 ms, Remark 100~200 ms였어요.
> **원인**: 사고 순간의 로그는 `ParNew (promotion failed)` 뒤에 `concurrent mode failure`와 `Full GC … 8.1 secs`였어요. 주말 배치가 늙은 세대에 크기가 제각각인 객체를 잔뜩 남겼고, 그게 쓸린 뒤 늙은 세대는 사용률 65%인데도 잘게 쪼개져 있었어요. 월요일 오전 트래픽으로 젊은 GC가 큰 응답 버퍼를 승격하려는 순간 들어갈 구멍이 없었고, CMS는 스레드 하나짜리 전체 GC로 10 GB 가까운 늙은 세대를 압축했어요.
> **해결**: 당장은 `CMSInitiatingOccupancyFraction=60`과 일요일 밤 재시작으로 버텼어요. 근본 해결은 G1 전환이었어요. 리전 단위로 조금씩 압축하니 단편화가 쌓이지 않았고, 최악의 멈춤이 수백 ms로 줄었어요.
> **교훈**: 옮기지 않는 GC는 압축 비용을 **미뤘다가 한꺼번에** 내요. 그 순간은 대개 가장 바쁠 때 와요. 멈춤의 "평균"보다 "최악"과 "그 원인"을 보세요.

### 🎤 면접 포인트

> [!question]- Q. CMS GC는 무엇이었고 왜 제거됐나요?
> **답변 뼈대**: CMS는 늙은 세대를 애플리케이션과 동시에 표시하고 쓸어서 멈춤을 줄인 GC였습니다. Initial Mark와 Remark만 짧게 멈추고 나머지는 동시에 실행했습니다. 하지만 객체를 옮기지 않아 단편화가 쌓였고, 큰 객체를 승격할 자리가 없거나(promotion failed) 동시 주기가 끝나기 전에 늙은 세대가 가득 차면(concurrent mode failure) 단일 스레드 전체 GC로 물러나 수 초씩 멈췄습니다. 튜닝 옵션도 많고 유지보수 부담이 커서 JDK 9에서 폐기 예고되고 JDK 14에서 제거됐습니다. 그 교훈으로 G1은 리전 단위로 조금씩 압축하고, 시작 시점을 적응형으로 정하고, 전체 GC를 병렬화했습니다.
> **꼬리 질문** → "concurrent mode failure를 줄이려면 어떻게 했나요?" → 동시 주기를 더 일찍 시작하도록 `CMSInitiatingOccupancyFraction`을 낮추고 `UseCMSInitiatingOccupancyOnly`로 고정하거나, 힙을 늘리거나, 승격량을 줄였습니다. 근본적으로는 압축하는 G1으로 옮겼습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4 · 21.0.12, 리눅스 6.18 x86_64): `CmsLessons.java`(① 두 JDK 모두 `Unrecognized VM option 'UseConcMarkSweepGC'`·시작 실패, ② 쓸기만: 주기 177, 228칸 실패, 사용 91.6%, 빈 칸 1,686칸·414조각·최대 225칸 / 압축: 주기 321, 162칸 실패, 사용 99.4%, ③ 시작 문턱 92%/70% × 승격 50~400 MB/s 계산, ④ G1 `-Xmx256m` 동시 주기 100번·대피 실패 168번·전체 GC 96번(가운데 17.8 ms) / `ParallelGCThreads=1` 65·108·62번(32.2 ms)), 퀴즈 2(세 번)
- ⚙️ HotSpot 소스: jdk13u `gc/cms/concurrentMarkSweepGeneration.hpp·cpp`(`CollectorState`, `init_initiating_occupancy`, `do_compaction_work` → `GenMarkSweep::invoke_at_safepoint`), jdk13u `gc/cms/cms_globals.hpp`(`CMSTriggerRatio=80`, `CMSInitiatingOccupancyFraction=-1`), jdk14u `runtime/arguments.cpp`(`UseConcMarkSweepGC` obsolete 14 · expired 15)
- [JEP 363: Remove the Concurrent Mark Sweep (CMS) Garbage Collector](https://openjdk.org/jeps/363) — 제거 이유(유지보수할 기여자 없음, 대안 GC의 성숙), 14의 경고 문구
- JEP 173, JEP 214, JEP 248, JEP 291, JEP 307
