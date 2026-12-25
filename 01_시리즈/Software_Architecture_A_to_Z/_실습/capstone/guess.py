"""틀린 방법: "선택 칸이니까 괜찮겠지" 하고 판 번호를 올리지 않은 채 대여소 칸만 더해 보내요. 받는 쪽은 아직 옛 보상이에요.
   python3 change.py make 를 먼저 해요. python3 guess.py"""
from accept import *

CAP = HERE.parent / '.runtime' / 'cap'
w = App('v3-reward', 'reward.RewardApp', db_reward='jdbc:h2:mem:guess;MODE=PostgreSQL;DB_CLOSE_DELAY=-1')
def ask(path, body):
    req = urllib.request.Request(f'http://127.0.0.1:{w.port}{path}', method='POST', headers={'Content-Type': 'application/json'}, data=json.dumps(body).encode())
    try:
        with urllib.request.urlopen(req, timeout=10) as r: return r.status, json.loads(r.read() or b'{}')
    except urllib.error.HTTPError as e: return e.code, json.loads(e.read())
body = lambda version, n, station: dict(schemaVersion=version, epoch=1, eventId=f'E{n}', tenant='A', rentalId=f'R{n}', rider='U1', bike='B17', returnedAt=MAY, station=station)
def tell(who, version, n, station):
    code, said = ask('/returns', body(version, n, station)); line = said.get('line')
    print(f"  {station}에 반납, 판 번호 {version}: {code} " + (f"{line['points']}점 지급" if line else said.get('code') or said.get('status')))
try:
    for step, who in ((1, '옛 보상(대여소 조건을 몰라요)'), (2, '새 보상')):
        w.swap(CAP / str(step)); ask('/tenants/A/turn', dict(mine=True, epoch=1, lines=[])); print(who)
        tell(who, 1, 1, 'S2'); tell(who, 2, 2, 'S2'); tell(who, 2, 3, 'S1')
finally: w.kill()
