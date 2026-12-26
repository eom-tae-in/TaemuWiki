"""로그와 추적에 물어 짧게 보여 줘요: tel.py logs '질의' | spans 추적번호"""
import json, os, sys, urllib.parse, urllib.request
op = urllib.request.build_opener(urllib.request.ProxyHandler({})); sys.path.insert(0, os.path.join(os.path.dirname(__file__), '..', '..'))
from table import flush
get = lambda u: json.loads(op.open(u).read())
def logs(q):
    R = get(os.environ['LOKI'] + '/loki/api/v1/query_range?' + urllib.parse.urlencode({'query': q, 'limit': 200, 'since': '15m'}))['data']['result']
    return sorted((int(t), r['stream'].get('service_name', '-'), r['stream'].get('service_version', '-'), r['stream'].get('trace_id', ''), line) for r in R for t, line in r['values'])
def spans(i):
    out = []
    for b in get(f"{os.environ['TEMPO']}/api/traces/{i}")['batches']:
        res = {a['key']: a['value'].get('stringValue') for a in b['resource']['attributes']}
        for ss in b['scopeSpans']:
            for s in ss['spans']: out.append((int(s['startTimeUnixNano']), int(s['endTimeUnixNano']), res.get('service.name'), res.get('service.version'), s['name'], {a['key']: next(iter(a['value'].values())) for a in s.get('attributes', [])}))
    return sorted(out)
if __name__ == '__main__':
    if sys.argv[1] == 'logs':
        L = logs(sys.argv[2]); t0 = L[0][0] if L else 0
        flush([['때', '누가', '추적 번호', '남긴 말']] + [[f'+{(t - t0) / 1e6:.0f}ms', f'{s} {v}', i[:8] or '없음', line] for t, s, v, i, line in L])
    else:
        S = spans(sys.argv[2]); t0 = S[0][0]
        flush([['시작', '걸린 시간', '누가', '한 일', '코드']] + [[f'+{(a - t0) / 1e6:.0f}ms', f'{(b - a) / 1e6:.1f}ms', f'{s} {v}', n, str(at.get('http.response.status_code', ''))] for a, b, s, v, n, at in S])
