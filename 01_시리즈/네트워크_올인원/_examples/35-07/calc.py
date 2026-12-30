#!/usr/bin/env python3
"""네트워크 식 계산기. 단위를 붙여 적으면 맞춰서 계산하고, 과정과 조건을 함께 보여 줘요.

쓰는 법: python3 calc.py                         식의 목록
         python3 calc.py 동시 초당=417 머묾=120ms   계산
         python3 calc.py 문제 5 [씨앗]             문제 내기 (답은 --답)
단위:    120ms 60s 10m 1h | 64KB 1MiB | 100Mbps 1Gbps | 2% | 2000km"""
import random
import re
import sys

TIME = {"us": 1e-6, "ms": 1e-3, "s": 1, "초": 1, "m": 60, "분": 60, "h": 3600, "시간": 3600, "일": 86400}
SIZE = {"B": 1, "KB": 1e3, "MB": 1e6, "GB": 1e9, "KiB": 2**10, "MiB": 2**20, "GiB": 2**30}
RATE = {"bps": 1, "Kbps": 1e3, "Mbps": 1e6, "Gbps": 1e9}
UNITS = {"시간": TIME, "크기": SIZE, "빠르기": RATE, "수": {"": 1, "번": 1, "개": 1}, "비율": {"%": 0.01, "": 1}, "거리": {"km": 1}}


def read(text, kind):
    """'120ms'를 0.12로. 단위가 종류와 안 맞으면 멈춰요."""
    m = re.fullmatch(r"([\d.,]+)\s*([A-Za-z가-힣%]*)", text)
    if not m or m[2] not in UNITS[kind]: sys.exit(f"'{text}'는 여기에 못 넣어요. {kind}가 필요해요. 쓸 수 있는 단위: {' '.join(u for u in UNITS[kind] if u) or '없이 숫자만'}")
    return float(m[1].replace(",", "")) * UNITS[kind][m[2]]


def show(value, kind):
    if value == float("inf"): return "끝나지 않아요"
    if kind == "수": return f"{value:,.0f}" if value >= 100 or abs(value - round(value)) < 0.05 else f"{value:,.1f}"
    if kind == "비율": return f"{value * 100:.4g}%"
    if kind == "거리": return f"{value:,.0f}km"
    if kind == "시간" and value >= 60: m, s = divmod(round(value), 60); return f"{m // 60}시간 {m % 60}분" if m >= 60 else f"{m}분 {s}초"
    table = [(u, n) for u, n in UNITS[kind].items() if u in ("us", "ms", "초", "B", "KB", "MB", "GB", "bps", "Kbps", "Mbps", "Gbps")]
    unit, n = next(((u, n) for u, n in sorted(table, key=lambda x: -x[1]) if value >= n), table[0])
    return f"{value / n:.4g}{unit}"


# 이름: (묻는 것, {넣는 값: 종류}, 답의 종류, 식, 과정, 언제 틀리나, 장)
FORMULAS = {
    "전송": ("싣는 데 얼마나", {"크기": "크기", "회선": "빠르기"}, "시간", lambda 크기, 회선: 크기 * 8 / 회선, "크기 × 8 ÷ 회선", "창이 작거나 천천히 출발하면 더 걸려요", "01-09"),
    "왕복": ("거리만으로 얼마나", {"거리": "거리"}, "시간", lambda 거리: 거리 / 204e3 * 2, "거리 ÷ 204,000km/초 × 2", "케이블은 직선보다 길고, 장비마다 더해져요", "01-09"),
    "창": ("미리 보내 둘 양", {"회선": "빠르기", "왕복": "시간"}, "크기", lambda 회선, 왕복: 회선 * 왕복 / 8, "회선 × 왕복 ÷ 8", "줄이 생기면 왕복이 늘어요", "29-03"),
    "연결": ("연결 하나의 빠르기", {"창": "크기", "왕복": "시간"}, "빠르기", lambda 창, 왕복: 창 * 8 / 왕복, "창 × 8 ÷ 왕복", "회선보다 클 수는 없어요", "29-03"),
    "바쁜초": ("하루를 바쁜 1초로", {"하루": "수", "배수": "수"}, "수", lambda 하루, 배수: 하루 / 86400 * 배수, "하루 ÷ 86,400 × 배수", "배수는 우리 기록에서 가져와요", "29-01"),
    "동시": ("안에 있는 수", {"초당": "수", "머묾": "시간"}, "수", lambda 초당, 머묾: 초당 * 머묾, "초당 × 머묾", "들어온 만큼 나갈 때만 맞아요. 평균이라 여유가 필요해요", "29-02"),
    "한도": ("1초에 몇 번까지", {"자리": "수", "붙잡음": "시간"}, "수", lambda 자리, 붙잡음: 자리 / 붙잡음, "자리 ÷ 붙잡음", "다 찬 값이에요. 그 전에 줄이 생겨요", "29-02"),
    "회선": ("나가는 회선", {"초당": "수", "크기": "크기"}, "빠르기", lambda 초당, 크기: 초당 * 크기 * 8, "초당 × 크기 × 8", "헤더와 재전송은 안 셌어요", "01-08"),
    "포트": ("묶이는 포트", {"새연결": "수", "묶임": "시간"}, "수", lambda 새연결, 묶임: 새연결 * 묶임, "새연결 × 묶임", "목적지(주소와 포트)마다 따로 세요", "08-06"),
    "기다림": ("줄까지 더한 시간", {"일": "시간", "사용률": "비율"}, "시간", lambda 일, 사용률: 일 / (1 - 사용률), "일 ÷ (1 - 사용률)", "자리 하나에 들쭉날쭉한 일일 때예요. 자리가 많으면 훨씬 짧아요", "29-04"),
    "회복": ("언제 따라잡나", {"밀림": "수", "처리": "수", "도착": "수"}, "시간", lambda 밀림, 처리, 도착: 밀림 / (처리 - 도착) if 처리 > 도착 else float("inf"), "밀림 ÷ (처리 - 도착)", "처리가 도착보다 커야 끝나요", "29-13"),
    "꼬리": ("하나라도 느릴 확률", {"한번": "비율", "부름": "수"}, "비율", lambda 한번, 부름: 1 - (1 - 한번) ** 부름, "1 - (1 - 한번)^부름", "서로 상관없이 느려질 때예요", "29-01"),
    "재시도": ("맨 아래가 받는 배수", {"시도": "수", "층": "수"}, "수", lambda 시도, 층: 시도 ** 층, "시도^층", "모두 실패할 때의 가장 큰 값이에요", "29-10"),
    "이어짐": ("거쳐 가는 것의 가용성", {"하나": "비율", "수": "수"}, "비율", lambda 하나, 수: 하나 ** 수, "하나^수", "서로 상관없이 멈출 때예요", "29-12"),
    "예산": ("멈춰도 되는 시간", {"목표": "비율", "기간": "시간"}, "시간", lambda 목표, 기간: (1 - 목표) * 기간, "(1 - 목표) × 기간", "요청 수로 재면 바쁜 시간의 1분이 더 비싸요", "29-12"),
    "배수": ("늘렸을 때 빨라지는 배수", {"못나눔": "비율", "대수": "수"}, "수", lambda 못나눔, 대수: 1 / (못나눔 + (1 - 못나눔) / 대수), "1 ÷ (못나눔 + (1 - 못나눔) ÷ 대수)", "서로 맞추는 일이 많으면 이보다 나빠요", "29-07"),
}
SAMPLES = {"전송": [("5MB", "100Mbps"), ("1GB", "1Gbps")], "왕복": [("9000km",), ("300km",)], "창": [("1Gbps", "100ms"), ("100Mbps", "30ms")], "연결": [("64KiB", "150ms"), ("4MB", "80ms")],
           "바쁜초": [("12,000,000", "3"), ("50,000,000", "4")], "동시": [("800", "150ms"), ("2000", "60ms")], "한도": [("20", "40ms"), ("50", "125ms")], "회선": [("3000", "20KB"), ("400", "150KB")],
           "포트": [("400", "60초"), ("700", "60초")], "기다림": [("10ms", "80%"), ("20ms", "90%")], "회복": [("60000", "900", "700"), ("240000", "1500", "1100")], "꼬리": [("1%", "50"), ("0.1%", "200")],
           "재시도": [("3", "2"), ("4", "3")], "이어짐": [("99.9%", "5"), ("99.99%", "10")], "예산": [("99.95%", "30일"), ("99.9%", "7일")], "배수": [("5%", "20"), ("10%", "8")]}


def solve(name, given):
    ask, inputs, kind, f, how, when, chapter = FORMULAS[name]
    if set(given) != set(inputs): sys.exit(f"{name}에 넣을 값: " + " ".join(f"{k}=({v})" for k, v in inputs.items()))
    answer = show(f(**{k: read(v, inputs[k]) for k, v in given.items()}), kind)
    filled = how
    for k, v in given.items(): filled = re.sub(rf"(?<![가-힣]){k}(?![가-힣])", v, filled)
    return ask, how, filled, answer, when, chapter


def main():
    if len(sys.argv) < 2:
        print(__doc__, "\n")
        for name, (ask, inputs, _, _, how, _, chapter) in FORMULAS.items(): print(f"{name:　<5}{how}   ({ask}, {chapter})")
    elif sys.argv[1] == "문제":
        words = [a for a in sys.argv[2:] if a != "--답"]
        pick = random.Random(int(words[1]) if len(words) > 1 else 1)
        for i, name in enumerate(pick.sample(list(SAMPLES), min(int(words[0]) if words else 5, len(SAMPLES))), 1):
            given = dict(zip(FORMULAS[name][1], pick.choice(SAMPLES[name]))); ask, how, filled, answer, _, chapter = solve(name, given)
            print(f"{i}. {ask}? " + ", ".join(f"{k} {v}" for k, v in given.items()) + (f"\n   {filled} = {answer}  ({chapter})" if "--답" in sys.argv else ""))
    elif sys.argv[1] in FORMULAS:
        ask, how, filled, answer, when, chapter = solve(sys.argv[1], dict(a.split("=", 1) for a in sys.argv[2:]))
        print(f"{ask}: {how}\n  = {filled}\n  = {answer}\n조심: {when} ({chapter})")
    else: sys.exit(f"'{sys.argv[1]}'이라는 식은 없어요. 그냥 python3 calc.py로 목록을 봐요")


if __name__ == "__main__": main()
