#!/usr/bin/env python3
"""학습 목표 23개를 스스로 점검하고, 다음에 볼 장을 골라 줘요. 결과는 내 컴퓨터의 내_점검.txt에만 남아요.

    python3 goals.py          # 점검 (0 못 해요, 1 보면서 해요, 2 안 보고 해요, 엔터는 건너뛰기)
    python3 goals.py 보기      # 지금까지의 결과와 다음에 볼 장"""
import sys
from datetime import date
from pathlib import Path

HERE = Path(__file__).resolve().parent
SAVED = HERE / "내_점검.txt"
goals = [[c.strip() for c in line.split("|")] for line in (HERE / "goals.txt").read_text(encoding="utf-8").splitlines() if line.strip() and line[0] != "#"]
marks = {}          # 목표: [(날짜, 점수), …]
if SAVED.exists():
    for line in SAVED.read_text(encoding="utf-8").splitlines(): day, score, name = line.split("\t"); marks.setdefault(name, []).append((day, int(score)))


def look():
    if not marks: return print("아직 점검한 것이 없어요. python3 goals.py로 시작해요")
    now = {name: marks[name][-1][1] if name in marks else None for _, name, _ in goals}
    for group in dict.fromkeys(g for g, _, _ in goals):
        mine = [now[n] for g, n, _ in goals if g == group]
        print(f"{group}  {''.join('■' if s == 2 else '▥' if s == 1 else '□' for s in mine)}  {sum(s == 2 for s in mine)}/{len(mine)}")
    print("\n다음에 볼 것")
    for _, name, chapters in sorted((g for g in goals if now[g[1]] != 2), key=lambda g: (now[g[1]] is None, now[g[1]] or 0))[:5]: print(f"  {name}\n      {chapters.replace(' ', ', ')}")
    up = [n for n, h in marks.items() if len(h) > 1 and h[-1][1] > h[0][1]]
    if up: print(f"\n처음보다 나아진 목표 {len(up)}개")


if sys.argv[1:] == ["보기"]: look()
else:
    print(__doc__.split("\n\n")[0] + "\n")
    with SAVED.open("a", encoding="utf-8") as f:
        for n, (group, name, _) in enumerate(goals, 1):
            try: got = input(f"{n:2}. [{group}] {name}\n    0 못 해요  1 보면서  2 안 보고 > ").strip()
            except EOFError: print(); break
            if got in ("0", "1", "2"): f.write(f"{date.today()}\t{got}\t{name}\n"); marks.setdefault(name, []).append((str(date.today()), int(got)))
    print(); look()
