"""면접 질문 300개를 꺼내 소리 내어 답해 보는 연습 도구예요. 파이썬 3.9 이상, 설치할 것은 없어요.

    python3 drill.py                    # 아무 질문이나 하나
    python3 drill.py 4                  # 레벨 4에서 하나
    python3 drill.py 070                # 그 번호의 질문
    python3 drill.py weak               # 지난번에 막힌 질문에서 하나
    python3 drill.py say "할 말"         # 이 답을 말하면 몇 초쯤인가
    python3 drill.py count              # 질문 수와 30초 답의 길이
"""
import re
import sys
import time
import random
from pathlib import Path

HERE = Path(__file__).resolve().parent
BOOK = HERE.parent.parent / "34_네트워크_기술_면접"
MEMO = HERE / "막힌_질문.txt"
SPEED = 4.82          # 1초에 읽는 음절 수. 성인 412명이 글을 읽은 평균(2017년 논문)


def sounds(text):
    """소리의 수를 어림해요. 한글은 글자마다 1, 대문자는 글자마다 1, 영어 낱말은 두 글자에 1, 숫자는 자리마다 1.2."""
    hangul = len(re.findall(r"[가-힣]", text))
    capital = len(re.findall(r"[A-Z](?![a-z])", text))
    words = sum((len(w) + 1) // 2 for w in re.findall(r"[A-Za-z]?[a-z]+", text))
    digits = len(re.findall(r"\d", text)) * 1.2
    return round(hangul + capital + words + digits)


def plain(text):
    text = re.sub(r"\[\[[^\]|]*\|([^\]]*)\]\]", r"\1", text)
    return re.sub(r"^> ?|\*\*|`", "", text, flags=re.M).strip()


def load():
    found = {}
    for note in sorted(BOOK.glob("34-*_*.md")):
        level = re.search(r"Level_(\d)", note.name)
        for part in re.split(r"^### (?=\d{3} )", note.read_text("utf-8"), flags=re.M)[1:]:
            part = re.split(r"^#{2,3} ", part, flags=re.M)[0]
            head, body = part.split("\n", 1)
            pick = lambda a, b: plain(re.search(a + r"(.*?)" + b, body, re.S)[1])
            tails = re.search(r"> \[!note\]- 꼬리 질문과 답\n(.*?)\n\*\*보는 역량", body, re.S)[1]
            tails = [(plain(a), plain(b)) for a, b in re.findall(r"^> \*\*(.+)\*\*\n>\n> (.+)$", tails, re.M)]
            deep = re.search(r"> \[!note\]- 1~2분 답\n((?:>.*\n)+)", body)[1]
            found[head[:3]] = {
                "질문": plain(head[4:]), "레벨": int(level[1]), "글": note.name,
                "묻는 이유": pick(r"\*\*묻는 이유\*\*: ", r"\n"), "30초 답": pick(r"\*\*30초 답\*\*\n\n", r"\n\n"),
                "심화": plain(re.sub(r"```.*?```", "", re.sub(r"^> ?", "", deep, flags=re.M), flags=re.S)),
                "잘못된 답": pick(r"\*\*흔히 하는 잘못된 답\*\*: ", r"\n\n"), "꼬리": tails,
                "역량": pick(r"\*\*보는 역량\*\*: ", r"\n"), "장": pick(r"\*\*관련 장\*\*: ", r"\n")}
    return found


def wait(text):
    start = time.time()
    input(text)
    return time.time() - start


def ask(number, q):
    print(f"\n[{number}] 레벨 {q['레벨']}\n{q['질문']}\n")
    took = wait("소리 내어 답하고 엔터를 눌러요. ")
    print(f"\n{took:.0f}초 걸렸어요. (목표 20~40초)\n\n30초 답\n{q['30초 답']}\n\n잘못된 답\n{q['잘못된 답']}\n")
    for tail, answer in q["꼬리"]:
        print("꼬리 질문:", tail)
        wait("답하고 엔터. ")
        print(answer, "\n")
    memo = set(MEMO.read_text("utf-8").split()) if MEMO.exists() else set()
    memo = memo | {number} if input("막혔나요? (y/n) ").strip().lower() == "y" else memo - {number}
    MEMO.write_text("\n".join(sorted(memo)), "utf-8")
    print(f"더 읽을 곳: {q['글']} / {q['장']}\n막힌 질문 {len(memo)}개를 적어 두었어요.")


def count(found):
    names = ["묻는 이유", "30초 답", "심화", "잘못된 답", "꼬리", "역량", "장"]
    for level in range(1, 6):
        mine = [q for q in found.values() if q["레벨"] == level]
        if mine:
            short = sorted(sounds(q["30초 답"]) / SPEED for q in mine)
            deep = sorted(sounds(q["심화"]) / SPEED for q in mine)
            print(f"레벨 {level}: 질문 {len(mine):3}개, 30초 답 {short[0]:.0f}~{short[-1]:.0f}초"
                  f", 1~2분 답 {deep[0]:.0f}~{deep[-1]:.0f}초")
    print("모두", len(found), "개, 빠진 항목", sum(not q[n] for q in found.values() for n in names), "개,",
          "꼬리 질문", sum(len(q["꼬리"]) for q in found.values()), "개")


def main():
    what = sys.argv[1] if len(sys.argv) > 1 else ""
    if what == "say":
        n = sounds(sys.argv[2])
        return print(f"소리 {n}개, 읽으면 {n / SPEED:.0f}초쯤")
    found = load()
    if what == "count":
        return count(found)
    if what == "weak":
        found = {k: found[k] for k in (MEMO.read_text("utf-8").split() if MEMO.exists() else []) if k in found}
    elif re.fullmatch(r"\d{3}", what):
        found = {what: found[what]}
    elif re.fullmatch(r"[1-5]", what):
        found = {k: q for k, q in found.items() if q["레벨"] == int(what)}
    if not found:
        return print("꺼낼 질문이 없어요.")
    ask(*random.choice(sorted(found.items())))


if __name__ == "__main__":
    main()
