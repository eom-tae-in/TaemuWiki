"""통합 프로젝트의 소스에서 모듈마다 어느 표를 읽고 쓰는지, 어느 모듈을 부르는지 세요. 실제 코드를 읽은 결과예요."""
import re
from pathlib import Path
src = Path(__file__).resolve().parent.parent / "capstone/src/main"
tables = re.findall(r"CREATE TABLE (?:IF NOT EXISTS )?(\w+)", "".join(p.read_text() for p in sorted((src / "resources/db/migration").glob("*.sql"))))
code = {}
for p in list(src.rglob("*.java")) + list(src.rglob("*.kt")):
    m = p.parent.name
    if m not in ("modutta", "mocklock"): code[m] = code.get(m, "") + re.sub(r"(?<!:)//.*|/\*.*?\*/", "", p.read_text())     # 설명 글은 빼요

# #region scan
WRITE = r"(?:INSERT INTO|UPDATE|DELETE FROM)\s+{}\b"
READ = r"(?:FROM|JOIN)\s+{}\b"
def touch(text, table):
    w = re.search(WRITE.format(table), text)
    r = re.search(READ.format(table), re.sub(r"DELETE FROM", "", text))
    return "씀" if w else "읽음" if r else "."
# #endregion
order = ["rental", "device", "events", "reward", "stats", "notice", "map", "ops"]
used = [t for t in tables if any(touch(code[m], t) != "." for m in order)]
pad = lambda s, n: s + " " * (n - sum(2 if ord(c) > 0x1100 else 1 for c in s))
print(pad("표", 15) + "".join(pad(m, 8) for m in order) + "쓰는 모듈")
for t in used:
    marks = [touch(code[m], t) for m in order]
    print(pad(t, 15) + "".join(pad(x, 8) for x in marks) + f"{marks.count('씀')}")
print("\n코드로 부르는 모듈 (shared는 뺌)")
for m in order:
    calls = sorted(set(re.findall(r"import modutta\.(\w+)\.", code[m])) - {m, "shared"})
    if calls: print(f"  {m} -> {', '.join(calls)}")
