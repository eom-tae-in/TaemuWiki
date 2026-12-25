"""API마다 부탁과 답을 하나씩. 진짜로 켠 V2에 물은 것이에요.   python3 api.py [v2]"""
from accept import *

w = World(next((a for a in sys.argv[1:] if not a.startswith('--')), 'v2'))
def show(title, method, path, body=None, who='A-U1', key=None):
    code, said = w.call(method, path, body, who, key)
    print(f'## {title}\n{method} {path}'); print(f'Authorization: Bearer lab-{who}') if who else None; print(f'Idempotency-Key: {key}') if key else None
    print(json.dumps(body, ensure_ascii=False)) if body else None; print(f'→ {code}'); print(json.dumps(said, ensure_ascii=False, indent=1) if said else ''); print()
try:
    w.reset(); w.until(lambda: w.call('GET', '/tenants/A/stations/S1')[1]['bikes'])
    show('지도 보기', 'GET', '/tenants/A/stations/S1', who=None)
    show('빌리기', 'POST', '/tenants/A/rentals', {'bike': 'B17'}, key='K1')
    show('빌리기: 같은 요청 번호, 다른 자전거', 'POST', '/tenants/A/rentals', {'bike': 'B18'}, key='K1')
    show('장치의 결과', 'POST', '/device/results', {'tenant': 'A', 'command': 'C1', 'outcome': 'UNLOCKED'}, who=None)
    w.lab('faults', rewards='down')
    show('반납하기', 'POST', '/tenants/A/rentals/R1/returns', {'lockedAt': EARLY})
    show('반납하기: 같은 대여, 다른 시각', 'POST', '/tenants/A/rentals/R1/returns', {'lockedAt': '2026-03-31T14:00:11Z'})
    w.tried(); show('운영자가 보기: 밀린 지급', 'GET', '/ops/tenants/A/cases', who='A-ops')
    w.lab('faults', rewards='up'); w.paid()
    show('대여 하나 보기', 'GET', '/tenants/A/rentals/R1')
    show('내 포인트', 'GET', '/tenants/A/me/rewards')
    show('다른 지역에 묻기', 'GET', '/tenants/B/me/rewards')
    show('남의 대여 보기', 'GET', '/tenants/A/rentals/R1', who='A-U2')
finally: w.close()
