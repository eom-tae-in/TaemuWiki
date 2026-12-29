#!/usr/bin/env python3
"""CS A to Z 원고 도구 (표준 라이브러리만 사용).

사용법 (CS_A_to_Z 폴더에서):
  python3 tools/book.py sync      원고의 반복 부분을 채운다 (앵커, 이동 줄, 목차, 코드, 면접 문항, 링크 축약)
  python3 tools/book.py glossary  tools/glossary.tsv로 GLOSSARY.md를 만든다
  python3 tools/book.py build     검수된 원고로 CS_All_in_One.md를 만든다
  python3 tools/book.py check     링크, 앵커, 필수 항목, 코드 일치, 문항 수를 검사한다
  python3 tools/book.py all       위 네 단계를 차례로 실행한다

원고에서 쓰는 약속:
  ### 4.3 제목 ^p07-s04-3        제목 끝의 ^식별자가 절의 고유 주소다.
  {{p07-s04-3}}  {{p07-s04-3|글자}}  sync가 실제 링크로 바꾼다.
  ```java title="labs/07/Rent.java"  제목이 있는 코드 블록의 내용은 파일에서 채운다.
  title="labs/07/Rent.java#approve"  // region approve ~ // endregion 사이만 채운다.
  ### Q07-01 (05번처럼 파트 13절)      INTERVIEW.md의 질문과 30초 답변으로 채운다.
"""
import re, sys, pathlib, unicodedata
from xml.etree import ElementTree

ROOT = pathlib.Path(__file__).resolve().parent.parent
FILES = """00-overview 01-foundations 02-architecture 03-operating-systems 04-data-structures 05-algorithms
06-networking 07-databases 08-programming-languages 09-design 10-software-engineering 11-concurrency 12-security
13-distributed-systems 14-architecture 15-infrastructure 16-system-design 17-performance 18-integration""".split()
NAMES = ["CS 전체 개요", "컴퓨터 과학 기초", "컴퓨터 구조", "운영체제", "자료구조", "알고리즘", "네트워크", "데이터베이스",
         "프로그래밍 언어론", "객체지향 및 설계", "소프트웨어 공학", "동시성 및 병렬성", "정보보안", "분산 시스템",
         "시스템 아키텍처", "인프라 및 클라우드", "대규모 시스템 설계", "성능 최적화 및 장애 대응", "CS 통합 실전"]
ITEMS = ["정의와 등장 배경", "선수 지식", "기초 개념", "핵심 개념", "내부 동작 원리", "심화 개념", "대안과 트레이드오프",
         "코드와 실습", "실무 적용", "장애와 해결", "다른 CS 분야와의 연결", "흔한 오해", "면접과 꼬리 질문",
         "복습 문제와 해설", "핵심 요약과 근거"]
HEAD = re.compile(r"^(#{1,6}) (.+?)(?: \^([a-zA-Z0-9-]+))?\s*$")
FENCE = re.compile(r"^(\s*)(`{3,}|~{3,})(.*)$")


def part_path(i): return ROOT / "parts" / (FILES[i] + ".md")
def existing(): return [i for i in range(19) if part_path(i).exists()]


def outline():
    d = {}
    for line in (ROOT / "tools/outline.txt").read_text("utf-8").splitlines():
        if line.startswith("p"):
            k, v = line.split("\t"); d[k] = v
    for i in range(19):
        for n, t in enumerate(ITEMS, 1): d[f"p{i:02d}-s{n:02d}"] = t
    return d


def label(ident, titles):
    m = re.match(r"p(\d\d)-s(\d\d)(?:-(\d+))?$", ident)
    if not m: return ident
    p, s, k = m.groups()
    num = f"{int(s)}.{k}" if k else s
    return f"{p}번 {num} {titles[ident]}"


def split_fences(lines):
    """(줄, 코드 블록 안인가) 를 낸다. 여닫는 줄도 안으로 본다."""
    fence = None
    for ln in lines:
        m = FENCE.match(re.sub(r"^> ?", "", ln))
        if fence is None and m and "`" not in m.group(3):
            fence = m.group(2); yield ln, True
        elif fence is not None:
            yield ln, True
            if m and m.group(2)[0] == fence[0] and len(m.group(2)) >= len(fence) and not m.group(3).strip(): fence = None
        else: yield ln, False


def snippet(ref):
    path, _, region = ref.partition("#")
    text = (ROOT / path).read_text("utf-8").rstrip("\n").split("\n")
    if not region: return [l for l in text if not re.match(r"\s*(//|--|#) (region|endregion)\b", l)]
    if path.endswith(".out"):                       # 실행 결과는 '[이름'으로 시작하는 묶음 하나만 고를 수 있어요
        k = next((k for k, l in enumerate(text) if l.startswith("[" + region)), None)
        if k is None: raise SystemExit(f"묶음 없음: {ref}")
        e = next((j for j in range(k + 1, len(text)) if text[j].startswith("[") or not text[j].strip()), len(text))
        return text[k:e]
    out, on = [], False
    for l in text:
        m = re.match(r"\s*(//|--|#) (region|endregion)\s*(\S*)", l)
        if m:
            if m.group(2) == "region" and m.group(3) == region: on = True; continue
            if m.group(2) == "endregion" and on and m.group(3) in ("", region): break      # 안쪽 region은 이름을 적어 닫아요
            continue
        if on: out.append(l)
    if not out: raise SystemExit(f"region 없음: {ref}")
    pad = min((len(l) - len(l.lstrip()) for l in out if l.strip()), default=0)
    return [l[pad:] for l in out]


def fill_code(lines):
    """title="labs/…"가 붙은 코드 블록을 파일에서 채워요. 접힌 상자(`> `) 안의 블록도 채워요."""
    out, i = [], 0
    while i < len(lines):
        m = re.match(r'^((?:> ?)?)(`{3,})(\w+) title="(labs/[^"]+)"\s*$', lines[i])
        if not m: out.append(lines[i]); i += 1; continue
        j, box = i + 1, m.group(1)
        while lines[j].removeprefix(">").strip() != m.group(2): j += 1
        out += [lines[i], *((box + l).rstrip() for l in snippet(m.group(4))), box + m.group(2)]; i = j + 1
    return out


def questions():
    """INTERVIEW.md에서 문항별 {제목, 질문, 짧은 답, 꼬리 질문}"""
    p = ROOT / "INTERVIEW.md"
    if not p.exists(): return {}
    qs, cur, key = {}, None, None
    for ln in p.read_text("utf-8").split("\n"):
        m = re.match(r"^### (Q\d\d-\d\d) (.+?) \^\S+\s*$", ln)
        if m: cur = qs.setdefault(m.group(1), {"title": m.group(2), "sec": {}}); key = None; continue
        if re.match(r"^#{1,3} ", ln): cur = None; continue
        if cur is None: continue
        m = re.match(r"^\*\*(질문|30초 답변|심화 설명|꼬리 질문과 답|흔한 오답|채점 기준|관련 본문)\*\*\s*$", ln)
        if m: key = m.group(1); cur["sec"][key] = []; continue
        if key: cur["sec"][key].append(ln)
    for q in qs.values(): q["sec"] = {k: "\n".join(v).strip() for k, v in q["sec"].items()}
    return qs


def fill_questions(lines, qs):
    out, i = [], 0
    while i < len(lines):
        m = re.match(r"^### (Q\d\d-\d\d)\b", lines[i])
        if not m or m.group(1) not in qs: out.append(lines[i]); i += 1; continue
        qid = m.group(1); q = qs[qid]; j = i + 1
        while j < len(lines) and not re.match(r"^#{1,3} ", lines[j]) and not lines[j].startswith('<a id="'): j += 1
        tails = re.findall(r"^- \*\*(.+?)\*\*", q["sec"].get("꼬리 질문과 답", ""), re.M)
        out += [f"### {qid} {q['title']}", "", q["sec"]["질문"], "", "> [!success]- 30초 답변\n" + q["sec"]["30초 답변"], "",
                "이어서 물을 만한 질문이에요.", ""] + [f"- {t}" for t in tails]
        out += ["", f"심화 설명과 채점 기준은 [문제집의 {qid}](../INTERVIEW.md#^{qid.lower()})에 있어요.", ""]
        i = j
    return out


def relink(text, base, titles):
    def rep(m):
        ident, txt = m.group(1), m.group(2)
        if re.match(r"q\d\d-\d\d$", ident, re.I):
            tgt = "INTERVIEW.md" if base == "" else "../INTERVIEW.md"
            return f"[{txt or ident.upper()}]({tgt}#^{ident.lower()})"
        if ident not in titles: raise SystemExit(f"목차에 없는 식별자: {ident}")
        f = FILES[int(ident[1:3])] + ".md"
        return f"[{txt or label(ident, titles)}]({'parts/' if base == '' else ''}{f}#^{ident})"
    return re.sub(r"\{\{([pqPQ][0-9a-zA-Z-]+)(?:\\?\|([^}]+))?\}\}", rep, text)


def anchors(lines):
    out = []
    for ln, code in split_fences(lines):
        if not code:
            if re.match(r'^<a id="\^[^"]+"></a>\s*$', ln):
                if out and out[-1] == "" and len(out) > 1 and out[-2] == "": out.pop()
                continue
            m = HEAD.match(ln)
            if m and m.group(3):
                while out and out[-1] == "": out.pop()
                out += ["", f'<a id="^{m.group(3)}"></a>', ""]
        out.append(ln)
    return out


def topic(ident, title, titles):
    """목차 제목은 주장이라, 찾기 쉽게 주제 이름을 뒤에 붙여요. 제목에 이미 있으면 안 붙여요"""
    if ident.count("-") < 2: return ""
    name = titles.get(ident, ""); words = [w for w in re.split(r"[\s·,()]+", name) if w]
    return "" if not name or all(w in title for w in words) else f" · {name}"


def toc(lines, titles=None):
    titles = titles or outline()
    start = next((k for k, l in enumerate(lines) if l.strip() == "## 이 파트의 목차"), None)
    if start is None: return lines
    end = next(k for k in range(start + 1, len(lines)) if lines[k].startswith("## ") or lines[k].startswith('<a id="'))
    items = []
    for ln, code in split_fences(lines[end:]):
        m = None if code else HEAD.match(ln)
        if m and m.group(3) and len(m.group(1)) in (2, 3):
            items.append(("  " if len(m.group(1)) == 3 else "") + f"- [{m.group(2)}](#^{m.group(3)})" + topic(m.group(3), m.group(2), titles))
    box = ["> [!note]- 펼치면 항목과 소절로 바로 갈 수 있어요"] + ["> " + x for x in items]
    return lines[:start + 1] + [""] + box + [""] + lines[end:]


def nav(lines, i):
    parts = []
    if i > 0: parts.append(f"[← {i-1:02d} {NAMES[i-1]}]({FILES[i-1]}.md)")
    parts.append("[로드맵](../README.md)"); parts.append("[용어 사전](../GLOSSARY.md)"); parts.append("[면접 문제집](../INTERVIEW.md)")
    if i < 18: parts.append(f"[{i+1:02d} {NAMES[i+1]} →]({FILES[i+1]}.md)")
    line = "**이동** " + " · ".join(parts)
    body = [l for l in lines if not l.startswith("**이동** ")]
    # 첫 화면에는 질문, 답, 대표 그림, 세 줄만 둬요. 이동 줄은 목차 바로 위로 내려요
    h = next((k for k, l in enumerate(body) if l.strip() == "## 이 파트의 목차"), None)
    if h is None: h = next(k for k, l in enumerate(body) if l.startswith("# ")) + 1
    body[h:h] = ["", line, ""]
    while body and body[-1] == "": body.pop()
    return re.sub(r"\n{3,}", "\n\n", "\n".join(body + ["", line])).split("\n")


def escape_tilde(lines):
    out, start = [], 0
    if lines and lines[0] == "---":
        start = lines.index("---", 1) + 1; out = lines[:start]
    for ln, code in split_fences(lines[start:]):
        if not code and "~" in ln:
            seg = re.split(r"(`[^`]*`)", ln)
            ln = "".join(s if s.startswith("`") else re.sub(r"(?<![~\\])~(?!~)", r"\\~", s) for s in seg)
        out.append(ln)
    return out


def fill_index(lines):
    """'## 질문만 모은 색인' 아래를 문항 제목과 질문으로 채운다."""
    s = next((k for k, l in enumerate(lines) if l.startswith("## 질문만 모은 색인")), None)
    if s is None: return lines
    e = next(k for k in range(s + 1, len(lines)) if lines[k].startswith("## ") or lines[k].startswith('<a id="'))
    out, part = [], None
    for q, v in sorted(questions().items()):
        if q[1:3] != part:
            part = q[1:3]
            out += ["", f"**{part} · {NAMES[int(part)]}**" if part.isdigit() and int(part) < 19 else "**종합 문제**", ""]
        out.append(f"- [{q}](#^{q.lower()}) " + " ".join(v["sec"]["질문"].split("\n\n")[0].split()))
    return lines[:s + 1] + out + [""] + lines[e:]


def fill_status(lines):
    """README의 '## 진행과 검수 현황' 표를 tools/status.tsv로 채운다."""
    s = next((k for k, l in enumerate(lines) if l.startswith("## 진행과 검수 현황")), None)
    src = ROOT / "tools/status.tsv"
    if s is None or not src.exists(): return lines
    rows = [l.split("\t") for l in src.read_text("utf-8").splitlines() if l and not l.startswith("#")]
    a = next(k for k in range(s, len(lines)) if lines[k].startswith("| 파트"))
    b = a
    while b < len(lines) and lines[b].startswith("|"): b += 1
    t = ["| 파트 | 실행으로 확인한 것 | 남은 것, 확인하지 못한 것 |", "|---|---|---|"]
    for i, st, done, left in rows:
        mark = "" if st == "작성 완료" else f" ({st})"
        t.append(f"| [{i} {NAMES[int(i)]}](parts/{FILES[int(i)]}.md){mark} | {done} | {left} |")
    return lines[:a] + t + lines[b:]


def sync():
    titles, qs = outline(), questions()
    for name in ["README.md", "INTERVIEW.md", "GLOSSARY.md"]:
        p = ROOT / name
        if p.exists():
            old = p.read_text("utf-8")
            t = "\n".join(escape_tilde(anchors(fill_status(fill_index(relink(old, "", titles).split("\n")))))).rstrip("\n") + "\n"
            if t != old: p.write_text(t, "utf-8")
    qs = questions()
    for i in existing():
        p = part_path(i); old = p.read_text("utf-8")
        lines = fill_code(old.rstrip("\n").split("\n"))
        lines = fill_questions(lines, qs)
        lines = relink("\n".join(lines), "parts", titles).split("\n")
        lines = nav(toc(anchors(lines), titles), i)
        t = "\n".join(escape_tilde(lines)).rstrip("\n") + "\n"
        if t != old: p.write_text(t, "utf-8")


def glossary():
    src = ROOT / "tools/glossary.tsv"
    if not src.exists(): return
    titles, rows = outline(), []
    for n, ln in enumerate(src.read_text("utf-8").splitlines(), 1):
        if not ln.strip() or ln.startswith("#"): continue
        c = ln.split("\t")
        if len(c) != 6: raise SystemExit(f"glossary.tsv {n}행: 칸이 {len(c)}개")
        rows.append(c)
    head = (ROOT / "tools/glossary_head.md").read_text("utf-8").rstrip("\n")
    esc = lambda s: s.replace("|", "\\|")
    CHO = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ"; MERGE = {"ㄲ": "ㄱ", "ㄸ": "ㄷ", "ㅃ": "ㅂ", "ㅆ": "ㅅ", "ㅉ": "ㅈ"}
    def group(k):
        c = k[0]
        if "가" <= c <= "힣":
            j = CHO[(ord(c) - 0xAC00) // 588]; return MERGE.get(j, j)
        return "숫자·영문"
    rows.sort(key=lambda r: (group(r[0]) == "숫자·영문", r[0].lower()))
    out, g = [head, "", "## 한국어 순서", ""], None
    for ko, en, ab, de, di, ref in rows:
        if group(ko) != g:
            g = group(ko); out += ["", f"### {g}", "", "| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |", "|---|---|---|---|---|"]
        out.append(f"| **{esc(ko)}** | {esc(en)}{f' ({esc(ab)})' if ab else ''} | {esc(de)} | {esc(di)} | {{{{{ref}}}}} |")
    out += ["", "## 영어 순서 색인", "", "영어나 약어로 찾을 때 써요. 오른쪽의 한국어 이름으로 위 표에서 정의를 찾으세요.", "",
            "| 영어 · 약어 | 한국어 | 대표 설명 |", "|---|---|---|"]
    idx = []
    for ko, en, ab, de, di, ref in rows:
        idx.append((en, ko, ref))
        if ab: idx += [(a.strip(), ko, ref) for a in ab.split(",") if a.strip().lower() != en.lower()]
    for en, ko, ref in sorted(idx, key=lambda r: r[0].lower()): out.append(f"| {esc(en)} | {esc(ko)} | {{{{{ref}}}}} |")
    text = relink("\n".join(out), "", titles)
    p = ROOT / "GLOSSARY.md"; p.write_text("\n".join(escape_tilde(text.split("\n"))).rstrip("\n") + "\n", "utf-8")


def body_of(path):
    t = path.read_text("utf-8")
    return re.sub(r"\A---\n.*?\n---\n", "", t, flags=re.S)


def demote(lines, by=1):
    out = []
    for ln, code in split_fences(lines):
        m = None if code else re.match(r"^(#{1,6}) ", ln)
        out.append("#" * min(6, len(m.group(1)) + by) + ln[len(m.group(1)):] if m else ln)
    return out


def build():
    ids = [("part-" + f"{i:02d}", part_path(i)) for i in existing()]
    head = (ROOT / "tools/allinone_head.md").read_text("utf-8").rstrip("\n")
    chunks, tocs = [], []
    def convert(text):
        text = re.sub(r"\]\((?:\.\./)?(?:parts/)?(?:\d\d-[a-z-]+|INTERVIEW|GLOSSARY)\.md#(\^[a-z0-9-]+)\)", r"](#\1)", text)
        text = re.sub(r"\]\((?:\.\./)?(?:parts/)?(\d\d)-[a-z-]+\.md\)", r"](#^part-\1)", text)
        text = re.sub(r"\]\((?:\.\./)?INTERVIEW\.md\)", "](#^book-interview)", text)
        text = re.sub(r"\]\((?:\.\./)?GLOSSARY\.md\)", "](#^book-glossary)", text)
        text = re.sub(r"\]\(\.\./README\.md\)", "](README.md)", text)
        return text.replace("](assets/", "](parts/assets/").replace("](../labs/", "](labs/").replace("](../tools/", "](tools/")
    for i, path in [(int(k[-2:]), p) for k, p in ids]:
        lines = [l for l in body_of(path).split("\n") if not l.startswith("**이동** ")]
        lines = demote(lines)
        k = next(k for k, l in enumerate(lines) if l.startswith("## "))
        title = lines[k][3:]
        lines[k] = f"## {title} ^part-{i:02d}"
        lines[k:k] = [f'<a id="^part-{i:02d}"></a>', ""]
        tocs.append(f"- [{title}](#^part-{i:02d})")
        chunks.append(convert("\n".join(lines)).strip("\n"))
    refs = {}
    for i in existing():
        for ln in body_of(part_path(i)).split("\n"):
            for t, u in re.findall(r"\[([^\]]+)\]\((https?://[^)\s]+)\)", ln): refs.setdefault(u.split("#")[0], [t, set()])[1].add(i)
    for name, ident, title in [("GLOSSARY.md", "book-glossary", "한영 용어 사전"), ("INTERVIEW.md", "book-interview", "기술 면접 문제집")]:
        p = ROOT / name
        if not p.exists(): continue
        lines = demote([l for l in body_of(p).split("\n") if not l.startswith("**이동** ")])
        k = next(k for k, l in enumerate(lines) if l.startswith("## "))
        lines[k] = f"## {title} ^{ident}"; lines[k:k] = [f'<a id="^{ident}"></a>', ""]
        tocs.append(f"- [{title}](#^{ident})"); chunks.append(convert("\n".join(lines)).strip("\n"))
    tocs.append("- [참고자료 모음](#^book-references)")
    rl = ['<a id="^book-references"></a>', "", "## 참고자료 모음 ^book-references", "",
          "본문에서 링크한 외부 자료를 한곳에 모았어요. 자료마다 무엇을 뒷받침하는지는 각 파트의 **15 핵심 요약과 근거**에 적혀 있어요.", "",
          "| 자료 | 주소 | 쓰인 파트 |", "|---|---|---|"]
    for u, (t, ps) in sorted(refs.items(), key=lambda x: (min(x[1][1]), x[0])):
        rl.append(f"| {t.replace('|', chr(92) + '|')} | <{u}> | {', '.join(f'{x:02d} {NAMES[x]}' for x in sorted(ps))} |")
    chunks.append("\n".join(rl))
    text = head.replace("{{TOC}}", "\n".join(tocs)) + "\n\n" + "\n\n---\n\n".join(chunks) + "\n"
    (ROOT / "CS_All_in_One.md").write_text(re.sub(r"\n{3,}", "\n\n", text), "utf-8")


def idents(path):
    s = []
    for ln, code in split_fences(path.read_text("utf-8").split("\n")):
        m = None if code else HEAD.match(ln)
        if m and m.group(3): s.append(m.group(3))
    return s


def check():
    bad, titles, qs = [], outline(), questions()
    docs = [p for p in [ROOT / "README.md", *(part_path(i) for i in range(19)), ROOT / "GLOSSARY.md", ROOT / "INTERVIEW.md", ROOT / "CS_All_in_One.md"]]
    have = {p: idents(p) for p in docs if p.exists()}
    for p in docs:
        if not p.exists(): bad.append(f"{p.name}: 파일 없음")
    used = {u for p in [ROOT / "README.md", *(ROOT / "parts").glob("*.md")] for u in re.findall(r"\]\((?:parts/)?assets/([^)\s]+)\)", p.read_text("utf-8"))}
    for p in (ROOT / "parts/assets").glob("*.svg"):
        if p.name not in used: bad.append(f"쓰지 않는 그림: {p.name}")
        try: ElementTree.parse(p)                                          # 문법이 틀린 SVG는 Obsidian에서 깨진 그림으로 나와요
        except ElementTree.ParseError as e: bad.append(f"그림 문법: {p.name}: {e}")
    names = {}
    for p in sorted(q for q in ROOT.rglob("*") if q.is_file()):           # Mac은 대소문자만 다른 이름을 같은 파일로 봐요
        r = str(p.relative_to(ROOT)); k = r.lower()
        if k in names: bad.append(f"대소문자만 다른 파일: {names[k]}, {r}")
        names[k] = r
    for p, s in have.items():
        for x in {x for x in s if s.count(x) > 1}: bad.append(f"{p.name}: 식별자 중복 {x}")
        text = p.read_text("utf-8"); fences = 0
        for n, (ln, code) in enumerate(split_fences(text.split("\n")), 1):
            if code: continue
            plain = re.sub(r"`[^`]*`", "", ln)
            for t, u in re.findall(r"\[([^\]]*)\]\(([^)\s]+)\)", plain):
                if u.startswith("http"): continue
                f, _, frag = u.partition("#"); q = (p.parent / f).resolve() if f else p
                if not q.exists(): bad.append(f"{p.name}:{n}: 없는 파일 {u}"); continue
                if frag and frag.lstrip("^") not in have.get(q, []): bad.append(f"{p.name}:{n}: 없는 앵커 {u}")
            if "{{" in plain: bad.append(f"{p.name}:{n}: 안 바뀐 축약")
            if re.search(r"TODO|FIXME|작성 예정", plain): bad.append(f"{p.name}:{n}: 미완성 표시")
            if not ln.startswith(">") and re.search(r"(습니다|입니다|합니까|습니까)[.?!]?(\s|$)", re.sub(r"[“\"'‘].*?[”\"'’]", "", plain)): bad.append(f"{p.name}:{n}: 합니다체 — {ln[:50]}")
            seg = plain.split("**")
            if any(k % 2 and seg[k][-1:] in tuple(")]\"”’.,!?%:") and re.match(r"[가-힣]", seg[k + 1]) for k in range(len(seg) - 1)): bad.append(f"{p.name}:{n}: 굵은 글씨가 풀릴 자리 — {ln[:60]}")
            if ln.startswith("|") and n > 1:
                pass
        # 표의 칸 수
        rows = [(n, ln) for n, (ln, code) in enumerate(split_fences(text.split("\n")), 1) if not code]
        prev = None
        for n, ln in rows:
            if ln.startswith("|"):
                c = len(re.findall(r"(?<!\\)\|", re.sub(r"`[^`]*`", lambda m: m.group(0).replace("|", "") if "\\|" not in m.group(0) else m.group(0), ln)))
                raw = len(re.findall(r"(?<!\\)\|", ln))
                if prev and prev[0] == n - 1 and prev[1] != raw: bad.append(f"{p.name}:{n}: 표 칸 수 {prev[1]}→{raw}")
                prev = (n, raw)
        if sum(1 for l in text.split("\n") if FENCE.match(l)) % 2: bad.append(f"{p.name}: 코드 블록 여닫기 불일치")
    for i in existing():
        s = have[part_path(i)]; text = part_path(i).read_text("utf-8")
        for n, item in enumerate(ITEMS, 1):
            if f"p{i:02d}-s{n:02d}" not in s: bad.append(f"{i:02d}: 항목 {n:02d} {item} 없음")
            elif not re.search(rf"^## {n:02d} {item}.* \^p{i:02d}-s{n:02d}$", text, re.M): bad.append(f"{i:02d}: 항목 {n:02d} 이름 다름")
        for k in titles:
            if k.startswith(f"p{i:02d}-s") and k not in s: bad.append(f"{i:02d}: 목차의 {k} {titles[k]} 없음")
        for k in s:
            if k not in titles: bad.append(f"{i:02d}: 목차에 없는 {k}")
        mine = [q for q in qs if q.startswith(f"Q{i:02d}-")]
        if len(mine) < 3: bad.append(f"{i:02d}: 면접 문항 {len(mine)}개")
        for q in mine:
            if f"### {q} " not in text: bad.append(f"{i:02d}: 본문에 {q} 없음")
        if text != "\n".join(fill_code(text.split("\n"))): bad.append(f"{i:02d}: 코드가 파일과 다름")
    for q, v in qs.items():
        for k in ["질문", "30초 답변", "심화 설명", "꼬리 질문과 답", "흔한 오답", "채점 기준", "관련 본문"]:
            if not v["sec"].get(k): bad.append(f"INTERVIEW: {q} '{k}' 없음")
    print(f"파트 {len(existing())}/19, 면접 문항 {len(qs)}개, 절 식별자 {sum(len(v) for p, v in have.items() if p.parent.name == 'parts')}개")
    for i in existing():
        t = part_path(i).read_text("utf-8")
        figures, svgs, labs = t.count('```mermaid'), len(re.findall(r"!\[[^\]]*\]\(assets/", t)), len(set(re.findall(r'title=.(labs/[^#]+?)[#.\"]', t)))
        print(f"  {i:02d} {len(t):>7,}자 {len(t.encode()):>8,}바이트  그림 {svgs:>2} + mermaid {figures}  실습 파일 {labs}")
    todo = {FILES[i] + ".md" for i in range(19) if not part_path(i).exists()} | {p.name for p in docs if not p.exists()}
    later = [b for b in bad if any(f in b for f in todo)]
    bad = [b for b in bad if b not in later]
    if later: print(f"아직 안 쓴 파일과 관련된 항목 {len(later)}건은 생략")
    print(f"문제 {len(bad)}건"); [print(" -", b) for b in bad[:80]]
    return not bad


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "check"
    if cmd in ("glossary", "all"): glossary()
    if cmd in ("sync", "all"): sync()
    if cmd in ("build", "all"): build()
    if cmd in ("check", "all"): sys.exit(0 if check() else 1)
