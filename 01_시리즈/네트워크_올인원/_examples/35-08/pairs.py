#!/usr/bin/env python3
"""헷갈리는 짝을 맞히는 연습이에요. 문제는 pairs.txt에 있고, 한 줄씩 더 적어도 돼요.

    python3 pairs.py           # 열 문제. 1이나 2를 눌러요
    python3 pairs.py 34        # 모두
    python3 pairs.py 목록       # 짝의 이름만"""
import random
import sys
from pathlib import Path

rows = [[c.strip() for c in line.split("|")] for line in (Path(__file__).parent / "pairs.txt").read_text(encoding="utf-8").splitlines() if line.strip() and line[0] != "#"]
bad = [r for r in rows if len(r) != 5 or r[3] not in r[:2]]
if bad: sys.exit(f"pairs.txt에서 고칠 줄: {' | '.join(bad[0])}")

want = sys.argv[1] if len(sys.argv) > 1 else "10"
if want == "목록":
    for pair in dict.fromkeys((r[0], r[1]) for r in rows): print(" / ".join(pair))
    sys.exit()

missed, done = [], 0
asked = random.sample(rows, min(int(want), len(rows)))
for n, (left, right, say, answer, chapter) in enumerate(asked, 1):
    sides = [left, right]
    try: got = input(f"\n{n}. {say}\n   1 {left}   2 {right}   > ").strip()
    except EOFError: print(); break
    done += 1
    ok = got in "12" and got != "" and sides[int(got) - 1] == answer
    print("   맞아요" if ok else f"   맞는 쪽: {answer} ({chapter}장)")
    if not ok: missed.append((f"{left} / {right}", chapter))
print(f"\n{done}문제에서 {done - len(missed)}개 맞았어요")
for pair, chapter in dict.fromkeys(missed): print(f"  다시 볼 짝: {pair} ({chapter})")
