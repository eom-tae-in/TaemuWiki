#!/usr/bin/env python3
"""설계 답안(글 파일)의 숫자를 검사해요. 파일만 읽고, 아무 데도 접속하지 않아요.
쓰는 법: python3 design.py 답안.ini [--숨김]    --숨김을 붙이면 몇 군데인지만 알려 줘요."""
import configparser
import re
import sys

ROOM = 0.7      # 자리의 70%까지만 써요. 이 책이 정한 여유예요
UNIT = {"ms": 0.001, "초": 1, "분": 60}


def number(text): return float(text.replace(",", ""))


def seconds(text):
    m = re.fullmatch(r"([\d.,]+)(ms|초|분)", text.replace(" ", ""))
    if not m: sys.exit(f"'{text}'는 시간이 아니에요. 5ms, 2초, 3분처럼 적어요")
    return number(m[1]) * UNIT[m[2]]


def show(s): return f"{s * 1000:g}ms" if s < 1 else f"{s:g}초"


class Step:
    """부르는 곳 하나"""
    def __init__(self, name, box):
        self.name, self.lack = name, [k for k in ("초당", "머묾", "대수", "한대자리", "시간제한", "멈추면") if not box.get(k)]
        self.rate, self.stay = number(box.get("초당", "0")), seconds(box.get("머묾", "0초"))
        self.count, self.each = number(box.get("대수", "1")), number(box.get("한대자리", "1"))
        self.limit = 0 if box.get("시간제한") == "손님과 같음" or box.get("답한뒤") == "예" else seconds(box.get("시간제한", "0초"))
        self.tries = number(box.get("시도", "1"))
        self.write, self.key = box.get("쓰기") == "예", box.get("멱등키") == "예"
        self.after = box.get("멈추면", "")

    def busy(self, more=0, down=0): return (self.rate + more) * self.stay / max(self.each * (self.count - down), 0.001)


def look(goal, steps):
    """잘못을 하나씩 내놓아요: (어디, 무엇, 다시 볼 장)"""
    for s in steps.values():
        if s.lack: yield s.name, f"안 적은 칸이 있어요: {', '.join(s.lack)}", "35-13"; continue
        if s.busy() > 1: yield s.name, f"{s.rate:,.0f} × {show(s.stay)} = 동시에 {s.rate * s.stay:,.0f}개. 자리 {s.each * s.count:,.0f}개를 넘어요", "29-02"
        elif s.count == 1: yield s.name, "한 대뿐이에요. 그 한 대가 멈추면 같이 멈춰요", "27-16"
        elif s.busy(down=1) > ROOM: yield s.name, f"한 대가 빠지면 자리의 {s.busy(down=1):.0%}를 써요. {ROOM:.0%}를 넘어요", "29-04"
        if s.write and s.tries > 1 and not s.key: yield s.name, "쓰는 일을 다시 하는데 멱등 키가 없어요. 두 번 처리돼요", "21-10"
        to = next((t for n, t in steps.items() if s.after in (f"{n}로 가요", f"{n}으로 가요")), None)
        if to and to.busy(more=s.rate) > 1: yield s.name, f"멈추면 {to.name}에 초당 {s.rate:,.0f}개가 더 가요. 동시 {(to.rate + s.rate) * to.stay:,.0f}개, 자리 {to.each * to.count:,.0f}개", "22-14"
    worst = sum(s.limit * s.tries for s in steps.values() if not s.lack)
    if worst > goal: yield "전체", f"모두 끝까지 기다리면 {show(worst)}예요. 손님은 {show(goal)}만 기다려요", "22-06"


def main(path, hide):
    ini = configparser.ConfigParser(); ini.optionxform = str
    if not ini.read(path, encoding="utf-8"): sys.exit(f"{path}를 못 찾았어요")
    goal = seconds(ini["손님"]["기다림"]); steps = {n: Step(n, ini[n]) for n in ini.sections() if n != "손님"}
    for s in steps.values():
        print(f"{s.name}: 동시에 {s.rate * s.stay:,.0f}개, 자리 {s.each * s.count:,.0f}개의 {s.busy():.0%}")
    found = list(look(goal, steps))
    print(f"\n다시 볼 곳 {len(found)}군데")
    if not hide:
        for where, what, chapter in found: print(f"- {where}: {what}  ({chapter})")


if __name__ == "__main__":
    if len(sys.argv) < 2: sys.exit(__doc__)
    main(sys.argv[1], "--숨김" in sys.argv)
