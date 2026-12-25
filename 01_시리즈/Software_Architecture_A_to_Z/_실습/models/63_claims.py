"""발표에서 할 말마다 증거가 있는지 실행 기록에서 찾아요.   python3 models/63_claims.py"""
import csv
import re
from pathlib import Path

HERE = Path(__file__).resolve().parent
pad = lambda s, n: s + ' ' * (n - sum(2 if ord(c) >= 0x1100 else 1 for c in s))

#region judge
def judge(c, text):
    if not c['기록']: return '기록이 없어요'
    if c['반대 증거'] and re.search(c['반대 증거'], text):
        return '반대 증거가 있어요'
    if not re.search(c['맞는 증거'] or '$^', text): return '증거를 못 찾았어요'
    if re.search('절대|언제나|반드시', c['주장']): return '증거보다 넓어요'
    return '말해도 돼요'
#endregion

rows = list(csv.DictReader(open(HERE / '63_claims.csv', encoding='utf-8')))
for c in rows:
    f = HERE.parent / '기록' / (c['기록'] + '.txt')
    said = judge(c, f.read_text(encoding='utf-8') if c['기록'] else '')
    print(f"{pad(c['주장'], 38)}{said}")
    if c['고친 말']: print(f"   고친 말: {c['고친 말']}")
