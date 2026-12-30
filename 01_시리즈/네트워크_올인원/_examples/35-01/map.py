"""장과 장이 어떻게 이어지는지 이 시리즈의 글에서 직접 찾아요.

  python3 map.py 찾기 TIME_WAIT        이름에 그 말이 들어 있는 장
  python3 map.py 먼저 26-08            그 장을 읽기 전에 볼 장을 거꾸로 따라가기
  python3 map.py 잇기 09-07 23-11      두 장을 잇는 가장 짧은 길
  python3 map.py 많이                  다른 장이 가장 많이 가리키는 장
"""
import re
import sys
from collections import Counter, deque
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
LINK = re.compile(r"\[\[(\d\d-\d\d)_")
SKIP = ("00", "34", "35", "99")          # 안내, 면접, 복습은 모든 장을 가리켜서 빼요

name, links, before = {}, {}, {}
for path in sorted(ROOT.glob("[0-9][0-9]_*/[0-9][0-9]-[0-9][0-9]_*.md")):
    no = path.name[:5]
    if no[:2] in SKIP or no.endswith("-00"):
        continue
    text = path.read_text(encoding="utf-8")
    name[no] = re.search(r"^# \d\d-\d\d\. (.+)$", text, re.M).group(1)
    links[no] = set(LINK.findall(text)) - {no}
    line = re.search(r"^- \*\*선행 지식\*\*.*$", text, re.M)
    before[no] = list(dict.fromkeys(LINK.findall(line.group(0)))) if line else []

near = {no: set() for no in name}        # 어느 쪽이 가리키든 이어진 것으로 봐요
for a, others in links.items():
    for b in others & name.keys():
        near[a].add(b)
        near[b].add(a)


def show(no):
    return f"{no} {name[no]}"


def find(word):
    for no in name:
        if word.lower() in name[no].lower():
            print(show(no))


def first(no, depth=0, seen=None):
    """그 장의 선행 지식을 거꾸로 따라가요. 한 번 나온 장은 다시 펼치지 않아요."""
    seen = set() if seen is None else seen
    print("   " * depth + show(no))
    seen.add(no)
    for b in before[no]:
        if b in name and b not in seen and depth < 3:
            first(b, depth + 1, seen)


def path(a, b):
    """너비 우선으로 찾아요. 길이가 같으면 덜 붐비는 장을 지나요."""
    came, line = {a: None}, deque([a])
    while line:
        here = line.popleft()
        if here == b:
            break
        for c in sorted(near[here], key=lambda n: (len(near[n]), n)):
            if c not in came:
                came[c] = here
                line.append(c)
    if b not in came:
        print("이어진 길이 없어요")
        return
    road = [b]
    while came[road[-1]]:
        road.append(came[road[-1]])
    for no in reversed(road):
        print(show(no))


def most():
    count = Counter(b for others in links.values() for b in others & name.keys())
    for no, n in count.most_common(8):
        print(f"{n:3d}개 장이 가리킴  {show(no)}")


if __name__ == "__main__":
    word, rest = (sys.argv + [""])[1], sys.argv[2:]
    job = {"찾기": find, "먼저": first, "잇기": path, "많이": most}.get(word)
    wrong = [r for r in rest if word in ("먼저", "잇기") and r not in name]
    if wrong:
        sys.exit(f"없는 장 번호예요: {', '.join(wrong)}")
    if not job or len(rest) != {"찾기": 1, "먼저": 1, "잇기": 2, "많이": 0}[word]:
        sys.exit(__doc__)
    job(*rest)
