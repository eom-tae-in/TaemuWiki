#!/usr/bin/env python3
"""스프링 올인원 동기화: 완료된 장을 읽어 지도(00-00), 파트 개요, 부록 3종(99-01~03)을 다시 만들어요.

사용법: python3 sync.py            파일을 갱신
        python3 sync.py --check    바뀔 파일만 알려 주고 저장하지 않음
        python3 sync.py --unknown  설명이 없는 애노테이션과 나온 장을 출력

- 부록에서 표·질문이 있는 부분만 새로 만들고, 머리말과 이전/다음 링크는 그대로 둬요.
- 애노테이션 설명은 annotations.json 이 원본이에요. 새 애노테이션은 거기에 한 줄 추가해요.
"""
import collections
import json
import re
import sys
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent
TRACKS = ["기초", "코어", "부트", "웹", "데이터", "테스트", "시큐리티", "리액티브", "메시징·배치",
          "아키텍처", "클라우드", "AI", "운영", "실전", "부록"]
GENERATED = {"99-01", "99-02", "99-03"}
MAX_LINKS = 4


def frontmatter(text):
    m = re.match(r"---\n(.*?)\n---\n", text, re.S)
    out = {}
    for line in (m[1].split("\n") if m else []):
        k, _, v = line.partition(":")
        out[k.strip()] = v.strip().strip('"')
    return out


def load():
    chapters = {}
    for p in sorted(ROOT.glob("[0-9][0-9]_*/*.md")):
        text = p.read_text(encoding="utf-8")
        fm = frontmatter(text)
        if fm.get("type") == "chapter":
            chapters[fm["id"]] = dict(path=p, stem=p.stem, text=text, fm=fm)
    return chapters


def strip_code(text):
    return re.sub(r"^([ >]*)```.*?^[ >]*```[ ]*$", "", text, flags=re.S | re.M)


def section(text, pattern):
    """'## ' 제목이 pattern 에 맞는 절의 본문. '---' 구분선은 뺀다."""
    m = re.search(r"^##+ [^\n]*" + pattern + r"[^\n]*\n(.*?)(?=^## |^---$|\Z)", text, re.S | re.M)
    return m[1].strip("\n") if m else ""


def short_title(ch, overview_titles):
    return overview_titles.get(ch["fm"]["id"]) or f'{ch["fm"]["id"]} {ch["fm"]["title"]}'


def titles_from_overviews():
    """파트 개요 표의 '[[파일\\|01-01 짧은 제목]]'에서 짧은 제목을 모은다."""
    out = {}
    for p in list(ROOT.glob("*/[0-9][0-9]-00_*.md")) + [next(ROOT.glob("00-00_*.md"))]:
        for t in re.findall(r"\[\[\d\d-\d\d[a-z]?_[^\]|\\]+\\?\|(\d\d-\d\d[a-z]? [^\]]+)\]\]", p.read_text(encoding="utf-8")):
            out.setdefault(t.split(" ")[0], t)
    return out


def split_row(line):
    """표 한 줄을 셀로 나눈다. '\\|' 와 백틱 안의 '|' 는 구분자가 아니다."""
    cells, cur, tick, i = [], "", False, 0
    s = line.strip()
    s = s[1:] if s.startswith("|") else s
    while i < len(s):
        c = s[i]
        if c == "\\" and i + 1 < len(s) and s[i + 1] == "|":
            cur += "\\|"
            i += 2
            continue
        if c == "|":
            cells.append(cur.strip())
            cur = ""
        else:
            cur += c
        i += 1
    if cur.strip():
        cells.append(cur.strip())
    return cells


def term_key(term):
    """'가상 스레드(virtual thread)'와 '가상 스레드'를 같은 용어로 본다. 백틱 안의 괄호는 남긴다."""
    parts = re.split(r"(`[^`]*`)", term)
    s = "".join(p if p.startswith("`") else re.sub(r"\([^)]*\)", "", p) for p in parts)
    return re.sub(r"[*`\s]", "", s).lower()


def build_terms(chapters, done):
    """용어는 처음 설명한 장의 트랙에 싣고, 뒤에서 다시 설명한 장도 함께 링크한다."""
    terms = {}
    for i in done:
        ch = chapters[i]
        body = section(ch["text"], "먼저 알아 둘 용어")
        for line in body.split("\n"):
            line = re.sub(r"^>\s?", "", line)
            if not line.startswith("|") or re.match(r"\|[\s:|-]+\|?$", line):
                continue
            cells = split_row(line)
            if len(cells) < 2 or cells[0] in ("용어", "말"):
                continue
            key = term_key(cells[0])
            if not key:
                continue
            t = terms.setdefault(key, dict(term=cells[0], desc=cells[1], track=ch["fm"]["track"], where=[]))
            link = f'[[{ch["stem"]}\\|{i}]]'
            if link not in t["where"]:
                t["where"].append(link)
    out = []
    for track in TRACKS:
        rows = [(k, t) for k, t in terms.items() if t["track"] == track]
        if not rows:
            continue
        out += [f"## {track}", "", "| 용어 | 쉬운 설명 | 장 |", "|---|---|---|"]
        for _, t in sorted(rows, key=lambda kt: re.sub(r"^[^0-9a-z가-힣@]+", "", kt[0])):
            out.append(f'| {t["term"]} | {t["desc"]} | {" · ".join(t["where"][:MAX_LINKS])} |')
        out.append("")
    return "\n".join(out).rstrip("\n"), len(terms)


ANN = re.compile(r"(?<![\w.@/])@([A-Z][A-Za-z0-9]+)(?![\w]*@)")


def annotation_uses(chapters, done):
    uses = collections.defaultdict(collections.Counter)
    for i in done:
        if i in GENERATED:
            continue
        for a in ANN.findall(chapters[i]["text"]):
            uses[a][i] += 1
    return uses


def build_annotations(chapters, done, desc):
    uses = annotation_uses(chapters, done)
    rows = []
    for a in sorted((a for a in uses if desc.get(a)), key=str.lower):
        top = sorted(uses[a].items(), key=lambda kv: (-kv[1], kv[0]))[:MAX_LINKS]
        links = " · ".join(f'[[{chapters[i]["stem"]}\\|{i}]]' for i, _ in top)
        rows.append(f"| `@{a}` | {desc[a]} | {links} |")
    return "\n".join(["| 애노테이션 | 한 줄 설명 | 많이 다룬 장 |", "|---|---|---|"] + rows), len(rows)


def part_titles():
    out = {}
    hub = next(ROOT.glob("00-00_*.md")).read_text(encoding="utf-8")
    for p, t in re.findall(r"^\| \[\[[^\]|\\]+\\\|(\d\d) ([^\]]+)\]\]", hub, re.M):
        out[p] = t
    return out


def build_interviews(chapters, done, titles):
    out, n, nch, part = [], 0, 0, None
    names = part_titles()
    for i in done:
        if i in GENERATED:
            continue
        ch = chapters[i]
        body = section(ch["text"], "🎤 면접 질문")
        q = len(re.findall(r"^> \[!question\]", body, re.M))
        if not q:
            continue
        if i[:2] != part:
            part = i[:2]
            out += [f"## {part}. {names[part]}", ""]
        star = "⭐ " if ch["fm"].get("star") == "true" else ""
        out += [f'### {star}[[{ch["stem"]}|{short_title(ch, titles)}]]', "", body.strip("\n"), ""]
        n += q
        nch += 1
    return "\n".join(out).rstrip("\n"), n, nch


def replace_body(text, start_pat, body):
    """start_pat 이 처음 나오는 곳부터 맨 끝 '---' + 이전/다음 줄 앞까지를 body 로 바꾼다."""
    start = re.search(start_pat, text, re.M).start()
    end = text.rindex("\n---\n\n⬅️")
    return text[:start] + body + "\n" + text[end:]


def main():
    check = "--check" in sys.argv
    chapters = load()
    done = [i for i in sorted(chapters) if chapters[i]["fm"]["status"] == "완료"]
    desc = json.loads((TOOLS / "annotations.json").read_text(encoding="utf-8"))
    if "--unknown" in sys.argv:
        uses = annotation_uses(chapters, done)
        for a in sorted(uses, key=str.lower):
            if a not in desc:
                print(f"{a}\t{sum(uses[a].values())}\t{' '.join(f'{i}:{c}' for i, c in uses[a].most_common(4))}")
        return
    titles = titles_from_overviews()
    result = {}

    src = [i for i in done if i not in GENERATED]
    t = chapters["99-01"]["text"]
    body, n = build_terms(chapters, src)
    t = replace_body(t, r"^## ", body)
    result[chapters["99-01"]["path"]] = re.sub(r"지금까지 \*\*\d+개\*\* 용어", f"지금까지 **{n}개** 용어", t)

    t = chapters["99-02"]["text"]
    body, n2 = build_annotations(chapters, src, desc)
    t = replace_body(t, r"^\| 애노테이션 \|", body)
    result[chapters["99-02"]["path"]] = re.sub(r"지금까지 \*\*\d+개\*\*", f"지금까지 **{n2}개**", t)

    t = chapters["99-03"]["text"]
    body, n3, nch = build_interviews(chapters, src, titles)
    t = replace_body(t, r"^## ", body)
    result[chapters["99-03"]["path"]] = re.sub(r"질문: \*\*\d+개\*\* \(\d+개 장\)", f"질문: **{n3}개** ({nch}개 장)", t)

    # 파트 개요: 장 표의 첫 칸
    state = {chapters[i]["stem"]: {"완료": "✅", "초안": "✏️"}.get(chapters[i]["fm"]["status"], "⬜") for i in chapters}
    for p in sorted(ROOT.glob("*/[0-9][0-9]-00_*.md")):
        text = p.read_text(encoding="utf-8")
        result[p] = re.sub(r"^\| (?:✅|⬜|✏️) \| \[\[([^\]|\\]+)", lambda m: f"| {state[m[1]]} | [[{m[1]}", text, flags=re.M)

    # 전체 지도: '완료 / 장' 칸
    hub = next(ROOT.glob("00-00_*.md"))
    cnt = collections.Counter(i[:2] for i in done)
    total = collections.Counter(i[:2] for i in chapters)
    text = hub.read_text(encoding="utf-8")
    text = re.sub(r"^(\| \[\[[^\]|\\]+\\\|(\d\d) .*?\]\] \|[^|]*\|[^|]*\|) \d+ / \d+ \|",
                  lambda m: f"{m[1]} {cnt[m[2]]} / {total[m[2]]} |", text, flags=re.M)
    result[hub] = text

    for p, text in result.items():
        if p.read_text(encoding="utf-8") != text:
            print(("바뀔 파일: " if check else "갱신: ") + p.name)
            if not check:
                p.write_text(text, encoding="utf-8")
    print(f"완료 {len(done)} / {len(chapters)}장 · 용어 {n} · 애노테이션 {n2} · 면접 질문 {n3}({nch}개 장)")


if __name__ == "__main__":
    main()
