"""검증 기록 노트의 그림. 색은 그 시나리오를 '어디까지 진짜로 두고' 돌렸는지예요. 근거는 카드의 '환경, 실제로 돈 것' 줄이에요."""
from te_fig import Figure, figure

LEVEL = {'계산만': ('A01 A02 A03 A04', 'rest'), 'HTTP와 장치 모형': ('B01 B02 B03 B04', 'shared'),
         '진짜 DB': ('A05 A06 C01 C02 C03 C04 C05 C06 C07 C08 C09 C10 C11 C12 D01 D03 D04 D05 E03', 'main'),
         '프로세스를 죽임': ('D02', 'good'), '만든 증거로 판정': ('E01 E02 E04 E05', 'now')}
TONE = {i: t for ids, t in LEVEL.values() for i in ids.split()}

@figure('te-vf-1_어디까지_진짜였나')
def f():
    f = Figure('절반 넘게 진짜 DB 위에서 확인했어요', 330, '시나리오 32개를 실습 A부터 E까지 줄로 놓고, 계산만, HTTP와 장치 모형, 진짜 DB, 프로세스를 죽임, 만든 증거로 판정 가운데 어디까지 확인했는지 색으로 나눈 그림')
    for r, (k, name, n) in enumerate((('A', '요금', 6), ('B', '자물쇠', 4), ('C', '대여 승인', 12), ('D', '보상', 5), ('E', '배포 판단', 5))):
        y = 60 + r * 40
        f.text(24, y + 21, name, 14, 'plain', True)
        for i in range(n): f.box(108 + i * 49, y, 45, 32, f'{k}{i + 1:02}', tone=TONE[f'{k}{i + 1:02}'], size=13)
    x = 24
    for name, (_, tone) in LEVEL.items():
        w = 20 + len(name) * 12.5
        f.box(x, 276, w, 32, name, tone=tone, size=13); x += w + 10
    return f
