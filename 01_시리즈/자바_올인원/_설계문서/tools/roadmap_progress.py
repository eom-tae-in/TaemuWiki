"""로드맵.md의 '파트별 진행 현황' 표를 실제 노트 파일 기준으로 다시 계산해요.
사용: python3 roadmap_progress.py   (build_maps.py 다음에 실행)"""
import re
from build_maps import ROOT, NOTES, PARTS, status

path = ROOT / "_설계문서" / "로드맵.md"
text = path.read_text(encoding="utf-8")
total_all = written_all = 0
lines = text.split("\n")
for i, line in enumerate(lines):
    m = re.match(r"^\| (\d\d) ([^|]+?) \| (\d+) \| (\d+) \| ([^|]*) \|$", line)
    if m:
        pid = m.group(1)
        notes = [n for n in NOTES if n["part"] == pid and n["id"] != f"{pid}-00"]
        if pid == "00":
            notes = [n for n in NOTES if n["part"] == "00"]
        written = sum(1 for n in notes if status(n) != "todo")
        finished = all(status(n) in ("done", "map") for n in notes)
        icon = "⬜" if written == 0 else ("✅" if finished else ("🔍" if written == len(notes) else "✍️"))
        lines[i] = f"| {pid} {m.group(2)} | {len(notes)} | {written} | {icon} |"
        total_all += len(notes)
        written_all += written
    elif line.startswith("| **합계** | **"):
        lines[i] = f"| **합계** | **{total_all}** | **{written_all}** | |"
path.write_text("\n".join(lines), encoding="utf-8")
print("roadmap:", written_all, "/", total_all)
