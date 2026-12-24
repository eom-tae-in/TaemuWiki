"""
스프링 올인원 — 물결표(~) 취소선 막기
==================================

GitHub는 한 문단 안의 물결표 두 개 사이를 취소선으로 그어요. "2~3배 … 4~5배"라고 쓰면
"3배 … 4"에 줄이 그어지고, 근처의 굵은 글씨(**)도 깨져요. Obsidian에서는 생기지 않는 일이라 눈치채기 어려워요.
이 도구는 한 덩어리(문단·목록 항목·표의 줄·제목) 안에 물결표가 둘 이상 있으면 `\\~`로 바꿔요. 두 곳 모두에서 `~`로 보여요.

- 코드 블록, 인라인 코드, [[링크]], 주소, 머리의 속성(---)은 건드리지 않아요.
- 여러 번 실행해도 결과가 같아요.

사용법 (스프링_올인원 폴더에서). 자바 올인원의 같은 이름 도구를 가져왔어요.
    python3 .tools/escape_tilde.py            # 전부 고치기
    python3 .tools/escape_tilde.py --check    # 고치지 않고, 고칠 노트만 보여 주기
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]      # 스프링_올인원 폴더
SKIP = re.compile(r"(`+)(?:(?!\1).)+?\1(?!`)|\[\[[^\]]*\]\]|\]\([^)]*\)|https?://\S+|<[^<>\n]*>|\\.|~~+", re.S)
FENCE = re.compile(r"^\s*(`{3,}|~{3,})")
NEW_BLOCK = re.compile(r"^\s*(?:[-*+] |\d+[.)] |#{1,6} |\||\[!)")


def body(line):
    """인용 표시(>)를 뗀 줄"""
    return re.sub(r"^(?:\s*> ?)+", "", line)


def tildes(text):
    """바꿀 수 있는 물결표의 위치"""
    masked = SKIP.sub(lambda m: "x" * len(m[0]), text)
    return [i for i, ch in enumerate(masked) if ch == "~"]


def escape(text):
    lines = text.split("\n")
    i, blocks, cur, fence = 0, [], [], None
    if lines and lines[0] == "---":                      # 머리의 속성은 건너뜀
        i = lines.index("---", 1) + 1
    for n in range(i, len(lines)):
        b = body(lines[n])
        m = FENCE.match(b)
        if fence:
            if m and m[1].startswith(fence):
                fence = None
            continue
        if m:
            fence = m[1]
        if m or not b.strip():
            blocks.append(cur)
            cur = []
            continue
        if NEW_BLOCK.match(b):
            blocks.append(cur)
            cur = []
        cur.append(n)
    blocks.append(cur)
    for block in blocks:
        joined = "\n".join(lines[n] for n in block)
        at = tildes(joined)
        if len(at) + joined.count("\\~") < 2 or not at:
            continue
        for p in reversed(at):
            joined = joined[:p] + "\\" + joined[p:]
        for n, line in zip(block, joined.split("\n")):
            lines[n] = line
    return "\n".join(lines)


def main():
    check, changed = "--check" in sys.argv, 0
    for p in sorted(ROOT.rglob("*.md")):
        if {"_examples", ".tools", "node_modules"} & set(p.parts):
            continue
        old = p.read_text(encoding="utf-8")
        new = escape(old)
        if new != old:
            changed += 1
            print(p.relative_to(ROOT), new.count("\\~") - old.count("\\~"))
            if not check:
                p.write_text(new, encoding="utf-8")
    print(f"노트 {changed}개" + (" (고치지 않음)" if check else " 고침"))


if __name__ == "__main__":
    main()
