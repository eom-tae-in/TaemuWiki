"""인증 서버가 3분 멈췄다 돌아올 때, 앱이 다시 두드리는 방법에 따라 얼마나 몰리나.

셈이에요. 앱 6,000대, 액세스 토큰 5분(끝나는 때가 고르게 퍼짐), 서버는 1초에 200건을 처리해요.
넘친 요청을 돌려보내는 데도 한 건의 20분의 1만큼 힘이 든다고 잡았어요.
"""
import random

APPS, TOKEN, DOWN, CAP, REFUSE = 6000, 300, 180, 200, 0.05


# #region wait
def every_second(tries):
    """실패하면 1초 뒤에 또."""
    return 1


def back_off(tries):
    """실패할수록 길게, 그 안에서 아무 때나. 길어도 60초."""
    return random.uniform(0, min(60, 2 ** tries))
# #endregion


def run(wait):
    random.seed(61)
    due = {}                                     # 몇 초에 누가 두드리나
    for _ in range(APPS):
        due.setdefault(random.randrange(TOKEN), []).append(0)
    during = peak = 0
    waiting = sum(len(v) for t, v in due.items() if t < DOWN)
    left, t = waiting, 0
    done_at = {}
    while left > 0 and t < 2000:
        now = due.pop(t, [])
        if t < DOWN:
            during += len(now)
            ok = 0
        else:
            peak = max(peak, len(now))
            n = len(now)
            ok = n if n <= CAP else max(0, int((CAP - REFUSE * n) / (1 - REFUSE)))
            before = left
            random.shuffle(now)
            served = now[:ok]
            left -= sum(1 for tries in served if tries > 0)
            for mark in (0.5, 0.95):
                if left <= waiting * (1 - mark) and mark not in done_at:
                    done_at[mark] = t - DOWN
            if left == 0:
                done_at[1] = t - DOWN
        for tries in now[ok:]:
            at = t + max(1, round(wait(tries + 1)))
            due.setdefault(at, []).append(tries + 1)
            if t >= DOWN and tries == 0:
                left += 1
                waiting += 1
        t += 1
    return during, peak, done_at


def width(s):
    return sum(2 if ord(c) > 0x1100 else 1 for c in s)


def row(cells, widths=(20, 16, 20, 12, 12)):
    print(''.join(str(c) + ' ' * max(1, w - width(str(c))) for c, w in zip(cells, widths)).rstrip())


if __name__ == '__main__':
    row(('다시 두드리는 방법', '멈춘 동안 요청', '돌아온 뒤 1초 최대', '절반이 됨', '95%가 됨'))
    for name, wait in (('1초마다', every_second), ('점점 길게, 흩어서', back_off)):
        during, peak, done = run(wait)
        row((name, f'{during:,}건', f'{peak:,}건', f'{done.get(0.5, "?")}초 뒤', f'{done.get(0.95, "?")}초 뒤'))
    print()
    print(f'멈춘 3분 동안 토큰이 끝난 앱: 약 {APPS * DOWN // TOKEN:,}대')
    print('  5xx를 로그아웃으로 다루면 모두 로그인 화면으로\n  잠깐의 실패로 다루면 그대로 기다림')
