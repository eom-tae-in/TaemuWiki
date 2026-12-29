"""23장: 가상 추적 한 건과 가상 요청 묶음을 읽어요. 모든 숫자는 가정이에요."""
from garam.telemetry import Span, burn_rate, cost_per_success, critical_path, self_ms
from steps.load_test import percentile

TRACE = [
    Span("s1", "", "POST /questions", 0, 3400),
    Span("s2", "s1", "agent run-0001", 20, 3380),
    Span("s3", "s2", "model call 1", 30, 930),
    Span("s4", "s2", "tool find_station (1차)", 940, 1940, ok=False),
    Span("s5", "s2", "tool find_station (2차)", 2090, 2190),
    Span("s6", "s2", "tool quote_overage_fee", 940, 1000),
    Span("s7", "s2", "model call 2", 2200, 3360),
    Span("s8", "s7", "queue wait", 2210, 2860),
]


def bars(spans, width=48):
    end = max(s.end for s in spans)
    for s in spans:
        a, b = int(s.start / end * width), max(1, int(s.ms / end * width))
        print(f"  {' ' * a + '#' * b:<{width}} {s.ms:5.0f} {'' if s.ok else '실패 '}{s.name}")


def main():
    print("[1] 추적 한 건: 막대, 걸린 시간(ms), 이름")
    bars(TRACE)
    print("\n[2] 전체 시간을 결정한 구간 (합은 전체와 같아요)")
    path = critical_path(TRACE)
    for name, ms in path:
        print(f"  {ms:5.0f}  {name}")
    print(f"  {sum(ms for _, ms in path):5.0f}  합계")
    print("  모든 구간의 단순 합:", int(sum(s.ms for s in TRACE)), "(잘못된 계산)")
    call2 = next(s for s in TRACE if s.id == "s7")
    print(f"  model call 2의 {call2.ms:.0f}ms 중 직접 쓴 시간은 {self_ms(call2, TRACE):.0f}ms예요")

    print("\n[3] 요청 100건의 지연 (가상)")
    values = [1000 + 5 * i for i in range(90)] + [2500 + 100 * i for i in range(8)] + [9000, 20000]
    print(f"  평균 {sum(values) / 100:.0f} | p50 {percentile(values, 50)} | "
          f"p95 {percentile(values, 95)} | p99 {percentile(values, 99)}")

    print("\n[4] 성공한 과업당 비용 (가정: 입력 1천 토큰 2원, 출력 1천 토큰 8원)")
    old = [{"in": 900, "out": 120, "success": i < 95} for i in range(100)]
    new = [{"in": 700, "out": 100, "success": i < 70} for i in range(100)]
    for name, runs in (("변경 전", old), ("변경 후", new)):
        spent, ok, each = cost_per_success(runs, 2, 8)
        print(f"  {name}: 요청당 {spent / 100:.2f}원, 성공 {ok}/100, 성공당 {each:.2f}원")

    print("\n[5] GPU 한 대가 하루 72,000원일 때 (가정: 시간당 3,000원, 안 써도 나감)")
    for requests in (500, 5_000, 50_000):
        print(f"  하루 {requests:>6,}건: 요청당 {72_000 / requests:6.2f}원")

    print("\n[6] 목표 99% (30일)일 때 실패 예산이 줄어드는 속도")
    for bad, total in ((1, 100), (6, 100), (3, 20)):
        rate = burn_rate(bad, total, 0.99)
        print(f"  {total}건 중 {bad}건 실패: {rate:.0f}배, 이대로면 {30 / rate:.0f}일 만에 소진")


if __name__ == "__main__":
    main()
