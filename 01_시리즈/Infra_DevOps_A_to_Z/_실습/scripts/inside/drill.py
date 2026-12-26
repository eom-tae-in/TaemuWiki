"""56장의 합동 훈련. 이용자 노릇, 경보, 담당 넷의 일을 시각과 함께 적어요. 앞문 밖에서 본 것과 DB, 장치의 기록을 마지막에 맞대요."""
import collections, json, os, re, subprocess, sys, threading, time
LAB = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))); sys.path[:0] = [LAB, f'{LAB}/capstone']
import accept; from accept import call; from table import flush
X = accept.X = accept.Compose(); save = sys.argv[1]; T0 = time.time(); seen = collections.defaultdict(list); lines = []; done = threading.Event()
def say(who, what): lines.append((time.time() - T0, who, what))
def press(i):
    t = time.time(); code = call('POST', X.edge + '/api/rides', {'userId': f'V{i}', 'region': 'A', 'bikeId': f'L{i}'}, {'Idempotency-Key': f'D{i}'}, 9)[0]; seen[i].append((t - T0, time.time() - T0, code)); return code
def user(i):      # 셋 가운데 하나는 실패하면 같은 키로 다시 눌러요. 나머지는 포기하고 떠나요
    n = 0
    while press(i) != 202 and i % 3 == 0 and n < 8: n += 1; time.sleep(3)
def users():
    i = 0
    while not done.is_set(): i += 1; threading.Thread(target=user, args=(i,)).start(); threading.Thread(target=lambda: maps.append(call('GET', X.edge + '/api/bikes/B17')[0])).start(); time.sleep(0.25)
maps = []; crowd = threading.Thread(target=users); crowd.start(); time.sleep(5)
said = X.run('release', 'r2').stdout.strip().splitlines(); say('배포', f'r2로 바꿈. 배포 전 점검은 "{said[0].split(": ")[1][:16]}…"만 봤어요'); cut = time.time() - T0
def recent():     # 경보: 최근 10초에 끝난 대여가 열 번 넘고 5% 넘게 실패
    now = time.time() - T0; r = [c for v in list(seen.values()) for a, b, c in list(v) if b > now - 10]; bad = sum(c != 202 for c in r); return len(r) > 10 and bad / len(r) > 0.05 and f'{bad}/{len(r)}'
while not (hit := recent()): time.sleep(0.5)
say('경보', f'대여 실패 5% 넘음 (최근 10초 {hit})')
#region steps
log = X.run('dc', 'logs', '--no-log-prefix', 'edge').stdout.splitlines()                       # 1. 영향: 무엇이, 누구에게, 어느 버전에서
hits = collections.Counter((m[1], m[2]) for l in log[-60:] if (m := re.search(r' (\d{3}) [\d.]+:8080 .*"\w+ (/api/\w+)', l)))
say('업무', f"대여 {hits['504', '/api/rides']}번이 504, 지도는 200 {hits['200', '/api/bikes']}번. 대여만 아파요")
X.run('dc', 'kill', '-s', 'QUIT', 'api-r2'); time.sleep(1)                                     # 2. 증거: 지금 무엇을 하는지 찍어 두고 옮겨요
app = X.run('dc', 'logs', '--no-log-prefix', 'api-r2').stdout; open(f'{save}/api-r2.log', 'w').write(app); open(f'{save}/edge.log', 'w').write('\n'.join(log))
say('앱', f"r2의 로그와 스레드 {app.count('drawReceipt')}개가 멈춘 자리를 저장")
X.run('freeze', 'r1', '대여 504 사고 중'); no = X.run('release', 'r2').stdout.strip()            # 3. 변경 중지
say('배포', f'"{no}"')
X.run('release', 'r1'); back = time.time() - T0; say('배포', 'r1으로 되돌림')                      # 4. 트래픽 복구
#endregion steps
while recent(): time.sleep(0.5)
say('경보', '풀림'); time.sleep(3); done.set(); crowd.join(); time.sleep(4)
last = max((b for v in seen.values() for a, b, c in v if c != 202)); lines.append((last, '업무', '마지막 실패. 되돌리기 전에 r2로 간 요청이에요')); lines.sort()
print('[사고의 시간표]'); flush([['때', '맡은 이', '한 일과 본 것']] + [[f'{max(0, t - cut):.0f}초', w, x] for t, w, x in lines])
rows = {l.split()[0]: l.split()[1] for l in X.sql("select idem_key, status from rides where idem_key like 'D%'").splitlines()}; lock = json.loads(X.inside('device', '/device/opened'))
def saw(v): return '바로 성공' if v[0][2] == 202 else '실패, 다시 눌러 성공' if v[-1][2] == 202 else '실패로 보고 떠남'
c = collections.Counter((saw(v), rows.get(f'D{i}', '없음'), f"{lock.get(f'A:L{i}', '0')}번 열림") for i, v in seen.items())
print('\n[이용자가 본 것과 기록을 맞대요]'); flush([['이용자가 본 것', 'DB의 대여', '자물쇠', '사람']] + [[*k, f'{n}명'] for k, n in sorted(c.items(), key=lambda x: ('바로', '실패,', '실패로').index(x[0][0].split()[0]))])
broken = sum(int(X.sql(l.split('|', 1)[1].strip()) or 0) for l in open(f'{LAB}/capstone/reconcile.sql', encoding='utf-8') if '|' in l and not l.startswith('--'))
print(f'\n장부 맞추기 질의 여섯 개에서 어긋난 줄: {broken}개'); json.dump({'cut': cut, 'lines': lines, 'counts': [[*k, n] for k, n in c.items()]}, open(f'{save}/drill.json', 'w'), ensure_ascii=False)
