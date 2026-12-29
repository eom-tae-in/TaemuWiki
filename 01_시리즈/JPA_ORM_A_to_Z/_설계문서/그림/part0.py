"""학습 로드맵의 그림이에요."""
from jpa_fig import Figure, figure

@figure('jpa-map-1_아홉_부의_지도')
def f():
    f = Figure('아홉 부는 이 순서로 이어져요', 430, '1부에서 자바 객체, 나간 SQL, 커밋된 행을 따로 보는 법을 배우고, 객체는 2부 3부 4부, SQL은 5부 6부, 커밋은 7부 8부에서 깊이 보고, 9부에서 모두 합치는 지도')
    f.box(24, 58, 672, 52, '1부. 코드 두 줄', sub='세 가지를 따로 확인해요', tone='now')
    cols = [('자바 객체', 'main', ['2부. 생명주기', '3부. 엔티티와 키', '4부. 관계']), ('나간 SQL', 'plan', ['5부. 조회 도구', '6부. 로딩, 페이지']), ('커밋된 행', 'good', ['7부. 동시성', '8부. 운영과 시험'])]
    for i, (name, tone, parts) in enumerate(cols):
        x = 24 + i * 232
        f.arrow(x + 104, 110, x + 104, 134)
        f.text(x + 104, 154, name, 15, tone, True, 'middle')
        for k, p in enumerate(parts): f.box(x, 166 + k * 52, 208, 42, p, tone=tone, size=15)
        f.arrow(x + 104, 166 + len(parts) * 52 - 8, x + 104, 344)
    f.box(24, 346, 672, 52, '9부. 돌멩이 서비스 통합 실전', sub='통계, 속도, 동시 승인, 도구 고르기', tone='now')
    f.h = 418
    return f

@figure('jpa-map-2_세_가지_길')
def f():
    f = Figure('어디서 시작할까요', 300, '처음 배우는 사람은 1부부터 4부, 20장부터 22장, 24장 순서로, 써 본 사람은 0장, 6부, 7부, 8부, 9부 순서로, 면접을 앞둔 사람은 면접 질문, 막힌 장의 첫 화면, 연습문제 순서로 읽는 그림')
    rows = [('처음 배워요', 'main', ['1부', '2부', '3부', '4부', '20~22장', '24장']), ('써 봤어요', 'plan', ['00장', '6부', '7부', '8부', '9부']), ('면접을 봐요', 'good', ['면접 질문', '막힌 장의 첫 화면', '연습문제'])]
    for r, (who, tone, steps) in enumerate(rows):
        y = 64 + r * 74
        f.text(24, y + 28, who, 15, tone, True)
        gap = 20; w = (696 - 140 - gap * (len(steps) - 1)) / len(steps)
        for k, s in enumerate(steps):
            x = 140 + k * (w + gap)
            f.box(x, y, w, 46, s, tone=tone, size=14)
            if k: f.arrow(x - gap, y + 23, x - 1, y + 23)
    f.h = 276
    return f
