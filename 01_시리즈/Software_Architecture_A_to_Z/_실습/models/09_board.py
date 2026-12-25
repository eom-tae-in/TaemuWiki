"""이벤트 스토밍 보드가 말이 되는지 읽는 규칙 네 가지로 봐요. 붙임쪽지의 내용은 지어낸 회의 결과예요."""
import csv
from pathlib import Path

PAST = ('했음', '됐음', '났음', '었음', '됨')
def read(name): return {r['번호']: r for r in csv.DictReader(Path(__file__).with_name(name).open(encoding='utf-8'))}

#region rules
def problems(board):
    kind = lambda n: board[n]['종류'] if n in board else None
    for n, r in board.items():
        before = kind(r['앞의 것'])
        if r['종류'] == '사건' and not r['글'].endswith(PAST):
            yield f"사건은 이미 일어난 일이라 과거로 적어요: {r['글']}"
        if r['종류'] == '사건' and before not in ('명령', '외부'):
            yield f"무엇이 이 사건을 일으켰는지 없어요: {r['글']}"
        if r['종류'] == '명령' and before not in ('행위자', '정책'):
            yield f"누가 시켰는지 없어요: {r['글']}"
        after = [x['종류'] for x in board.values() if x['앞의 것'] == n]
        if r['종류'] == '정책' and '명령' not in after:
            yield f"정책이 아무 명령도 부르지 않아요: {r['글']}"
#endregion

for title, name in (('첫 초안', '09_first.csv'), ('고친 보드', '09_board.csv')):
    board = read(name); bad = list(problems(board))
    print(f'[{title}] 쪽지 {len(board)}장, 고칠 것 {len(bad)}개, 미결 {sum(r["종류"] == "미결" for r in board.values())}개')
    for b in bad: print('  ' + b)
