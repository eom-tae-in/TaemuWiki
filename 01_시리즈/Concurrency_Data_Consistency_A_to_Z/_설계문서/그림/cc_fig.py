"""동시성 교재 그림의 공통 모양이에요. 색과 글자 크기는 위키의 wiki_figure.py를 그대로 써요.

    cd 01_시리즈/Concurrency_Data_Consistency_A_to_Z
    python3 _설계문서/그림/part1.py             # 1부의 그림을 모두 다시 만들어요
    python3 _설계문서/그림/part1.py cc-00-1     # 이름이 맞는 그림만 만들어요

이 책의 대표 그림은 race()예요. 위아래로 두 요청을 놓고 가운데에 함께 쓰는 값을 두어, 시간이 왼쪽에서 오른쪽으로 흘러요.
값은 본문과 _실습/기록/의 실행 결과에서 옮겨 적어요.
"""
import sys
from pathlib import Path

HERE = Path(__file__).resolve()
ROOT = HERE.parents[2]
for _p in [*(p / '99_가이드' / '도구' for p in HERE.parents), Path('/mnt/project-files/writing-rules/도구')]:
    if (_p / 'wiki_figure.py').exists():
        sys.path.insert(0, str(_p)); break
from wiki_figure import Figure as _Figure, TONES, text_width  # noqa: E402

class Figure(_Figure):
    def note(self, text='', y=None):
        """그림만 보면 잘못 읽을 수 있을 때만 적어요. 비워 두면 그 자리만큼 그림을 줄여요."""
        if text: return super().note(text, y)
        self.h = (self.h - 60 if y is None else y) + 8

NUM = [str(i) for i in range(1, 13)]

def figure(name):
    """@figure('cc-00-1_이름')을 붙인 함수는 Figure를 돌려주고, 이름이 고른 것과 맞으면 저장돼요."""
    def wrap(make):
        want = sys.argv[1:]
        if not want or any(name.startswith(w) for w in want):
            make().save(ROOT / 'assets' / f'{name}.svg'); print('그림', name)
        return make
    return wrap

# ---- 시간표 ----
def lane(name, *steps, sub=''):
    """일하는 쪽 한 줄. step은 (칸, 글, 작은 글, 색, 방향, 칸 수). 색이 None이면 기다림(빗금).
    방향은 'r'(가운데 값에서 읽음), 'w'(가운데 값에 씀), 'x'(쓰려다 거절됨), ''(없음)."""
    return ('lane', name, steps, sub)

def state(name, *parts, sub=''):
    """함께 쓰는 값 한 줄. part는 (처음 칸, 끝 칸, 글, 색)."""
    return ('state', name, parts, sub)

def race(title, rows, slots, desc, note='', left=112, times=None, head='', box_h=50, gap=28, now=None, legend='', refused='0행'):
    """두 요청의 시간표. rows는 lane()과 state()를 위에서 아래로 놓은 목록이에요. now는 '처음 틀린' 칸 번호예요."""
    sw = (696 - left) / slots
    top = 58 + (22 if head else 0) - (24 if times and not any(times) else 0)
    ys, y = [], top + 34
    for i, r in enumerate(rows):
        h = box_h if r[0] == 'lane' else 32
        ys.append((y, h)); y += h + gap
    height = y - gap + 24 + (24 if legend else 0) + 60
    f = Figure(title, height, desc)
    if head: f.text(24, 62, head, 14, 'rest')
    x = lambda s: left + s * sw
    bottom = ys[-1][0] + ys[-1][1]
    if now is not None:
        up = 14 if times and not any(times) else 2             # 칸 이름이 없으면 제목에 닿지 않게 내려요
        f.shapes.append(f'<rect x="{x(now) + 1:g}" y="{top + up:g}" width="{sw - 2:g}" height="{bottom - top + 8 - up:g}" rx="8" fill="#FFF3BF" opacity=".65"/>')
    for s in range(slots):
        label = times[s] if times else NUM[s]
        if label: f.text(x(s) + sw / 2, top + 22, label, 14, 'now' if s == now else 'rest', True, 'middle', room=sw)
    for (kind, name, items, sub), (y, h) in zip(rows, ys):
        f.text(24, y + h / 2 + (5 if not sub else -2), name, 14, 'shared' if kind == 'state' else 'plain', True, room=left - 28)
        if sub: f.text(24, y + h / 2 + 16, sub, 13, 'rest', room=left - 28)
        if kind == 'lane': f.line(left, y + h / 2, 696, y + h / 2, 'plain', width=1.5)
    for i, ((kind, name, items, sub), (y, h)) in enumerate(zip(rows, ys)):
        if kind == 'state':
            for a, b, text, tone in items: f.box(x(a) + 2, y, (b - a) * sw - 4, h, text, tone=tone, size=14)
            continue
        for st in items:
            slot, text, small, tone, way, span = (list(st) + ['', 'main', '', 1][len(st) - 2:])[:6]
            bx, bw = x(slot) + 4, sw * span - 8
            if tone is None:
                f.shapes.append(f'<rect x="{bx:g}" y="{y:g}" width="{bw:g}" height="{h:g}" rx="8" fill="#FFFFFF"/>')
                f.empty(bx, y + 6, bw, h - 12, text)
            else: f.box(bx, y, bw, h, text, sub=small, tone=tone, size=14)
            if not way: continue
            target = i + 1 if i + 1 < len(rows) and rows[i + 1][0] == 'state' else i - 1
            if way[-1] == '^': way, target = way[:-1], i - 1
            ty, th = ys[target]
            cx = bx + bw / 2
            edge, far = (y + h, ty) if target > i else (y, ty + th)
            if way == 'r': f.arrow(cx, far, cx, edge, tone=tone or 'rest')
            else:
                f.arrow(cx, edge, cx, far, tone=tone or 'rest', dashed=way == 'x')
                if way == 'x':
                    my = (edge + far) / 2
                    f.text(cx + 8, my + 5, '✕ ' + refused, 13, 'bad', True)
    if legend: f.text(24, bottom + 30, legend, 13, 'rest')
    f.note(note)
    return f

# ---- 표, 객체, 막대 ----
def table(f, x, y, cols, rows, name='', tone='rest', tones=None, h=30, head=True, size=14):
    """DB의 표. cols는 (열 이름, 너비), 값이 None이면 빗금 친 빈 칸이에요. tones는 {줄: 색} 또는 {(줄, 칸): 색}.
    돌려주는 것은 줄 번호를 넣으면 그 줄의 가운데 y를 주는 함수예요(-1이면 표의 맨 아래)."""
    tones = tones or {}
    if name: f.text(x, y - 8, name, 14, tone, True)
    top = y
    if head:
        at = x
        for label, w in cols:
            f.shapes.append(f'<rect x="{at:g}" y="{y:g}" width="{w:g}" height="26" fill="#F1F3F5" stroke="#CED4DA"/>')
            f.text(at + 9, y + 18, label, 13, 'rest', True, room=w - 12); at += w
        top = y + 26
    for r, row in enumerate(rows):
        at, yy = x, top + r * h
        for c, ((_, w), value) in enumerate(zip(cols, row)):
            t = tones.get((r, c), tones.get(r, 'plain'))
            line, fill, _ink = TONES[t]
            if value is None:
                f.shapes.append(f'<rect x="{at:g}" y="{yy:g}" width="{w:g}" height="{h:g}" fill="url(#hatch)" stroke="#CED4DA"/>')
            else:
                f.shapes.append(f'<rect x="{at:g}" y="{yy:g}" width="{w:g}" height="{h:g}" fill="{fill}" stroke="{line if t != "plain" else "#CED4DA"}"/>')
                f.text(at + 9, yy + h / 2 + 5, str(value), size, t, t != 'plain', room=w - 12)
            at += w
    return lambda r: top + len(rows) * h if r == -1 else top + r * h + h / 2

def obj(f, x, y, w, name, lines, tone='main', dashed=False, h=None):
    """자바 객체. 윗줄은 이름, 아래는 필드 = 값. 줄은 글자 또는 (글자, 색)이에요. 맨 아래 y를 돌려줘요."""
    line, fill, _ = TONES[tone]
    h = h or 34 + 24 * len(lines) + 6
    dash = ' stroke-dasharray="5 4"' if dashed else ''
    f.shapes.append(f'<rect x="{x:g}" y="{y:g}" width="{w:g}" height="{h:g}" rx="10" fill="#FFFFFF" stroke="{line}" stroke-width="1.5"{dash}/>')
    f.shapes.append(f'<path d="M{x:g} {y + 30:g}V{y + 10:g}Q{x:g} {y:g} {x + 10:g} {y:g}H{x + w - 10:g}Q{x + w:g} {y:g} {x + w:g} {y + 10:g}V{y + 30:g}Z" fill="{fill}" stroke="{line}" stroke-width="1.5"{dash}/>')
    f.text(x + 11, y + 21, name, 14, tone, True, room=w - 18)
    for i, l in enumerate(lines):
        t, c = l if isinstance(l, tuple) else (l, 'plain')
        f.text(x + 11, y + 51 + 24 * i, t, 14, c, c != 'plain', room=w - 18)
    return y + h

def bar(f, x1, x2, y, text='', tone='main', h=30, size=14):
    """시간표 막대. x1에서 x2까지 그 일을 해요. tone이 None이면 기다리는 시간(빗금)이에요."""
    if tone is None: f.empty(x1, y, x2 - x1, h, text)
    else: f.box(x1, y, x2 - x1, h, text, tone=tone, size=size)

def mark(f, x, y, ok, text='', size=14, anchor='start'):
    """✓와 ✕. 색을 못 봐도 구분돼요."""
    f.text(x, y, ('✓ ' if ok else '✕ ') + text, size, 'good' if ok else 'bad', True, anchor)

def pairs(title, heads, rows, desc, note='', widths=(146, 336, 142)):
    """'한 일 → 코드나 SQL → 결과'를 줄마다 짝지은 그림. row는 (한 일, 코드, 결과, 색, 덧붙임 dict)이고 높이는 알아서 정해요."""
    def height(r):
        extra = r[4] if len(r) > 4 else {}
        return max(54, 20 + 20 * (len(r[1].split('\n')) + bool(extra.get('miss'))), 16 + 21 * len(r[2].split('\n')))
    f = Figure(title, 78 + sum(height(r) + 12 for r in rows) + 4 + 56, desc)
    a, c, r_ = widths; gap = (720 - 48 - a - c - r_) / 2
    for x, t in zip((24, 24 + a + gap, 24 + a + c + gap * 2), heads): f.text(x, 68, t, 13, 'rest')
    y = 78
    for r in rows: y = f.pair(y, '', r[0], r[1], r[2], r[3] if len(r) > 3 else 'good', widths=widths, **(r[4] if len(r) > 4 else {}))
    f.note(note, y + 4)
    return f

def history(f, x0, x1, y, span, ops, label_w=0, h=30):
    """실행 기록. ops는 (이름, 시작, 끝, 글, 색, 점의 자리 또는 None). 점은 효과가 난 순간이에요. 돌려주는 것은 맨 아래 y."""
    k = (x1 - x0) / span
    for i, (name, a, b, text, tone, dot) in enumerate(ops):
        yy = y + i * (h + 12)
        if name: f.text(x0 - label_w, yy + h / 2 + 5, name, 14, 'plain', True)
        f.box(x0 + a * k, yy, (b - a) * k, h, text, tone=tone, size=14)
        if dot is not None:
            cx = x0 + dot * k
            f.shapes.append(f'<path d="M{cx:g} {yy - 4:g}V{yy + h + 4:g}" stroke="#F59F00" stroke-width="3"/><circle cx="{cx:g}" cy="{yy + h + 4:g}" r="5" fill="#F59F00"/>')
    return y + len(ops) * (h + 12) - 12

def record(name):
    """_실습/기록/에서 실행 결과를 읽어요. 그림의 숫자를 손으로 옮기지 않으려고 써요."""
    return (ROOT / '_실습' / '기록' / (name + '.txt')).read_text(encoding='utf-8').rstrip('\n')
