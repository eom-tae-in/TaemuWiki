"""10부(36~39장)의 그림. 값은 _실습/기록/cli/와 probe/의 기록에서 옮겼어요."""
import re

from rd_fig import ROOT, Figure, bar, figure, flow, hbars, keyspace, lane, matrix, obj, race, ruler, state, steps

def log(name): return (ROOT / '_실습' / '기록' / f'{name}.txt').read_text(encoding='utf-8')
G, X, N, W = lambda t: (t, 'good'), lambda t: (t, 'bad'), lambda t: (t, 'rest'), lambda t: (t, 'now')

# ---- 36장 ----
@figure('rd-36-1_똑같은_셋과_나눈_셋')
def f():
    n = [int(x.replace(',', '')) for x in re.findall(r'키\s+([\d,]+)개', log('cli/36-copy'))]
    f = Figure('복제본은 똑같은 셋, 클러스터는 나눈 셋', 296, '키 삼만 개를 복제본 구성에서는 세 서버가 모두 갖고, 클러스터에서는 셋이 만 개쯤씩 나눠 갖는 모습')
    f.text(24, 78, '주 노드 + 복제본 둘', 14, 'plain', True); f.text(24, 170, '클러스터의 주 노드 셋', 14, 'plain', True)
    for i, (name, tone) in enumerate((('주 노드', 'main'), ('복제본', 'rest'), ('복제본', 'rest'))): f.box(24 + i * 228, 90, 216, 50, f'{n[i]:,}개', sub=name, tone=tone, size=15)
    for i, name in enumerate(('0~5460번', '5461~10922번', '10923~16383번')): f.box(24 + i * 228, 182, 216, 50, f'{n[3 + i]:,}개', sub=name, tone='good', size=15)
    f.note('복제본은 고장에, 클러스터는 용량에 답해요.', 246)
    return f

@figure('rd-36-2_키에서_노드까지')
def f():
    return flow('키 이름이 번호가 되고, 번호가 노드를 정해요', [('키', 'lab05:{A:B17}:rev', 'main'), ('슬롯', '15526번', 'now'), ('N3', '10923~16383번 담당', 'good')],
        '키 이름에서 슬롯 번호를 셈하고 그 번호를 맡은 노드로 가는 길', 'CRC16으로 셈한 수를 16,384로 나눈 나머지예요. 누가 셈해도 같아요.', labels={}, gap=60)

@figure('rd-36-3_하나가_죽었을_때')
def f():
    return matrix('주 노드 하나가 죽으면', '', ('죽은 노드의 키', '산 노드의 키'), [
        (('복제본 없음', '기본 설정'), [X('못 씀'), X('못 씀, CLUSTERDOWN')]),
        (('복제본 없음', '산 쪽은 계속하기'), [X('못 씀'), G('됨')]),
        ('복제본 하나씩', [W(f"{re.search(r'다시 되기까지 ([0-9.]+)초', log('cli/36-down'))[1]}초 뒤 됨"), G('됨')])],
        '세 대뿐인 클러스터는 용량만 늘어요. 고장에는 더 약해져요.', '복제본이 없는 클러스터와 있는 클러스터에서 주 노드 하나가 죽었을 때 키를 쓸 수 있는지', first=190, h=48)

@figure('rd-36-4_앱이_배치를_다시_묻는_때')
def f():
    s = re.findall(r'이어받음: ([\d.]+)초, 앱에서 다시 됨: ([^,\n]+)', log('probe/TakeOver'))
    return matrix('클러스터가 바꾼 뒤에 앱이 알아야 해요', '', ('주 노드가 죽음', '주 노드가 얼어 있음'), [
        ('복제본이 이어받음', [G(f'{s[0][0]}초'), G(f'{s[2][0]}초')]),
        (('앱: 낌새가 있을 때만', '배치를 다시 물음'), [W(s[0][1]), X(s[2][1])]),
        (('앱: 2초마다도', '배치를 다시 물음'), [G(s[1][1]), G(s[3][1])])],
        '앱이 쥔 배치표가 낡으면, 없는 서버를 계속 찾아가요.', '복제본이 이어받은 시간과 앱의 배치 갱신 설정별로 다시 되기까지 걸린 시간', first=210, h=48)

# ---- 37장 ----
@figure('rd-37-1_중괄호_안만_번호가_돼요')
def f():
    f = Figure('중괄호 안의 글자만 번호를 정해요', 312, '네 키의 중괄호 부분이 슬롯 번호를 정하고 같은 태그의 두 키만 같은 번호가 되는 모습')
    for i, (a, tag, z, slot, tone) in enumerate((('lab05:', '{A:B17}', ':rev', '15526', 'good'), ('lab05:', '{A:B17}', ':snap', '15526', 'good'), ('lab05:', '{B:B17}', ':snap', '4724', 'rest'), ('lab05:', '{A:B18}', ':rev', '3401', 'rest'))):
        y = 66 + i * 46
        f.text(40, y + 23, a, 15, 'rest'); f.box(96, y, 96, 34, tag, tone=tone, size=15); f.text(202, y + 23, z, 15, 'rest')
        f.arrow(270, y + 17, 430, y + 17, tone=tone); f.box(430, y, 130, 34, slot + '번', tone=tone, size=15)
    f.text(580, 108, '함께 쓸 수 있음', 14, 'good', True)
    f.note('번호가 같아야 한 명령, 한 스크립트에서 함께 써요.', 256)
    return f

@figure('rd-37-2_나눠_보낸_MGET')
def f():
    return race('한 번 불렀지만 세 번 물었어요', [
        lane('앱', (0, 'mget(a, b, c)', '한 번 부름', 'main', ''), (4, 'v1, v1, v2', '섞임', 'bad', '')),
        state('N1의 a', (0, 1, 'v1', 'rest'), (1, 2, 'v1 읽힘', 'main'), (2, 5, 'v2', 'good')),
        state('N2의 b', (0, 1, 'v1', 'rest'), (1, 2, 'v1 읽힘', 'main'), (2, 5, 'v2', 'good')),
        state('N3의 c', (0, 2, 'v2로 먼저 바뀜', 'good'), (2, 3, 'v2 읽힘', 'now'), (3, 5, 'v2', 'good'))], 5,
        '노드마다 답한 때가 달라요. 같은 순간의 모습이 아니에요.', '클라이언트가 세 노드로 나눠 보낸 읽기에서 옛값과 새값이 섞이는 시간표', left=96, now=2)

@figure('rd-37-3_한곳에_몰린_지역')
def f():
    s = [int(x.replace(',', '')) for x in re.findall(r'키\s+([\d,]+)개', log('cli/37-skew'))]
    f = Figure('크게 묶으면 한 노드가 다 가져요', 300, '지역 하나로 묶은 키 이만 개가 한 노드에 몰리고, 자전거마다 묶으면 세 노드로 고르게 나뉘는 모습')
    for g, (name, vals, tone) in enumerate((('{A} 하나로', s[:3], 'bad'), ('{A:Bn}마다', s[3:], 'good'))):
        y = 72 + g * 88; f.text(24, y + 34, name, 14, tone, True)
        for i, v in enumerate(vals): f.box(150 + i * 184, y, 172, 56, f'{v:,}개', sub=f'N{i + 1}', tone=tone if v else 'rest', size=16)
    f.note('한 번에 바꿔야 하는 가장 작은 것끼리만 묶어요. 여기서는 자전거 한 대예요.', 244)
    return f

@figure('rd-37-4_누가_방송을_듣나')
def f():
    return matrix('N1에서 한 번 방송했을 때', '', ('N1의 구독자', 'N2의 구독자', 'N3의 구독자'), [
        (('PUBLISH', '모든 노드로 퍼짐'), [G('받음'), G('받음'), G('받음')]),
        (('SPUBLISH', '채널의 노드만'), [N('구독 거절'), G('받음'), N('구독 거절')]),
        (('만료 알림', '키를 가진 노드만'), [X('못 받음'), X('못 받음'), G('받음')])],
        '만료 알림은 주 노드마다 하나씩 구독해야 다 들어요.', '일반 방송과 샤드 방송과 키 만료 알림을 노드별 구독자가 받는지', first=180, h=48)

# ---- 38장 ----
@figure('rd-38-1_이사_중과_이사_뒤')
def f():
    return steps('같은 "저쪽으로 가세요"인데 뜻이 달라요', ('받은 답', '무슨 일이 있었나', '앱이 할 일'), [
        ('MOVED 15526 N1', '이사가 끝났어요. 이제 저 집이에요', '주소록을 고치고 다시', 'main'),
        ('ASK 15526 N1', '이사 중이에요. 이 짐은 먼저 갔어요', '이번 한 번만 저쪽에', 'now'),
        ('TRYAGAIN', '짐이 양쪽에 나뉘어 있어요', '잠시 뒤 다시', 'bad')],
        '셋 다 명령이 실행되지 않았다는 답이에요. 다시 보내도 두 번이 아니에요.', '클러스터가 돌려보내는 세 가지 답의 뜻과 앱이 할 일', widths=(150, 280, 178))

@figure('rd-38-2_슬롯이_옮겨_가는_동안')
def f():
    return race('옮기는 동안에도 답해요', [
        state('N3의 짐', (0, 1, 'rev, snap', 'main'), (1, 3, 'snap만', 'now'), (3, 5, '없음', 'rest')),
        lane('N3의 답', (0, 'GET rev', '"8"', 'good', ''), (1, 'GET rev', 'ASK N1', 'now', ''), (2, 'MGET 둘', 'TRYAGAIN', 'bad', ''), (4, 'GET rev', 'MOVED N1', 'main', '')),
        state('N1의 짐', (0, 1, '없음', 'rest'), (1, 3, 'rev만', 'now'), (3, 5, 'rev, snap', 'good')),
        lane('N1의 답', (1, 'GET rev', 'MOVED N3', 'bad', ''), (2, 'ASKING', '"8"', 'good', ''), (4, 'GET rev', '"8"', 'good', ''))], 5,
        '끝나기 전에는 N3이 주인이에요.', '슬롯을 옮기는 동안 두 노드가 가진 키와 같은 질문에 하는 답이 바뀌는 시간표', left=96)

@figure('rd-38-3_다시_보내도_되는_답')
def f():
    return matrix('INCR을 다시 보내도 될까요?', '', ('실행됐나', '다시 보내면'), [
        ('MOVED, ASK, TRYAGAIN', [G('안 됨'), G('한 번')]),
        ('CLUSTERDOWN', [G('안 됨'), G('한 번')]),
        ('시간 초과, 연결 끊김', [X('모름'), X('두 번일 수 있음')])],
        '거절은 안 한 것이고, 침묵은 모르는 거예요.', '클러스터가 준 답마다 명령이 실행됐는지와 다시 보냈을 때의 결과', first=230, h=44)

# ---- 39장 ----
@figure('rd-39-1_노드를_늘려도_인기_키는_하나')
def f():
    s = log('cli/39-hot'); r = [int(x) for x in re.findall(r'N\d\s+(\d+)%', '\n'.join(l for l in s.split('\n') if '조회:' in l))]
    f = Figure('노드를 늘려도 인기 키는 한 노드에 있어요', 336, '조회 절반이 한 대여소에 몰릴 때 노드 셋과 다섯에서 노드마다 받은 조회의 비율')
    for g, (name, vals) in enumerate((('노드 셋', r[:3]), ('노드 다섯', r[3:]))):
        y = 70 + g * 104; f.text(24, y + 44, name, 14, 'plain', True); w = 560 / len(vals)
        for i, v in enumerate(vals):
            h = 72 * v / 70; tone = 'bad' if v > 30 else 'good'
            f.shapes.append(f'<rect x="{120 + i * w:g}" y="{y + 72 - h:g}" width="{w - 14:g}" height="{h:g}" rx="5" fill="{"#FFF5F5" if v > 30 else "#EBFBEE"}" stroke="{"#E03131" if v > 30 else "#2B8A3E"}" stroke-width="1.5"/>')
            f.text(120 + i * w + (w - 14) / 2, y + 72 - h - 6 if h < 24 else y + 72 - h / 2 + 5, f'{v}%', 15, tone, True, 'middle'); f.text(120 + i * w + (w - 14) / 2, y + 90, f'N{i + 1}', 13, 'rest', anchor='middle')
    f.note('키 하나는 슬롯 하나, 슬롯 하나는 노드 하나예요.', 280)
    return f

@figure('rd-39-2_인기_키를_줄이는_네_가지')
def f():
    n = [int(x.replace(',', '')) for x in re.findall(r'가장 바쁜 서버\s+([\d,]+)번', log('probe/HotStation'))]
    return hbars('대여소 하나를 20,000번 물을 때 가장 바쁜 서버', [('그대로', n[0], 'bad', f'{n[0]:,}번'), ('복제본에서도 읽기', n[1], 'now', f'{n[1]:,}번'), ('이름을 바꿔 8벌', n[2], 'now', f'{n[2]:,}번'), ('서버 안에 1초', n[3], 'good', f'{n[3]:,}번')],
        '인기 키를 다루는 네 방법마다 가장 바쁜 서버가 받은 조회 수', '8벌이 세 노드에 2, 2, 4벌로 놓여서 절반은 한 노드로 갔어요.', left=170, right=100)

@figure('rd-39-3_조각_낸_재고')
def f():
    f = Figure('조각을 내면 쓰기는 나뉘고, 합은 비싸져요', 290, '재고 하나를 열 조각으로 나누면 쓰기는 여러 노드로 가지만 전체를 알려면 모두 읽어야 하는 모습')
    f.box(24, 90, 130, 60, '재고 100', sub='키 하나', tone='bad', size=15); f.arrow(154, 120, 214, 120, tone='main')
    for i in range(10): f.box(214 + (i % 5) * 62, 76 + (i // 5) * 46, 56, 38, '10', tone='good', size=14)
    f.box(570, 90, 126, 60, '남은 수?', sub='열 번 읽어 더함', tone='now', size=15); f.arrow(524, 120, 570, 120, tone='now')
    f.text(214, 198, '한 조각이 0이어도 다른 조각에는 남아 있어요', 14, 'bad', True)
    f.note('승인처럼 정확해야 하면 조각내지 말고, 들어오는 수부터 줄여요.', 230)
    return f

@figure('rd-39-4_큰_키는_이사도_한_번에')
def f():
    s = re.findall(r'기다린 시간 ([\d,]+)ms', log('cli/39-big'))
    return hbars('옮기는 동안 다른 명령이 가장 오래 기다린 시간', [('필드 50만 개 하나', int(s[0]), 'bad', f'{s[0]}ms'), ('500개씩 1,000개', int(s[1]), 'good', f'{s[1]}ms')],
        '큰 해시 하나와 나눈 해시를 옮기는 동안 다른 명령이 기다린 최장 시간', '키 하나는 통째로 옮겨요. 그동안 그 노드는 아무 답도 못 해요.', left=180)

@figure('rd-39-5_더하고_빼는_순서')
def f():
    s = re.findall(r'키 ([\d,+ ]+) = ', log('cli/39-grow'))
    return steps('단계마다 확인하고, 되돌릴 수 있어요', ('한 일', '노드마다 가진 키', '확인한 것'), [
        ('add-node', '1만 · 1만 · 1만 · 0', '아직 그대로', 'rest'),
        ('rebalance', s[2].replace(' + ', ' · '), '합 30,001', 'good'),
        ('몫을 0으로', '1만 · 1만 · 1만 · 0', 'N4가 비었음', 'now'),
        ('del-node', '1만 · 1만 · 1만', '합 30,001', 'good')],
        '쉬지 않고 더했는데 빠진 것이 없었어요.', '노드를 더하고 다시 빼는 네 단계와 단계마다 노드가 가진 키 수', widths=(120, 330, 170))
