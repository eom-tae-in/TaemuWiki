"""한 배포(V2)와 보상을 뗀 배포(V3)의 값을 같은 컴퓨터에서 재요. PostgreSQL이 켜져 있어야 해요(../box up pg).
   python3 cost.py"""
import re
from statistics import median
from accept import *

if not os.environ.get('PG_URL'): raise SystemExit('PG_URL이 없어요. ../box up pg 를 먼저 해요')
N = 1000
java = lambda m: [f for f in (HERE / m / 'src/main/java').rglob('*.java')]
lines = lambda fs: sum(1 for f in fs for l in f.read_text().splitlines() if l.strip() and not l.strip().startswith(('//#region', '//#endregion')))
tables = lambda m: sum(len(re.findall('CREATE TABLE', f.read_text())) for f in (HERE / m / 'src/main/resources').glob('*.sql'))
rss = lambda app: int(re.search(r'VmRSS:\s+(\d+)', Path(f'/proc/{app.p.pid}/status').read_text())[1]) // 1024
def psql(db, sql): return subprocess.run(['bash', str(Path(__file__).resolve().parent / 'pg.sh'), db], input='\\t on\n\\a\n' + sql, text=True, check=True, capture_output=True).stdout.strip()

def flood(w):
    """보낼 일 1,000건을 한꺼번에 쌓고, 다 비울 때까지."""
    db = f'cap{STEP}_{w.v}_rental'; now = int(time.time() * 1000)
    psql(db, f"INSERT INTO outbox(tenant,event_id,rental_id,rider,bike,at_ms,state,attempts,next_ms,queued_ms) SELECT 'B','X'||n,'X'||n,'U1','B17',1774969200000,'WAITING',0,0,{now} FROM generate_series(1,{N}) n;")
    t = time.time()
    while int(psql(db, "SELECT COUNT(*) FROM outbox WHERE state='WAITING';")): time.sleep(0.05)
    return time.time() - t

def measure(v):
    out = {}; t = time.time(); w = World(v); out['켜지는 시간'] = f'{time.time() - t:.1f}초'
    try:
        w.reset(); spent = []
        for i in range(1, 61):
            w.rent(key=f'K{i}'); w.device(c=f'C{i}'); t = time.perf_counter(); s, _ = w.back(EARLY, r=f'R{i}'); spent.append((time.perf_counter() - t) * 1000)
        out['반납의 답(60번의 가운데)'] = f'{median(spent[10:]):.1f}ms'; w.quiet(); flood(w); out[f'지급 {N:,}건 전하기'] = f'{flood_again(w):.1f}초'
        out['메모리'] = ' + '.join(f'{rss(a)}MB' for a in ([w.app] + ([w.reward] if v == 'v3' else [])))
        w.reset(); after = lambda n: (w.ride(EARLY, key=f'K{n}', n=n, u='U2'), t := time.time(), w.paid(u='U2', r=f'R{n}'), time.time() - t)[-1]
        usual = median(after(n) for n in range(1, 8)); slow = None
        if v == 'v3': w.reward_lab(slowFor='R8'); w.ride(EARLY, key='K8', n=8); slow = after(9); w.reward_lab(slowFor='')
        out['반납 뒤 지급까지'] = f'{usual:.2f}초'; out['앞사람의 답이 늦을 때'] = f'{slow:.2f}초' if slow else '답을 기다릴 일이 없어요'
        w.reset(); w.rent(); w.device(); victim = w.reward if v == 'v3' else w.app; victim.kill()     # 보상 코드가 프로세스를 죽였다고 쳐요
        try: s, r = w.back(EARLY); out['보상 쪽 프로세스가 죽으면'] = f"반납 {s}, 보상 {r['reward']['status']}"
        except OSError: out['보상 쪽 프로세스가 죽으면'] = '반납도 안 돼요(연결 거부)'
        victim.start()
    finally: w.close()
    return out

def flood_again(w):
    """첫 번은 몸풀기. 같은 번호가 겹치지 않게 비우고 다시 재요."""
    w.reset(); return flood(w)

rows = {'프로세스': ('1개', '2개'), '업무 코드 파일': (f"{len(java('v2'))}개", f"{len(java('v2'))} + {len(java('v3-app'))} + {len(java('v3-reward'))}개"),
        '업무 코드 줄': (f"{lines(java('v2')):,}줄", f"{lines(java('v2')):,} + {lines(java('v3-app')):,} + {lines(java('v3-reward')):,}줄"), '표': (f"{tables('v2')}개", f"{tables('v2')} + {tables('v3-app')} + {tables('v3-reward')}개")}
a, b = measure('v2'), measure('v3')
rows.update({k: (a[k], b[k]) for k in a})
print(f'{pad("", 28)}{pad("한 배포(V2)", 30)}보상을 뗀 배포(V3)')
for k, (x, y) in rows.items(): print(f'{pad(k, 28)}{pad(x, 30)}{y}')
