"""act가 JSON으로 남긴 기록에서 job과 step의 결과만 뽑아요: steps.py 기록 [기록 …]. 여러 개면 옆으로 견줘요"""
import json, sys
def read(path):
    out = {}
    for line in open(path):
        try: r = json.loads(line)
        except ValueError: continue
        name = r.get('step', '')
        if r.get('stepResult') and r.get('stage') == 'Main': out[(r['jobID'], name)] = (r['stepResult'], r.get('executionTime', 0) / 1e9)
    return out
R = [read(p) for p in sys.argv[1:]]; keys = list(dict.fromkeys(k for r in R for k in r))
word = {'success': '통과', 'failure': '실패', 'skipped': '건너뜀'}
for k in keys: print(k[0], k[1], *(f'{word[r[k][0]]} {r[k][1]:.0f}초' if k in r and r[k][0] != 'skipped' else '안 돌았어요' for r in R), sep='\t')
