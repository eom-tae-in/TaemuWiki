"""기록 한 줄마다 앞줄의 지문을 이어 붙여요.  chain.py seal < 기록 > 봉한기록    chain.py check 봉한기록"""
import hashlib, sys


def mark(prev, line): return hashlib.sha256((prev + line).encode()).hexdigest()[:16]


prev = "0" * 16
if sys.argv[1] == "seal":
    for line in sys.stdin: line = line.rstrip("\n"); prev = mark(prev, line); print(prev, line)
else:
    for no, row in enumerate(open(sys.argv[2]), 1):
        got, line = row.rstrip("\n").split(" ", 1)
        if got != mark(prev, line): print(f"{no}번째 줄에서 어긋남"); break
        prev = got
    else: print("이어짐, 마지막 지문", prev)
