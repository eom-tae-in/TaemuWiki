#!/usr/bin/env python3
"""책 전체의 첫 화면(질문과 한 문장 답)을 카드로 꺼내 떠올려 보는 연습이에요. 파이썬 3만 있으면 돼요.

    python3 recall.py            # 아무 장이나 다섯 장
    python3 recall.py 09         # PART 09에서 다섯 장
    python3 recall.py 찾기 포트    # 질문이나 답에 '포트'가 든 카드
    python3 recall.py 몇장        # 파트마다 카드가 몇 장인지"""
import random
import re
import sys
from pathlib import Path

BOOK = Path(__file__).resolve().parents[2]


def cards():
    for path in sorted(BOOK.glob("[0-3][0-9]_*/[0-3][0-9]-[0-9][0-9]_*.md")):
        if path.name[3:5] == "00": continue
        text = path.read_text(encoding="utf-8")
        ask = re.search(r"^# .*?\n+\*\*(.+?)\*\*\s*$", text, re.M)
        answer = re.search(r"^> \*\*한 문장 답\*\*: ?(.+)$", text, re.M)
        if ask and answer: yield path.stem.replace("_", " "), ask[1], re.sub(r"\*\*|`", "", answer[1])


def main():
    word = sys.argv[1] if len(sys.argv) > 1 else ""
    deck = list(cards())
    if word == "몇장":
        for part in sorted({c[0][:2] for c in deck}): print(f"PART {part}: {sum(c[0][:2] == part for c in deck)}장")
        return print(f"모두 {len(deck)}장")
    if word == "찾기":
        for chapter, ask, answer in deck:
            if len(sys.argv) > 2 and sys.argv[2] in ask + answer: print(f"\n{chapter}\n  {ask}\n  {answer}")
        return
    if word: deck = [c for c in deck if c[0].startswith(word)]
    if not deck: sys.exit(f"'{word}'로 시작하는 카드가 없어요")
    again = []
    for chapter, ask, answer in random.sample(deck, min(5, len(deck))):
        print(f"\n{ask}")
        try: input("   소리 내어 답하고 엔터 > "); print(f"   {answer}"); ok = input("   비슷했나요? (y/n) > ").strip().lower() == "y"
        except EOFError: print(); break
        if not ok: again.append(chapter)
    print("\n다시 볼 장: " + (", ".join(again) if again else "없어요"))


if __name__ == "__main__": main()
