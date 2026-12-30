"""노트가 '설명 구조 규칙'의 숫자를 지키는지 재요. 파이썬 표준 라이브러리만 써요.

    python3 note_check.py 노트.md                    # 재서 고칠 곳을 알려줘요
    python3 note_check.py 노트.md --skim             # 제목과 그림만 뽑아요. 5분 읽기 시험에 써요
    python3 note_check.py 묶음.md --split '^# 장'     # 파일 하나에 여러 장이 있으면 장마다 나눠 재요

숫자는 '한번 보라'는 신호예요. 그림 수를 채우려고 뜻 없는 그림을 넣지 않아요.
"""
import argparse
import html
import re
from pathlib import Path

GAP, FIRST, PARA, TERMS, LR_NODES, SMALL = 1500, 500, 180, 3, 4, 12   # 글자 수는 공백을 빼고 세요
CODE, OUT = 20, 8                                                    # 겉에 보이는 코드와 출력의 줄 수
WORDS = 160                                                          # 그림 한 장에 든 글자 수(코드 제외)
OUTPUT = {"", "text", "txt", "log", "console", "output"}
SKIP = re.compile(r"참고 자료|출처|근거|면접|복습|문제|검증|이해 점검|용어")   # 읽는 흐름이 아닌 절
MERMAID = re.compile(r"^```mermaid\n(.*?)^```", re.S | re.M)
IMAGE = re.compile(r"!\[\[([^\]|#]+)[^\]]*\]\]|!\[[^\]]*\]\(([^)\s]+)[^)]*\)")
JOSA = "은|는|이|가|을|를|과|와|의|에|로|도|만|부터|까지|처럼|보다|에서|에게|으로|이라|라고"
NUMBER = re.compile(rf"[①-⑳](?:[가-힣]|\s*[①-⑳~,·/)\]]|\s*[.!?]|\s*$)|\(\d\)(?:{JOSA})(?![가-힣]{{2}})"
                    rf"|(?:위|앞|아래|그림|표|목록|코드)(?:의|에서|에 있는)? ?\d+번(?!째)"
                    rf"|(?:방법|방식|경우|시나리오|유형|예시|실험|규칙|조건|질문|원인|후보|사례) ?\d+(?:{JOSA})(?=[ ,.)])")
TERM = re.compile(r"\*\*[^*\n]{1,30}\*\*\([A-Za-z][^)]{1,45}\)|\*\*[^*\n(]{1,30}\([A-Za-z][^)]{1,45}\)")


def clean(text):
    """앞의 속성과 접힌 상자를 빼요. 접힌 글은 펼친 사람만 읽으니까요."""
    text = re.sub(r"\A---\n.*?\n---\n", "", text, flags=re.S)
    return re.sub(r"^> \[!\w+\]-.*(?:\n>.*)*", "", text, flags=re.M)


def size(text):
    text = re.sub(r"```.*?```", "", text, flags=re.S)
    text = re.sub(r"\[\[[^\]|]*\|([^\]]*)\]\]|\]\([^)]*\)|<[^>]+>", r"\1", text)
    return len(re.sub(r"\s", "", text))


def longest(graph):
    edges = []
    for line in graph.split("\n")[1:]:
        edges += re.findall(r"(?=\b(\w+)(?:\[[^\]]*\]|\([^)]*\)|\{[^}]*\})?\s*(?:-->|-\.->|==>|---)(?:\|[^|]*\|)?\s*(\w+))", line)

    def depth(node, seen):
        return 1 + max([depth(b, seen | {b}) for a, b in edges if a == node and b not in seen], default=0)
    return max([depth(a, {a}) for a, _ in edges], default=0)


def find(name, note):
    """그림 파일을 노트 옆에서 찾고, 없으면 위키 맨 위(.obsidian이나 .git이 있는 곳)부터 찾아요."""
    near = note.parent / name
    if near.exists():
        return near
    for top in note.resolve().parents:
        if (note.parent / "assets" / Path(name).name).exists():
            return note.parent / "assets" / Path(name).name
        if (top / ".obsidian").exists() or (top / ".git").exists():
            return next((p for p in top.rglob(Path(name).name) if ".git" not in p.parts), None)
    return None


def smallest(svg):
    text = svg.read_text(encoding="utf-8")
    box = re.search(r'viewBox="[\d.-]+[ ,]+[\d.-]+[ ,]+([\d.]+)', text)
    sizes = [float(x) for x in re.findall(r'font-size[=:]\s*"?([\d.]+)', text)]
    return min(sizes) * min(1, 700 / float(box.group(1))) if box and sizes else None


def blocks(text):
    """(시작, 끝, 언어, 줄 수) 목록이에요. Mermaid는 그림이라 빼요."""
    found = re.finditer(r"^```([\w+-]*)[^\n]*\n(.*?)^```[ \t]*$", text, re.S | re.M)
    return [(m.start(), m.end(), m.group(1).lower(), m.group(2).count("\n")) for m in found if m.group(1) != "mermaid"]


def pasted(raw, figs_text, note):
    """짝 그림에 옮겨 적은 코드가 노트의 코드 블록(접힌 것까지)에 그대로 있는지 봐요. …로 줄인 곳은 건너뛰어요."""
    flat = lambda s: re.sub(r"\s+", "", s)
    source = flat("".join(re.findall(r"^```[^\n]*\n(.*?)^```", re.sub(r"^> ?", "", raw, flags=re.M), re.S | re.M)))
    out = []
    for m in IMAGE.finditer(figs_text):
        path = find(m.group(1) or m.group(2), note)
        if path is None or path.suffix != ".svg":
            continue
        for line in re.findall(r'<text[^>]*class="code"[^>]*>(.*?)</text>', path.read_text(encoding="utf-8"), re.S):
            line = html.unescape(re.sub(r"<[^>]+>", "", line))
            if any(flat(part) not in source for part in line.split("…")):
                out.append(f"그림 속 코드가 본문이나 접힌 기록에 없어요: {line.strip()}")
    return out


def called(text, note):
    """번호만으로 다시 부르는 곳이에요. '①은 막았어요'는 찾고, '① 연결'처럼 이름이 붙은 번호와 표의 번호 칸은 지나가요."""
    out = []
    prose = re.sub(r"^> ?", "", re.sub(r"\A---\n.*?\n---\n", "", text, flags=re.S), flags=re.M)
    prose = re.sub(r"^```.*?^```", "", prose, flags=re.S | re.M)
    for line in prose.split("\n"):
        for cell in line.strip().strip("|").split("|") if line.lstrip().startswith("|") else [line]:
            if not re.fullmatch(r"\W*[①-⑳]\W*", cell) and NUMBER.search(cell):
                out.append(f"번호만으로 불러요. 이름과 내용으로 바꿔요: {cell.strip()[:60]}")
    for m in IMAGE.finditer(text):
        path = find(m.group(1) or m.group(2), note)
        if path is not None and path.suffix == ".svg":
            for t in re.findall(r"<(?:text|title|desc)[^>]*>(.*?)</(?:text|title|desc)>", path.read_text(encoding="utf-8"), re.S):
                t = html.unescape(re.sub(r"<[^>]+>", "", t)).strip()
                if not re.fullmatch(r"\W*[①-⑳]\W*", t) and NUMBER.search(t):
                    out.append(f"그림 {path.name}의 글이 번호만으로 불러요: {t[:60]}")
    return out


def repeated(text, note):
    """그림의 제목이나 결론 줄을 바로 아래 글에서 되풀이한 문장이에요. 글은 그림에 없는 '왜'를 말해야 해요."""
    pairs = lambda s: {s[i:i + 2] for s in re.findall(r"[가-힣A-Za-z0-9]+", s) for i in range(len(s) - 1)}
    out = []
    for m in IMAGE.finditer(text):
        path = find(m.group(1) or m.group(2), note)
        if path is None or path.suffix != ".svg":
            continue
        lines = [html.unescape(re.sub(r"<[^>]+>", "", t)) for t in
                 re.findall(r'<text[^>]*font-weight="700"[^>]*>(.*?)</text>', path.read_text(encoding="utf-8"), re.S)]
        lines = [pairs(t) for t in lines if len(t) > 14]
        after = re.split(r"^!\[|^#|^```|^\|", text[m.end():], maxsplit=1, flags=re.M)[0]
        for sentence in re.split(r"(?<=[.?!])\s+|\n+", after):
            mine = pairs(sentence)
            if len(mine) >= 8 and any(len(mine & t) / len(mine) > 0.6 for t in lines):
                out.append(f"그림에 있는 말을 되풀이해요: {sentence.strip()[:60]}")
    return out


def struck(text):
    """한 문단이나 한 칸에 물결표가 둘이면 GitHub와 일부 화면에서 그 사이에 취소선이 그어져요."""
    plain = re.sub(r"```.*?```|`[^`\n]*`|\]\([^)]*\)|~~", " ", text, flags=re.S)
    parts = [c for para in re.split(r"\n\s*\n|\n(?=\s*(?:>\s*)*(?:[-*+]|\d+\.|\|)\s?)", plain)
             for c in (para.split("|") if para.lstrip("> ").startswith("|") else [para])]
    return [f"물결표가 둘이라 취소선으로 보일 수 있어요. '에서'나 '부터'로 바꿔요: {c.strip()[:50]}"
            for c in parts if len(re.findall(r"(?<=\S)~(?=\S)", c)) > 1]


def wordy(text, note):
    """글이 너무 많은 그림이에요. 그림에는 이름, 값, 짧은 말만 두고 설명은 노트의 글로 보내요."""
    out = []
    for m in IMAGE.finditer(text):
        path = find(m.group(1) or m.group(2), note)
        if path is not None and path.suffix == ".svg":
            words = [t for head, t in re.findall(r"<text\b([^>]*)>(.*?)</text>", path.read_text(encoding="utf-8"), re.S) if 'class="code"' not in head and 'class="mono"' not in head]
            n = sum(len(re.sub(r"\s", "", html.unescape(re.sub(r"<[^>]+>", "", t)))) for t in words)
            if n > WORDS:
                out.append(f"그림 {path.name}에 글이 {n}자 들었어요. {WORDS}자 안으로 줄이고 설명은 글로 보내요")
    return out


def figures(text, note):
    """(시작, 끝, 이름, 문제) 목록이에요."""
    out = []
    for m in MERMAID.finditer(text):
        head, warn = m.group(1).split("\n")[0], ""
        if re.match(r"(flowchart|graph) (LR|RL)", head) and longest(m.group(1)) > LR_NODES:
            warn = f"가로로 {longest(m.group(1))}칸. {LR_NODES}칸을 넘으면 글자가 작아져요. 세로(TB)나 SVG로"
        before = [x for x in text[:m.start()].strip().split("\n") if x.strip()]
        out.append((m.start(), m.end(), "Mermaid: " + (before[-1][:60] if before else head), warn))
    for m in IMAGE.finditer(re.sub(r"```.*?```", lambda c: " " * len(c.group(0)), text, flags=re.S)):
        name = m.group(1) or m.group(2)
        path, title, warn = find(name, note), name, ""
        if path is None:
            warn = "" if name.startswith("http") else "그림 파일을 못 찾았어요"
        elif path.suffix == ".svg":
            t = re.search(r"<title[^>]*>(.*?)</title>", path.read_text(encoding="utf-8"), re.S)
            title = t.group(1).strip() if t else name
            small = smallest(path)
            if small and small < SMALL:
                warn = f"가장 작은 글자가 화면에서 {small:.1f}px. {SMALL}px 이상으로"
        out.append((m.start(), m.end(), title, warn))
    return sorted(out)


def check(name, raw, note, skim):
    text = clean(raw)
    figs = figures(text, note)
    heads = [(m.start(), m.group(2)) for m in re.finditer(r"^(#{1,4}) (.+)$", re.sub(
        r"```.*?```", lambda c: " " * len(c.group(0)), text, flags=re.S), re.M)]
    print(f"\n== {name}")
    if skim:
        for _, line in sorted([(p, h) for p, h in heads] + [(a, f"   [그림] {t}") for a, _, t, _ in figs]):
            print("  ", line)
        return 0
    warns = []
    where = lambda p: next((h for q, h in reversed(heads) if q <= p), "맨 앞")
    keep = [(p, heads[i + 1][0] if i + 1 < len(heads) else len(text)) for i, (p, h) in enumerate(heads) if SKIP.search(h)]
    body = text
    for a, b in keep:                          # 문제와 출처 절은 길이를 재지 않아요
        body = body[:a] + " " * (b - a) + body[b:]
    cuts = [0] + [x for a, b, _, _ in figs for x in (a, b)] + [len(body)]
    first = size(body[:figs[0][0]]) if figs else None
    if first is None:
        warns.append("그림이 하나도 없어요")
    elif first > FIRST:
        warns.append(f"첫 그림까지 {first:,}자예요. {FIRST}자 안에 대표 그림을 둬요")
    for a, b in zip(cuts[::2], cuts[1::2]):
        if size(body[a:b]) > GAP:
            warns.append(f"그림 없이 {size(body[a:b]):,}자 이어져요: '{where(a)}'부터")
    warns += [f"{t}: {w}" for _, _, t, w in figs if w]
    plain = re.sub(r"```.*?```", "", body, flags=re.S)
    for para in re.split(r"\n\s*\n", plain):
        if re.match(r"\s*([|#>\-*+]|\d+\.|!\[)", para) or not para.strip():
            continue
        if size(para) > PARA:
            warns.append(f"문단이 {size(para)}자예요. 화면에서 다섯 줄({PARA}자)을 넘지 않게: {para.strip()[:30]}…")
    shown = blocks(body)
    for (_, end, _, _), (start, _, lang, n) in zip(shown, shown[1:]):
        if not body[end:start].strip():
            warns.append(f"코드 블록 둘이 설명 없이 붙어 있어요. 무엇인지 이름표를 달거나 원본 기록은 접어요: '{where(start)}'")
    for start, _, lang, n in shown:
        if n > (OUT if lang in OUTPUT else CODE):
            warns.append(f"{'출력이' if lang in OUTPUT else '코드가'} {n}줄 이어져요. 볼 줄만 남기고 전체는 접어요: '{where(start)}'")
    warns += struck(raw) + pasted(raw, text, note) + called(raw, note) + repeated(text, note) + wordy(raw, note)
    for (p, h), nxt in zip(heads, heads[1:] + [(len(body), "")]):
        n = len(TERM.findall(body[p:nxt[0]]))
        if n > TERMS:
            warns.append(f"새 용어가 {n}개 한꺼번에 나와요: '{h}'")
    total = size(body)
    print(f"   글 {total:,}자, 그림 {len(figs)}개" + (f", {total // len(figs):,}자마다 하나" if figs else ""))
    for w in warns:
        print("   -", w)
    if not warns:
        print("   숫자로 볼 문제는 없어요. 이제 화면을 직접 보세요")
    return len(warns)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("notes", nargs="+", type=Path)
    ap.add_argument("--skim", action="store_true")
    ap.add_argument("--split", help="장이 시작되는 줄의 정규식")
    a = ap.parse_args()
    total = 0
    for note in a.notes:
        raw = note.read_text(encoding="utf-8")
        if a.split:
            starts = [m.start() for m in re.finditer(a.split, raw, re.M)]
            for s, e in zip(starts, starts[1:] + [len(raw)]):
                total += check(f"{note.name} · {raw[s:e].splitlines()[0]}", raw[s:e], note, a.skim)
        else:
            total += check(note.name, raw, note, a.skim)
    if not a.skim:
        print(f"\n살펴볼 곳 {total}군데")


if __name__ == "__main__":
    main()
