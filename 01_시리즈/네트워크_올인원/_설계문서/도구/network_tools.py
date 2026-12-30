#!/usr/bin/env python3
"""네트워크 올인원의 목차·링크·검사를 관리하는 도구.

사용법 (시리즈 폴더에서):
    python3 _설계문서/도구/network_tools.py sync    # 링크, 파트 지도, 홈, 진행 표, 참고 자료와 실습 목록 갱신
    python3 _설계문서/도구/network_tools.py check   # 규칙 검사 (오류가 있으면 종료 코드 1)
    python3 _설계문서/도구/network_tools.py refs 01-03   # 그 장이 가리키는 다른 장을 앞 문맥과 함께 출력
    python3 _설계문서/도구/network_tools.py book    # 파트마다 한 파일로 이은 통합본을 다시 만들기 (sync 뒤에)

기준은 _설계문서/네트워크_확정_목차.md의 표 하나예요. 다른 목록은 모두 여기서 만들어요.
표준 라이브러리만 써요(Python 3.9+).
"""
import re
import sys
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DESIGN = ROOT / "_설계문서"
TOC = DESIGN / "네트워크_확정_목차.md"
ROW = re.compile(r"^\| (\d\d-\d\d) \| (.+?) \| (★+☆*) \| (.+?) \|$")
PART = re.compile(r"^## PART (\d\d)\. (.+)$")
BOOK = ROOT / "통합본"
DONE = ("초안", "완료")

# 절 번호는 고정이에요. 해당 없는 절은 빼되 번호를 당기지 않아요.
SECTIONS = {
    0: "학습 정보", 1: "한 문장 정의", 2: "쉽게 이해하기", 3: "등장 배경", 4: "핵심 개념",
    5: "내부 구조", 6: "내부 동작 원리", 7: "시각화", 8: "실제 데이터 예시", 9: "실제 코드 및 설정 예시",
    10: "장점과 단점", 11: "관련 기술과 비교", 12: "실제 서비스 적용 사례", 13: "장애 상황과 해결 방법",
    14: "자주 하는 오해", 15: "실습", 16: "핵심 요약", 17: "이해도 검증", 18: "예상 기술 면접 질문",
    19: "참고 자료",
}
REQUIRED = (0, 1, 2, 4, 6, 14, 16, 17, 18, 19)
LEVELS = {
    1: ("기초 확인", "명령 하나나 계산 하나로 값을 읽어요. 대부분 10분 안쪽이에요."),
    2: ("동작 원리 검증", "책에서 읽은 순서가 정말 그런지 패킷과 커널의 기록으로 확인해요."),
    3: ("백엔드 연동", "Java, Spring Boot, Redis, Kafka, DB가 네트워크를 쓰는 모습을 코드로 봐요."),
    4: ("인프라 구성", "nginx, Docker, Kubernetes, 흉내 낸 AWS, 감시 도구를 직접 켜고 설정해요."),
    5: ("성능 측정", "조건을 하나씩 바꾸며 시간과 양을 재요. 숫자는 컴퓨터마다 달라요."),
    6: ("장애 재현과 복구", "내 컴퓨터 안의 격리된 망에서 고장을 내고, 증상으로 찾고, 고쳐요."),
}


def nfc(text):
    return unicodedata.normalize("NFC", text)


def slug(title):
    return title.replace("/", "-").replace(" ", "_")


class Chapter:
    def __init__(self, no, title, stars, topics, part):
        self.no, self.title, self.stars, self.topics, self.part = no, title, stars, topics, part
        self.stem = f"{no}_{slug(title)}"
        self.path = part.folder / f"{self.stem}.md"

    @property
    def exists(self):
        return self.path.exists()

    @property
    def meta(self):
        return frontmatter(self.path.read_text("utf-8")) if self.exists else {}

    @property
    def status(self):
        return self.meta.get("status", "초안") if self.exists else "예정"


class Part:
    def __init__(self, no, title):
        self.no, self.title, self.chapters = no, title, []
        self.folder = ROOT / f"{no}_{slug(title).replace(',', '')}"
        self.map_stem = f"{no}-00_{slug(title).replace(',', '')}_지도"


def frontmatter(text):
    meta = {}
    if text.startswith("---\n"):
        for line in text[4:text.index("\n---", 4)].splitlines():
            if ":" in line and not line.startswith(" "):
                key, value = line.split(":", 1)
                meta[key.strip()] = value.strip().strip('"')
    return meta


def load():
    parts = []
    for line in TOC.read_text("utf-8").splitlines():
        if m := PART.match(line):
            parts.append(Part(*m.groups()))
        elif m := ROW.match(line):
            parts[-1].chapters.append(Chapter(*m.groups(), parts[-1]))
    return parts


def notes():
    return sorted(p for p in ROOT.rglob("*.md") if "node_modules" not in p.parts)


def replace_block(path, name, body):
    """<!-- name:start --> 와 <!-- name:end --> 사이를 바꿔요."""
    text = path.read_text("utf-8")
    start, end = f"<!-- {name}:start -->", f"<!-- {name}:end -->"
    if start not in text or end not in text:
        raise SystemExit(f"{path.name}: {name} 표시가 없어요")
    head, rest = text.split(start, 1)
    tail = rest.split(end, 1)[1]
    write(path, f"{head}{start}\n{body.strip()}\n{end}{tail}")


def write(path, text):
    if not path.exists() or path.read_text("utf-8") != text:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, "utf-8")
        print("갱신:", path.relative_to(ROOT))


def link(chapter, in_table=False, label=None):
    label = label or f"{chapter.no} {chapter.title}"
    if not chapter.exists:
        return f"{label} (예정)"
    return f"[[{chapter.stem}{chr(92) if in_table else ''}|{label}]]"


def sync_links(chapters):
    """[[09-03]] 과 '09-03 제목 (예정)' 을 실제 상태에 맞는 링크로 바꿔요."""
    planned = {f"{c.no} {c.title} (예정)": c for c in chapters.values()}
    short = re.compile(r"\[\[(\d\d-\d\d)\]\]")
    for path in notes():
        if path == TOC or path.parent == BOOK:
            continue
        lines, fence = path.read_text("utf-8").split("\n"), False
        for i, line in enumerate(lines):
            if line.lstrip("> ").startswith("```"):
                fence = not fence
            if fence:
                continue
            table = line.lstrip("> ").startswith("|")
            line = short.sub(lambda m: link(chapters[m[1]], table) if m[1] in chapters else m[0], line)
            if "(예정)" in line:
                for text, chapter in planned.items():
                    if chapter.exists and text in line:
                        line = line.replace(text, link(chapter, table))
            lines[i] = line
        write(path, "\n".join(lines))


def count(chapters):
    return sum(c.status in DONE for c in chapters), len(chapters)


def build_maps(parts):
    every = {c.no: c for p in parts for c in p.chapters}
    for index, part in enumerate(parts):
        if part.no in ("00", "99") or not any(c.exists for c in part.chapters):
            continue
        done, total = count(part.chapters)
        intro_path = DESIGN / "파트_소개" / f"소개_{part.no}.txt"
        intro = intro_path.read_text("utf-8").strip() if intro_path.exists() else ""
        intro = "\n".join(re.sub(r"\[\[(\d\d-\d\d)\]\]", lambda m: link(every[m[1]], line.startswith("|")), line)
                          for line in intro.split("\n"))   # 소개글도 번호 옆에 제목을 붙여요
        nodes = "\n".join(
            f'    N{c.no.replace("-", "")}["{c.no}<br>{c.title}"]' for c in part.chapters)
        arrows = "    " + " --> ".join(f'N{c.no.replace("-", "")}' for c in part.chapters)
        rows = "\n".join(
            f"| {link(c, True)} | {c.stars} | {c.topics} | {c.status} |" for c in part.chapters)
        near = []
        for offset, word in ((-1, "이전 파트"), (1, "다음 파트")):
            if 0 <= index + offset < len(parts):
                other = parts[index + offset]
                has_map = other.no not in ("00", "99") and any(c.exists for c in other.chapters)
                near.append(f"{word}: " + (f"[[{other.map_stem}|PART {other.no} {other.title}]]"
                                           if has_map else f"PART {other.no} {other.title}"))
        near.append("[[00-00_네트워크_올인원_홈|홈]]")
        write(part.folder / f"{part.map_stem}.md", f"""---
id: "{part.no}-00"
title: "{part.title} 지도"
type: map
tags: [network]
---

# PART {part.no}. {part.title} 지도

> 이 노트는 `network_tools.py`가 만들어요. 직접 고치지 않아요.

{intro}

진행: {done}/{total}편 작성

## 읽는 순서

```mermaid
flowchart TB
{nodes}
{arrows}
```

## 장 목록

| 장 | 중요도(백엔드) | 다루는 개념 | 상태 |
|---|---|---|---|
{rows}

{" · ".join(near)}
""")


def build_home(parts):
    rows = []
    for part in parts:
        done, total = count(part.chapters)
        has_map = part.no not in ("00", "99") and any(c.exists for c in part.chapters)
        name = f"[[{part.map_stem}\\|{part.title}]]" if has_map else part.title
        book = f"[[{book_stem(part)}\\|PART {part.no}]]" if (BOOK / f"{book_stem(part)}.md").exists() else "-"
        rows.append(f"| {part.no} | {name} | {done}/{total} | {book} |")
    done, total = count([c for p in parts for c in p.chapters])
    state = f"전체 {total}편이에요." if done == total else f"전체 {total}편 중 {done}편을 썼어요."
    body = (f"{state} 통합본은 파트의 글을 한 파일로 이은 것이라, 링크를 누르지 않고 죽 읽거나 한 번에 찾을 때 좋아요.\n\n"
            "| PART | 제목 | 작성 | 통합본 |\n|---|---|---|---|\n" + "\n".join(rows))
    replace_block(ROOT / "00-00_네트워크_올인원_홈.md", "파트", body)


def build_progress(parts):
    everything = [c for p in parts for c in p.chapters if p.no != "99"]
    written = [c for c in everything if c.status in DONE]
    waiting = [c for c in everything if c.status not in DONE]
    current = [p for p in parts if 0 < count(p.chapters)[0] < count(p.chapters)[1] and p.no != "99"]
    lines = [f"- 작성: {len(written)}편 / {len(everything)}편 (부록 제외)",
             f"- 진행 중인 파트: {', '.join(f'PART {p.no} {p.title}' for p in current) or '없음'}",
             f"- 다음에 쓸 장: {f'{waiting[0].no} {waiting[0].title}' if waiting else '없음'}", "",
             "| 장 | 상태 | 자료 확인일 | 코드·실습 확인 |", "|---|---|---|---|"]
    lines += [f"| {link(c, True)} | {c.status} | {c.meta.get('verified', '')} | {c.meta.get('lab', '')} |"
              for c in written]
    replace_block(DESIGN / "네트워크_진행_기록.md", "진행", "\n".join(lines))


def build_references(chapters):
    found = {}
    for c in chapters.values():
        if not c.exists or c.no.startswith(("00", "99")):
            continue
        text = c.path.read_text("utf-8")
        if "\n## 19." not in text:
            continue
        for name, url in re.findall(r"^- \[(.+?)\]\((https?://[^)]+)\)", text.split("\n## 19.", 1)[1], re.M):
            found.setdefault(url, (name, []))[1].append(c)
    rows = [f"| [{name}]({url}) | {', '.join(link(c, True, c.no) for c in used)} |"
            for url, (name, used) in sorted(found.items(), key=lambda x: x[1][0])]
    body = f"자료 {len(rows)}개\n\n| 자료 | 쓴 장 |\n|---|---|\n" + "\n".join(rows)
    replace_block(ROOT / "99_부록" / "99-02_네트워크_참고_자료_목록.md", "자료", body)


def build_labs(chapters):
    """실습_분류.txt의 단계와 한 줄 설명으로 99-03의 표를 만들어요. 폴더는 15절의 첫 `cd _examples/…`에서 읽어요."""
    rows, wrong = {}, []
    for line in (DESIGN / "실습_분류.txt").read_text("utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        no, level, what = line.split("|")
        text = chapters[no].path.read_text("utf-8")
        if "\n## 15." not in text:
            wrong.append(no)
            continue
        folder = re.search(r"_examples/(\d\d-\d\d)", text.split("\n## 15.", 1)[1].split("\n## 16.", 1)[0])
        rows.setdefault(int(level), []).append(f"| {link(chapters[no], True)} | {what} | {'`' + folder[1] + '`' if folder else '없음'} |")
    if wrong:
        print("실습_분류.txt에 있는데 15절이 없는 장:", ", ".join(wrong))
    parts = [f"### {name} ({len(rows[level])}개)\n\n{say}\n\n| 장 | 해 보는 것 | 실습\u00a0폴더 |\n|---|---|---|\n" + "\n".join(rows[level])
             for level, (name, say) in LEVELS.items()]
    replace_block(ROOT / "99_부록" / "99-03_네트워크_실습_목록.md", "실습", "\n\n".join(parts))


def book_stem(part):
    return f"네트워크_통합본_{part.no}_{slug(part.title).replace(',', '')}"


def build_books(parts):
    """장을 순서대로 이어 파트마다 한 파일로 만들어요. 같은 파트의 장으로 가는 링크는 이 파일 안을 가리키게 바꿔요."""
    made = set()
    for part in parts:
        if part.no == "99" or not all(c.exists for c in part.chapters):
            continue
        titles, bodies = {}, []
        for c in part.chapters:
            text = c.path.read_text("utf-8")
            body = text[text.index("\n---", 4) + 4:].strip()
            titles[c.stem] = re.search(r"^# (.+)$", body, re.M)[1]
            bodies.append(body)

        def inside(m):
            stem, heading, rest = m[1], m[2], m[3]
            return f"[[{heading or '#' + titles[stem]}{rest}" if stem in titles else m[0]

        out, fence = [], False
        for line in "\n\n---\n\n".join(bodies).split("\n"):
            if line.lstrip("> ").startswith("```"):
                fence = not fence
            out.append(line if fence else re.sub(r"(?<!!)\[\[([^\]|#\\]+)(#[^\]|\\]+)?(\\?\|[^\]]*\]\])", inside, line))
        name = book_stem(part)
        toc = "\n".join(f"- [[#{titles[c.stem]}|{c.no} {c.title}]]" for c in part.chapters)
        head = (f'---\ntitle: "네트워크 통합본 PART {part.no} {part.title}"\ntype: book\ntags: [network]\n---\n\n'
                f"# 네트워크 통합본 PART {part.no}. {part.title}\n\n"
                f"PART {part.no}의 {len(part.chapters)}편을 순서대로 이은 파일이에요. 내용은 장마다의 글과 같아요. "
                "고칠 때는 장을 고치고 `network_tools.py book`으로 다시 만들어요.\n\n"
                f"{toc}\n\n---\n\n")
        write(BOOK / f"{name}.md", head + "\n".join(out) + "\n")
        made.add(f"{name}.md")
    for path in BOOK.glob("*.md"):
        if path.name not in made:
            print("목차에 없는 통합본:", path.name)


def number_only(text):
    """번호만으로 앞의 것을 다시 부르는 곳을 찾아요. 읽는 사람이 위로 돌아가야 하거든요. (PART 10부터)
    객관식 보기의 ①~④와 RFC 같은 문서의 절 번호는 괜찮아요."""
    found, section = [], -1
    for number, line in enumerate(text.split("\n"), 1):
        if m := re.match(r"## (\d+)\. ", line):
            section = int(m[1])
        if section == 19:
            break
        plain = re.sub(r"`[^`]*`", "", line)
        if re.search(r"[①-⑳]", line) and not (section == 17 and len(re.findall(r"[①-⑳]", line)) >= 3):
            found.append((number, "①처럼 번호만으로 부르지 말고 이름을 써요"))
        if not re.search(r"RFC|802\.|문서", plain) and re.search(r"\((?:[2-9]|1[0-8])\.\d\)|(?<![\d.])(?:[4-6]|13)\.\d(?:절|에서|의 )|(?<![\d.])\d{1,2}절", plain):
            found.append((number, "절 번호만으로 부르지 말고 내용을 써요"))
        if section == 15 and re.match(r"# \d+\. ", line):
            found.append((number, "실습 단계는 번호 대신 이름표를 달고, 바로 아래에 명령과 결과를 붙여요"))
    return found


def check(parts):
    errors = []
    chapters = {c.no: c for p in parts for c in p.chapters}
    wiki = ROOT.parents[1]
    names = {}
    if (wiki / "00_TaemuWiki_홈.md").exists():
        for p in wiki.rglob("*.md"):
            if not {".git", "node_modules", ".tools", "build"} & set(p.parts):
                names.setdefault(nfc(p.stem), []).append(p)
    else:
        for p in notes():
            names.setdefault(nfc(p.stem), []).append(p)
    planned = {c.path for c in chapters.values()}
    figures = {}
    for p in ROOT.rglob("assets/*"):
        figures.setdefault(nfc(p.name), []).append(p)
    used = set()
    for path in notes():
        rel, text = path.relative_to(ROOT), path.read_text("utf-8")
        if len(names.get(nfc(path.stem), [])) > 1:
            errors.append(f"{rel}: 위키 안에 같은 이름의 노트가 있어요")
        if re.match(r"\d\d-\d\d_", path.name) and "-00_" not in path.name[:6] and path not in planned:
            errors.append(f"{rel}: 확정 목차에 없는 장이에요")
        prose, fence = [], False
        for number, line in enumerate(text.split("\n"), 1):
            if line.lstrip("> ").startswith("```"):
                fence = not fence
                continue
            if fence:
                continue
            plain = re.sub(r"`[^`]*`", "", line)
            prose.append(plain)
            for target in re.findall(r"!\[\[([^\]|#\\]+\.(?:svg|png))", plain):
                used.add(nfc(target))
                if nfc(target) not in figures:
                    errors.append(f"{rel}:{number}: 없는 그림 ![[{target}]]")
            for target in re.findall(r"!?\[\[([^\]|#\\]+)", plain):
                if len(names) and nfc(target) not in names and not target.endswith((".svg", ".png", ".base")):
                    errors.append(f"{rel}:{number}: 없는 노트로 가는 링크 [[{target}]]")
            if re.search(r"[.,:!?%)\]”\"']\*\*[가-힣]", plain) and re.search(r"\*\*[^*]+[.,:!?%)\]”\"']\*\*[가-힣]", plain):
                errors.append(f"{rel}:{number}: 문장부호 뒤에서 닫는 굵은 글씨 (조사까지 감싸요)")
            if "작성_규칙" not in str(rel) and re.search(r"`\*\*[가-힣]", line) and re.search(r"\*\*[^*]*`[^`]+`\*\*[가-힣]", line):
                errors.append(f"{rel}:{number}: 코드 글자 뒤에서 닫는 굵은 글씨 (조사까지 감싸요)")
            if line.lstrip("> ").startswith("|") and re.search(r"\[\[[^\]\\]+\|", plain):
                errors.append(f"{rel}:{number}: 표 안 링크의 |에 \\가 없어요")
            if re.search(r"(?<!아)니다[.\s?]", plain) and not line.lstrip().startswith(">"):
                errors.append(f"{rel}:{number}: 해요체가 아닌 문장")
        if re.match(r"(1\d|2\d|3[0-5])-\d\d_", path.name) and "-00_" not in path.name:
            errors += [f"{rel}:{n}: {why}" for n, why in number_only(text)]
        if fence:
            errors.append(f"{rel}: 닫지 않은 코드 블록")
    for name, where in figures.items():
        if name not in used:
            errors.append(f"{where[0].relative_to(ROOT)}: 어느 노트에도 없는 그림이에요")
        if len(where) > 1:
            errors.append(f"{name}: 같은 이름의 그림이 둘 이상이에요")
    for c in chapters.values():
        if not c.exists or c.no[:2] in ("00", "34", "35", "99"):
            continue
        text = c.path.read_text("utf-8")
        found = {int(n): t.strip() for n, t in re.findall(r"^## (\d+)\. (.+)$", text, re.M)}
        for n, name in found.items():
            if SECTIONS.get(n) != name:
                errors.append(f"{c.stem}: {n}절 제목은 '{SECTIONS.get(n)}'이어야 해요")
        if list(found) != sorted(found):
            errors.append(f"{c.stem}: 절 순서가 어긋나요")
        for n in REQUIRED:
            if n not in found:
                errors.append(f"{c.stem}: 필수 {n}절({SECTIONS[n]})이 없어요")
        for key in ("id", "title", "part", "status", "verified", "lab"):
            if key not in c.meta:
                errors.append(f"{c.stem}: 속성 {key}가 없어요")
    for e in errors:
        print("오류:", e)
    print(f"노트 {len(notes())}개 검사, 오류 {len(errors)}개")
    return not errors


def refs(chapters, wanted):
    """번호만 맞고 내용이 다른 장을 가리키는 실수는 check가 못 찾으니 눈으로 확인해요."""
    planned = {f"{c.no} {c.title} (예정)": no for no, c in chapters.items()}
    for no in wanted:
        print(f"## {no} {chapters[no].title}")
        for number, line in enumerate(chapters[no].path.read_text("utf-8").split("\n"), 1):
            line = re.sub(r"\[\[(\d\d-\d\d)[^\]]*\]\]", r"<\1>", line)
            for text, target in planned.items():
                line = line.replace(text, f"<{target}>")
            for m in re.finditer(r"<(\d\d-\d\d)>", line):
                if m[1] in chapters:
                    print(f"{number}: …{line[max(0, m.start() - 45):m.start()]} -> {m[1]} {chapters[m[1]].title}")


def main():
    command = sys.argv[1] if len(sys.argv) > 1 else ""
    parts = load()
    chapters = {c.no: c for p in parts for c in p.chapters}
    if command == "sync":
        sync_links(chapters)
        build_maps(parts)
        build_home(parts)
        build_progress(parts)
        build_references(chapters)
        build_labs(chapters)
    elif command == "book":
        build_books(parts)
    elif command == "check":
        sys.exit(0 if check(parts) else 1)
    elif command == "refs":
        refs(chapters, sys.argv[2:] or [no for no, c in chapters.items() if c.exists])
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    main()
