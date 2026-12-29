"""15장: 모델 라우팅, 다중 에이전트의 비용과 고장 신고 검사를 숫자로 봐요."""
from garam.report import review

# 가정한 단가와 성공률이에요. 실제 가격이나 측정값이 아니에요.
SMALL = {"won": 1.0, "ok": 0.80}
LARGE = {"won": 10.0, "ok": 0.95}


def route(caught, false_alarm=0.0):
    """작은 모델에 먼저 묻고, 검사기가 틀렸다고 본 요청만 큰 모델로 보내요.

    caught: 작은 모델의 오답 중 검사기가 잡아내는 비율
    false_alarm: 정답인데 틀렸다고 잘못 보는 비율
    """
    wrong = 1 - SMALL["ok"]
    sent = wrong * caught + SMALL["ok"] * false_alarm
    ok = SMALL["ok"] * (1 - false_alarm) + sent * LARGE["ok"]
    won = SMALL["won"] + sent * LARGE["won"]
    return ok, won


def context_tokens(agents, shared=2000, own=500, turns=3, report=300):
    """에이전트마다 공통 문맥을 다시 읽는 입력 토큰이에요. 캐시 재사용은 빼고 세요."""
    workers = agents * turns * (shared + own)
    lead = 0 if agents == 1 else 2 * shared + agents * report  # 나눠 주기와 합치기
    return workers + lead


def main():
    print("[1] 라우팅: 성공률 | 요청당 비용 | 성공한 요청당 비용 (가정)")
    rows = [("작은 모델만", SMALL["ok"], SMALL["won"]), ("큰 모델만", LARGE["ok"], LARGE["won"]),
            ("검사기 100% + 재시도", *route(1.0)), ("검사기 50% + 재시도", *route(0.5)),
            ("검사기 0%", *route(0.0))]
    for name, ok, won in rows:
        print(f"  {ok:5.1%} | {won:5.2f}원 | {won / ok:5.2f}원 | {name}")
    print("\n[2] 에이전트 수에 따른 입력 토큰 (가정: 공통 2,000, 각자 500, 3번 호출)")
    for n in (1, 2, 4):
        print(f"  {n}개: {context_tokens(n):6,}")
    print("\n[3] 고장 신고 검사")
    registry = {"GR-1027": "CITY_A", "GR-1072": "CITY_A", "GR-5001": "CITY_B"}
    for read in ({"text": "GR-1027", "score": 0.98}, {"text": "GR-1O27", "score": 0.97},
                 {"text": "GR-1072", "score": 0.62}, {"text": "GR-5001", "score": 0.99}):
        d = review(read, "뒷바퀴가 헛돌아요", registry, "CITY_A")
        print(f"  {read['text']} ({read['score']}): {d.status} {d.reasons} 후보 {d.candidates}")


if __name__ == "__main__":
    main()
