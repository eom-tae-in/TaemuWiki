#!/usr/bin/env python3
"""모의 면접 한 벌을 처음부터 끝까지 물어보고, 시간을 재고, 본보기와 견줘 채점해요.
질문과 답은 35-11장의 글에서 읽어요. 그 글을 고치면 여기도 바뀌어요.

    python3 talk.py 깊이      요청을 따라 내려가는 면접
    python3 talk.py 장애      장애에서 시작하는 면접
    python3 talk.py 설계      설계에서 시작하는 면접"""
import re
import sys
import time
from pathlib import Path

NOTE = next(Path(__file__).resolve().parents[2].glob("35_*/35-11_*.md")).read_text(encoding="utf-8")
KINDS = {"깊이": "4.1", "장애": "4.2", "설계": "4.3"}
ITEMS = ("결론이 첫 문장이었나요", "안에서 벌어지는 일을 말했나요", "조건을 스스로 말했나요", "모르는 데서 지어내지 않았나요")


def load(kind):
    part = re.search(rf"^### {re.escape(KINDS[kind])} .*?(?=^##)", NOTE, re.M | re.S)[0]
    plain = lambda s: re.sub(r"\*\*|`", "", s)
    asks = [plain(q) for q in re.findall(r"^\d+\. (.+)$", part, re.M)]
    answers = [plain(a) for a in re.findall(r"^> \*\*.+?\*\*: (.+)$", part, re.M)]
    if len(asks) != len(answers): sys.exit(f"글의 질문 {len(asks)}개와 답 {len(answers)}개가 안 맞아요")
    return list(zip(asks, answers))


def main():
    if len(sys.argv) < 2 or sys.argv[1] not in KINDS: return print(__doc__)
    talk, times = load(sys.argv[1]), []
    print("책을 덮고 시작해요. 답은 열 문제가 끝난 뒤에 나와요.")
    try:
        for n, (ask, _) in enumerate(talk, 1):
            print(f"\n[{n}/{len(talk)}] {ask}"); start = time.monotonic(); input("   소리 내어 답하고, 끝나면 엔터 > ")
            took = time.monotonic() - start; times.append(took)
            print(f"   {took:.0f}초" + (" (조금 길어요. 결론부터 짧게)" if took > 45 else ""))
        low = []
        print("\n이제 채점해요. 0, 1, 2로 답해요.")
        for (ask, answer), took in zip(talk, times):
            print(f"\n{ask}\n   본보기: {answer}"); score = 0
            for item in ITEMS:
                got = input(f"   {item}? > ").strip(); score += int(got) if got in ("0", "1", "2") else 0
            if score < 6: low.append((score, ask))
    except (EOFError, KeyboardInterrupt): return print("\n여기서 멈춰요")
    print(f"\n평균 {sum(times) / len(times):.0f}초, 다시 볼 질문 {len(low)}개")
    for score, ask in sorted(low): print(f"  {score}점  {ask}")


if __name__ == "__main__": main()
