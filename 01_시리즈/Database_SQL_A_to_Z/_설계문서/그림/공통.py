"""이 교재의 그림을 그리는 도우미예요. 위키의 99_가이드/도구/wiki_figure.py 위에 표와 시간표를 얹었어요.

    python3 _설계문서/그림/그림_26장.py        # 26장의 그림을 모두 다시 그려요 (본문/assets/에 저장)
    python3 _설계문서/그림/모두.py             # 모든 장의 그림을 다시 그려요

그림 속 값은 본문의 실행 결과(_실습/results/)와 같아야 해요. 값이 바뀌면 여기를 고치고 다시 그려요.
"""
import pathlib, sys
HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[1]
for d in [p / '99_가이드' / '도구' for p in HERE.parents] + [pathlib.Path('/mnt/project-files/writing-rules/도구')]:
    if (d / 'wiki_figure.py').exists(): sys.path.insert(0, str(d)); break
else: sys.exit('99_가이드/도구/wiki_figure.py를 찾지 못했어요')
from wiki_figure import Figure, TONES, text_width
def 값(name, pattern, n=1):
    """실행 결과 파일에서 숫자를 읽어요. 결과를 다시 만들면 그림도 따라 바뀌게요"""
    import re
    return re.search(pattern, (ROOT / '_실습' / 'results' / name).read_text())[n]
def 결과(key, eng='mysql', n=-1):
    """본문 SQL의 저장된 결과. 줄 목록을 돌려줘요. 결과가 여럿이면 n번째(기본은 마지막)"""
    import json
    rs = json.loads((ROOT / '_실습/results' / f'{key.split("-")[0]}.{eng}.json').read_text())['results'][key]
    return [r for r in rs if r['kind'] == 'rows'][n]['rows']
def 글(key, eng='mysql'):
    """본문 SQL이 돌려준 오류와 알림을 모두 이어 붙인 글"""
    import json
    rs = json.loads((ROOT / '_실습/results' / f'{key.split("-")[0]}.{eng}.json').read_text())['results'][key]
    return '\n'.join(r['text'] for r in rs if 'text' in r)
def 세션(key, eng='mysql'):
    """두 세션 대본의 결과. 순서대로 (세션, SQL, 결과의 마지막 줄)"""
    import json
    st = json.loads((ROOT / '_실습/results' / f'session_{key}.{eng}.json').read_text())['steps']
    return [(x['s'], x['sql'], x['result'].split('<br>')[-1].strip('*')) for x in st]
OUT = ROOT / '본문' / 'assets'

class Fig(Figure):
    def save(self, name):
        p = super().save(next((ROOT / d / 'assets' for k, d in (('DB-연습', '연습문제'), ('DB-면접', '참고'), ('DB-참고', '참고'), ('DB-00_세', '.'), ('DB-00_실습', '_실습')) if name.startswith(k)), OUT) / f'{name}.svg'); print('그림', p.name); return p
    def head(self, x, y, text, sub='', tone='plain'):
        """소제목 한 줄과 작은 설명"""
        self.text(x, y, text, 15, tone, True)
        if sub: self.text(x, y + 19, sub, 13, 'rest')
    def row(self, x, y, widths, cells, tone='plain', h=28, bold=False, size=14, ends=()):
        """표의 한 줄. ends에 든 칸은 오른쪽 맞춤이에요"""
        line, fill, _ = TONES[tone]
        self.shapes.append(f'<rect x="{x:g}" y="{y:g}" width="{sum(widths):g}" height="{h:g}" rx="5" fill="{fill}" stroke="{line}" stroke-width="1.3"/>')
        at = x
        for i, (w, c) in enumerate(zip(widths, cells)):
            if c != '':
                if i in ends: self.text(at + w - 8, y + h / 2 + size * .36, c, size, tone, bold, 'end', room=w - 10)
                else: self.text(at + 9, y + h / 2 + size * .36, c, size, tone, bold, room=w - 11)
            at += w
    def table(self, x, y, widths, header, rows, tones=(), h=28, gap=4, ends=(), size=14):
        """머리글과 줄들. tones는 줄마다의 색(없으면 흰색). 다 그린 뒤의 y를 돌려줘요"""
        if header:
            at = x
            for i, (w, c) in enumerate(zip(widths, header)):
                if c: self.text(at + (w - 8 if i in ends else 9), y + 14, c, 13, 'rest', anchor='end' if i in ends else 'start')
                at += w
            y += 20
        for i, r in enumerate(rows):
            self.row(x, y, widths, r, tones[i] if i < len(tones) and tones[i] else 'plain', h, size=size, ends=ends); y += h + gap
        return y
    def bar(self, x, y, w, h, text='', tone='main', size=14, wait=False):
        """시간표나 크기 막대. wait면 빗금(기다림)"""
        if wait: return self.empty(x, y, w, h, text)
        line, fill, _ = TONES[tone]
        self.shapes.append(f'<rect x="{x:g}" y="{y:g}" width="{w:g}" height="{h:g}" rx="5" fill="{fill}" stroke="{line}" stroke-width="1.5"/>')
        if text: self.text(x + w / 2, y + h / 2 + size * .36, text, size, tone, True, 'middle', room=w - 6)
    def foot(self, x1, x2, y, left='1', right='0n', text='', tone='plain'):
        """관계선과 까마귀발. 끝 모양은 '1' 꼭 하나, '01' 없거나 하나, '0n' 없거나 여럿, '1n' 하나 이상"""
        c = '#1f2430' if tone == 'plain' else TONES[tone][0]
        L = lambda a, b, p, q: self.shapes.append(f'<line x1="{a:g}" y1="{b:g}" x2="{p:g}" y2="{q:g}" stroke="{c}" stroke-width="1.7"/>')
        L(x1, y, x2, y)
        for x, d, k in ((x1, 1, left), (x2, -1, right)):
            if not k: continue
            if k.endswith('n'): L(x, y - 9, x + 14 * d, y); L(x, y + 9, x + 14 * d, y); far = 21
            else: L(x + 10 * d, y - 8, x + 10 * d, y + 8); far = 19
            if k[0] == '0': self.shapes.append(f'<circle cx="{x + (far + 1) * d:g}" cy="{y:g}" r="5.5" fill="#fff" stroke="{c}" stroke-width="1.7"/>')
            else: L(x + (far - 3) * d, y - 8, x + (far - 3) * d, y + 8)
        if text: self.text((x1 + x2) / 2, y - 12, text, 14, tone, anchor='middle')
    def tick(self, x, y1, y2, text='', tone='rest', below=True):
        """시간표의 세로선"""
        self.line(x, y1, x, y2, tone, dashed=True, width=1.5)
        if text: self.text(x, y2 + 16 if below else y1 - 6, text, 13, tone, anchor='middle')
    def lane(self, y, name, items, n, tone='plain', x0=104, h=40, size=14.5):
        """시간표의 한 사람. 가로를 n칸으로 나누고 items의 (몇 번째 칸부터, 몇 칸, 글, 색[, 기다림])을 놓아요"""
        self.text(24, y + h / 2 + 5, name, 15, tone, True); u = (696 - x0) / n
        for c, k, t, tn, *wait in items: self.bar(x0 + c * u + 2, y, k * u - 4, h, t, tone=tn, size=size, wait=bool(wait))
        return lambda c: x0 + c * u
    def cols(self, y, *names, widths=(146, 336, 142)):
        """짝 그림의 머리글. 한 일, 실제로 나간 SQL, 결과의 자리에 맞춰 적어요"""
        gap = (self.w - 48 - sum(widths)) / 2; x = 24
        for n, w in zip(names, widths): self.text(x + 2, y, n, 13, 'rest'); x += w + gap
    def duo(self, y, action, code, result, tone='good', sub='', miss='', widths=(146, 336, 142)):
        """번호 없는 짝 그림 한 줄(한 일 → SQL → 결과). 글에서는 번호가 아니라 '한 일'의 이름으로 불러요"""
        return self.pair(y, '', action, code, result, tone, sub, miss, widths)
    def end(self, y, text=''):
        """마지막 줄의 y에 맞춰 그림의 높이를 정해요(처음 높이는 넉넉히 900).
        text는 결론 한 줄이에요. 그림만 보면 잘못 읽을 수 있을 때만 적고, 아니면 비워요"""
        if text: self.h = y + 60; self.note(text, y=y + 4)
        else: self.h = y + 14
