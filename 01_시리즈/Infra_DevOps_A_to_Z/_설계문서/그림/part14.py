"""14부(52~55장)의 그림. 값은 _실습/기록의 52-rbac, 53-external, 54-net, 54-tenant, 55-pitr, lab08/recovery_lab, models/rto에서 옮겼어요."""
import re
from if_fig import *
cut = lambda n, a, b: [re.split(r'\s{2,}', r.strip()) for r in log(n).splitlines()[a:b]]
num = lambda s: float(re.search(r'[\d.]+', s.replace(',', '')).group(0))

@figure('if-p14_이번_부에서_다룰_곳')
def f():
    f = Figure('이번 부는 막고, 그래도 뚫린 날을 준비하는 일이에요', 214, '권한, 비밀, 벽, 되살리기의 네 걸음')
    for i, (t, s) in enumerate((('권한', '52장'), ('비밀', '53장'), ('벽', '54장'), ('되살리기', '55장'))):
        x = 24 + i * 176; f.box(x, 66, 144, 58, t, sub=s, tone='main' if i < 3 else 'good', size=15)
        if i < 3: f.arrow(x + 144, 95, x + 176, 95, tone='main')
    f.box(24, 138, 496, 40, '틀리기 전: 번지는 범위를 좁혀요', tone='rest', size=14); f.box(552, 138, 144, 40, '틀린 뒤', tone='rest', size=14); return f

@figure('if-52-1_다섯_신분_두_개의_문')
def f():
    f = Figure('문은 둘이고, 문마다 허락한 목록이 따로예요', 398, '사람, CI, Argo CD, 노드, 앱이 쿠버네티스의 RBAC과 AWS의 IAM 가운데 어느 문을 지나는지 그린 그림')
    f.box(540, 72, 156, 150, '쿠버네티스', '문: RBAC', 'main', size=15); f.box(540, 240, 156, 98, 'AWS', '문: IAM', 'shared', size=15)
    for i, (t, s, k, a) in enumerate((('사람', '개발자, 당직', '보기, 되돌리기', ''), ('Argo CD', '배포', '제 앱 고치기', ''), ('노드', '컴퓨터', '제 Pod의 것만', ''), ('CI', '만들기', '', '이미지 올리기'), ('앱', '일하기', '', '제 사진 버킷만'))):
        y = 72 + i * 54; f.box(24, y, 190, 44, f'{t} · {s}', tone='now' if a else 'main', size=14)
        f.arrow(214, y + 22, 540, y + 22, k or a, tone='shared' if a else 'main')
    f.note('노드는 이미지를 받으러 AWS의 문도 지나요. 하나를 막아도 다른 문은 그대로예요.', 350); return f

@figure('if-52-2_진짜로_물어본_권한')
def f():
    R = cut('scripts/52-rbac', 0, 6); pick = [1, 2, 3, 4, 5, 8]
    return matrix('안 적은 것은 모두 거절이에요', '누가', [R[0][i].replace('Pod 안에서 명령', '안에서 명령') for i in pick],
        [(r[0], [G('네') if r[i] == '네' else N('아니요') for i in pick]) for r in R[1:]], '아무도 Secret을 바로 못 읽어요. 그런데 옆문이 하나 있어요.', '다섯 신분이 여섯 가지 일을 할 수 있는지 진짜 API 서버에 물은 표', first=100)

@figure('if-52-3_옆문으로_비밀을_읽어요')
def f():
    f = Figure('배포를 고칠 수 있으면 비밀도 읽어요', 292, '당직이 Secret을 바로 읽으면 거절되지만 배포를 고쳐 노드가 대신 읽어 오게 하면 로그에 비밀이 보이는 그림')
    f.box(24, 112, 120, 58, '당직', tone='now', size=15); f.box(560, 72, 136, 50, 'Secret', '비밀번호', 'shared', size=15)
    f.arrow(144, 126, 560, 97, 'get secret → 거절', tone='bad')
    f.arrow(84, 170, 84, 196, tone='main'); f.box(24, 196, 190, 40, '배포를 고쳐요', tone='main', size=14)
    f.arrow(214, 216, 300, 216, '', tone='main'); f.box(300, 196, 180, 40, '노드가 Pod를 켜요', tone='rest', size=14)
    f.arrow(480, 206, 600, 122, tone='bad')
    f.text(560, 180, '대신 읽어 와요', 14, 'bad')
    f.note('Pod의 로그에 찍으면 당직이 봐요. 로그 권한은 있으니까요.', 246); return f

@figure('if-53-1_비밀이_지나가는_네_곳')
def f():
    return steps('곳마다 새는 모양이 달라요', ('지나가는 곳', '이렇게 새요', '막는 법'), [
        ('적는 곳', 'Git에 올리면 지워도 기록에 남아요', '이름만 적기', 'bad'), ('두는 곳', 'etcd와 그 백업을 얻으면 다 읽어요', '저장할 때 잠금', 'main'),
        ('건네는 길', '환경 변수, 빌드 인자, 로그에 딸려 가요', '파일로 건넴', 'now'), ('쓰는 동안', '샌 줄 모른 채 몇 년을 살아요', '바꾸는 연습', 'good')],
        '네 곳을 다 막아야 하나가 돼요.', '적는 곳, 두는 곳, 건네는 길, 쓰는 동안마다 새는 모양과 막는 법', widths=(120, 370, 134))

@figure('if-53-2_새_값이_퍼지는_데_걸린_시간')
def f():
    R = {r[0]: r[1] for r in cut('scripts/53-external', 0, 20) if len(r) == 2}; a, b = num(R['쿠버네티스 Secret']), num(R['Pod 안의 파일'])
    return hbars('창고에서 바꿔도 앱에 닿기까지 한참이에요', [('창고', 0, 'main', '0초'), ('Secret', a, 'main', f'{a:g}초'), ('Pod 안의 파일', b, 'now', f'{b:g}초'), ('환경 변수', b * 1.35, 'bad', '다시 켤 때까지 옛 값')],
        f'창고 0초, Secret {a:g}초, 파일 {b:g}초, 환경 변수는 안 바뀌는 막대', note='Secret까지는 10초마다 묻게 했어요. 파일은 노드가 1분쯤마다 맞춰요.', left=140, right=170)

@figure('if-54-1_벽_다섯_개')
def f():
    f = Figure('벽마다 막는 것이 달라요', 372, '권한, Pod의 등급, 길, 몫, 데이터의 벽이 바깥에서 안으로 겹친 그림')
    for i, (t, s, tone) in enumerate((('권한', '남의 배포를 못 고쳐요', 'rest'), ('Pod의 등급', '노드로 못 새요', 'main'), ('길', '갈 일 없는 곳에 못 가요', 'main'), ('몫', '자리를 다 못 가져가요', 'now'), ('데이터의 줄', '남의 지역을 못 봐요', 'good'))):
        y = 62 + i * 50; x = 24 + i * 26; f.box(x, y, 672 - 2 * (x - 24), 42, f'{t}: {s}', tone=tone, size=15)
    f.note('네임스페이스는 이 벽들을 거는 못이에요. 못만으로는 안 막아요.', 322); return f

@figure('if-54-2_필요한_길만_남겨요')
def f():
    f = Figure('두 길만 열고 나머지는 답 없이 버려요', 318, 'api에서 db와 DNS로 가는 길만 열리고 web과 옆 네임스페이스에서 db로 가는 길은 막힌 그림')
    f.box(24, 76, 130, 48, 'api', tone='main', size=15); f.box(24, 146, 130, 48, 'web', tone='rest', size=15); f.box(24, 216, 130, 48, '옆 네임스페이스', tone='rest', size=14)
    f.box(566, 146, 130, 48, 'db', '5432', 'shared', size=15); f.box(566, 76, 130, 48, 'DNS', '이름 묻기', 'shared', size=15)
    f.arrow(154, 90, 566, 90, '이름은 물어도 돼요', tone='good'); f.arrow(154, 114, 566, 158, '', tone='good'); f.text(420, 134, '가요', 14, 'good', True)
    f.arrow(154, 176, 566, 176, '', tone='bad', dashed=True); f.arrow(154, 240, 566, 190, '', tone='bad', dashed=True); f.text(250, 168, '막힘', 14, 'bad', True); f.text(250, 252, '막힘', 14, 'bad', True)
    f.note('보내는 쪽과 받는 쪽을 둘 다 열어야 가요.', 272); return f

@figure('if-54-3_연결에_남은_지역')
def f():
    f = Figure('연결은 앞 사람이 적은 것을 기억해요', 306, 'set으로 적으면 돌려받은 연결에 A가 남아 다음 요청이 A의 자료를 보고 set local이면 빈 채로 돌아오는 그림')
    for j, (w, mid, last, tone) in enumerate((('set', '연결에 A가 남아 있어요', 'A 2줄을 봐요', 'bad'), ('set local', '끝나며 지워졌어요', '0줄을 받아요', 'good'))):
        y = 74 + j * 86; f.text(24, y + 32, w, 15, 'plain', True)
        for i, (t, to) in enumerate((('A의 요청', 'main'), (mid, tone), (f'다음 요청: {last}', tone))):
            x = 116 + (0, 146, 372)[i]; ww = (110, 190, 208)[i]; f.box(x, y, ww, 52, t, tone=to, size=14)
            if i < 2: f.arrow(x + ww, y + 26, x + ww + 36, y + 26, tone='rest')
    f.note('다음 요청은 지역 적기를 빼먹었어요. 틀릴 거면 막힌 쪽으로 틀려야 해요.', 246); return f

@figure('if-55-1_되살리기까지가_백업')
def f():
    return flow('백업은 네 걸음이고, 대부분 첫 걸음에서 멈춰요', [('뜨기', '파일이 생겨요', 'rest'), ('되살리기', '다른 곳에', 'main'), ('세고 맞대기', '바깥 기록과', 'main'), ('다시 열기', '확실한 것부터', 'good')],
        '뜨기, 되살리기, 세고 맞대기, 다시 열기의 네 걸음', note='"백업 성공"은 첫 걸음의 말이에요.')

@figure('if-55-2_무엇이_어디까지_돌아오나')
def f():
    R = cut('scripts/55-pitr', 1, 5); f = Figure('실수를 되돌린 것은 시점 복구뿐이에요', 356, '1번부터 1650번까지의 대여 가운데 방법마다 돌아온 구간을 그린 막대')
    px = lambda n: 176 + n / 1650 * 500
    f.text(px(500), 66, '새벽까지 1,000건', 13, 'rest', False, 'middle'); f.text(px(1300), 66, '그 뒤 600건', 13, 'rest', False, 'middle'); f.text(px(1625), 66, '50건', 13, 'rest', False, 'middle')
    for i, (r, n) in enumerate(zip(R, ('사고 난 DB', '복제본', '논리 백업', '시점 복구'))):
        y = 78 + i * 52; a, b = num(r[1]), num(r[2]); f.text(24, y + 24, n, 15, 'plain', True)
        f.box(px(0), y, 500, 36, '', tone='rest')
        if a: f.box(px(0), y, px(a) - px(0), 36, f'{a:,.0f}건', tone='good' if a == 1600 else 'now', size=14)
        if b: f.box(px(1600), y, px(1650) - px(1600), 36, '', tone='main')
    f.line(px(1600), 72, px(1600), 286, 'bad', width=3); f.text(px(1600) - 8, 302, '여기서 잘못 지웠어요', 14, 'bad', True, 'end')
    f.note('빨간 줄 뒤의 50건은 사고 난 DB에서 옮겨 담아요.', 310); return f

@figure('if-55-3_되돌리기_셋')
def f():
    return steps('셋은 서로 다른 것을 되돌려요', ('되돌리기', '돌아오는 것', '그대로 남는 것'), [
        ('트래픽', '새 요청이 가는 곳', '이미 한 반납과 지급', 'main'), ('앱과 설정', '앞으로 돌 코드', '바뀐 DB, 열린 자물쇠', 'now'), ('DB의 시점', '그때의 저장된 상태', '그 뒤에 나간 돈과 명령', 'bad')],
        'DB를 되돌리면 바깥과 어긋나요. 맞댄 뒤에 열어요.', '트래픽, 앱, DB 되돌리기가 저마다 돌려놓는 것과 남는 것', widths=(120, 250, 254))

@figure('if-55-4_잃은_구간과_멈춘_시간')
def f():
    f = Figure('시각 넷이 두 가지를 말해요', 256, '10시 2분, 5분, 12분, 18분의 네 시각 사이에 잃은 3분과 멈춘 13분을 그린 시간표')
    px = lambda m: 60 + (m - 2) * 37.5
    for m, t, tone in ((2, '마지막 기록', 'good'), (5, '사고', 'bad'), (12, '서버 켜짐', 'now'), (18, '업무 시작', 'good')):
        f.line(px(m), 82, px(m), 176, tone, width=2); f.text(px(m), 60, f'10:{m:02d}', 15, tone, True, 'middle'); f.text(px(m), 77, t, 13, 'plain', False, 'middle')
    f.box(px(2), 92, px(5) - px(2), 34, '3분 잃음', tone='bad', size=14); f.box(px(5), 92, px(18) - px(5), 34, '13분 멈춤 (RTO와 견줄 것)', tone='now', size=14)
    f.box(px(12), 136, px(18) - px(12), 34, '6분은 맞대기', tone='main', size=14)
    f.note('서버만 켜진 7분을 RTO로 적으면 6분을 숨기는 거예요.', 196); return f

