"""
구조_설계서.md 의 커리큘럼에서 노트 목록(id·파일명·제목·표시·파트)을 뽑아 notes.json 으로 저장해요.
모든 링크·파트 지도·홈 노트는 이 목록을 기준으로 만들어져서 파일명이 어긋나지 않아요.
사용: python3 build_registry.py
"""
import json, re, pathlib

ROOT = pathlib.Path(__file__).resolve().parents[2]          # 자바_올인원/
SPEC = ROOT / "_설계문서" / "구조_설계서.md"

FORBIDDEN = r'[#^\[\]|\\/:*?"<>`]'
OVERRIDE = {  # 자동 변환이 어색한 몇 개만 직접 지정
    "05-07": "레코드_패턴과_이름_없는_변수",
    "03-17": "var_지역_변수_타입_추론",
    "14-14": "Fork·Join과_작업_훔치기",   # 실제 파일 이름(가운뎃점)에 맞춤
}

PART_DIRS = {
    "00": "00_가이드", "01": "01_컴퓨터_기초", "02": "02_자바_시작하기", "03": "03_기본_문법",
    "04": "04_객체지향_기본", "05": "05_타입_설계_심화", "06": "06_예외_처리", "07": "07_핵심_클래스",
    "08": "08_날짜와_시간", "09": "09_제네릭", "10": "10_컬렉션_프레임워크", "11": "11_람다와_스트림",
    "12": "12_입출력_IO와_NIO", "13": "13_동시성_기초", "14": "14_동시성_심화", "15": "15_JVM_내부_구조",
    "16": "16_메모리와_GC", "17": "17_JIT과_성능", "18": "18_도구와_트러블슈팅",
    "19": "19_리플렉션과_메타프로그래밍", "20": "20_빌드·모듈·배포", "21": "21_로깅·테스트·코드_품질",
    "22": "22_네트워크", "23": "23_데이터베이스_JDBC", "24": "24_보안", "25": "25_설계와_패턴",
    "26": "26_자바_생태계", "27": "27_버전_히스토리", "28": "28_실무와_면접", "99": "99_부록",
}


def slug(title: str) -> str:
    t = title.replace("I/O", "IO")
    t = re.sub(FORBIDDEN, "", t)
    t = t.replace(" — ", " ").strip()
    t = re.sub(r"\s+", "_", t)
    return t.strip("_")


def main():
    text = SPEC.read_text(encoding="utf-8").replace("\\~", "~")      # escape_tilde.py가 바꾼 물결표 되돌리기
    notes = []
    part_titles = {}
    for m in re.finditer(r"^#### `(\d\d)_[^`]+` — (.+)$|^#### `(\d\d)_[^`]+`(.*)$", text, re.M):
        pass
    for line in text.splitlines():
        h = re.match(r"^#### `(\d\d)_([^`]+)`(?: — (.+?))?(?: · (Lv[\d~]+))?$", line)
        if h:
            part_titles[h.group(1)] = {"dir": PART_DIRS[h.group(1)], "name": h.group(2).replace("_", " "),
                                       "subtitle": (h.group(3) or "").strip(), "levels": h.group(4) or ""}
            continue
        m = re.match(r"^- `(\d\d-\d\d)` (\S*?)\s*\*\*(.+)$", line)
        if not m:
            continue
        nid, marks, rest = m.group(1), m.group(2), m.group(3)
        bolds = re.findall(r"\*\*(.+?)\*\*", "**" + rest)
        title = "".join(bolds).replace("`", "")
        desc = re.sub(r"^.*\*\*", "", "**" + rest).strip()
        desc = re.sub(r"^\(\d+\)", "", desc).strip()
        desc = desc.lstrip("— ").strip()
        file_title = OVERRIDE.get(nid, slug(title))
        notes.append({
            "id": nid, "part": nid[:2], "title": title, "file": f"{nid}_{file_title}",
            "star": "⭐" in marks, "anim": "🎬" in marks, "deep": "🔬" in marks, "preview": "🧪" in marks,
            "desc": desc,
        })
    # 루트 홈은 폴더 밖
    for n in notes:
        n["dir"] = "" if n["id"] == "00-00" else PART_DIRS[n["part"]]
    files = [n["file"] for n in notes]
    assert len(files) == len(set(files)), "파일명 중복"
    out = ROOT / "_설계문서" / "tools" / "notes.json"
    out.write_text(json.dumps({"parts": part_titles, "notes": notes}, ensure_ascii=False, indent=1),
                   encoding="utf-8")
    print(len(notes), "notes,", len(part_titles), "parts →", out)


if __name__ == "__main__":
    main()
