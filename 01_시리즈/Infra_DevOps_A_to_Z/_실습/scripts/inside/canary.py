"""조금씩 보내며 지켜보다 나쁘면 멈춰요: canary.py 문의-주소 네임스페이스 → 단계마다 한 줄"""
import concurrent.futures as cf, http.client, json, pathlib, re, subprocess, sys, time
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[2] / 'models')); from canary import judge
door, ns = sys.argv[1:3]
def k(*a): return subprocess.run(['kubectl', '-n', ns, *a], capture_output=True, text=True).stdout
def route(old, new):
    k('patch', 'httproute', 'ride', '--type=json', '-p', json.dumps([{'op': 'replace', 'path': f'/spec/rules/0/backendRefs/{i}/weight', 'value': w} for i, w in ((0, old), (1, new))])); time.sleep(3)
def seen(rel):                                      # 버전마다 앱이 스스로 센 지도 요청: (실패, 전체)
    bad = n = 0
    for pod in k('get', 'pod', '-l', f'app=ride-{rel}', '-o', 'name').split():
        for out, v in re.findall(r'lab_map_requests_total\{[^}]*outcome="(\w+)"[^}]*\} ([\d.]+)', k('get', '--raw', f'/api/v1/namespaces/{ns}/{pod.replace("pod/", "pods/")}:8080/proxy/actuator/prometheus')):
            n += float(v); bad += float(v) if out != 'ok' else 0
    return int(bad), int(n)
def users(n):                                       # 이용자 흉내: 요청 n번, 실패한 수
    host, port = door.split(':')
    def some(m):
        c, bad = http.client.HTTPConnection(host, int(port), timeout=5), 0
        for _ in range(m): c.request('GET', '/api/bikes/B17', headers={'Host': 'api.moduta.example'}); r = c.getresponse(); r.read(); bad += r.status != 200
        return bad
    with cf.ThreadPoolExecutor(16) as ex: return sum(ex.map(some, [n // 16] * 16))
def show(w, bad, n, old_bad, old, verdict): print(f'{w}%', f'{bad:,}/{n:,}', f'{old_bad:,}/{old:,}', verdict, sep='\t', flush=True)
hurt = 0
#region loop
for weight in (5, 25, 50, 100):
    route(100 - weight, weight)
    bad0, n0 = seen('r2'); old_bad0, old0 = seen('r1')
    hurt += users(8000)                          # 이 단계에서 지켜볼 만큼
    bad, n = (a - b for a, b in zip(seen('r2'), (bad0, n0)))
    old_bad, old = (a - b for a, b in zip(seen('r1'), (old_bad0, old0)))
    verdict = judge(bad, n, old_bad, max(old, 1))
    show(weight, bad, n, old_bad, old, verdict)
    if verdict.startswith('중지'):
        route(100, 0); break                     # 옛 버전으로 모두 돌려요
#endregion loop
print(f'그동안 실패를 겪은 요청 {hurt:,}번. {"돌린" if weight < 100 else "끝난"} 뒤에는 1,600번 불러 {users(1600)}번 실패')
