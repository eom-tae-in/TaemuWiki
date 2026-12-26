"""act의 JSON 기록에서 job마다 결과를 뽑아 옆으로 견줘요: jobs.py 기록 [기록 …] -- job 이름들"""
import json, sys
i = sys.argv.index('--'); files, names = sys.argv[1:i], sys.argv[i + 1:]
word = {'success': '통과', 'failure': '실패'}; R = []
for f in files:
    out = {}
    for line in open(f):
        try: r = json.loads(line)
        except ValueError: continue
        if r.get('jobResult'): out[r['jobID']] = word.get(r['jobResult'], r['jobResult'])
    R.append(out)
for n in names: print(n, *(r.get(n, '건너뜀') for r in R), sep='\t')
