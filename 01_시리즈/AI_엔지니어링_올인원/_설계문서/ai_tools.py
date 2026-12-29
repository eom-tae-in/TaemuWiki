"""AI 엔지니어링 올인원의 검사와 통합본 만들기 도구예요. 표준 라이브러리만 써요.

사용법(이 파일이 있는 폴더에서):
  python3 ai_tools.py check [위키 폴더]   형식, 코드·출력 인용, 링크, 그림을 검사해요
  python3 ai_tools.py build               통합본을 다시 만들어요
  python3 ai_tools.py figures             그림/AI_그림_NN.py를 모두 실행해 그림을 다시 만들어요
  python3 ai_tools.py links               참고 자료의 웹 주소를 모아 보여 줘요
"""
import os
import re
import subprocess
import sys
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LAB = ROOT / "_실습"
WHOLE = ROOT / "_통합본" / "AI_엔지니어링_A_to_Z_통합본.md"
HOME = "AI_엔지니어링_올인원_홈"
SKIP = {"AI_집필_지시서"}
# 접힌 상자 안의 코드 블록은 줄마다 앞에 "> "가 붙어요
FENCE = re.compile(r"^((?:> ?)?)(`{3,})([^\n]*)\n(.*?)^\1\2[ \t]*$", re.M | re.S)
WIKI = re.compile(r"(?<!!)\[\[([^\]\n]+?)\]\]")
FIGURE = re.compile(r"!\[\[([^\]\n|]+\.svg)\]\]")
# 닫는 ** 바로 앞이 문장부호이고 뒤가 한글이면 GitHub에서 별표가 그대로 보여요
BOLD = re.compile(r"\*\*(?=\S)([^*\n]+?)\*\*")
NEEDED = ["> [!abstract]", "선수 개념:", "**핵심 결론**",
          "**흔한 오해와 반례**", "**직접 확인할 과제**", "**이해 점검**", "**참고 자료**"]


def nfc(text):
    return unicodedata.normalize("NFC", text)


def notes():
    """통합본과 지시서 사본을 뺀 노트예요."""
    return sorted((p for p in ROOT.rglob("*.md")
                   if p != WHOLE and nfc(p.stem) not in SKIP), key=lambda p: nfc(p.name))


def order():
    """홈, 00~25장, 실습 안내, 부록, 장별 확인 결과 순서예요."""
    everything = {nfc(p.stem): p for p in notes()}
    names = [HOME] + sorted(n for n in everything if re.match(r"AI-[0-2]\d_", n))
    names += [n for n in ("AI_실습_안내",) if n in everything]
    names += sorted(n for n in everything if re.match(r"AI-9\d_", n))
    names += [n for n in ("AI_장별_확인_결과",) if n in everything]
    return [everything[n] for n in names if n in everything]


def split_target(inner):
    """[[파일#제목|글자]]를 (파일, 제목, 글자)로 나눠요. 표 안의 \\|도 읽어요."""
    target, _, label = inner.replace("\\|", "|").partition("|")
    name, _, heading = target.partition("#")
    return nfc(name.strip()), heading.strip(), label.strip()


def plain_heading(text):
    """Obsidian이 제목 링크를 견줄 때처럼 문장부호와 빈칸 차이를 지워요."""
    text = re.sub(r"[!\"#$%&()*+,.:;<=>?@^`{|}~/\[\]\\]", " ", text)
    return " ".join(text.split()).lower()


def codes(text):
    """(정보, 내용) 목록이에요. 접힌 상자의 "> "는 떼고 돌려줘요."""
    for quote, _, info, body in FENCE.findall(text):
        yield info, re.sub(r"^> ?", "", body, flags=re.M) if quote else body


def check(wiki):
    problems, known = [], {nfc(p.stem) for p in ROOT.rglob("*.md")}
    if wiki:
        for folder, dirs, files in os.walk(wiki):
            dirs[:] = [d for d in dirs if d not in (".git", "node_modules")]
            known |= {nfc(f[:-3]) for f in files if f.endswith(".md")}
    pictures = {nfc(p.name): p for p in ROOT.rglob("assets/*.svg")}
    used = set()
    mine = {nfc(p.stem): {plain_heading(h) for h in re.findall(r"^#+ (.+)$", FENCE.sub("", p.read_text("utf-8")), re.M)}
            for p in notes()}
    for path in notes():
        text = path.read_text(encoding="utf-8")
        name = nfc(path.stem)

        def bad(message):
            problems.append(f"{name}: {message}")

        if not text.startswith("---\n"):
            bad("속성(frontmatter)이 없어요")
        if (text.count("\n```") + text.count("\n> ```")) % 2:
            bad("코드 블록이 닫히지 않았어요")
        for info, body in codes(text):
            title = re.search(r'title="([^"]+)"', info)
            if not title:
                continue
            title = title.group(1)
            if title.startswith("출력: "):
                source = LAB / "기록" / "출력" / (title[4:] + ".txt")
            else:
                source = LAB / title
            if not source.exists():
                bad(f"인용한 파일이 없어요: {title}")
            elif body.strip("\n") + "\n" not in source.read_text(encoding="utf-8") + "\n":
                bad(f"인용이 원본과 달라요: {title} / {body.strip().splitlines()[0][:50]}")
        prose = FENCE.sub("", text)
        plain = re.sub(r"`[^`\n]*`", "", prose)
        for shown in map(nfc, FIGURE.findall(plain)):
            used.add(shown)
            if shown not in pictures:
                bad(f"그림 파일이 없어요: {shown}")
            elif pictures[shown].parent.parent != path.parent:
                bad(f"그림이 노트 옆 assets/에 없어요: {shown}")
        targets = {split_target(inner)[0] for inner in WIKI.findall(plain)} - {""}
        for target in sorted(targets - known):
            bad(f"없는 노트로 가는 링크: {target}")
        for inner in WIKI.findall(plain):
            target, heading, _ = split_target(inner)
            if heading and (not target or target in mine) and plain_heading(heading) not in mine[target or name]:
                bad(f"없는 제목으로 가는 링크: {target}#{heading}")
        for m in re.finditer(r"^\|.*\[\[[^\]\\]*[^\\]\|[^\]]*\]\].*\|$", prose, re.M):
            bad(f"표 안의 링크에 \\|가 필요해요: {m.group(0)[:60]}")
        masked = re.sub(r"`[^`\n]*`", "x", prose)
        for m in BOLD.finditer(masked):
            after = masked[m.end():m.end() + 1]
            if re.match(r"[가-힣]", after) and not re.match(r"\w", m.group(1)[-1]):
                bad(f"굵은 글씨가 깨져요: {m.group(0)}{after}")
        if re.match(r"AI-[0-2]\d_", name):
            bad_parts = [part for part in NEEDED if part not in text]
            if bad_parts:
                bad(f"빠진 항목: {', '.join(bad_parts)}")
            if not name.startswith("AI-25") and "**다음 장이 필요한 이유**" not in text:
                bad("빠진 항목: 다음 장이 필요한 이유")
            if "실패 사례" not in text:
                bad("실패 사례가 없어요")
            top = prose[:prose.find("\n## ")]
            if not re.search(r"\n# .+\n\n\*\*.+\*\*\n\n!\[\[.+\.svg\]\]\n\n- .+\n- .+\n- .+\n", top):
                bad("첫 화면은 질문, 굵은 한 문장 답, 대표 그림, 세 줄 순서예요")
            number = name[3:5]
            if f"\n# {number}. " not in text:
                bad("제목 번호가 파일명과 달라요")
    problems += [f"아무 노트도 쓰지 않는 그림: {name}" for name in sorted(set(pictures) - used)]
    return problems


def top_title(text):
    """노트의 맨 위 제목이에요. 통합본에서는 이 제목이 링크가 가리킬 자리예요."""
    return re.search(r"^# (.+)$", FENCE.sub("", text), re.M).group(1).strip()


def jump(*headings):
    """Obsidian은 `#장 제목#절 제목`으로 찾아가요. 링크 주소에 못 쓰는 글자만 바꿔요."""
    path = "".join("#" + h for h in headings if h)
    for a, b in (("%", "%25"), (" ", "%20"), ("(", "%28"), (")", "%29")):
        path = path.replace(a, b)
    return path


def build():
    """모든 장을 하나로 묶고 위키 링크를 문서 안의 링크로 바꿔요."""
    paths = order()
    inside = {nfc(p.stem): top_title(p.read_text(encoding="utf-8")) for p in paths}
    out = ["---", "tags: [ai]", "---", ""]
    for path in paths:
        name = nfc(path.stem)
        text = re.sub(r"\A---\n.*?\n---\n", "", path.read_text(encoding="utf-8"), flags=re.S)

        def link(m):
            target, heading, label = split_target(m.group(1))
            if target == nfc(WHOLE.stem):
                return "이 파일"
            if target and target not in inside:
                return f"{(label or target).replace('_', ' ')}(위키의 다른 노트)"
            title = inside[target or name]
            return f"[{label or heading or title}]({jump(title, heading)})"

        def figure(m):
            """통합본은 다른 폴더에 있어서 상대 경로로 바꿔요. Obsidian과 GitHub에서 모두 보여요."""
            svg = path.parent / "assets" / m.group(1)
            title = re.search(r"<title[^>]*>(.*?)</title>", svg.read_text(encoding="utf-8"), re.S).group(1)
            return f"![{title}]({Path(os.path.relpath(svg, WHOLE.parent)).as_posix()})"

        parts, last = [], 0
        for m in FENCE.finditer(text):  # 코드 블록 안은 바꾸지 않아요
            parts += [WIKI.sub(link, FIGURE.sub(figure, text[last:m.start()])), m.group(0)]
            last = m.end()
        parts.append(WIKI.sub(link, FIGURE.sub(figure, text[last:])))
        out += ["".join(parts).strip(), "", "---", ""]
    WHOLE.parent.mkdir(exist_ok=True)
    WHOLE.write_text("\n".join(out), encoding="utf-8")
    return len(paths), WHOLE.stat().st_size


def links():
    found = {}
    for path in notes():
        for url in re.findall(r"https?://[^\s)>\]`\"']+", FENCE.sub("", path.read_text("utf-8"))):
            found.setdefault(url.rstrip(".,"), []).append(nfc(path.stem).split("_")[0])
    return found


def figures():
    """장마다 있는 그림 코드를 실행해요. 글자가 넘치거나 상자가 겹치면 그 자리에서 멈춰요."""
    folder = ROOT / "_설계문서" / "그림"
    made = sorted(folder.glob("AI_그림_*.py"), key=lambda p: nfc(p.name))
    for path in made:
        subprocess.run([sys.executable, "-B", path.name], cwd=folder, check=True)
    return len(made), len(list(ROOT.rglob("assets/*.svg")))


if __name__ == "__main__":
    command = sys.argv[1] if len(sys.argv) > 1 else "check"
    if command == "check":
        found = check(sys.argv[2] if len(sys.argv) > 2 else None)
        print("\n".join(found) or f"문제 없음: 노트 {len(notes())}개")
        sys.exit(bool(found))
    elif command == "build":
        print("통합본: %d개 문서, %d바이트" % build())
    elif command == "figures":
        print("그림: 코드 %d개, 그림 %d개" % figures())
    elif command == "links":
        for url, where in sorted(links().items()):
            print(url, " ".join(sorted(set(where))))
    else:
        sys.exit(__doc__)
