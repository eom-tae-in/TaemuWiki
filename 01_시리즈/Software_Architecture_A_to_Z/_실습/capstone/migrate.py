"""보상을 새 서비스로 옮기고 되돌리는 연습. 견주기 → 막힘 → 고치기 → 옮기다 끊김 → 이어 하기 → 되돌리기.
   python3 migrate.py            진짜 프로세스 둘로 해요. 이용자의 앱은 내내 같은 말을 해요"""
from accept import *

w = World('v3', app={'rewards_shadow': 'true'}, reward={'policy_v2-from': '2026-04-01T00:00:00Z'})   # 일부러 틀린 새 쪽: 한국 자정을 세계 표준시 자정으로 읽었어요
say = lambda what, seen: print(f'{pad(what, 34)}{seen}', flush=True)
ops = lambda method, path, **b: w.call(method, '/ops/tenants/A' + path, b or None, 'A-ops')
paid_there = lambda: w.call('GET', '/lab/ledger/A', port=w.reward.port)[1]['returns']
money = lambda: w.money()['balance']
checked = lambda n: w.until(lambda: ops('GET', '/shadow')[1]['checked'] >= n)
try:
    w.call('POST', '/lab/reset')
    print('[1] 옛 쪽이 주고, 새 쪽은 계산만 해요')
    w.ride(EARLY); w.ride(CUT, key='K2', bike='B18', n=2, now=LATER); checked(2); s = ops('GET', '/shadow')[1]
    say('견준 것, 다른 것', f"{s['checked']}건, {s['different']}건")
    for e in s['examples']: say(f"  {e['event']}", f"옛 쪽 {e['here']}, 새 쪽 {e['there']}")
    say('이용자의 포인트', f'{money()}점. 새 쪽이 준 것 {paid_there()}줄')
    code, said = w.move('A', 'REMOTE'); say('이대로 옮기려 하면', f"{code} {said['code']}")

    print('[2] 새 쪽을 고치고 처음부터 다시 견줘요')
    w.reward.props['policy_v2-from'] = CUT; w.reward.kill(); w.reward.start(); ops('POST', '/shadow/again', to='', why='새 쪽의 경계 시각을 고침')
    w.ride(LATER, key='K3', n=3, now=LATER); checked(1); s = ops('GET', '/shadow')[1]; say('견준 것, 다른 것', f"{s['checked']}건, {s['different']}건")

    print('[3] 옮기는 도중에 새 쪽이 죽어요')
    w.reward.kill(); code, said = w.move('A', 'REMOTE'); say('옮기기', f"{code} {said['code']}. 지금 줄 차례: {said['owner']}(아무도 아님)")
    back, r = w.ride(LATER, key='K4', bike='B18', n=4, now=LATER); w.tried(); p = w.cases()['pending'][0]
    say('그동안의 반납', f"{back}, 보상 {r['reward']['status']}"); say(f"기다리는 소식 {p['event']}", p['lastError'])
    say('그동안의 포인트', w.money()['status'])

    print('[4] 새 쪽을 켜고 같은 단추를 다시 눌러요')
    w.reward.start(); code, said = w.move('A', 'REMOTE'); w.paid(r='R4'); w.quiet(); say('옮기기', f"{code}. 지금 줄 차례: {said['owner']}")
    say('이용자의 포인트', f'{money()}점. 새 쪽이 준 것 {paid_there()}줄')
    late = dict(schemaVersion=1, epoch=1, eventId='E9', tenant='A', rentalId='R9', rider='U1', bike='B17', returnedAt=LATER)
    say('옛 차례 번호로 온 늦은 부탁', f"{w.call('POST', '/returns', late, port=w.reward.port)[0]}. 새 쪽이 준 것 {paid_there()}줄")

    print('[5] 되돌려요')
    before = money(); code, said = w.move('A', 'LOCAL'); say('되돌리기', f"{code}. 지금 줄 차례: {said['owner']}")
    w.lab('outbox', tenant='A', event='E94', rental='R4', rider='U1', bike='B18', at=LATER); w.quiet(); say('새 쪽이 준 R4가 또 와도', f'{before}점 → {money()}점')
    w.ride(LATER, key='K5', n=5, now=LATER); w.paid(r='R5'); say('그 뒤의 새 반납', f'{money()}점. 새 쪽이 준 것은 여전히 {paid_there()}줄')
    print('운영 기록')
    for a in w.cases()['actions']: print('  ' + a['what'])
finally: w.close()
