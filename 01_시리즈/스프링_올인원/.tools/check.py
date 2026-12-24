#!/usr/bin/env python3
"""스프링 올인원 검사: 완료·초안 장의 형식, 링크, 코드 블록, 애니메이션을 확인해요.

사용법: python3 check.py              전체
        python3 check.py 09-12 10-01  지정한 장만
오류가 있으면 종료 코드 1. 경고는 종료 코드에 영향을 주지 않아요.
"""
import re
import sys
import unicodedata
import xml.dom.minidom
from pathlib import Path

from escape_tilde import escape
from sync import GENERATED, ROOT, load, strip_code

VAULT = ROOT.parent.parent
SECTIONS = ["먼저 알아 둘 용어", "왜 필요할까", "비유로 이해하기", "핵심 개념과 동작 원리", None,
            "흔한 오해", "실무 함정", "깊이 파기", "버전별 변화", "기억 고리", "연습 문제", "면접 질문"]
LIMIT_KB = 45


def names():
    out = set()
    for p in VAULT.rglob("*"):
        if ".git" in p.parts or "node_modules" in p.parts:
            continue
        out.update((p.name, p.stem))
    return out


def broken_bold(body):
    """닫는 ** 앞이 문장부호이고 바로 뒤가 글자면 GitHub과 편집 화면에서 별표가 그대로 보인다."""
    out = []
    for line in body.split("\n"):
        masked = re.sub(r"`[^`]*`", lambda m: "`" + "x" * (len(m[0]) - 2) + "`", line)
        marks = [m.start() for m in re.finditer(r"(?<![*\\])\*\*(?!\*)", masked)]
        for p in marks[1::2]:
            before, after = line[p - 1], line[p + 2:p + 3]
            if unicodedata.category(before)[0] in "PS" and after.isalnum():
                out.append(line[max(0, p - 20):p + 6])
    return out


def check(ch, known):
    err, warn = [], []
    text, fm, i = ch["text"], ch["fm"], ch["fm"]["id"]
    if not ch["stem"].startswith(i + "_"):
        err.append(f"파일명과 id 불일치: {i}")
    for k in ("title", "part", "track", "level", "status", "animation", "star", "tags"):
        if not fm.get(k):
            err.append(f"속성 {k} 없음")
    fences = re.findall(r"^[ >]*```", text, re.M)
    if len(fences) % 2:
        err.append(f"닫히지 않은 코드 블록 (``` {len(fences)}개)")
    body = strip_code(text)
    plain = re.sub(r"`[^`\n]*`", "", body)
    for link in re.findall(r"\[\[([^\]|#\\]+)", plain):
        if Path(link.strip()).name not in known:
            err.append(f"깨진 링크: [[{link}]]")
    for line in body.split("\n"):
        if re.match(r"^[> ]*\|", line) and re.search(r"\[\[[^\]\\|]+\|", re.sub(r"`[^`]*`", "", line)):
            err.append(f"표 안 링크의 | 를 \\| 로: {line.strip()[:60]}")
    for part in broken_bold(body):
        err.append(f"별표가 그대로 보이는 굵은 글씨(뒤의 조사까지 감싸기): {part}")
    if escape(text) != text:
        err.append("한 문단에 물결표가 둘 이상이라 GitHub에서 취소선이 그어짐: escape_tilde.py 실행")
    if not re.search(r"⬅️ 이전: .*➡️ 다음: ", text.rstrip().split("\n")[-1]) and i not in ("00-01", "99-09"):
        err.append("마지막 줄에 이전/다음 링크가 없음")
    if fm["status"] != "완료":
        return err, warn
    if "📝 작성 예정" in text:
        err.append("설계 메모가 남아 있음")
    if not fm.get("verified"):
        err.append("속성 verified 없음")
    if not i.startswith("00-"):
        for n, name in enumerate(SECTIONS, 1):
            m = re.search(rf"^## {n}\. (.+)$", text, re.M)
            if not m:
                err.append(f"{n}절이 없음")
            elif name and name not in m[1]:
                err.append(f"{n}절 제목이 '{name}'이 아님: {m[1]}")
        for name in ("## ✅ 셀프 체크", "## 📚 참고 자료"):
            if name not in text:
                err.append(f"'{name}'이 없음")
        if "비유와 실제가 다른 점" not in text:
            warn.append("'비유와 실제가 다른 점'이 없음")
        q = len(re.findall(r"^> \[!question\]", text, re.M))
        if not 3 <= q <= 7:
            warn.append(f"면접 질문 {q}개 (3~7개)")
        ex = len(re.findall(r"^\*\*문제 \d", text, re.M))
        if ex != len(re.findall(r"^> \[!success\]", text, re.M)):
            err.append("연습 문제와 정답 수가 다름")
    svgs = re.findall(r"!\[\[([^\]|]+\.svg)", text)
    if fm["animation"] == "완료" and not svgs:
        err.append("animation: 완료인데 그림이 없음")
    if fm["animation"] == "계획":
        warn.append("애니메이션이 아직 없음")
    for s in svgs:
        p = ch["path"].parent / "assets" / s
        if not p.exists():
            err.append(f"그림 파일 없음: {s}")
            continue
        svg = p.read_text(encoding="utf-8")
        try:
            xml.dom.minidom.parseString(svg)
        except Exception as e:
            err.append(f"{s}: XML 오류 {e}")
        for need in ("<title", "<desc", "prefers-reduced-motion"):
            if need not in svg:
                err.append(f"{s}: {need} 없음")
    kb = len(text.encode()) / 1024
    if kb > LIMIT_KB:
        warn.append(f"{kb:.0f}KB ({LIMIT_KB}KB 초과)")
    return err, warn


def main():
    chapters, known = load(), names()
    ids = [a for a in sys.argv[1:] if not a.startswith("-")] or sorted(chapters)
    ne = nw = 0
    for i in ids:
        if i in GENERATED and len(ids) > 5:
            continue
        err, warn = check(chapters[i], known)
        ne += len(err)
        nw += len(warn)
        for e in err:
            print(f"❌ {i} {e}")
        for w in warn if len(ids) <= 20 or "--warn" in sys.argv else []:
            print(f"⚠️  {i} {w}")
    print(f"{len(ids)}장 검사: 오류 {ne}, 경고 {nw}" + ("" if len(ids) <= 20 or "--warn" in sys.argv else " (--warn 으로 보기)"))
    sys.exit(1 if ne else 0)


if __name__ == "__main__":
    main()
