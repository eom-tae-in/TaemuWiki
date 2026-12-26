"""탭으로 나눈 줄들을 한글 너비(두 칸)까지 셈해 표처럼 줄 세워요. 빈 줄이 나오면 새 표로 봐요. 표준 입력을 읽어요."""
import sys, unicodedata
wide = lambda s: sum(2 if unicodedata.east_asian_width(c) in 'WF' else 1 for c in s)
def flush(rows):
    many = [r for r in rows if len(r) > 1]
    size = [max((wide(r[i]) for r in many if i < len(r) - 1), default=0) for i in range(max(map(len, rows), default=0))]
    for r in rows: print('  '.join(c + ' ' * (size[i] - wide(c)) if i < len(r) - 1 else c for i, c in enumerate(r)).rstrip())
if __name__ == '__main__':
    rows = []
    for l in sys.stdin:
        r = l.rstrip('\n').split('\t')
        if r == ['']: flush(rows); rows = []; print()
        else: rows.append(r)
    flush(rows)
