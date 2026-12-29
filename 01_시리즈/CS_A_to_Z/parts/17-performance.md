---
title: 17. 성능 최적화 및 장애 대응
part: "17"
tags: [cs]
aliases: [성능 최적화, 장애 대응, 지연, 처리량, 백분위, p99, SLI, SLO, 오류 예산, 리틀의 법칙, 대기열, 관측 가능성, 로그, 메트릭, 분산 추적, 프로파일링, JFR, 부하 실험, 포스트모템]
checked: 2026-12-23
env: JDK 25, PostgreSQL 18, HikariCP 7.1.0
---

# 17 · 성능 최적화 및 장애 대응: 평균 응답 시간은 비슷한데 일부 사용자가 오래 기다리는 이유는 무엇일까요?

**평균은 많은 사람의 빠름으로 몇 사람의 느림을 덮어요. 그 느림은 대개 일이 아니라 줄에서 나와요.**

![승인 지연의 p50 3ms, 평균 67ms, p95 346ms, p99 553ms를 견준 막대그래프](assets/cs17_평균이_숨긴_사람.svg)

- 느리다는 말을 들으면 p50과 p99를 나란히 봐요.
- 느린 요청의 시간은 99%가 DB 연결을 빌리려고 줄 선 시간이었어요.
- 연결을 쥐고 있던 것은 승인이 아니라 결제 회사를 기다리던 영수증 요청이었어요.

**읽고 나면 할 수 있는 것**

- 평균, p50, p95, p99가 각각 무엇을 말하고 무엇을 숨기는지 설명할 수 있어요.
- 초당 요청과 머무는 시간으로 시스템 안의 요청 수를 계산할 수 있어요.
- 느린 요청 하나를 구간으로 나누고, 관측값으로 원인 후보를 지울 수 있어요.
- 같은 "풀 대기"라도 원인이 셋 이상임을 알고, 다음에 볼 계기판을 고를 수 있어요.
- 급한 불 끄기, 근본 수정, 회귀 검사, 재발 방지를 나눠 적을 수 있어요.

**이동** [← 16 대규모 시스템 설계](16-system-design.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [18 CS 통합 실전 →](18-integration.md)

## 이 파트의 목차

> [!note]- 펼치면 항목과 소절로 바로 갈 수 있어요
> - [01 정의와 등장 배경: 서버는 괜찮다는데요](#^p17-s01)
> - [02 선수 지식](#^p17-s02)
> - [03 기초 개념: 느리다는 것은 무엇이 긴 걸까요?](#^p17-s03)
>   - [3.1 줄의 길이와 창구의 바쁨을 따로 봐요](#^p17-s03-1) · 처리량·지연·대기열·포화도
>   - [3.2 평균이 같아도 꼬리는 스무 배 다를 수 있어요](#^p17-s03-2) · 평균과 백분위
>   - [3.3 무엇이 실패인지 정해야 목표가 생겨요](#^p17-s03-3) · SLI와 SLO
>   - [3.4 메트릭으로 알아채고, 추적으로 찾고, 로그로 확인해요](#^p17-s03-4) · 로그·메트릭·분산 추적
> - [04 핵심 개념: 80%밖에 안 찼는데 왜 느릴까요?](#^p17-s04)
>   - [4.1 들어오는 속도에 머무는 시간을 곱하면 안에 있는 수예요 (완료 과제)](#^p17-s04-1) · 리틀의 법칙
>   - [4.2 줄의 원인은 바쁨과 들쭉날쭉함이에요](#^p17-s04-2) · 사용률과 대기 시간
>   - [4.3 짐작하지 말고 CPU를 어디에 쓰는지 물어봐요](#^p17-s04-3) · 프로파일링
>   - [4.4 부하 실험이 나쁜 순간을 숨길 수 있어요](#^p17-s04-4) · 부하 실험과 워밍업
> - [05 내부 동작 원리: 3ms면 끝나는 승인이 왜 640ms를 기다렸을까요?](#^p17-s05)
>   - [5.1 느린 승인 하나를 구간으로 나누면 범인이 보여요 (완료 과제)](#^p17-s05-1) · 느려진 대여 요청 추적
>   - [5.2 풀 대기는 같아 보여도 DB를 보면 갈려요](#^p17-s05-2) · 병목별 관측값
> - [06 심화 개념: 1%만 느리면 괜찮지 않을까요?](#^p17-s06)
>   - [6.1 부르는 요청이 많을수록 꼬리가 앞으로 나와요](#^p17-s06-1) · 꼬리 지연 증폭
>   - [6.2 급한 불을 끄는 일과 다시 안 나게 하는 일은 달라요 (완료 과제)](#^p17-s06-2) · 장애 대응과 사후 기록
>   - [6.3 고치기 전에 가장 잘됐을 때를 계산해요](#^p17-s06-3) · 얼마나 빨라질 수 있을까
> - [07 대안과 트레이드오프](#^p17-s07)
> - [08 코드와 실습](#^p17-s08)
> - [09 실무 적용](#^p17-s09)
> - [10 장애와 해결: 알림은 조용한데 문의가 와요](#^p17-s10)
> - [11 다른 CS 분야와의 연결](#^p17-s11)
> - [12 흔한 오해](#^p17-s12)
> - [13 면접과 꼬리 질문](#^p17-s13)
> - [14 복습 문제와 해설](#^p17-s14)
> - [15 핵심 요약과 근거](#^p17-s15)

<a id="^p17-s01"></a>

## 01 정의와 등장 배경: 서버는 괜찮다는데요 ^p17-s01

### 서버도 맞고 사용자도 맞아요

![개발자는 모든 요청을 뭉친 평균을 보고 괜찮다고 하고, 사용자는 자기 한 번의 요청을 겪고 느리다고 하는 비교](assets/cs17_다른_숫자를_봐요.svg)

고객센터에 "대여 버튼을 누르고 한참 기다렸어요"라는 글이 하루 열 건씩 올라와요. 대시보드의 평균 응답 시간은 지난주와 비슷하고 CPU는 20%예요. 이 파트는 사용자가 겪은 그 한 번을 찾아서 설명하는 방법이에요.

### 목표가 없으면 언제 끝낼지 알 수 없어요

![목표를 정하고 재고 원인 하나를 찾아 하나만 고친 뒤 다시 재서, 목표에 닿으면 멈추고 아니면 원인 찾기로 돌아가는 순서](assets/cs17_하나만_고치고_재기.svg)

**성능(performance)은** 정해진 자원으로 일을 얼마나 많이, 얼마나 빨리, 얼마나 고르게 하는가예요. **최적화(optimization)는** 그중 하나를 목표로 정하고 재면서 고치는 일이에요.

**목표에 닿았으면 멈춰요.** 한 번에 셋을 고치면 무엇이 도왔는지 모르고, 그중 하나가 해를 끼친 것도 몰라요.

<a id="^p17-s02"></a>

## 02 선수 지식 ^p17-s02

| 필요한 것 | 짧은 복습 | 돌아갈 곳 |
|---|---|---|
| 커넥션 풀 | 연결이 다 나가 있으면 줄을 서요 | [07번 6.4 커넥션 풀](07-databases.md#^p07-s06-4) |
| 락 | 같은 행을 고치려면 앞 트랜잭션이 끝나야 해요 | [07번 6.2 락과 데드락](07-databases.md#^p07-s06-2) |
| GC와 멈춤 | 쓰레기를 치우는 동안 앱이 잠깐 멈출 수 있어요 | [08번 6.2 GC와 일시 정지](08-programming-languages.md#^p08-s06-2) |
| JIT와 예열 | 자바는 처음에 느리고 점점 빨라져요 | [08번 6.1 인터프리터와 JIT](08-programming-languages.md#^p08-s06-1) |
| 암달의 법칙 | 고치지 않는 부분이 끝을 정해요 | [11번 6.4 암달의 법칙](11-concurrency.md#^p11-s06-4) |

**진단 질문**

- 아홉 명이 10ms, 한 명이 1,000ms 걸리면 평균은? 그 평균만큼 걸린 사람은 몇 명인가요?
- CPU가 20%인데 요청이 느릴 수 있나요?

> [!success]- 풀이
> - 평균은 109ms이고, 그만큼 걸린 사람은 **아무도 없어요.**
> - 느릴 수 있어요. 기다리는 것은 CPU를 안 써요.

<a id="^p17-s03"></a>

## 03 기초 개념: 느리다는 것은 무엇이 긴 걸까요? ^p17-s03

**지연은 기다린 시간과 일한 시간의 합이에요. 느린 요청은 대개 기다린 시간이 길어요.**

![평범한 승인은 일하는 3.4ms가 전부이고, 가장 느린 승인은 연결을 기다린 640ms와 일한 2ms로 이뤄진 막대](assets/cs17_기다린_시간과_일한_시간.svg)

- 백분위는 더하거나 평균 낼 수 없어요.
- 무엇을 실패로 셀지 먼저 정해야 목표가 뜻을 가져요.
- 메트릭은 언제, 추적은 어디서, 로그는 무슨 일인지 답해요.

<a id="^p17-s03-1"></a>

### 3.1 줄의 길이와 창구의 바쁨을 따로 봐요 ^p17-s03-1

![요청들이 대기열에 서고 연결 10개짜리 풀에서 처리되어 나가는 그림. 줄에 선 수가 대기열, 창구가 찬 정도가 포화도, 나가는 수가 처리량, 들어와서 나갈 때까지가 지연](assets/cs17_줄과_창구.svg)

은행 창구와 견줘 보면 이래요.

| 말 | 뜻 | 은행에서 | 승인에서 |
|---|---|---|---|
| **처리량(throughput)** | 일정 시간에 끝낸 일의 수 | 한 시간에 맞은 손님 | 초당 승인 60건 |
| **지연(latency)** | 하나를 시작해 끝날 때까지 | 들어와서 나갈 때까지 | 요청부터 응답까지 |
| **대기열(queue)** | 아직 처리받지 못한 줄 | 번호표 든 사람 | 풀에서 연결을 기다리는 요청 |
| **포화도(saturation)** | 얼마나 꽉 찼나 | 창구 대부분이 바쁨 | 풀 10개 중 10개 사용 |

**은행과 다른 점**은 서버의 줄이 **여러 곳에 숨어** 있다는 거예요. 접속을 받는 곳, 스레드 풀, 연결 풀, DB의 락, 디스크마다 줄이 하나씩 있어요. 그리고 사람은 줄이 길면 돌아가지만, 앱은 시간 초과가 날 때까지 서 있다가 **한 번 더 줄을 서요**(재시도).

**지연 = 기다린 시간 + 일한 시간이에요.** 일한 시간은 코드를 고쳐서 줄이고, 기다린 시간은 **줄의 원인**을 고쳐야 줄어요.

<a id="^p17-s03-2"></a>

### 3.2 평균이 같아도 꼬리는 스무 배 다를 수 있어요 ^p17-s03-2

![고른 서비스와 꼬리가 긴 서비스의 평균은 60ms로 같지만 p99는 79ms와 1,510ms로 다른 표](assets/cs17_같은_평균_다른_꼬리.svg)

**백분위수(percentile)는** 작은 것부터 늘어놓고 몇 번째인지로 말하는 값이에요. **p99가 500ms**라면 백 명 중 아흔아홉 명은 500ms 안에 끝났고 한 명은 그보다 오래 걸렸다는 뜻이에요. p50은 **중앙값**, 가운데 사람이에요.

**코드: 백분위수 구하기**

```java title="labs/17/Percentile.java#pct"
/** 작은 것부터 늘어놓고 p% 자리에 있는 값 */
static double pct(double[] sorted, double p) { return sorted[Math.max(0, (int) Math.ceil(sorted.length * p / 100) - 1)]; }
```

> [!quote]- 코드와 실제 출력 전체: 같은 평균, 잘못 합친 p99, 여러 요청을 부르는 화면
> ```java title="labs/17/Percentile.java"
> import java.util.*;
>
> /** 평균은 같고 꼬리가 다른 두 서비스. 그리고 백분위를 잘못 합치는 경우 */
> public class Percentile {
>     static double mean(double[] a) { return Arrays.stream(a).average().orElse(0); }
>     /** 작은 것부터 늘어놓고 p% 자리에 있는 값 */
>     static double pct(double[] sorted, double p) { return sorted[Math.max(0, (int) Math.ceil(sorted.length * p / 100) - 1)]; }
>     static void show(String name, double[] a) {
>         double[] s = a.clone(); Arrays.sort(s);
>         System.out.printf("  %-10s 평균 %5.1fms   p50 %5.1f   p95 %5.1f   p99 %6.1f   최대 %6.1f%n", name, mean(a), pct(s, 50), pct(s, 95), pct(s, 99), s[s.length - 1]);
>     }
>     public static void main(String[] args) {
>         Random r = new Random(7); int n = 10_000; double[] even = new double[n], tail = new double[n];
>         for (int i = 0; i < n; i++) {
>             even[i] = Math.max(5, 60 + r.nextGaussian() * 8);
>             tail[i] = i % 50 == 0 ? 1_000 + r.nextDouble() * 1_000 : Math.max(5, 30 + r.nextGaussian() * 5);      // 50명 중 한 명은 1~2초
>         }
>         System.out.println("[요청 10,000건]"); show("고른 서비스", even); show("꼬리가 긴", tail);
>
>         double[] a = new double[9_900], b = new double[100];                       // 서버 A는 빠르고 요청이 많고, B는 느리고 요청이 적어요
>         for (int i = 0; i < a.length; i++) a[i] = 20 + r.nextDouble() * 10; for (int i = 0; i < b.length; i++) b[i] = 900 + r.nextDouble() * 100;
>         double[] all = new double[n]; System.arraycopy(a, 0, all, 0, a.length); System.arraycopy(b, 0, all, a.length, b.length);
>         for (double[] x : List.of(a, b, all)) Arrays.sort(x);
>         System.out.printf("[서버 둘의 p99를 합치면]%n  A의 p99 %.0fms(9,900건), B의 p99 %.0fms(100건)%n  둘의 평균 %.0fms   ← 틀린 값%n  요청을 모두 모아 다시 구한 p99 %.0fms, p99.5 %.0fms%n",
>             pct(a, 99), pct(b, 99), (pct(a, 99) + pct(b, 99)) / 2, pct(all, 99), pct(all, 99.5));
>         System.out.println("[화면 하나가 요청 여러 개를 함께 부를 때, 하나라도 p99보다 느릴 확률]");
>         for (int k : new int[] {1, 10, 50, 100}) System.out.printf("  %3d개: %4.1f%%%n", k, 100 * (1 - Math.pow(0.99, k)));
>     }
> }
> ```
>
> ```text title="labs/17/Percentile.out"
> [요청 10,000건]
>   고른 서비스     평균  60.1ms   p50  60.1   p95  73.1   p99   78.5   최대   90.0
>   꼬리가 긴      평균  59.6ms   p50  30.2   p95  39.5   p99 1509.7   최대 1989.3
> [서버 둘의 p99를 합치면]
>   A의 p99 30ms(9,900건), B의 p99 998ms(100건)
>   둘의 평균 514ms   ← 틀린 값
>   요청을 모두 모아 다시 구한 p99 30ms, p99.5 950ms
> [화면 하나가 요청 여러 개를 함께 부를 때, 하나라도 p99보다 느릴 확률]
>     1개:  1.0%
>    10개:  9.6%
>    50개: 39.5%
>   100개: 63.4%
> ```

**2%의 느림은 p95까지 봐도 안 보여요.** 꼬리가 긴 서비스는 50명 중 한 명만 1초를 넘어요.

![A의 p99 30ms와 B의 p99 998ms를 평균 내면 514ms라는 틀린 값이 나오고, 요청을 모두 모아 다시 구하면 30ms인 그림](assets/cs17_백분위_합치기.svg)

**백분위수는 더하거나 평균 낼 수 없어요.** 요청을 모두 모아 다시 구하거나, 구간별 개수(히스토그램)를 모아 합쳐야 해요. 여러 서버의 대시보드에서 `avg(p99)`를 보면 의심하세요.

| 숫자 | 잘 답하는 질문 | 숨기는 것 |
|---|---|---|
| 평균 | 자원이 얼마나 필요한가([리틀의 법칙](#^p17-s04-1)) | 누가 얼마나 느린지 |
| p50 | 보통 사용자는 어떤가 | 느린 절반의 모양 |
| p95, p99 | 느린 쪽은 얼마나 느린가 | 그보다 더 느린 1%, 왜 느린지 |
| 최대 | 최악은 무엇인가 | 한 번의 우연일 수도 있어요 |

p99를 볼 때는 **몇 건 중의 p99인지**도 함께 봐요. 1분에 50건이면 p99는 사실상 최댓값이에요.

<a id="^p17-s03-3"></a>

### 3.3 무엇이 실패인지 정해야 목표가 생겨요 ^p17-s03-3

![201 승인과 409 이미 나간 자전거는 성공으로 세고, 500과 시간 초과는 실패로 세는 비교](assets/cs17_성공과_실패.svg)

"빨라야 한다"를 약속으로 바꾸는 세 낱말이에요([구글 SRE, 서비스 수준 목표](https://sre.google/sre-book/service-level-objectives/)).

- **서비스 수준 지표(SLI)는** 무엇을 재는가예요. "승인 요청 가운데 500ms 안에 끝난 비율."
- **서비스 수준 목표(SLO)는** 얼마면 되는가예요. "28일 동안 99%."
- **서비스 수준 협약(SLA)은** 못 지키면 무엇을 하는가까지 적은 계약이에요.

**돌멩이 서비스의 승인으로 적으면 (가정)**

| | SLI | SLO |
|---|---|---|
| 가용성 | 성공한 승인 요청 ÷ 유효한 승인 요청 | 28일 동안 99.9% |
| 지연 | 500ms 안에 답한 비율 | 28일 동안 99% |

**`409 BIKE_UNAVAILABLE`을 실패로 세면** 인기 있는 날마다 SLO가 깨져요.

![하루 승인 20만 건 가운데 0.1%인 200건이 오류 예산인 막대](assets/cs17_오류_예산.svg)

**오류 예산(error budget)은** `1 − SLO`예요. 예산이 남으면 새 기능을 과감히 내보내고, 다 썼으면 안정시키는 일을 먼저 해요. **100%를 목표로 하지 않는 이유는** 예산이 0이면 아무것도 바꿀 수 없어서예요.

<a id="^p17-s03-4"></a>

### 3.4 메트릭으로 알아채고, 추적으로 찾고, 로그로 확인해요 ^p17-s03-4

![메트릭은 언제부터 이상한지, 추적은 어디서 시간을 썼는지, 로그는 그때 무슨 일이 있었는지 답하고 추적과 로그는 같은 추적 번호로 이어지는 그림](assets/cs17_세_가지_기록.svg)

밖에서 보고 안을 짐작할 수 있는 성질을 **관측 가능성(observability)이라고** 해요([OpenTelemetry 신호](https://opentelemetry.io/docs/concepts/signals/)).

| 기록 | 생김새 | 잘 답하는 질문 | 약한 점 |
|---|---|---|---|
| **메트릭(metric)** | 시간마다의 숫자 | **지금 이상한가? 언제부터?** | 누구 때문인지 모름 |
| **추적(trace)** | 요청 하나의 구간들 | **어디서 시간을 썼나?** | 모두 남기면 비싸서 일부만 뽑아요 |
| **로그(log)** | 사건의 기록 | **그때 정확히 무슨 일이?** | 양이 많고 흩어져 있어요 |

**추적과 로그는 추적 번호(trace ID)로 이어요.** 요청이 들어올 때 하나를 만들고 다른 서비스를 부를 때 함께 보내요. 표준 헤더는 `traceparent`이고 `버전-추적 번호-부모 구간-표시` 모양이에요([W3C Trace Context](https://www.w3.org/TR/trace-context/)). 모든 로그에 이 번호를 찍으면 "이 요청의 로그만"을 모을 수 있어요.

추적의 한 구간을 **스팬(span)이라고** 해요. 하는 일은 시작 시각과 길이를 적는 것뿐이에요.

**코드: 라이브러리 없이 만든 스팬**

```java title="labs/17/SlowRental.java#span"
/** 한 구간의 시작과 길이를 추적 번호와 함께 남겨요 */
static <T> T span(String trace, String name, Work<T> work) throws Exception {
    double at = now(); try { return work.run(); } finally { spans.add(new Span(trace, name, at, now() - at)); }
}
```

**중요한 줄에는 직접 구간을 달아요.** OpenTelemetry 같은 도구가 HTTP와 DB 호출에는 자동으로 붙여 줘요. 하지만 풀에서 기다린 시간처럼 도구가 기본으로 안 남기는 구간이 범인인 때가 많아요.

> [!warning]
> 로그와 추적에 이름, 전화번호, 토큰을 넣지 마세요. 관측 도구는 많은 사람이 보고 오래 남아요([12번 6.4 개인정보 최소화와 로그 마스킹](12-security.md#^p12-s06-4)). 메트릭의 이름표에 사용자 번호를 넣는 것도 피해요. 사람 수만큼 시계열이 생겨서 관측 시스템이 먼저 쓰러져요.

**무엇을 볼지 모르겠으면 지연, 트래픽, 오류, 포화도부터 봐요.** 구글은 이것을 네 가지 황금 신호라고 불러요([분산 시스템 감시](https://sre.google/sre-book/monitoring-distributed-systems/)).

**알림은 사용자가 겪는 증상에 걸어요**(승인이 느려요, 실패해요). CPU 같은 원인 후보는 들여다볼 때 봐요. CPU 90%는 잘 쓰고 있는 것일 수도 있으니까요.

<a id="^p17-s04"></a>

## 04 핵심 개념: 80%밖에 안 찼는데 왜 느릴까요? ^p17-s04

**손님이 고르게 오지 않아서 줄은 100%가 되기 전부터 생겨요. 끝으로 갈수록 가파르게 길어져요.**

![창구 하나가 바쁜 비율에 따른 평균 머문 시간. 50%에서 20ms, 70%에서 33ms, 80%에서 50ms, 90%에서 98ms, 95%에서 192ms인 막대그래프](assets/cs17_바쁠수록_가파르게.svg)

- 안에 있는 요청 수 = 초당 들어오는 수 × 머무는 시간이에요.
- CPU가 바쁘면 프로파일러를 켜고, 한가하면 줄을 찾아요.
- 부하 실험은 보냈어야 할 때부터 재요.

<a id="^p17-s04-1"></a>

### 4.1 들어오는 속도에 머무는 시간을 곱하면 안에 있는 수예요 (완료 과제) ^p17-s04-1

![초당 들어오는 300건에 머무는 시간 0.08초를 곱하면 안에 있는 요청 평균 24건이 되는 식](assets/cs17_늘_24건.svg)

안에 있는 요청의 수는 세 보지 않아도 알 수 있어요.

**식**

```text
L = λ × W

L  시스템 안에 있는 요청 수의 평균
λ  초당 들어오는(그리고 나가는) 요청 수의 평균
W  요청 하나가 안에 머무는 시간의 평균
```

**이것이 리틀의 법칙(Little's law)이에요.** 1초 동안 300명이 저마다 0.08초씩 자리를 차지하면 차지한 시간의 합은 24초예요. 그것이 1초 안에 일어났으니 **늘 24자리가 차 있는 셈**이에요. 도착이 고르든 몰리든, 머무는 시간이 어떤 모양이든 상관없어요.

**맞으려면 조건이 셋 필요해요.**

1. **들어온 만큼 나가요.** 계속 도는 서버라면 정상 상태예요. 줄이 끝없이 길어지는 중이면 W의 평균이 정해지지 않아요. 하루치 기록처럼 **비어 있을 때 시작해 비어 있을 때 끝난 구간**이라면 중간에 몰림이 있었어도 정확히 맞아요([Little's Law 50년](https://people.cs.umass.edu/\~emery/classes/cmpsci691st/readings/OS/Littles-Law-50-Years-Later.pdf)).
2. **같은 경계**예요. λ와 W를 같은 문에서 재요. 로드밸런서에서 잰 도착 수와 DB에서 잰 시간을 곱하면 안 돼요.
3. **평균**이에요. p99를 넣으면 안 돼요.

![298에 0.0779초를 곱한 값 23.2건과 직접 센 평균 23.1건이 거의 같고, 가장 많을 때는 40건, p99로 곱한 값은 82건인 막대그래프](assets/cs17_곱한_값과_센_값.svg)

도착 간격은 제멋대로이고 열에 하나는 200ms가 넘게 머무는 요청을 20초 동안 보내고, 1ms마다 안에 있는 수를 직접 셌어요.

> [!quote]- 코드와 실제 출력 전체: 곱한 값과 직접 센 값
> ```java title="labs/17/Little.java"
> import java.util.*;
> import java.util.concurrent.*;
> import java.util.concurrent.atomic.*;
>
> /** 초당 300건이 들어와 평균 80ms 머무를 때, 안에 있는 요청은 평균 몇 건일까요? 실제로 돌려서 세 봐요. */
> public class Little {
>     public static void main(String[] args) throws Exception {
>         double perSec = 300; int seconds = 20; Random r = new Random(5);
>         AtomicInteger inside = new AtomicInteger(), done = new AtomicInteger(); LongAdder stay = new LongAdder(); List<Double> times = Collections.synchronizedList(new ArrayList<>());
>         AtomicBoolean stop = new AtomicBoolean(); List<Integer> samples = new ArrayList<>();
>         Thread meter = Thread.ofPlatform().start(() -> { while (!stop.get()) { samples.add(inside.get()); try { Thread.sleep(1); } catch (InterruptedException e) { return; } } });
>         try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
>             double next = System.nanoTime(); long end = System.nanoTime() + seconds * 1_000_000_000L;
>             while (next < end) {
>                 next += -Math.log(1 - r.nextDouble()) / perSec * 1e9;                          // 도착 간격은 들쭉날쭉해요. 평균은 1/300초
>                 double ms = r.nextDouble() < 0.9 ? 40 + r.nextDouble() * 40 : 200 + r.nextDouble() * 80;   // 열에 하나는 200ms가 넘어요
>                 long wait = (long) next - System.nanoTime(); if (wait > 0) Thread.sleep(wait / 1_000_000, (int) (wait % 1_000_000));
>                 pool.submit(() -> {
>                     long t = System.nanoTime(); inside.incrementAndGet();
>                     try { Thread.sleep((long) ms); } finally { inside.decrementAndGet(); }
>                     long took = System.nanoTime() - t; stay.add(took); times.add(took / 1e6); return done.incrementAndGet();
>                 });
>             }
>             stop.set(true); meter.join();
>         }
>         double rate = done.get() / (double) seconds, w = stay.sum() / 1e9 / done.get(); Collections.sort(times);
>         double l = samples.stream().mapToInt(i -> i).average().orElse(0);
>         System.out.printf("들어온 속도  초당 %.0f건%n머문 시간    평균 %.1fms, p99 %.0fms%n", rate, w * 1000, times.get((int) (times.size() * 0.99)));
>         System.out.printf("곱한 값      %.0f × %.4f초 = %.1f건%n직접 센 값   평균 %.1f건, 가장 많을 때 %d건%n", rate, w, rate * w, l, Collections.max(samples));
>         System.out.printf("p99로 곱하면 %.0f × %.3f초 = %.0f건  ← 평균과 상관없는 값%n", rate, times.get((int) (times.size() * 0.99)) / 1000, rate * times.get((int) (times.size() * 0.99)) / 1000);
>     }
> }
> ```
>
> ```text title="labs/17/Little.out"
> 들어온 속도  초당 298건
> 머문 시간    평균 77.9ms, p99 273ms
> 곱한 값      298 × 0.0779초 = 23.2건
> 직접 센 값   평균 23.1건, 가장 많을 때 40건
> p99로 곱하면 298 × 0.273초 = 82건  ← 평균과 상관없는 값
> ```

> [!important]
> **24는 "스레드가 24개 필요하다"는 뜻이 아니에요.** 24는 평균이라, 24자리만 만들면 몰릴 때마다 누군가 줄을 서요. 게다가 80ms 중 대부분이 DB를 기다리는 시간이라면 필요한 CPU는 훨씬 적어요. L은 **안에 있는 수**이고, 필요한 자원은 무엇을 하느라 안에 있는지에 달렸어요.

**같은 식을 안쪽 경계에도 써요.** 연결 풀이라면 `초당 쿼리 묶음 × 연결을 쥔 시간`이 늘 나가 있는 연결 수예요.

<a id="^p17-s04-2"></a>

### 4.2 줄의 원인은 바쁨과 들쭉날쭉함이에요 ^p17-s04-2

![90% 바쁠 때 평균 머문 시간. 창구 하나 98ms, 한 줄로 서는 창구 넷 30ms, 딱딱 맞춰 오면 10ms인 막대그래프](assets/cs17_같은_90퍼센트.svg)

평균 10ms 걸리는 일에 손님 백만 명을 흘려 계산했어요. 손님이 오는 때도, 처리 시간도 들쭉날쭉해요.

> [!quote]- 코드와 실제 출력 전체: 바쁜 비율과 창구 수를 바꿔 가며
> ```java title="labs/17/Busy.java"
> import java.util.*;
>
> /** 창구 하나, 손님은 제멋대로 와요. 창구가 바쁜 비율에 따라 얼마나 기다릴까요? 시계는 계산으로만 흘러요. */
> public class Busy {
>     /** 돌려주는 값: 평균 머문 시간, p99 (둘 다 처리 시간 10ms 기준) */
>     static double[] run(double busy, int servers, boolean regular, long seed) {
>         Random r = new Random(seed); int n = 1_000_000; double mean = 10, gap = mean / busy / servers, now = 0; double[] free = new double[servers], stay = new double[n];
>         for (int i = 0; i < n; i++) {
>             now += regular ? gap : -Math.log(1 - r.nextDouble()) * gap;
>             double work = regular ? mean : -Math.log(1 - r.nextDouble()) * mean;
>             int s = 0; for (int k = 1; k < servers; k++) if (free[k] < free[s]) s = k;
>             double start = Math.max(now, free[s]); free[s] = start + work; stay[i] = free[s] - now;
>         }
>         double avg = Arrays.stream(stay).average().orElse(0); Arrays.sort(stay); return new double[] {avg, stay[(int) (n * 0.99)]};
>     }
>     public static void main(String[] args) {
>         System.out.println("처리는 평균 10ms. 표의 값은 기다림까지 합친 시간이에요");
>         System.out.println("  바쁜 비율   창구 1개 평균 / p99      공식 10÷(1−비율)   창구 4개 평균 / p99     딱딱 맞춰 올 때");
>         for (double b : new double[] {0.5, 0.7, 0.8, 0.9, 0.95}) {
>             double[] one = run(b, 1, false, 1), four = run(b, 4, false, 2), reg = run(b, 1, true, 3);
>             System.out.printf("  %4.0f%%      %5.0fms / %5.0fms         %5.0fms           %5.0fms / %5.0fms        %5.0fms%n", b * 100, one[0], one[1], 10 / (1 - b), four[0], four[1], reg[0]);
>         }
>     }
> }
> ```
>
> ```text title="labs/17/Busy.out"
> 처리는 평균 10ms. 표의 값은 기다림까지 합친 시간이에요
>   바쁜 비율   창구 1개 평균 / p99      공식 10÷(1−비율)   창구 4개 평균 / p99     딱딱 맞춰 올 때
>     50%         20ms /    92ms            20ms              11ms /    48ms           10ms
>     70%         33ms /   151ms            33ms              14ms /    55ms           10ms
>     80%         50ms /   228ms            50ms              18ms /    70ms           10ms
>     90%         98ms /   447ms           100ms              30ms /   122ms           10ms
>     95%        192ms /   908ms           200ms              57ms /   231ms           10ms
> ```

- **50%에서 90%로, 일은 두 배가 안 되게 늘었는데 시간은 다섯 배예요.** 95%면 다시 두 배예요.
- **공식 `일하는 시간 ÷ (1 − 바쁜 비율)`과 잘 맞아요.** 도착과 처리가 모두 특정한 모양으로 들쭉날쭉하고 창구가 하나일 때의 공식이에요. 내 시스템에 그대로 넣기보다 **모양**을 기억하세요.
- **풀 하나를 함께 쓰는 것이 잘게 나누는 것보다 효율적이에요.** 한 줄로 서서 빈 창구로 가니까요. [16번의 격벽](16-system-design.md#^p16-s05-1)은 이 효율을 조금 내주고 안전을 산 거예요.

**그래서 자원은 100%를 목표로 채우지 않아요.** 어디까지가 괜찮은지는 부하 실험으로 무릎처럼 꺾이는 곳을 찾아서 정해요.

<a id="^p17-s04-3"></a>

### 4.3 짐작하지 말고 CPU를 어디에 쓰는지 물어봐요 ^p17-s04-3

![부를 때마다 정규식을 새로 만들면 자전거 5,000대를 살피는 데 0.84ms, 한 번 만든 것을 쓰면 0.11ms가 걸린 결과](assets/cs17_정규식을_한_번만.svg)

**프로파일링(profiling)은** 프로그램이 **시간이나 메모리를 어디에 쓰는지** 재는 일이에요. 보통 짧은 간격으로 "지금 무엇을 하고 있니?"를 물어 가장 자주 나오는 이름을 찾아요. 전부 재는 것이 아니라 표본이라서 부담이 적어요.

가까운 자전거를 찾는 코드가 느려서, JDK에 들어 있는 프로파일러 **JFR**에게 물었어요.

> [!quote]- 명령과 실제 출력 전체: CPU를 가장 많이 쓴 메서드
> ```bash title="labs/17/profile.sh"
> #!/usr/bin/env bash
> # 프로파일러(JFR)를 켜고 실행한 뒤, CPU를 가장 많이 쓴 메서드를 보여 줘요
> set -euo pipefail; cd "$(dirname "$0")"; out=$(mktemp -d); trap 'rm -r "$out"' EXIT; javac -d "$out" Nearest.java
> for mode in slow fast; do
>   echo "[$mode]"
>   java -XX:StartFlightRecording=filename="$out/$mode.jfr",settings=profile -Xlog:jfr*=off -cp "$out" Nearest $mode | grep -v '^\[\|jcmd'
>   jfr view --width 100 --truncate beginning hot-methods "$out/$mode.jfr" | sed -n '4,10p'
> done
> ```
>
> ```text title="labs/17/profile.out"
> [slow]
> matches()  첫 호출 28.1ms, 예열 뒤 중앙값 0.84ms, 5초에 5,168번
> Method                                                                              Samples Percent
> ----------------------------------------------------------------------------------- ------- -------
> java.util.regex.Pattern.expr(Pattern$Node)                                              113  26.22%
> java.util.regex.Pattern.compile()                                                        99  22.97%
> java.util.regex.Pattern$BmpCharPropertyGreedy.match(Matcher, int, CharSequence)          45  10.44%
> java.util.regex.Pattern$Node.study(Pattern$TreeInfo)                                     34   7.89%
> java.util.regex.Pattern.clazz(boolean)                                                   27   6.26%
> [fast]
> Pattern    첫 호출 7.8ms, 예열 뒤 중앙값 0.11ms, 5초에 35,350번
> Method                                                                              Samples Percent
> ----------------------------------------------------------------------------------- ------- -------
> java.util.regex.Pattern$BmpCharPropertyGreedy.match(Matcher, int, CharSequence)         273  59.87%
> java.util.ArrayList$Itr.next()                                                           92  20.18%
> Nearest.nearest(List, double, double, boolean)                                           45   9.87%
> java.util.regex.Matcher.<init>(Pattern, CharSequence)                                    38   8.33%
> java.util.regex.Pattern.matcher(CharSequence)                                             4   0.88%
> ```

**`matches()`는 부를 때마다 규칙을 해석해요.** 자전거 5,000대면 5,000번이에요. 표본의 절반 넘게가 정규식을 만드는 메서드에 있었어요.

**코드: 거리 계산과 두 가지 번호 검사**

```java title="labs/17/Nearest.java#slow"
static double distance(Bike b, double x, double y) { double dx = b.x - x, dy = b.y - y; return Math.sqrt(dx * dx + dy * dy); }
static boolean validSlow(Bike b) { return b.id.matches("[AB]\\d+"); }              // 부를 때마다 정규식을 새로 만들어요
static boolean validFast(Bike b) { return ID.matcher(b.id).matches(); }           // 한 번 만든 것을 써요
```

**고친 뒤에도 1등은 늘 있어요.** 멈출 때는 순위가 아니라 목표에 닿았는지로 정해요.

![CPU가 바쁘면 프로파일러로 코드를 찾고, CPU가 한가한데 느리면 어디에 줄이 있는지 찾는 두 갈래](assets/cs17_바쁘면_한가하면.svg)

**CPU 프로파일은 일하는 시간만 보여요.** 연결을 640ms 기다린 승인도 CPU 프로파일로 보면 아무 문제가 없어 보일 거예요. 기다림을 보려면 구간 시간이나 스레드가 멈춰 있는 이유를 봐요.

<a id="^p17-s04-4"></a>

### 4.4 부하 실험이 나쁜 순간을 숨길 수 있어요 ^p17-s04-4

![답을 받아야 다음을 보내며 보낸 때부터 재면 p99가 6ms이고, 정한 시각에 보내며 보냈어야 할 때부터 재면 1,929ms인 결과](assets/cs17_멈춘_2초를_숨긴_도구.svg)

**부하 실험(load test)은** 정한 요청을 정한 속도로 보내며 재는 실험이에요. 답할 질문부터 정해요. "평소의 세 배에서 p99가 500ms 안인가?", "어디서 꺾이나?"

**답을 받아야 다음을 보내는 도구는 가장 나쁜 순간의 표본을 빠뜨려요.** 서버가 멈추면 도구도 함께 멈춰서예요. 이것을 조율된 누락(coordinated omission)이라고 불러요. 10초 동안 돌리며 서버를 중간에 2초 멈췄어요.

> [!quote]- 코드와 실제 출력 전체: 같은 멈춤을 두 방식으로 재기
> ```java title="labs/17/Omission.java"
> import java.util.*;
> import java.util.concurrent.*;
>
> /** 서버가 2초 멈췄는데 부하 실험은 괜찮다고 해요. 손님이 기다렸다 보내느냐, 제시간에 보내느냐의 차이예요. */
> public class Omission {
>     static final long START = System.nanoTime(); static final Semaphore door = new Semaphore(8);
>     static double ms() { return (System.nanoTime() - START) / 1e6; }
>     static void serve(double from, double to) throws InterruptedException {                       // 5ms 걸리는 일. 정한 구간에는 멈춰 있어요
>         door.acquire(); try { double now = ms(); if (now >= from && now < to) Thread.sleep((long) (to - now)); Thread.sleep(5); } finally { door.release(); }
>     }
>     static void show(String name, List<Double> t) { Collections.sort(t); System.out.printf("  %-28s 요청 %,5d건   p50 %4.0fms   p99 %5.0fms   최대 %5.0fms%n", name, t.size(), t.get(t.size() / 2), t.get((int) (t.size() * 0.99)), t.get(t.size() - 1)); }
>
>     public static void main(String[] args) throws Exception {
>         List<Double> closed = Collections.synchronizedList(new ArrayList<>()), open = Collections.synchronizedList(new ArrayList<>());
>         double a = ms(), stall = a + 4_000;
>         try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
>             for (int u = 0; u < 4; u++) pool.submit(() -> {                                  // 네 명이 답을 받아야 다음 것을 보내요
>                 while (ms() < a + 10_000) { double t = ms(); serve(stall, stall + 2_000); closed.add(ms() - t); Thread.sleep(5); }
>                 return null; });
>         }
>         double b = ms(), stall2 = b + 4_000;
>         try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
>             for (int i = 0; i < 3_800; i++) {                                                 // 답과 상관없이 초당 380건씩 제시간에 보내요
>                 double due = b + i / 380.0 * 1_000; while (ms() < due) Thread.sleep(0, 200_000);
>                 pool.submit(() -> { serve(stall2, stall2 + 2_000); open.add(ms() - due); return null; });
>             }
>         }
>         System.out.println("10초 동안 돌리는데 중간에 서버가 2초 멈춰요"); show("답을 받아야 다음을 보냄", closed); show("정한 시각에 보냄", open);
>     }
> }
> ```
>
> ```text title="labs/17/Omission.out"
> 10초 동안 돌리는데 중간에 서버가 2초 멈춰요
>   답을 받아야 다음을 보냄                요청 2,976건   p50    5ms   p99     6ms   최대  2000ms
>   정한 시각에 보냄                    요청 3,800건   p50    6ms   p99  1929ms   최대  2005ms
> ```

답을 기다리던 네 명이 새 요청을 안 보내서, 2초 동안의 고통이 표본 네 개로 줄었어요. 진짜 사용자는 서버가 멈췄다고 앱을 안 켜지 않아요.

| | 답을 받아야 다음(닫힌 방식) | 정한 시각에(열린 방식) |
|---|---|---|
| 흉내 내는 것 | 정해진 수의 작업자, 배치 | 서로 모르는 많은 사용자 |
| 서버가 느려지면 | 부하도 줄어요 | 부하는 그대로, 줄이 길어져요 |
| 재는 법 | 보낸 때부터 | **보냈어야 할 때부터** |

![같은 함수의 첫 호출은 28.1ms, 예열 뒤 중앙값은 0.84ms인 막대그래프](assets/cs17_첫_호출과_예열.svg)

**예열 뒤의 값과 막 켠 뒤의 값을 따로 적어요.** 처음 몇 분을 버리고 재는 것이 보통이지만, 배포 직후의 사용자는 그 처음을 겪어요.

**실험 환경이 다르면 결과도 달라요.** 데이터가 백 배 적거나, 캐시가 늘 차 있거나, 부하를 만드는 컴퓨터가 먼저 지치면 현실과 달라요. 부하 도구의 CPU도 함께 봐요.

**부하 실험은 내가 책임지는 환경에서만 해요.** 남의 서비스에 하면 공격이에요.

<a id="^p17-s05"></a>

## 05 내부 동작 원리: 3ms면 끝나는 승인이 왜 640ms를 기다렸을까요? ^p17-s05

**영수증 요청이 결제 회사의 답을 기다리는 1초 동안 DB 연결을 쥐고 있어서, 승인이 줄을 섰어요.**

![고치기 전에는 영수증이 읽기부터 쓰기까지 1초 내내 연결을 쥐고, 고친 뒤에는 읽고 돌려준 뒤 기다리고 다시 빌려 쓰는 시간 막대](assets/cs17_쥔_채_기다리기.svg)

- 풀 고갈은 원인이 아니라 증상이에요. 누가 쥐고 있는지 봐요.
- 느린 곳과 고칠 곳은 다를 수 있어요. 승인 코드는 한 글자도 안 고쳤어요.
- 같은 풀 대기라도 DB에서 놀기, 락, 계산으로 갈려요.

<a id="^p17-s05-1"></a>

### 5.1 느린 승인 하나를 구간으로 나누면 범인이 보여요 (완료 과제) ^p17-s05-1

![구간마다 걸린 시간. 연결 빌리기는 평범한 승인 0.0ms와 느린 승인 640.3ms, 갱신은 1.3ms와 0.9ms, 기록은 0.9ms와 0.5ms, 커밋은 1.1ms와 0.6ms인 표](assets/cs17_두_승인의_구간.svg)

앱 하나, 연결 10개짜리 풀에 승인 초당 60건, 영수증 초당 7건을 12초 동안 보냈어요. 영수증은 결제 회사(실습에서는 1초 걸리는 가짜 서버)를 불러요.

> [!quote]- 코드와 실제 출력 전체: 느려진 승인을 추적하고 고치기
> ```java title="labs/17/SlowRental.java"
> import com.sun.net.httpserver.*;
> import com.zaxxer.hikari.*;
> import java.net.*;
> import java.net.http.*;
> import java.sql.*;
> import java.util.*;
> import java.util.concurrent.*;
>
> /**
>  * 승인은 평소 몇 ms인데 가끔 아주 느려요. 요청마다 추적 번호를 달고, 구간마다 걸린 시간을 남겨서 범인을 찾아요.
>  * 가짜 결제 회사(1초)는 같은 컴퓨터의 다른 포트예요. 실제 결제는 하지 않아요.
>  */
> public class SlowRental {
>     record Span(String trace, String name, double at, double ms) {}
>     static final Queue<Span> spans = new ConcurrentLinkedQueue<>(); static final Queue<String> payLog = new ConcurrentLinkedQueue<>();
>     static final long ZERO = System.nanoTime(); static double now() { return (System.nanoTime() - ZERO) / 1e6; }
>     static HikariDataSource pool; static boolean fixed; static volatile int heldWhilePaying; static final HttpClient http = HttpClient.newHttpClient();
>
>     interface Work<T> { T run() throws Exception; }
>     /** 한 구간의 시작과 길이를 추적 번호와 함께 남겨요 */
>     static <T> T span(String trace, String name, Work<T> work) throws Exception {
>         double at = now(); try { return work.run(); } finally { spans.add(new Span(trace, name, at, now() - at)); }
>     }
>
>     static void approve(String trace, int bike) throws Exception {
>         try (Connection c = span(trace, "풀에서 연결 빌리기", pool::getConnection); Statement s = c.createStatement()) {
>             c.setAutoCommit(false);
>             int won = span(trace, "자전거 조건부 갱신", () -> s.executeUpdate("update slow_bike set state = 'HELD' where id = " + bike + " and state = 'AVAILABLE'"));
>             if (won == 1) span(trace, "승인 기록", () -> s.executeUpdate("insert into slow_approval (bike_id) values (" + bike + ")"));
>             span(trace, "커밋", () -> { c.commit(); return null; });
>         }
>     }
>     /** 영수증: 승인 정보를 읽고, 결제 회사에 물어보고, 결과를 적어요 */
>     static void receipt(String trace) throws Exception {
>         if (!fixed) {
>             try (Connection c = span(trace, "풀에서 연결 빌리기", pool::getConnection); Statement s = c.createStatement()) {
>                 s.executeQuery("select count(*) from slow_approval where bike_id = 1");
>                 span(trace, "결제 회사 호출", () -> pay(trace));                              // 연결을 쥔 채 1초를 기다려요
>                 s.executeUpdate("insert into slow_receipt (note) values ('ok')");
>             }
>         } else {
>             try (Connection c = span(trace, "풀에서 연결 빌리기", pool::getConnection); Statement s = c.createStatement()) { s.executeQuery("select count(*) from slow_approval where bike_id = 1"); }
>             span(trace, "결제 회사 호출", () -> pay(trace));                                  // 돌려주고 기다려요
>             try (Connection c = span(trace, "풀에서 연결 빌리기", pool::getConnection); Statement s = c.createStatement()) { s.executeUpdate("insert into slow_receipt (note) values ('ok')"); }
>         }
>     }
>     static int pay(String trace) throws Exception {
>         return http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:18081/pay")).header("traceparent", "00-" + trace + "-00f067aa0ba902b7-01").build(), HttpResponse.BodyHandlers.discarding()).statusCode();
>     }
>
>     static void run(String name) throws Exception {
>         try (Connection c = DriverManager.getConnection(url()); Statement s = c.createStatement()) {
>             s.execute("drop table if exists slow_bike, slow_approval, slow_receipt; create table slow_bike as select g as id, 'AVAILABLE' as state from generate_series(1, 5000) g; alter table slow_bike add primary key (id)");
>             s.execute("create table slow_approval (id bigserial primary key, bike_id int unique); create table slow_receipt (id bigserial primary key, note text)");
>         }
>         spans.clear(); payLog.clear(); Random r = new Random(11); double begin = now(), end = begin + 12_000, nextA = begin, nextR = begin; int bike = 0;
>         List<String> approvals = new ArrayList<>(), receipts = new ArrayList<>(); List<int[]> gauge = Collections.synchronizedList(new ArrayList<>());
>         Thread meter = Thread.ofPlatform().daemon().start(() -> { while (now() < end) { var m = pool.getHikariPoolMXBean(); gauge.add(new int[] {m.getActiveConnections(), m.getThreadsAwaitingConnection()}); try { Thread.sleep(10); } catch (InterruptedException e) { return; } } });
>         try (var users = Executors.newVirtualThreadPerTaskExecutor()) {
>             while (Math.min(nextA, nextR) < end) {                                              // 승인 초당 60건, 영수증 초당 7건. 제멋대로 와요
>                 boolean a = nextA <= nextR; double due = a ? nextA : nextR; double wait = due - now(); if (wait > 0) Thread.sleep((long) wait, (int) (wait % 1 * 1_000_000));
>                 String trace = "%016x%016x".formatted(r.nextLong(), r.nextLong());
>                 if (a) { int b = ++bike; approvals.add(trace); users.submit(() -> span(trace, "POST /v1/tenants/A/rental-approvals", () -> { approve(trace, b); return null; })); nextA += -Math.log(1 - r.nextDouble()) / 60 * 1000; }
>                 else { receipts.add(trace); users.submit(() -> span(trace, "POST /receipts", () -> { receipt(trace); return null; })); nextR += -Math.log(1 - r.nextDouble()) / 7 * 1000; }
>             }
>         }
>         meter.join(); Map<String, List<Span>> by = new HashMap<>(); for (Span s : spans) by.computeIfAbsent(s.trace, k -> new ArrayList<>()).add(s);
>         List<Span> roots = approvals.stream().map(t -> by.get(t).stream().filter(s -> s.name.startsWith("POST")).findFirst().orElseThrow()).sorted(Comparator.comparingDouble(Span::ms)).toList();
>         double mean = roots.stream().mapToDouble(Span::ms).average().orElse(0);
>         System.out.printf("[%s] 승인 %d건: 평균 %.0fms, p50 %.0fms, p95 %.0fms, p99 %.0fms, 최대 %.0fms%n", name, roots.size(), mean, at(roots, .50), at(roots, .95), at(roots, .99), roots.getLast().ms);
>         System.out.printf("  풀: 사용 중 평균 %.1f/10, 기다리는 요청 평균 %.1f, 최대 %d%n", gauge.stream().mapToInt(g -> g[0]).average().orElse(0), gauge.stream().mapToInt(g -> g[1]).average().orElse(0), gauge.stream().mapToInt(g -> g[1]).max().orElse(0));
>         if (fixed) return;
>         print("평범한 승인", by.get(roots.get(roots.size() / 2).trace)); Span slow = roots.getLast(); print("가장 느린 승인", by.get(slow.trace));
>         double from = slow.at, to = slow.at + slow.ms; System.out.println("  그 승인이 기다리는 동안 연결을 쥐고 있던 요청들");
>         Map<String, double[]> holders = new TreeMap<>();
>         for (var e : by.entrySet()) { Span root = null, got = null; for (Span s : e.getValue()) { if (s.name.startsWith("POST")) root = s; if (s.name.startsWith("풀")) got = s; }
>             double a = got.at + got.ms, z = root.at + root.ms, overlap = Math.min(z, to) - Math.max(a, from); if (overlap > 0 && !e.getKey().equals(slow.trace)) { double[] v = holders.computeIfAbsent(root.name, k -> new double[2]); v[0]++; v[1] += overlap; } }
>         holders.forEach((k, v) -> System.out.printf("    %-38s %3.0f건, 쥐고 있던 시간의 합 %,6.0fms%n", k, v[0], v[1]));
>         System.out.println("  결제 회사 쪽 기록(같은 추적 번호): " + payLog.peek());
>     }
>     static double at(List<Span> s, double p) { return s.get((int) Math.ceil(s.size() * p) - 1).ms; }
>     static void print(String title, List<Span> t) {
>         t.sort(Comparator.comparingDouble(Span::at)); double zero = t.getFirst().at; System.out.println("  " + title + "  trace=" + t.getFirst().trace.substring(0, 8) + "…");
>         for (Span s : t) System.out.printf("    %+8.1fms  %8.1fms  %s%s%n", s.at - zero, s.ms, s.name.startsWith("POST") ? "" : "└ ", s.name);
>     }
>     static String url() { return System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/lab?user=postgres&password=lab"); }
>
>     public static void main(String[] args) throws Exception {
>         HttpServer bank = HttpServer.create(new InetSocketAddress("127.0.0.1", 18081), 100); bank.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
>         bank.createContext("/pay", ex -> { String t = ex.getRequestHeaders().getFirst("traceparent"); heldWhilePaying = pool.getHikariPoolMXBean().getActiveConnections(); try { Thread.sleep(1000); } catch (InterruptedException e) { } payLog.add("traceparent=" + t.substring(0, 11) + "… 처리 1,000ms"); ex.sendResponseHeaders(200, -1); ex.close(); }); bank.start();
>         HikariConfig h = new HikariConfig(); h.setJdbcUrl(url()); h.setMaximumPoolSize(10); h.setConnectionTimeout(10_000); pool = new HikariDataSource(h);
>         for (int i = 0; i < 300; i++) { try (Connection c = pool.getConnection()) { c.createStatement().execute("select 1"); } } pay("0".repeat(32));
>         fixed = false; run("고치기 전"); fixed = true; run("고친 뒤");
>         try (Connection c = pool.getConnection(); ResultSet r = c.createStatement().executeQuery("select count(*), count(distinct bike_id) from slow_approval")) { r.next(); System.out.println("[상태 확인] 승인 " + r.getInt(1) + "건, 서로 다른 자전거 " + r.getInt(2) + "대"); }
>         for (boolean f : new boolean[] {false, true}) { fixed = f; regression(); }
>         pool.close(); bank.stop(0); System.exit(0);
>     }
>     /** 회귀 검사: 혼자 영수증을 만들 때, 결제 회사가 일하는 동안 쥐고 있는 연결은 0개여야 해요 */
>     static void regression() throws Exception {
>         heldWhilePaying = -1; receipt("%032x".formatted(1));
>         System.out.printf("[회귀 검사] %s: 결제 중에 쥔 연결 %d개 → %s%n", fixed ? "고친 코드" : "고치기 전 코드", heldWhilePaying, heldWhilePaying == 0 ? "통과" : "실패");
>     }
> }
> ```
>
> ```text title="labs/17/SlowRental.out"
> [고치기 전] 승인 689건: 평균 67ms, p50 3ms, p95 346ms, p99 553ms, 최대 642ms
>   풀: 사용 중 평균 7.3/10, 기다리는 요청 평균 4.0, 최대 43
>   평범한 승인  trace=1ff3545b…
>         +0.0ms       3.4ms  POST /v1/tenants/A/rental-approvals
>         +0.0ms       0.0ms  └ 풀에서 연결 빌리기
>         +0.1ms       1.3ms  └ 자전거 조건부 갱신
>         +1.3ms       0.9ms  └ 승인 기록
>         +2.2ms       1.1ms  └ 커밋
>   가장 느린 승인  trace=f24ccc38…
>         +0.0ms     642.4ms  POST /v1/tenants/A/rental-approvals
>         +0.0ms     640.3ms  └ 풀에서 연결 빌리기
>       +640.4ms       0.9ms  └ 자전거 조건부 갱신
>       +641.3ms       0.5ms  └ 승인 기록
>       +641.8ms       0.6ms  └ 커밋
>   그 승인이 기다리는 동안 연결을 쥐고 있던 요청들
>     POST /receipts                          16건, 쥐고 있던 시간의 합  6,312ms
>     POST /v1/tenants/A/rental-approvals     42건, 쥐고 있던 시간의 합    107ms
>   결제 회사 쪽 기록(같은 추적 번호): traceparent=00-06c1f8f7… 처리 1,000ms
> [고친 뒤] 승인 689건: 평균 3ms, p50 3ms, p95 4ms, p99 5ms, 최대 8ms
>   풀: 사용 중 평균 0.2/10, 기다리는 요청 평균 0.0, 최대 1
> [상태 확인] 승인 689건, 서로 다른 자전거 689대
> [회귀 검사] 고치기 전 코드: 결제 중에 쥔 연결 1개 → 실패
> [회귀 검사] 고친 코드: 결제 중에 쥔 연결 0개 → 통과
> ```

**먼저 증상을 숫자로 적어요.** p50 3ms, p99 553ms예요. "전체가 느린" 병이 아니라 "**가끔 크게 느린**" 병이에요.

**한 건을 구간으로 나누면 "UPDATE 쿼리 튜닝"이 후보에서 빠져요.** 쿼리를 두 배 빠르게 해도 1ms를 아껴요.

**남은 후보를 관측값으로 지워요.**

| 후보 | 맞다면 보일 것 | 본 것 | 판정 |
|---|---|---|---|
| 앱 CPU 부족 | 모든 구간이 고르게 느림, CPU 높음 | 갱신·커밋 구간은 정상 | 지움 |
| GC 멈춤 | 여러 요청이 **같은 시각에** 모든 구간에서 멈춤 | 풀 구간만 김 | 지움 |
| 느린 쿼리 | 갱신 구간이 김 | 0.9ms | 지움 |
| 락 대기 | 갱신 구간이 김 | 0.9ms | 지움 |
| 네트워크 | 앱 안의 구간 합보다 전체가 훨씬 김 | 합과 전체가 같음 | 지움 |
| **풀 고갈** | 풀 구간이 김, 사용 중이 상한에 닿음 | 사용 중 평균 7.3, 대기 최대 43명 | **남음** |

![가장 느린 승인이 기다리는 동안 연결을 쥔 시간의 합. 영수증 16건이 6,312ms, 승인 42건이 107ms인 막대그래프](assets/cs17_누가_쥐고_있었나.svg)

**"풀 고갈"은 원인이 아니라 증상이에요.** 풀이 왜 비었는지 한 번 더 물어서, 누가 연결을 쥐고 있었는지를 봐요.

![연결 10개 가운데 영수증이 초당 7건 곱하기 1초로 평균 7개를 쥐고, 남은 셋을 승인이 쓰는 그림](assets/cs17_연결_열_개의_자리.svg)

**리틀의 법칙으로 확인해요.** 잰 값(사용 중 평균 7.3개)과 맞아요. 승인은 `60 × 0.003 = 0.2개`만 써요. 하지만 영수증이 우연히 몰리면 남는 연결이 0개가 되고, 그 순간에 온 승인이 p99의 사람이에요.

**근본 원인은 코드 한 줄의 위치예요.**

![결제 호출이 연결을 쥔 try 안에 있으면 승인 p99가 553ms, 밖으로 옮기면 5ms인 결과](assets/cs17_고친_한_줄.svg)

> [!quote]- 코드 전체: 고치기 전과 고친 뒤의 영수증
> ```java title="labs/17/SlowRental.java#receipt"
> /** 영수증: 승인 정보를 읽고, 결제 회사에 물어보고, 결과를 적어요 */
> static void receipt(String trace) throws Exception {
>     if (!fixed) {
>         try (Connection c = span(trace, "풀에서 연결 빌리기", pool::getConnection); Statement s = c.createStatement()) {
>             s.executeQuery("select count(*) from slow_approval where bike_id = 1");
>             span(trace, "결제 회사 호출", () -> pay(trace));                              // 연결을 쥔 채 1초를 기다려요
>             s.executeUpdate("insert into slow_receipt (note) values ('ok')");
>         }
>     } else {
>         try (Connection c = span(trace, "풀에서 연결 빌리기", pool::getConnection); Statement s = c.createStatement()) { s.executeQuery("select count(*) from slow_approval where bike_id = 1"); }
>         span(trace, "결제 회사 호출", () -> pay(trace));                                  // 돌려주고 기다려요
>         try (Connection c = span(trace, "풀에서 연결 빌리기", pool::getConnection); Statement s = c.createStatement()) { s.executeUpdate("insert into slow_receipt (note) values ('ok')"); }
>     }
> }
> static int pay(String trace) throws Exception {
>     return http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:18081/pay")).header("traceparent", "00-" + trace + "-00f067aa0ba902b7-01").build(), HttpResponse.BodyHandlers.discarding()).statusCode();
> }
> ```

> [!caution]
> 연결을 나눠 쓰면 한 트랜잭션이 아니게 돼요. 사이에 앱이 죽으면 결제 회사는 처리했는데 영수증은 안 적혀 있을 수 있어요. 그래서 부르기 전에 "요청함"을 적고, 같은 번호로 다시 물을 수 있게 해요([13번 4.7 Saga·보상·분산 트랜잭션](13-distributed-systems.md#^p13-s04-7)). 성능을 고치다 정확성의 구멍을 만들지 않았는지 늘 확인해요. 실습 마지막의 상태 확인이 그 일이에요.

<a id="^p17-s05-2"></a>

### 5.2 풀 대기는 같아 보여도 DB를 보면 갈려요 ^p17-s05-2

![풀 10개가 다 나가고 26명쯤 기다리는 세 경우. 연결을 오래 쥐면 DB에서 8.9개가 놀고, 같은 행을 고치면 8.8개가 락을 기다리고, 인덱스가 없으면 11.3개가 계산 중인 결과](assets/cs17_같은_줄_다른_병.svg)

40명이 연결 10개를 나눠 쓰는 승인에 병목을 하나씩 심고, 계기판이 어떻게 다른지 봤어요.

> [!quote]- 코드: 심은 병목 여섯 가지
> ```java title="labs/17/Signals.java#faults"
> static void normal(int bike) throws Exception { try (Connection c = pool.getConnection()) { hold(c, bike); } }
> static void cpu(int bike) throws Exception { burn(6); normal(bike); }                                           // 앱이 계산을 많이 해요
> static void garbage(int bike) throws Exception { byte[][] junk = new byte[60][]; for (int i = 0; i < 60; i++) junk[i] = new byte[40_000]; keep = junk; normal(bike); }
> static void holdPool(int bike) throws Exception { try (Connection c = pool.getConnection()) { hold(c, bike); Thread.sleep(40); } }      // 연결을 쥔 채 바깥을 불러요
> static void sameRow(int bike) throws Exception { try (Connection c = pool.getConnection()) { hold(c, 0); } }      // 모두가 같은 행을 고쳐요
> static void slowQuery(int bike) throws Exception { try (Connection c = pool.getConnection(); Statement s = c.createStatement()) { s.executeQuery("select count(*) from sig_history where user_id = 'U" + bike + "'"); hold(c, bike); } }
> ```

> [!quote]- 코드와 실제 출력 전체: 병목마다 다른 계기판
> ```java title="labs/17/Signals.java"
> import com.sun.management.OperatingSystemMXBean;
> import com.zaxxer.hikari.*;
> import java.lang.management.*;
> import java.sql.*;
> import java.util.*;
> import java.util.concurrent.*;
> import java.util.concurrent.atomic.*;
>
> /** 같은 승인에 병목을 하나씩 심고, 그때마다 어떤 계기판이 움직이는지 봐요. -Xmx160m으로 실행해요. */
> public class Signals {
>     static final int USERS = 40, POOL = 10; static HikariDataSource pool; static volatile Object keep;
>     interface Step { void run(Connection c, int bike) throws Exception; }
>     interface Request { void run(int bike) throws Exception; }
>
>     static void normal(int bike) throws Exception { try (Connection c = pool.getConnection()) { hold(c, bike); } }
>     static void cpu(int bike) throws Exception { burn(6); normal(bike); }                                           // 앱이 계산을 많이 해요
>     static void garbage(int bike) throws Exception { byte[][] junk = new byte[60][]; for (int i = 0; i < 60; i++) junk[i] = new byte[40_000]; keep = junk; normal(bike); }
>     static void holdPool(int bike) throws Exception { try (Connection c = pool.getConnection()) { hold(c, bike); Thread.sleep(40); } }      // 연결을 쥔 채 바깥을 불러요
>     static void sameRow(int bike) throws Exception { try (Connection c = pool.getConnection()) { hold(c, 0); } }      // 모두가 같은 행을 고쳐요
>     static void slowQuery(int bike) throws Exception { try (Connection c = pool.getConnection(); Statement s = c.createStatement()) { s.executeQuery("select count(*) from sig_history where user_id = 'U" + bike + "'"); hold(c, bike); } }
>     static void hold(Connection c, int bike) throws SQLException {
>         c.setAutoCommit(false);
>         try (PreparedStatement q = c.prepareStatement("update sig_bike set version = version + 1 where id = ?")) { q.setInt(1, bike); q.executeUpdate(); }
>         try (Statement s = c.createStatement()) { s.execute("select pg_sleep(0.003)"); }                              // 3ms 동안 다른 일도 해요
>         c.commit();
>     }
>     static void burn(int ms) { long end = threadCpu() + ms * 1_000_000L; double x = 1; while (threadCpu() < end) for (int i = 0; i < 500; i++) x = Math.sqrt(x + i); keep = x; }
>     static final ThreadMXBean threads = ManagementFactory.getThreadMXBean(); static long threadCpu() { return threads.getCurrentThreadCpuTime(); }
>     static long gcMs() { return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(GarbageCollectorMXBean::getCollectionTime).sum(); }
>
>     static void run(String name, Request request, int ms) throws Exception {
>         List<Long> times = Collections.synchronizedList(new ArrayList<>()); long end = System.nanoTime() + ms * 1_000_000L;
>         var os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean(); long cpu = os.getProcessCpuTime(), gc = gcMs(), start = System.nanoTime();
>         ExecutorService ex = Executors.newFixedThreadPool(USERS);
>         for (int u = 0; u < USERS; u++) { int me = u; ex.submit(() -> { while (System.nanoTime() < end) { long t = System.nanoTime(); try { request.run(me + 1); times.add(System.nanoTime() - t); } catch (Exception e) { e.printStackTrace(); return null; } Thread.sleep(20); } return null; }); }
>         double waiting = 0, active = 0, dbActive = 0, dbLock = 0, dbIdleTx = 0; int n = 0;
>         try (Connection c = DriverManager.getConnection(url()); PreparedStatement q = c.prepareStatement("""
>                 select count(*) filter (where state = 'active' and wait_event_type is null),
>                        count(*) filter (where wait_event_type = 'Lock'),
>                        count(*) filter (where state like 'idle%') from pg_stat_activity where application_name = 'signals'""")) {
>             while (System.nanoTime() < end) {
>                 Thread.sleep(40); n++; waiting += pool.getHikariPoolMXBean().getThreadsAwaitingConnection(); active += pool.getHikariPoolMXBean().getActiveConnections();
>                 try (ResultSet r = q.executeQuery()) { r.next(); dbActive += r.getInt(1); dbLock += r.getInt(2); dbIdleTx += r.getInt(3); }
>             }
>         }
>         ex.shutdown(); ex.awaitTermination(10, TimeUnit.SECONDS); double wall = (System.nanoTime() - start) / 1e6; Collections.sort(times);
>         if (name.isEmpty()) return;
>         System.out.printf("%-18s p50 %4dms  p99 %4dms | 앱 CPU %.1f코어  GC %3.0f%% | 풀 사용 %4.1f/%d  대기 %4.1f명 | DB에서 계산 중 %3.1f  락 대기 %3.1f  놀고 있음 %3.1f%n", name, times.get(times.size() / 2) / 1_000_000, times.get(times.size() * 99 / 100) / 1_000_000,
>             (os.getProcessCpuTime() - cpu) / 1e6 / wall, 100.0 * (gcMs() - gc) / wall, active / n, POOL, waiting / n, dbActive / n, dbLock / n, dbIdleTx / n);
>     }
>     static String url() { return System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/lab?user=postgres&password=lab"); }
>
>     public static void main(String[] args) throws Exception {
>         try (Connection c = DriverManager.getConnection(url()); Statement s = c.createStatement()) {
>             s.execute("drop table if exists sig_bike, sig_history; create table sig_bike as select g as id, 0 as version from generate_series(0, 100) g; alter table sig_bike add primary key (id)");
>             s.execute("create table sig_history as select g as id, 'U' || g % 5000 as user_id from generate_series(1, 400000) g; analyze sig_history");      // user_id에 인덱스가 없어요
>         }
>         HikariConfig h = new HikariConfig(); h.setJdbcUrl(url()); h.setMaximumPoolSize(POOL); h.setConnectionTimeout(10_000); h.addDataSourceProperty("ApplicationName", "signals"); pool = new HikariDataSource(h);
>         run("", Signals::normal, 3_000);
>         run("정상", Signals::normal, 4_000); run("앱의 계산", Signals::cpu, 4_000); run("많은 쓰레기", Signals::garbage, 4_000);
>         run("연결을 오래 쥠", Signals::holdPool, 4_000); run("같은 행의 락", Signals::sameRow, 4_000); run("인덱스 없는 쿼리", Signals::slowQuery, 4_000);
>         pool.close();
>     }
> }
> ```
>
> ```text title="labs/17/Signals.out"
> 정상                 p50    5ms  p99    9ms | 앱 CPU 0.4코어  GC   1% | 풀 사용  8.8/10  대기  0.6명 | DB에서 계산 중 0.3  락 대기 0.0  놀고 있음 2.5
> 앱의 계산              p50   47ms  p99   83ms | 앱 CPU 3.5코어  GC   0% | 풀 사용  6.1/10  대기  1.1명 | DB에서 계산 중 0.1  락 대기 0.0  놀고 있음 7.4
> 많은 쓰레기             p50    7ms  p99   36ms | 앱 CPU 0.9코어  GC  16% | 풀 사용  8.8/10  대기  1.7명 | DB에서 계산 중 0.2  락 대기 0.0  놀고 있음 3.0
> 연결을 오래 쥠           p50  165ms  p99  175ms | 앱 CPU 0.1코어  GC   0% | 풀 사용 10.0/10  대기 25.7명 | DB에서 계산 중 0.0  락 대기 0.0  놀고 있음 8.9
> 같은 행의 락            p50  186ms  p99  355ms | 앱 CPU 0.1코어  GC   0% | 풀 사용 10.0/10  대기 26.3명 | DB에서 계산 중 0.1  락 대기 8.8  놀고 있음 0.2
> 인덱스 없는 쿼리          p50  261ms  p99  334ms | 앱 CPU 0.1코어  GC   0% | 풀 사용 10.0/10  대기 27.2명 | DB에서 계산 중 11.3  락 대기 0.0  놀고 있음 0.7
> ```

**풀을 키우기 전에 DB 쪽을 봐요.** 그림의 세 경우 모두 앱에서는 풀 10개가 다 나갔고, 26명쯤 기다리고, 앱 CPU는 0.1코어로 한가했어요. 병마다 고칠 곳이 달라요.

| 병목 | 갈라 주는 신호 | 고칠 곳 | 풀을 키우면 |
|---|---|---|---|
| 앱의 계산 | 앱 CPU가 코어 수에 닿음, 풀은 여유 | 프로파일러로 찾은 코드, 그다음 Pod | 도움 안 됨 |
| 많은 쓰레기 | GC 시간 비율이 오름, p50은 괜찮고 p99만 나쁨 | 할당 줄이기, 힙 크기 | 도움 안 됨 |
| 연결을 오래 쥠 | 연결은 다 나갔는데 DB에서는 **놀고 있음** | 바깥 호출을 연결 밖으로 | 잠깐 나아 보임 |
| 같은 행의 락 | DB의 **락 대기**가 많음 | 트랜잭션 짧게, 행 나누기 | **더 나빠짐** |
| 인덱스 없는 쿼리 | DB가 **계산 중**, DB CPU 높음 | 인덱스, 쿼리 | **더 나빠짐** |

(인덱스 없는 쿼리의 "계산 중 11.3"이 풀의 10보다 큰 것은 PostgreSQL이 큰 표를 읽을 때 도우미 프로세스를 함께 쓰기 때문이에요.)

**디스크와 네트워크도 같은 생각으로 봐요.** DB가 계산 중도 락 대기도 아니고 `IO`를 기다리면 디스크예요. 앱이 소켓에서 읽기를 기다리면 상대가 느리거나 길이 느린 거예요. 상대의 추적 번호로 상대 쪽 시간을 견줘요. 상대는 10ms 걸렸다는데 나는 500ms를 기다렸다면 그 사이(네트워크, 상대의 접속 대기줄)예요.

![앱 CPU가 꽉 찼으면 프로파일러와 GC를 보고, 아니면 풀이 다 나갔는지 보고, 다 나갔으면 DB에서 그 연결이 무엇을 하는지 보는 순서](assets/cs17_좁혀_가는_순서.svg)

**DB에서 놀고 있으면 앱 코드, 락을 기다리면 트랜잭션, 계산 중이면 쿼리를 고쳐요.** 표를 외우기보다 이 순서를 기억하세요.

<a id="^p17-s06"></a>

## 06 심화 개념: 1%만 느리면 괜찮지 않을까요? ^p17-s06

**화면 하나가 요청을 100개 부르면, 하나라도 느릴 확률이 63%예요.**

![요청을 1개 부르면 1.0%, 10개면 9.6%, 50개면 39.5%, 100개면 63.4%의 확률로 하나라도 p99보다 느린 막대그래프](assets/cs17_하나라도_느릴_확률.svg)

- 장애 중에는 원인보다 먼저 사용자를 덜 아프게 해요.
- 회귀 검사는 고치기 전 코드에서 실패해야 믿을 수 있어요.
- 고치기 전에 가장 잘됐을 때의 이득을 계산해요.

<a id="^p17-s06-1"></a>

### 6.1 부르는 요청이 많을수록 꼬리가 앞으로 나와요 ^p17-s06-1

![첫 요청이 p95 시간이 지나도 답이 없으면 다른 서버에도 묻고, 먼저 온 답을 쓰는 시간 막대](assets/cs17_한_번_더_묻기.svg)

하나라도 느릴 확률은 `1 − 0.99ⁿ`이에요. 서로 상관없이 느려진다고 가정한 값이에요. 구글의 논문 "The Tail at Scale"에도 서버 100대에 나눠 묻는 같은 계산이 나와요([해설](https://blog.acolyer.org/2015/01/15/the-tail-at-scale/)).

**그래서 뒤쪽 서비스일수록 p99.9를 봐요.** 뒤의 1%가 앞의 과반수가 될 수 있으니까요.

| 줄이는 방법 | 어떻게 | 조심할 것 |
|---|---|---|
| 부르는 수를 줄이기 | 한 번에 묶어 묻기 | 하나가 느리면 묶음이 느려요 |
| 없어도 되는 것은 빼고 답하기 | 추천이 200ms를 넘으면 빼고 그려요 | 무엇이 없어도 되는지 업무가 정해요 |
| 늦으면 한 번 더 묻기(hedging) | p95가 지나도 답이 없으면 다른 서버에도 물어요. 추가 부하는 약 5% | **읽기나 멱등한 요청에만.** 몰릴 때는 꺼야 해요 |

**승인을 한 번 더 물으려면 같은 멱등 키가 꼭 필요해요.** 없으면 두 번 승인돼요.

<a id="^p17-s06-2"></a>

### 6.2 급한 불을 끄는 일과 다시 안 나게 하는 일은 달라요 (완료 과제) ^p17-s06-2

![장애를 알아챈 뒤 11분에 영수증의 동시 처리를 제한해 완화하고, 다음 날 결제 호출을 연결 밖으로 옮겨 고친 시간표](assets/cs17_완화와_수정.svg)

불이 났을 때 누전인지 가스인지 따지기 전에 사람을 내보내는 것과 같아요. **불과 다른 점**은 서버는 증거를 남기고 고칠 수 있다는 거예요. 다시 켜기 전에 스레드 덤프와 `pg_stat_activity`를 10초만 들여 저장해요.

| 단계 | 묻는 것 | 이번 사례 |
|---|---|---|
| 알아채기 | 사용자가 무엇을 겪나? | 승인 p99가 500ms를 넘음 |
| 긴급 완화 | 가장 빨리 덜 아프게 하려면? | 영수증의 동시 처리를 3개로 제한 |
| 원인 찾기 | 어떤 증거가 무엇을 지우나? | [후보를 관측값으로 지운 표](#^p17-s05-1) |
| 근본 수정 | 같은 일이 **일어날 수 없게** 하려면? | 결제 호출을 연결 밖으로 |
| 회귀 검증 | 고치기 전 코드가 **실패하는** 검사가 있나? | 결제 중에 쥔 연결을 세는 검사 |
| 재발 방지 | 다음에는 더 빨리 알려면? | 풀 대기 알림, 검토 목록 |

**긴급 완화의 근거도 계산이에요.** 영수증을 동시에 3개로 막으면 연결을 많아야 3개 쥐니 승인에 7개가 남아요. 대신 영수증은 밀려요. `7건/초`가 오는데 `3건/초`만 처리하니 1분에 240건씩 쌓여요. 그래서 이것은 **몇 분짜리 반창고**이고, 영수증은 나중에 다시 만들 수 있으니 이쪽을 희생하는 거예요. 풀을 10개에서 30개로 늘리는 것도 급할 때는 가능하지만 DB의 연결 예산([15번 6.1 연결 예산 나누기](15-infrastructure.md#^p15-s06-1))을 먼저 확인해요.

![결제 중에 쥔 연결을 세는 검사. 고치기 전 코드는 1개라 실패하고 고친 코드는 0개라 통과하는 그림](assets/cs17_실패하는_검사.svg)

**회귀 검사는 시간이 아니라 원인이 된 성질을 봐요**([10번 6.1 리팩터링과 회귀 방지](10-software-engineering.md#^p10-s06-1)). "p99가 100ms 아래"로 검사하면 컴퓨터가 바쁜 날 이유 없이 실패해요. 쥔 연결의 수는 느린 컴퓨터에서도 같은 답이 나와요.

**코드: 결제 중에 쥔 연결은 0개여야 해요**

```java title="labs/17/SlowRental.java#regression"
/** 회귀 검사: 혼자 영수증을 만들 때, 결제 회사가 일하는 동안 쥐고 있는 연결은 0개여야 해요 */
static void regression() throws Exception {
    heldWhilePaying = -1; receipt("%032x".formatted(1));
    System.out.printf("[회귀 검사] %s: 결제 중에 쥔 연결 %d개 → %s%n", fixed ? "고친 코드" : "고치기 전 코드", heldWhilePaying, heldWhilePaying == 0 ? "통과" : "실패");
}
```

**사후 기록(postmortem)은** 다음 사람을 위한 글이에요. 사람을 탓하지 않아요. "누가 실수했나"로 끝나면 다음 사람이 숨기고, "왜 그 실수가 배포까지 갈 수 있었나"를 물으면 고칠 것이 나와요([SRE, 서비스 운영의 좋은 습관](https://sre.google/sre-book/service-best-practices/)). 이번 사례로 써 본 것이에요. 시각과 영향 범위는 **연습용으로 꾸민 것**이고, 지연과 연결 수는 실습에서 잰 값이에요.

> [!example]- 예시 전체: 영수증 발급이 대여 승인을 느리게 한 일의 사후 기록
> ```text
> 제목      영수증 발급이 대여 승인을 느리게 한 일
> 영향      18:10~18:42(32분), 승인의 약 5%가 340ms 넘게, 1%가 550ms 넘게 걸림. 두 번 승인된 건 0건
> 알아챈 때 18:21. 고객 문의가 먼저. 우리 알림은 평균에 걸려 있어 울리지 않음
>
> 시간순
>   18:10  결제 회사의 응답이 0.2초에서 1초로 느려짐
>   18:21  고객 문의 3건. 승인 p99가 553ms임을 확인
>   18:26  느린 승인의 추적에서 640ms가 연결 대기임을 확인
>   18:29  영수증 동시 처리를 3개로 제한. p99가 돌아옴          ← 긴급 완화
>   18:42  밀린 영수증 처리 방법을 정하고 상황 종료
>   다음 날 결제 호출을 연결 밖으로 옮겨 배포                  ← 근본 수정
>
> 근본 원인  영수증 코드가 DB 연결을 쥔 채 바깥 서비스를 기다림
> 퍼진 이유  승인과 영수증이 같은 연결 풀을 씀. 결제 호출의 시간 제한이 30초
> 잘된 것    추적 번호 덕분에 5분 만에 구간을 찾음
> 운이 좋았던 것  결제 회사가 완전히 멈추지는 않음. 멈췄다면 승인도 멈췄음
>
> 할 일(맡은 사람, 날짜는 실제로 적어요)
>   1. 연결을 쥔 채 바깥을 부르는지 확인하는 회귀 검사 추가        막기
>   2. 승인과 영수증의 연결 풀 분리                               퍼짐 줄이기
>   3. 결제 호출의 시간 제한을 2초로                              퍼짐 줄이기
>   4. 승인 p99와 풀 대기 수에 알림                               빨리 알기
> ```

**할 일에는 사람이 조심하지 않아도 막히는 것이 하나는 있어야 해요.** "더 조심하기", "교육하기"뿐이라면 기록이 끝난 것이 아니에요.

<a id="^p17-s06-3"></a>

### 6.3 고치기 전에 가장 잘됐을 때를 계산해요 ^p17-s06-3

![느린 승인의 UPDATE를 고치면 1.001배, 평범한 승인의 UPDATE는 1.6배, 느린 승인의 풀 대기는 약 300배까지 빨라질 수 있는 비교](assets/cs17_가장_잘됐을_때.svg)

전체 시간의 비율이 p인 부분을 s배 빠르게 하면 전체는 `1 ÷ ((1 − p) + p ÷ s)`배예요([11번 6.4 암달의 법칙](11-concurrency.md#^p11-s06-4)).

| 고칠 것 | 차지하는 비율 |
|---|---|
| 느린 승인의 UPDATE | 0.9 ÷ 642 = 0.1% |
| 평범한 승인의 UPDATE | 1.3 ÷ 3.4 = 38% |
| 느린 승인의 풀 대기 | 640 ÷ 642 = 99.7% |

**같은 UPDATE라도 어느 요청을 고치려는지에 따라 답이 달라요.** p99를 고치려면 느린 요청을, 서버 비용을 줄이려면 평범한 요청을 봐요.

<a id="^p17-s07"></a>

## 07 대안과 트레이드오프 ^p17-s07

| 선택 | 얻는 것 | 내주는 것 | 맞는 때 |
|---|---|---|---|
| 풀을 키우기 | 급할 때 설정 하나로 | DB의 부담, 원인이 숨음 | 연결이 놀고 있고 예산이 남을 때 |
| 서버를 늘리기 | 코드를 안 고쳐요 | 돈, 연결 수 | 앱 CPU가 병목일 때 |
| 캐시 | 큰 폭의 감소 | 낡음, 비었을 때의 몰림 | 같은 읽기가 되풀이될 때 |
| 묶어서 처리(batch) | 처리량 | 하나하나의 지연 | 알림, 통계 |
| 비동기로 넘기기 | 응답이 빨라져요 | 완료를 따로 알려야 해요 | 영수증처럼 나중에 해도 될 때 |
| 알고리즘·쿼리 고치기 | 가장 오래가는 이득 | 찾는 시간 | 프로파일이 한 곳을 가리킬 때 |

![100건을 모아 한 번에 저장할 때 첫 번째 요청은 나머지 99건이 올 때까지 기다리는 그림](assets/cs17_모아서_처리하면.svg)

**처리량과 지연은 자주 부딪혀요.** 100건을 모아 한 번에 저장하면 처리량은 오르지만 지연은 나빠져요. 무엇이 목표인지 정하지 않으면 둘 다 "개선"이고 둘 다 "악화"예요.

**추적은 느리거나 실패한 요청만 모두 남겨요.** 전부 남기면 비싸고, 1%만 남기면 느린 요청을 놓쳐요. 끝나 봐야 느린지 아니, 잠깐 모아 뒀다가 고르는 장치가 필요해요.

**돌멩이 서비스의 선택.** 모든 승인의 구간 시간을 메트릭으로(풀 대기 포함), 500ms를 넘거나 실패한 요청은 추적 전체를, 나머지는 1%를 남기겠어요. 직접 만들지 않고 OpenTelemetry 같은 표준 도구를 써요. 실습의 `span()`은 원리를 보려고 만든 거예요.

<a id="^p17-s08"></a>

## 08 코드와 실습 ^p17-s08

**준비물.** JDK 25. `Signals`와 `SlowRental`은 [07번의 PostgreSQL](07-databases.md#^p07-s08)과 [15번에서 받은 jar 넷](15-infrastructure.md#^p15-s08)이 필요해요. 아래는 `labs/17`에서 실행해요.

```bash
java Percentile.java; java Busy.java                                  # 계산만
java Little.java; java Omission.java                                  # 20초쯤씩
./profile.sh                                                          # JFR
java -Xmx160m -XX:+UseSerialGC -cp "../15/lib/*" Signals.java         # 병목별 계기판
java -cp "../15/lib/*" SlowRental.java                                # 느린 승인 추적
```

`Signals`에 `-Xmx160m`을 주는 것은 쓰레기 줄에서 GC가 자주 일어나게 하려는 거예요. 실습용 표(`sig_*`, `slow_*`)는 실행할 때마다 지우고 다시 만들어요.

| 실습 | 답하는 질문 |
|---|---|
| `Percentile.java` | 평균은 같은데 꼬리가 다를 수 있나? p99를 평균 내면? |
| `Little.java` | 300 × 0.08은 정말 24인가? |
| `Busy.java` | 90%와 95%는 얼마나 다른가? |
| `Omission.java` | 부하 도구가 나쁜 순간을 숨기나? |
| `profile.sh` | CPU를 어디에 쓰나? |
| `Signals.java` | 같은 풀 대기의 서로 다른 원인은 어디서 갈리나? |
| `SlowRental.java` | 느린 요청 하나의 범인은 누구인가? |

**직접 바꿔 보기.** 리틀의 법칙으로 먼저 예상하고, 돌려 본 뒤 풀이와 견줘요.

- **풀 늘리기.** `SlowRental`에서 풀을 10에서 20으로 늘리면 고치기 전 코드의 p99는 어떻게 될까요?

> [!success]- 풀이: 풀 늘리기
> p99가 553ms에서 7ms로 좋아져요. 영수증이 평균 7개를 쥐니 20개면 거의 안 모자라거든요. **그래서 위험해요.** 고친 것처럼 보이지만 결제 회사가 3초로 느려지면 `7 × 3 = 21개`로 다시 터져요.

- **영수증 늘리기.** 영수증을 초당 7건에서 12건으로 늘리면요?

> [!success]- 풀이: 영수증 늘리기
> `12 × 1 = 12개 > 10개`라 정상 상태가 없어요. 12초만 돌렸는데도 승인의 p50까지 986ms로 무너지고 최대 144명이 줄을 섰어요. 더 오래 돌리면 더 나빠져요. 초당 7건과 12건의 차이가 "가끔 느림"과 "모두 느림"을 갈라요.

- **창구 나누기.** `Busy`에서 창구 4개를 창구 1개짜리 넷으로 나누면(손님도 넷으로 나눠요) 어떤 칸과 같아질까요?

> [!success]- 풀이: 창구 나누기
> "창구 1개" 칸과 같아요. 줄을 나누면 빈 창구를 두고도 기다려요. (돌리지 않고 식으로 생각한 답이에요.)

<a id="^p17-s09"></a>

## 09 실무 적용 ^p17-s09

**대시보드의 첫 화면(위에서 아래로)**

1. 사용자의 증상: 승인의 성공률, p50, p99, 초당 요청
2. 포화도: 앱 CPU, **풀 사용과 대기**, 스레드, 힙과 GC 시간
3. 의존하는 것: DB의 활성·락 대기·유휴 연결, 바깥 호출마다의 p99와 실패율
4. 최근 배포와 설정 변경의 표시. 장애의 첫 질문은 "무엇이 바뀌었나"예요

**시간 제한은 안쪽을 바깥쪽보다 짧게 정해요.** 사용자가 3초를 기다린다면 앱은 2.5초, DB와 바깥 호출은 1\~2초예요. 거꾸로면 사용자는 떠났는데 서버는 계속 일해요. 풀에서 기다리는 시간의 제한도 꼭 정해요. HikariCP의 기본값은 30초라, 그대로 두면 사용자의 제한보다 훨씬 길어요.

**Spring Boot라면 풀 대기에 알림을 걸어요.** Micrometer가 HTTP 요청 시간과 HikariCP의 사용 중, 대기 수, 연결을 빌리는 데 걸린 시간을 메트릭으로 내니, 켜져 있는지 확인해요. `@Transactional` 메서드 안에서 바깥 API를 부르는 코드를 찾는 것은 이 파트의 사고를 막는 가장 싼 검토예요.

**최적화를 시작하기 전 점검표**

- [ ] 목표가 숫자인가요? 닿으면 멈출 수 있나요?
- [ ] 지금 값을 같은 방법으로 두 번 재서 비슷한가요?
- [ ] 어느 구간이 얼마를 차지하는지 아나요?
- [ ] 가장 잘됐을 때의 이득을 계산했나요?
- [ ] 정확성을 확인할 방법이 있나요? 빨라졌는데 틀리면 실패예요

<a id="^p17-s10"></a>

## 10 장애와 해결: 알림은 조용한데 문의가 와요 ^p17-s10

![지도와 승인을 섞은 평균은 5.7ms이고, 승인이 열 배 느려져도 약 40ms라 300ms 기준에 닿지 않는 막대그래프](assets/cs17_울리지_않는_알림.svg)

느려진 원인은 찾았으니([느려진 대여 요청 추적](#^p17-s05-1)), 여기서는 **왜 늦게 알았는가**를 고쳐요.

**증상.** 승인 문의가 쌓이는데 알림은 하나도 안 울렸어요. 알림은 "5분 평균 응답 시간 > 300ms"예요.

**원인 후보**

| 후보 | 확인 |
|---|---|
| 평균이 꼬리를 덮음 | 같은 시각의 p50과 p99를 나란히. 평균 67ms, p99 553ms |
| 재는 곳이 사용자와 멂 | 앱이 요청을 받은 뒤부터 재나요? 앞의 접속 대기줄은 빠져요 |
| 실패가 빠짐 | 시간 초과로 끊긴 요청은 "응답 시간"에 안 들어갈 수 있어요 |
| 다른 기능에 묻힘 | 초당 1,000건의 지도와 60건의 승인을 한 숫자로 섞었나요? |

**확인.** 넷 다 조금씩 맞았어요. 그중 다른 기능에 묻힌 것이 컸어요. 지도(초당 1,000건, 2ms)와 승인(60건, 67ms)을 섞은 평균은 `(1,000 × 2 + 60 × 67) ÷ 1,060 ≈ 5.7ms`예요. 그래서 300ms 알림은 승인이 열 배 느려져도 안 울려요.

**긴급 완화.** 승인만의 p99 알림을 바로 추가해요. 틀리게 울리더라도 지금은 놓치는 것보다 나아요.

**근본 해결.** 알림을 SLO에 걸어요. "승인 중 500ms를 넘거나 실패한 비율"이 **오류 예산을 빠르게 쓰고 있을 때** 울려요. 예를 들어 한 시간 동안의 비율이 허용치의 14배쯤이면 바로 깨우고, 하루 동안 조금 넘으면 아침에 볼 할 일로 만들어요. 값은 팀이 정해요.

**재검증.** 스테이징에서 영수증 때문에 승인이 느려지는 상황을 일부러 만들고 몇 분 만에 울리는지 재요. 정상인 날 일주일 동안 헛울림이 없는지도 봐요. 너무 자주 우는 알림은 꺼진 알림과 같아요.

<a id="^p17-s11"></a>

## 11 다른 CS 분야와의 연결 ^p17-s11

- **확률과 통계**: 분포를 숫자 하나로 줄이면 잃는 것이 있어요. 백분위는 순서로 만든 요약이에요.
- **운영체제**: 스케줄러의 준비 줄, 디스크의 요청 줄도 같은 대기 이론을 따라요. CPU 제한으로 멈추는 것도 줄이에요([03번 6.2 CPU 한도와 스로틀링](03-operating-systems.md#^p03-s06-2)).
- **데이터베이스**: 락과 연결은 "쥐고 있는 시간"이 비용이에요. 짧은 트랜잭션이 성능의 규칙이기도 한 이유예요.
- **언어와 런타임**: GC와 예열은 꼬리와 시작을 나쁘게 해요.
- **소프트웨어 공학**: 고치기 전 코드에서 실패하는 검사, 탓하지 않는 기록은 같은 생각이에요. 사람이 아니라 장치로 막아요.

**"B17이 확보됐다"를 두 층에서 보기.** DB에서는 0.9ms 만에 참이 된 사실이에요. 사용자에게는 **642ms 뒤에야** 참이 된 사실이에요. 그 사이의 640ms 동안 아무 일도 안 일어났어요. 줄을 섰을 뿐이에요. 성능을 고친다는 것은 대개 사실이 되는 시간이 아니라 **사실이 되기를 기다리는 시간**을 줄이는 일이에요.

<a id="^p17-s12"></a>

## 12 흔한 오해 ^p17-s12

**"평균이 그대로니 문제가 없어요."**
- 그럴듯한 이유: 대부분의 대시보드 첫 칸이 평균이에요.
- 반례: 평균이 60ms로 같은 두 서비스의 p99는 79ms와 1,510ms였어요.
- 정확한 표현: 평균은 자원 계산에, 백분위는 사용자 경험에 써요.

**"초당 300건, 80ms니까 스레드는 24개면 돼요."**
- 그럴듯한 이유: `300 × 0.08 = 24`가 맞아요.
- 반례: 실제로 세어 보니 평균은 23건이지만 많을 때는 40건이었어요.
- 정확한 표현: 24는 안에 있는 요청의 **평균**이에요. 자리는 몰림과 여유를 더해서 정해요.

**"풀 대기가 기니 풀을 키워야 해요."**
- 그럴듯한 이유: 줄이 있으니 창구를 늘리면 될 것 같아요.
- 반례: 락과 느린 쿼리도 풀 대기로 보여요. 이때 키우면 DB만 더 바빠요.
- 정확한 표현: 그 연결들이 DB에서 무엇을 하는지 보고 정해요.

**"CPU가 20%니 서버는 여유가 있어요."**
- 그럴듯한 이유: CPU가 가장 눈에 띄는 숫자예요.
- 반례: 연결을 오래 쥐거나, 같은 행을 다투거나, 인덱스가 없던 실습에서 앱 CPU는 0.1코어였는데 지연은 서른 배가 넘었어요.
- 정확한 표현: CPU가 한가하고 느리면 기다리는 거예요. 줄을 찾아요.

**"부하 실험에서 p99가 6ms였어요. 안전해요."**
- 그럴듯한 이유: 도구가 직접 잰 값이에요.
- 반례: 서버가 2초 멈췄는데도 6ms로 나왔어요. 멈춘 동안 요청을 안 보냈으니까요.
- 정확한 표현: 보냈어야 할 때부터 재는 도구인지 확인해요.

<a id="^p17-s13"></a>

## 13 면접과 꼬리 질문 ^p17-s13

### Q17-01 평균은 그대로인데 느리다는 문의 (개념형)

평균 응답 시간은 지난달과 같은데 "너무 느리다"는 문의가 늘었어요. 어떻게 이런 일이 생기나요? 무엇을 재고, 무엇에 알림을 걸겠어요?

> [!success]- 30초 답변
> 평균은 빠른 다수가 느린 소수를 덮기 때문입니다. 50명 중 한 명이 1초를 넘어도 평균은 거의 변하지 않고, 심하면 p95에서도 보이지 않습니다. 그래서 기능별로 p50, p95, p99와 실패율을 나눠 봅니다. 지도와 승인을 한 숫자로 섞지 않습니다. 서버별 p99를 평균 내지 않고 요청을 모아 다시 구합니다. 알림은 평균이나 CPU가 아니라 "승인 중 500ms를 넘거나 실패한 비율"처럼 사용자가 겪는 증상에, 오류 예산을 쓰는 속도로 걸겠습니다.

이어서 물을 만한 질문이에요.

- p99도 놓치는 것이 있나요?
- 요청이 1분에 30건뿐이면요?

심화 설명과 채점 기준은 [문제집의 Q17-01](../INTERVIEW.md#^q17-01)에 있어요.

### Q17-02 초당 300건, 80ms (추적형)

정상 상태에서 초당 300건이 들어오고 평균 80ms를 머물러요. 시스템 안에는 평균 몇 건이 있나요? 그럼 스레드는 24개면 되나요? 요청마다 DB 연결을 20ms씩 쥔다면 연결은 몇 개쯤 준비하겠어요?

> [!success]- 30초 답변
> 리틀의 법칙으로 300 곱하기 0.08초, 평균 24건입니다. 스레드가 24개면 된다는 뜻은 아닙니다. 24는 평균이고 도착이 몰리면 더 많아지며, 80ms 중 얼마가 CPU를 쓰는 시간인지에 따라 필요한 자원이 다릅니다. 연결은 같은 식을 연결의 경계에 적용해 300 곱하기 0.02초, 평균 6개가 나가 있습니다. 6개로 맞추면 바쁜 비율이 100%라 줄이 끝없이 길어지므로, 60% 안팎을 목표로 10개쯤에서 시작해 부하 실험으로 확인하겠습니다.

이어서 물을 만한 질문이에요.

- 체류 시간이 80ms에서 160ms로 늘면요?
- 가상 스레드를 쓰면 이 계산이 필요 없나요?

심화 설명과 채점 기준은 [문제집의 Q17-02](../INTERVIEW.md#^q17-02)에 있어요.

### Q17-03 풀에서 기다리는 승인 (장애·설계형)

승인의 p50은 3ms, p99는 550ms예요. 느린 요청의 추적을 보니 시간의 99%가 DB 연결을 빌리는 구간이에요. 앱 CPU는 10%예요. 원인을 어떻게 좁히고, 지금 당장과 이번 주에 각각 무엇을 하겠어요? 고쳤다는 것은 어떻게 증명하나요?

> [!success]- 30초 답변
> 풀 고갈은 증상이므로 누가 왜 연결을 쥐고 있는지 봅니다. DB에서 그 연결들이 놀고 있으면 앱이 연결을 쥔 채 다른 일을 하는 것이고, 락 대기면 긴 트랜잭션, 계산 중이면 느린 쿼리입니다. 놀고 있다면 트랜잭션 안의 바깥 호출을 의심하고, 초당 건수 곱하기 쥔 시간으로 확인합니다. 당장은 그 기능의 동시 처리를 제한해 승인을 살립니다. 이번 주에는 바깥 호출을 연결 밖으로 옮기고 풀을 나눕니다. 증명은 고치기 전 코드에서 실패하는 검사와, 같은 부하에서의 p99, 그리고 승인의 정확성 확인입니다.

이어서 물을 만한 질문이에요.

- 회귀 검사를 "p99 < 100ms"로 만들면요?
- 사후 기록에 무엇을 꼭 넣나요?

심화 설명과 채점 기준은 [문제집의 Q17-03](../INTERVIEW.md#^q17-03)에 있어요.

<a id="^p17-s14"></a>

## 14 복습 문제와 해설 ^p17-s14

답을 먼저 적어 본 뒤에 풀이를 펼쳐요.

**1. 계산.** 초당 200건, 평균 체류 150ms인 API가 있어요. 안에 있는 요청은 평균 몇 건인가요? 이 API가 연결을 30ms 동안 쥔다면 평균 몇 개의 연결이 나가 있나요? 풀이 6개면 충분할까요?

> [!success]- 풀이
> `200 × 0.15 = 30건`. 연결은 `200 × 0.03 = 6개`예요. 풀이 6개면 **평균과 똑같아서** 바쁜 비율이 100%예요. 줄이 끝없이 길어져요. 50%에서 70% 사이로 돌게 하려면 9개에서 12개예요. 먼저 30ms를 줄일 수 있는지 봐요.

**2. 읽기.** p50 20ms, p95 25ms, p99 2,300ms, 평균 45ms예요. 어떤 모양의 문제인가요? 가장 먼저 무엇을 보겠어요?

> [!success]- 풀이
> 대부분은 고르게 빠르고 1\~2%만 백 배 느려요. 계산이 느린 것이 아니라 **가끔 무언가를 기다리는** 모양이에요. 느린 요청 몇 개의 추적을 봐요. 풀 대기, 락, GC, 바깥 호출의 재시도 중 어디에 시간이 몰리는지요. 느린 요청들이 같은 시각에 몰리는지도 봐요. 몰리면 GC나 배포, 흩어지면 줄이에요.

**3. 고르기.** 앱 CPU 15%, GC 1%, 풀 사용 20/20, 대기 35명, DB의 활성 연결 20개, 그중 18개가 락 대기예요. 원인은 무엇이고, 풀을 40으로 키우면 어떻게 되나요?

> [!success]- 풀이
> 같은 행을 놓고 다투는 락이에요. 연결 20개 중 18개가 앞사람을 기다려요. 풀을 40으로 키우면 38명이 DB 안에서 기다릴 뿐 처리량은 그대로이고, 락을 관리하는 비용이 늘어요. 어떤 행인지, 쥔 트랜잭션이 무엇을 하느라 오래 쥐는지 찾아요.

**4. 실험 비판.** 팀원이 "사용자 50명, 답을 받으면 바로 다음 요청"으로 1분 실험해서 초당 2,000건, p99 40ms라고 보고했어요. 무엇을 묻겠어요?

> [!success]- 풀이
> 이렇게 물어요.
>
> - 답을 받아야 다음을 보냈으니 서버가 멈춘 동안의 표본이 빠지지 않았나요?
> - 예열 구간을 뺐나요?
> - 데이터 크기와 캐시 상태가 실제와 같나요?
> - 부하를 만든 컴퓨터의 CPU는 괜찮았나요?
> - 실제 최대치는 초당 몇 건이고, 2,000건은 서버의 한계인가요 아니면 50명의 한계인가요?
>
> `50 ÷ 2,000 = 25ms`라서, 평균 25ms인 서버에 50명이면 딱 2,000건이에요. **도구의 한계를 잰 것**일 수 있어요.

**5. 기록.** 사후 기록의 할 일이 "배포 전에 꼼꼼히 확인한다" 하나예요. 무엇이 부족하고 어떻게 바꾸겠어요?

> [!success]- 풀이
> 사람의 주의에 기대요. 같은 상황의 다른 사람이 또 놓쳐요. "연결을 쥔 채 바깥을 부르면 실패하는 검사"처럼 **놓쳐도 막히는 장치**, "풀 대기 5명이 1분 넘으면 알림"처럼 **더 빨리 아는 장치**로 바꾸고, 맡을 사람과 날짜를 적어요.

<a id="^p17-s15"></a>

## 15 핵심 요약과 근거 ^p17-s15

**내 말로 설명할 수 있어야 할 문장**

- 평균은 느린 소수를 숨겨요. 백분위는 합치거나 평균 낼 수 없어요.
- 지연은 기다린 시간과 일한 시간의 합이에요. 고치는 방법이 서로 달라요.
- L = λ × W. 300건/초 × 0.08초 = 평균 24건이고, 필요한 스레드 수가 아니에요.
- 줄은 100%가 되기 전부터 가파르게 길어져요. 들쭉날쭉함 때문이에요.
- 풀 고갈은 증상이에요. 그 연결이 DB에서 노는지, 락을 기다리는지, 계산하는지 봐요.
- 느린 곳과 고칠 곳은 다를 수 있어요.
- 완화, 수정, 회귀 검사, 재발 방지는 서로 다른 일이에요.
- 검사는 고치기 전 코드에서 실패해야 해요.

**확인한 자료** (모두 2026-12-23에 확인)

| 자료 | 뒷받침하는 내용 |
|---|---|
| [구글 SRE, 서비스 수준 목표](https://sre.google/sre-book/service-level-objectives/) | SLI·SLO·SLA의 정의, 평균보다 백분위 |
| [구글 SRE, 분산 시스템 감시](https://sre.google/sre-book/monitoring-distributed-systems/) | 네 가지 황금 신호, 증상과 원인, 꼬리 |
| [구글 SRE, 운영의 좋은 습관](https://sre.google/sre-book/service-best-practices/) | 오류 예산, 탓하지 않는 사후 기록 |
| [OpenTelemetry, 신호](https://opentelemetry.io/docs/concepts/signals/) | 추적, 메트릭, 로그의 뜻 |
| [W3C Trace Context](https://www.w3.org/TR/trace-context/) | `traceparent` 헤더 |
| [Little's Law 50년](https://people.cs.umass.edu/\~emery/classes/cmpsci691st/readings/OS/Littles-Law-50-Years-Later.pdf) | 식, 구간의 조건, 분포와 상관없음 |
| [The Tail at Scale 해설](https://blog.acolyer.org/2015/01/15/the-tail-at-scale/) | 100대에서 63%, 늦으면 한 번 더 묻기의 추가 부하 약 5% |
| [HikariCP](https://github.com/brettwooldridge/HikariCP) | 연결을 기다리는 기본 제한 30초 |

**직접 확인한 것.** 모든 출력은 실행한 결과예요. 결제 회사는 1초를 기다리는 가짜 서버예요. 절대값은 컴퓨터마다 다르니 비율과 모양을 보세요. **확인하지 않은 것.** 실제 추적 도구의 부담과 표본 추출, 운영 환경의 알림 기준, 늦으면 한 번 더 묻기의 실제 효과예요. [사후 기록](#^p17-s06-2)의 시각과 사람 수는 연습용으로 꾸민 것이에요.

**다음 파트로 이어지는 질문.** 이제 도구를 다 모았어요. 버튼을 눌렀는데 응답이 사라졌어요. 휴대폰, 네트워크, 앱, DB, 잠금장치 중 어디까지 갔는지 어떤 증거로 말할 수 있을까요? [18번 CS 통합 실전](18-integration.md#^p18-s01)으로 이어져요.

**이동** [← 16 대규모 시스템 설계](16-system-design.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [18 CS 통합 실전 →](18-integration.md)
