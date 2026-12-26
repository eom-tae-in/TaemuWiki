"""5부(16~19장)의 그림. 값은 _실습/기록의 16-aws, 17-*, 18-*, 19-*와 models/aws_*에서 옮겼어요."""
import re
from if_fig import *
rows = lambda n, a, b: [re.split(r'\s{2,}', r.strip()) for r in log(n).splitlines()[a:b]]

@figure('if-p5_이번_부에서_다룰_곳')
def f():
    f = Figure('이번 부는 빌린 컴퓨터에 길과 저장소를 놓아요', 214, '이름과 문지기, 앱을 놓을 영역, 들어오고 나가는 길, 저장소를 차례로 다루는 그림')
    for i, (t, s) in enumerate((('이름과 문지기', '18장'), ('앱을 놓을 곳', '16장'), ('저장소', '19장'))):
        x = 24 + i * 236; f.box(x, 66, 200, 58, t, sub=s, tone='main', size=14)
        if i < 2: f.arrow(x + 200, 95, x + 236, 95, tone='main')
    f.box(24, 138, 672, 40, '사이를 잇는 길과 문 (17장)', tone='now', size=14); return f

# ---- 16장 ----
@figure('if-16-1_영역_둘에_걸친_세_겹')
def f():
    f = Figure('영역마다 같은 세 겹을 놓아요', 336, '서울 리전 안의 두 가용 영역에 공개, 사설, 데이터 서브넷을 하나씩 놓고 앞문, 앱, 데이터베이스를 겹마다 둔 배치도')
    for i, z in enumerate(('가용 영역 a', '가용 영역 c')):
        x = 118 + i * 294; f.panel(x, 58, 284, 214, z, 'rest')
        for j, (t, tone) in enumerate((('ALB, NAT', 'main'), ('앱 3개', 'good'), ('DB 원본' if i == 0 else 'DB 대기', 'shared'))):
            f.box(x + 14, 90 + j * 58, 256, 48, t, ('10.20.0.0/24', '10.20.16.0/20', '10.20.240.0/24')[j] if i == 0 else ('10.20.1.0/24', '10.20.32.0/20', '10.20.241.0/24')[j], tone, size=14, dashed=(i == 1 and j == 2))
    for j, t in enumerate(('공개', '사설', '데이터')): f.text(24, 119 + j * 58, t, 14, 'plain', True)
    f.note('한쪽이 꺼져도 다른 쪽에 세 겹이 모두 있어요.', 284); return f

Z = rows('models/aws_zones', 2, 6)
@figure('if-16-2_하나를_잃어도_버티는_수')
def f():
    f = Figure('영역 하나가 꺼진 뒤 몇 개가 남나 (필요한 것 6개)', 268, '두 영역에 세 개씩 두면 셋만 남아 모자라고, 두 영역에 여섯 개씩이나 세 영역에 세 개씩 두면 여섯 개가 남는 비교')
    for r, (n, zs, each, tone, end) in enumerate((('2곳에 3개씩', 2, 3, 'bad', '3개. 모자라요'), ('2곳에 6개씩', 2, 6, 'good', '6개. 모두 12개를 켜요'), ('3곳에 3개씩', 3, 3, 'good', '6개. 모두 9개를 켜요'))):
        y = 66 + r * 50; f.text(24, y + 21, n, 14, 'plain', True); x = 130
        for z in range(zs):
            for k in range(each): f.box(x, y, 24, 30, '', tone='rest' if z == 0 else tone, dashed=z == 0); x += 28
            x += 10
        f.text(500, y + 21, end, 14, tone, True)
    f.note('회색 점선이 꺼진 영역이에요. 영역이 많을수록 노는 몫이 줄어요.', 216); return f

@figure('if-16-3_누가_무엇을_책임지나')
def f():
    A, M = ('AWS', 'rest'), ('나', 'main')
    return matrix('관리형을 써도 끝까지 남는 내 몫', '할 일', ['EC2에 DB', 'RDS', 'S3'],
        [('건물, 전기, 장비', [A, A, A]), ('운영체제 패치', [M, A, A]), ('백업 켜고 연습하기', [M, M, M]), ('권한과 공개 범위', [M, M, M]), ('데이터의 내용', [M, M, M])],
        '아래 세 줄은 무엇을 골라도 내 일이에요.', 'EC2, RDS, S3에서 건물과 장비는 언제나 AWS가, 운영체제는 EC2만 내가, 백업과 권한과 데이터는 언제나 내가 책임지는 표', first=200, h=38)

# ---- 17장 ----
@figure('if-17-1_들어오는_길과_나가는_길')
def f():
    f = Figure('들어오는 길은 ALB로, 나가는 길은 NAT로', 330, '인터넷에서 IGW를 지나 공개 서브넷의 ALB와 사설 서브넷의 앱으로 들어오고, 앱에서 공개 서브넷의 NAT와 IGW를 지나 인터넷으로 나가는 두 길')
    f.box(24, 120, 96, 60, '인터넷', '', 'rest', size=14); f.box(156, 120, 70, 60, 'IGW', '', 'rest', size=14)
    f.panel(262, 58, 184, 208, '공개 서브넷', 'main'); f.panel(482, 58, 214, 208, '사설과 데이터', 'good')
    f.box(280, 92, 148, 50, 'ALB', '공인 주소', 'main', size=14); f.box(280, 196, 148, 50, 'NAT', '공인 주소', 'now', size=14)
    f.box(500, 92, 178, 50, '앱', '사설 주소만', 'good', size=14); f.box(500, 196, 178, 50, 'DB', '바깥 길 없음', 'shared', size=14)
    f.arrow(120, 134, 156, 134, tone='main'); f.arrow(226, 134, 280, 120, tone='main'); f.arrow(428, 110, 500, 110, tone='main')
    f.arrow(500, 134, 428, 210, tone='now', dashed=True); f.arrow(280, 214, 226, 170, tone='now', dashed=True); f.arrow(156, 168, 120, 168, tone='now', dashed=True); f.arrow(589, 142, 589, 196, tone='good')
    f.note('파란 선은 이용자가 들어오는 길, 점선은 앱이 먼저 건 길이에요.', 278); return f

@figure('if-17-2_나가는_것은_되고_먼저_들어오는_것은_안_돼요')
def f():
    f = Figure('NAT는 자기가 적어 둔 연결의 답만 들여보내요', 250, '앱이 먼저 건 연결은 NAT가 주소를 바꿔 적어 답까지 돌아오고, 바깥이 먼저 건 연결은 적어 둔 것이 없어 NAT에서 끝나는 비교')
    for r, (n, tone, a, b) in enumerate((('앱이 먼저', 'good', '10.20.16.10', '198.51.100.7'), ('밖이 먼저', 'bad', '', ''))):
        y = 66 + r * 68; f.text(24, y + 29, n, 14, 'plain', True)
        f.box(116, y, 130, 48, '앱', '10.20.16.10', 'good' if r == 0 else 'rest', size=14); f.box(330, y, 130, 48, 'NAT', '적어 둠' if r == 0 else '적은 것 없음', 'now' if r == 0 else 'bad', size=14); f.box(544, y, 152, 48, '바깥 서버', '198.51.100.99', 'rest', size=14)
        if r == 0: f.arrow(246, y + 16, 330, y + 16, tone='good'); f.arrow(460, y + 16, 544, y + 16, tone='good'); f.arrow(544, y + 34, 460, y + 34, tone='good', dashed=True); f.arrow(330, y + 34, 246, y + 34, tone='good', dashed=True)
        else: f.arrow(544, y + 24, 460, y + 24, tone='bad'); f.text(288, y + 29, '✕', 16, 'bad', True, 'middle')
    f.note('바깥 서버가 본 손님은 NAT의 주소 198.51.100.7이에요.', 198); return f

C = [(r[0], float(r[1])) for r in rows('models/aws_cost', 2, 10)]
@figure('if-17-3_한_달_요금은_어디서_나오나')
def f():
    return hbars('이 책의 설계, 한 달 요금 (달러)', [(n.split(' (')[0], round(v), 'now' if 'NAT' in n else 'main') for n, v in sorted(C, key=lambda c: -c[1]) if v],
        '데이터베이스가 가장 크고 앱 서버와 NAT, 인터넷으로 나간 값이 뒤를 잇는 막대', 'NAT는 요청이 없어도 켜 둔 값이 나가요.', left=170)

# ---- 18장 ----
@figure('if-18-1_이름에서_앱까지')
def f():
    f = Figure('이용자의 요청이 앱에 닿기까지', 246, '이름, 리스너, 규칙, 대상 그룹, 앱을 차례로 지나고 자리마다 틀렸을 때 보이는 것이 다른 그림')
    for i, (t, s, e) in enumerate((('이름', 'Route 53', '못 찾음'), ('리스너', '443, 인증서', '인증서 경고'), ('규칙', '주소로 고름', '404'), ('대상 그룹', '건강한 명단', '503'), ('앱', '8080', '502, 504'))):
        x = 24 + i * 138; f.box(x, 70, 112, 58, t, sub=s, tone='main' if i < 4 else 'good', size=14)
        if i < 4: f.arrow(x + 112, 99, x + 138, 99, tone='main')
        f.text(x + 56, 160, e, 14, 'bad', True, 'middle')
    f.text(24, 186, '', 13); f.note('아래 빨간 글은 그 자리가 틀렸을 때 이용자가 보는 것이에요.', 194); return f

T = rows('scripts/18-target', 1, 5)
@figure('if-18-2_빼고_끄면_0이에요')
def f():
    return hbars('놓친 요청 (14초 동안 280번 가운데)', [(r[0], int(r[1].split(' /')[0]), 'bad' if i < 2 else 'good') for i, r in enumerate(T)],
        '갑자기 꺼지거나 앱만 얌전히 끄면 수십 번을 놓치고, 명단에서 먼저 빼거나 준비 검사를 내리고 끄면 하나도 놓치지 않는 막대', '앱이 얌전히 끝나도 문지기가 모르면 놓쳐요.', unit='번', left=230)

# ---- 19장 ----
@figure('if-19-1_사라지는_것과_되돌리는_것')
def f():
    return matrix('무엇이 데이터를 없애나', '저장소', ['서버를 지움', '영역이 꺼짐', '실수로 지움'],
        [('인스턴스 스토어', [X('✕ 사라짐'), X('✕ 사라짐'), X('✕ 사라짐')]), ('EBS (남기게 설정)', [G('✓ 남음'), X('✕ 못 씀'), X('✕ 사라짐')]), ('RDS Multi-AZ', [G('✓ 남음'), G('✓ 이어받음'), X('✕ 함께 지워짐')]), ('RDS + 시점 복구', [G('✓ 남음'), G('✓ 이어받음'), G('✓ 되돌림')]), ('S3 + 버전 관리', [G('✓ 남음'), G('✓ 남음'), G('✓ 되돌림')])],
        '마지막 칸을 채우는 것은 복제가 아니라 백업과 옛 버전이에요.', '인스턴스 스토어는 셋 모두에 사라지고, 복제는 영역 고장만 막고, 실수로 지운 것은 시점 복구와 버전 관리만 되돌리는 표', first=190, h=38)

@figure('if-19-2_복제는_지우는_것까지_따라_해요')
def f():
    return race('같은 순간, 세 곳의 줄 수', [
        state('원본', (0, 2, '1,000', 'shared'), (2, 6, '900 (실수로 100줄 지움)', 'bad')),
        state('대기 (복제)', (0, 2, '1,000', 'shared'), (2, 6, '900. 그대로 따라 해요', 'bad')),
        state('백업', (0, 6, '지우기 전 1,000줄의 기록', 'good'))],
        6, '되돌릴 때는 복제본이 아니라 백업으로 새 DB를 만들어요.', '원본에서 줄을 지우면 대기도 곧바로 900줄이 되고 백업에만 지우기 전의 기록이 남는 시간표', times=['', '', '지운 순간', '', '', ''], left=112)
