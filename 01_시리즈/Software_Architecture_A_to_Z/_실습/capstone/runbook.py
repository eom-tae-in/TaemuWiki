"""운영 안내서의 물음을 진짜 고장에 대고 연습해요. PostgreSQL이 필요해요(../box up pg).
   python3 runbook.py"""
import csv
import io
from accept import *

#region one
ONE_RENTAL = """
SELECT r.rental, r.state AS 대여, o.state AS 전달, o.attempts AS 시도,
       o.last_error AS 마지막_오류
FROM rental r LEFT JOIN outbox o
  ON o.tenant = r.tenant AND o.rental_id = r.rental
WHERE r.tenant = 'A' AND r.rental = '{r}'"""
ONE_REWARD = """
SELECT purpose AS 목적, policy_version AS 정책, points AS 점수
FROM reward_ledger WHERE tenant = 'A' AND rental_id = '{r}'"""
#endregion
#region both
RETURNED = """
SELECT r.tenant, r.rental, r.rider, r.bike, r.returned_ms,
       EXISTS (SELECT 1 FROM outbox o
               WHERE o.tenant = r.tenant AND o.rental_id = r.rental
                 AND o.state <> 'DELIVERED') AS waiting
FROM rental r WHERE r.state = 'RETURNED'"""
PAID = """
SELECT tenant, rental_id, rider, bike, at_ms
FROM reward_ledger WHERE purpose = 'RETURN'"""
#endregion
#region refill
REFILL = """
INSERT INTO outbox(tenant, event_id, rental_id, rider, bike, at_ms,
                   state, attempts, next_ms, queued_ms)
SELECT tenant, 'FIX-' || rental, rental, rider, bike, returned_ms,
       'WAITING', 0, 0, 0
FROM rental
WHERE tenant = 'A' AND rental = 'R3' AND state = 'RETURNED'
ON CONFLICT DO NOTHING"""
#endregion

def ask(db, sql):
    out = subprocess.run(['bash', str(HERE / 'pg.sh'), f'cap0_v2_{db}'], input=f"COPY ({sql}) TO STDOUT WITH CSV HEADER;", text=True, check=True, capture_output=True).stdout
    return list(csv.reader(io.StringIO(out)))

def table(rows, indent='  '):
    if len(rows) == 1: print(indent + '(없음)'); return
    size = [max(wide(r[i]) for r in rows) + 2 for i in range(len(rows[0]))]
    for r in rows: print((indent + ''.join(pad(c or '-', n) for c, n in zip(r, size))).rstrip())

def one(rental):
    print('대여 DB'); table(ask('rental', ONE_RENTAL.format(r=rental)))
    print('보상 DB'); table(ask('rewards', ONE_REWARD.format(r=rental)))

def reconcile():
    """두 DB에서 따로 읽어 대여 번호로 짝을 맞춰요."""
    paid = {(r[0], r[1]): r[2:] for r in ask('rewards', PAID)[1:]}
    found = dict(맞음=[], 기다림=[], 사라짐=[], 다름=[])
    for tenant, rental, *fact, waiting in ask('rental', RETURNED)[1:]:
        have = paid.pop((tenant, rental), None)
        kind = '맞음' if have == fact else '다름' if have else '기다림' if waiting == 't' else '사라짐'
        found[kind].append(rental)
    found['반납 없는 지급'] = [k[1] for k in paid]
    for kind, who in found.items(): print(f"  {pad(kind, 16)}{len(who)}건  {', '.join(who)}".rstrip())

if __name__ == '__main__':
    if not os.environ.get('PG_URL'): raise SystemExit('PostgreSQL이 없어요. ../box up pg를 먼저 하세요')
    w = World('v2')
    try:
        w.reset(); at = lambda s: f'2026-03-31T14:00:{s}Z'
        w.ride(at(10)); w.paid()                                                   # R1은 잘 됨
        w.lab('outbox', tenant='A', event='E99', rental='R1', rider='U2', bike='B17', at=at(10)); w.until(lambda: w.cases()['held'])
        w.lab('faults', rewards='down'); w.ride(at(20), key='K2', n=2); w.tried()    # R2는 밀림
        w.ride(at(30), key='K3', n=3)                                              # R3은 보낼 일이 지워짐
        pg("DELETE FROM outbox WHERE rental_id = 'R3'", 'cap0_v2_rental')
        print('[1] "R2의 포인트가 안 보여요"'); one('R2')
        print('[2] 조사함'); [print(f"  {h['event']}  {h['rental']}  {h['lastError']}") for h in w.cases()['held']]
        print('[3] 두 DB를 견줘요(보상이 고장 난 동안)'); reconcile()
        w.lab('faults', rewards='up'); w.paid(r='R2')
        print('[4] 보상을 고친 뒤 다시 견줘요'); reconcile()
        print('[5] R3의 보낼 일을 대여 기록에서 다시 만들어요'); pg(REFILL, 'cap0_v2_rental'); w.paid(r='R3'); one('R3'); reconcile()
        print('[6] 이미 준 R1에 같은 일을 또 하면'); pg(REFILL.replace("'R3'", "'R1'"), 'cap0_v2_rental'); w.quiet()
        print(f"  R1의 지급 {len(ask('rewards', ONE_REWARD.format(r='R1'))) - 1}줄, 이용자 {w.money()['balance']}점")
    finally: w.close()
