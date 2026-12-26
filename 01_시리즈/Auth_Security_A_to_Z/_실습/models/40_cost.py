"""로그인을 어디에 맡길지 비용을 셈해 봐요. 아래 숫자는 모두 지어낸 가정이에요.

어느 회사의 요금도 아니에요. 여러분의 견적과 시간을 넣어 다시 돌리세요.
"""
# #region assume
HOUR = 60_000                         # 개발자 한 시간(원)
PLANS = {      # 처음 만들기(시간), 해마다 돌보기(시간), 서버비(원/월)
    '바깥 로그인만': (80, 60, 0),
    '관리형 서비스': (120, 80, 0),
    '직접 운영':     (480, 400, 400_000),
}
FREE, PER_USER = 10_000, 30           # 관리형: 무료 인원, 한 사람의 월 요금(원)
# #endregion


def wide(c): return ord(c) >= 0x1100
def pad(s, w): return str(s) + ' ' * max(0, w - sum(2 if wide(c) else 1 for c in str(s)))
def row(ws, *cells): print(''.join(pad(c, w) for c, w in zip(cells, ws)).rstrip())


# #region cost
def yearly(plan, users, years=3, per_user=PER_USER):
    """만드는 비용을 3년에 나눠 담은 한 해 비용(원)."""
    build, keep, servers = PLANS[plan]
    fee = max(0, users - FREE) * per_user * 12 if plan == '관리형 서비스' else 0
    return (build / years + keep) * HOUR + servers * 12 + fee
# #endregion


def man(won): return f'{won / 10_000:,.0f}만'


W = (22, 18, 18, 14)
row(W, '한 달 이용자', *PLANS)
for n in (1_000, 10_000, 50_000, 100_000, 300_000):
    row(W, f'{n:,}명', *[man(yearly(p, n)) for p in PLANS])


def crossing(per_user):
    n = FREE
    while yearly('관리형 서비스', n, per_user=per_user) < yearly('직접 운영', n): n += 1_000
    return n


print()
row((22, 30), '한 사람의 월 요금', '직접 운영이 더 싸지는 이용자')
for won in (10, 30, 100): row((22, 30), f'{won}원', f'약 {crossing(won):,}명부터')

print()
row((22, 18, 18), '돌보는 시간을 반으로 봤다면', '', '')
PLANS['직접 운영'] = (240, 200, 400_000)
row((22, 30), '한 사람의 월 요금', '직접 운영이 더 싸지는 이용자')
for won in (10, 30, 100): row((22, 30), f'{won}원', f'약 {crossing(won):,}명부터')
