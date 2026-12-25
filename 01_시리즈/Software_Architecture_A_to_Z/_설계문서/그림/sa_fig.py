"""소프트웨어 아키텍처 교재 그림의 공통 모양이에요. 색과 글자 크기는 위키의 wiki_figure.py를 그대로 써요.

    cd 01_시리즈/Software_Architecture_A_to_Z
    python3 _설계문서/그림/part1.py             # 1부의 그림을 모두 다시 만들어요
    python3 _설계문서/그림/part1.py sa-00-1     # 이름이 맞는 그림만 만들어요

이 책의 대표 그림은 둘이에요. race()는 누가 언제 무엇을 했는지를 왼쪽에서 오른쪽으로, matrix()는 조건마다 결과가 어떻게 달라지는지를 표로 그려요.
값은 본문과 _실습/기록/의 실행 결과에서 옮겨 적어요.
"""
import sys
from pathlib import Path

HERE = Path(__file__).resolve()
ROOT = HERE.parents[2]
for _p in [*(p / '99_가이드' / '도구' for p in HERE.parents), Path('/home/user/sa/tools'), Path('/mnt/project-files/writing-rules/도구')]:
    if (_p / 'wiki_figure.py').exists():
        sys.path.insert(0, str(_p)); break
from wiki_figure import Figure, TONES, text_width  # noqa: E402

NUM = '①②③④⑤⑥⑦⑧⑨⑩⑪⑫'

def figure(name):
    """@figure('sa-00-1_이름')을 붙인 함수는 Figure를 돌려주고, 이름이 고른 것과 맞으면 저장돼요."""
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

def race(title, rows, slots, note, desc, left=112, times=None, head='', box_h=50, gap=28, now=None, legend=''):
    """두 요청의 시간표. rows는 lane()과 state()를 위에서 아래로 놓은 목록이에요. now는 '처음 틀린' 칸 번호예요."""
    sw = (696 - left) / slots
    top = 58 + (22 if head else 0)
    ys, y = [], top + 34
    for i, r in enumerate(rows):
        h = box_h if r[0] == 'lane' else 32
        ys.append((y, h)); y += h + gap
    height = y - gap + 24 + (24 if legend else 0) + (60 if note else 0)
    f = Figure(title, height, desc)
    if head: f.text(24, 62, head, 14, 'rest')
    x = lambda s: left + s * sw
    bottom = ys[-1][0] + ys[-1][1]
    if now is not None:
        f.shapes.append(f'<rect x="{x(now) + 1:g}" y="{top + 2:g}" width="{sw - 2:g}" height="{bottom - top + 6:g}" rx="8" fill="#FFF3BF" opacity=".65"/>')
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
                    f.text(cx + 8, my + 5, '✕ 0행' if h else '✕', 13, 'bad', True)
    if legend: f.text(24, bottom + 30, legend, 13, 'rest')
    if note: f.note(note)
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

def pairs(title, heads, rows, note, desc, widths=(146, 336, 142)):
    """'한 일 → 코드나 SQL → 결과'를 줄마다 짝지은 그림. row는 (한 일, 코드, 결과, 색, 덧붙임 dict)이고 높이는 알아서 정해요."""
    def height(r):
        extra = r[4] if len(r) > 4 else {}
        return max(54, 20 + 20 * (len(r[1].split('\n')) + bool(extra.get('miss'))), 16 + 21 * len(r[2].split('\n')))
    f = Figure(title, 74 + sum(height(r) + 12 for r in rows) + (60 if note else 6), desc)
    a, c, r_ = widths; gap = (720 - 48 - a - c - r_) / 2
    for x, t in zip((24, 24 + a + gap, 24 + a + c + gap * 2), heads): f.text(x, 64, t, 13, 'rest')
    y = 74
    for r in rows: y = f.pair(y, '', r[0], r[1], r[2], r[3] if len(r) > 3 else 'good', widths=widths, **(r[4] if len(r) > 4 else {}))
    if note: f.note(note, y + 4)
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

# ---- 시리즈가 함께 쓰는 모양 ----
def matrix(title, corner, cols, rows, note, desc, first=190, h=42, head_h=30, top=60):
    """표 모양의 검출표. rows는 (이름, [칸...])이고 칸은 글자나 (글자, 색)이에요. 색은 good·bad·rest·now 같은 이름이에요."""
    f = Figure(title, top + head_h + len(rows) * (h + 6) + (62 if note else 14), desc)
    w = (672 - first) / len(cols)
    if corner: f.text(24, top + 20, corner, 13, 'rest')
    for i, c in enumerate(cols): f.text(24 + first + i * w + w / 2, top + 20, c, 14, 'plain', True, 'middle', room=w - 4)
    y = top + head_h
    for name, cells in rows:
        n, sub = name if isinstance(name, tuple) else (name, '')
        f.text(24, y + h / 2 + (5 if not sub else -2), n, 14, 'plain', True, room=first - 8)
        if sub: f.text(24, y + h / 2 + 16, sub, 13, 'rest', room=first - 8)
        for i, c in enumerate(cells):
            t, tone = c if isinstance(c, tuple) else (c, 'plain')
            f.box(24 + first + i * w + 3, y, w - 6, h, t, tone=tone, size=14, bold=tone != 'plain')
        y += h + 6
    if note: f.note(note, y + 6)
    return f

def ruler(f, x0, x1, y, lo, hi, marks, h=8):
    """숫자 눈금. marks는 (값, 글, 색). 값의 x 자리를 주는 함수를 돌려줘요."""
    x = lambda v: x0 + (v - lo) / (hi - lo) * (x1 - x0)
    f.line(x0, y, x1, y, 'rest', width=2)
    for v, t, tone in marks:
        f.line(x(v), y - h / 2, x(v), y + h / 2, tone, width=2)
        if t: f.text(x(v), y + 22, t, 13, tone, tone != 'rest', 'middle')
    return x

def steps(title, heads, rows, note, desc, widths=(130, 340, 154)):
    """pairs와 같은 모양인데 가운데 칸이 코드가 아니라 말이에요. row는 (이름, 가운데 말, 결과, 색). 줄은 \\n으로 나눠요."""
    a, c, r_ = widths; gap = (672 - a - c - r_) / 2
    hs = [max(50, 18 + 21 * max(len(r[1].split('\n')), len(r[2].split('\n')))) for r in rows]
    f = Figure(title, 74 + sum(h + 10 for h in hs) + (58 if note else 12), desc)
    xs = (24, 24 + a + gap, 24 + a + c + gap * 2)
    for x, t in zip(xs, heads): f.text(x, 64, t, 13, 'rest')
    y = 74
    for r, h in zip(rows, hs):
        tone = r[3] if len(r) > 3 else 'good'
        f.box(xs[0], y, a, h, r[0], size=14); f.box(xs[1], y, c, h, r[1], size=14, bold=False)
        first, *more = r[2].split('\n'); f.box(xs[2], y, r_, h, first, sub='\n'.join(more), tone=tone, size=14)
        f.arrow(xs[0] + a, y + h / 2, xs[1], y + h / 2); f.arrow(xs[1] + c, y + h / 2, xs[2], y + h / 2, tone=tone)
        y += h + 10
    if note: f.note(note, y + 6)
    return f

# ---- 기록 줄과 막대 ----
def plog(f, x, y, cells, cw=86, h=42, first=0, name='', marks=(), end=True, size=14, numbers=True):
    """파티션 하나의 기록 줄. cells는 (글, 색) 또는 글이고, None이면 비어 있는 번호(빗금)예요. 번호는 칸 아래에 적어요.
    marks는 (오프셋, 글, 색, 'top' 또는 'bottom'). 그 번호의 칸 가운데를 가리켜요. end면 다음에 적힐 빈칸을 점선으로 그려요.
    오프셋을 넣으면 그 칸의 가운데 x를 주는 함수를 돌려줘요."""
    if name: f.text(24, y + h / 2 + 5, name, 14, 'shared', True, room=x - 30)
    mid = lambda o: x + (o - first) * cw + cw / 2
    for i, c in enumerate(cells):
        cx = x + i * cw
        if c is None: f.empty(cx + 2, y, cw - 4, h)
        else:
            t, tone = c if isinstance(c, tuple) else (c, 'main')
            f.box(cx + 2, y, cw - 4, h, t, tone=tone, size=size)
        if numbers: f.text(cx + cw / 2, y + h + 17, str(first + i), 13, 'rest', anchor='middle')
    if end:
        f.box(x + len(cells) * cw + 2, y, cw - 4, h, '', tone='rest', dashed=True)
        if numbers: f.text(mid(first + len(cells)), y + h + 17, str(first + len(cells)), 13, 'rest', anchor='middle')
    for o, t, tone, side in marks:
        if side == 'top': f.arrow(mid(o), y - 26, mid(o), y - 2, tone=tone); f.text(mid(o), y - 32, t, 14, tone, True, 'middle')
        else: f.arrow(mid(o), y + h + 48, mid(o), y + h + 22, tone=tone); f.text(mid(o), y + h + 64, t, 14, tone, True, 'middle')
    return mid

def hbars(title, rows, desc, note='', unit='', left=190, top=62, h=30, scale=None, right=110):
    """가로 막대 그래프. row는 (이름, 값, 색[, 보일 글]). 길이는 값에 비례해요."""
    f = Figure(title, top + len(rows) * (h + 12) + (58 if note else 8), desc)
    most = scale or max(r[1] for r in rows)
    room = 696 - left - right
    for i, r in enumerate(rows):
        y = top + i * (h + 12); name, v, tone = r[:3]
        f.text(24, y + h / 2 + 5, name, 14, 'plain', True, room=left - 30)
        w = max(3, room * v / most)
        f.shapes.append(f'<rect x="{left}" y="{y}" width="{w:g}" height="{h}" rx="5" fill="{TONES[tone][1]}" stroke="{TONES[tone][0]}" stroke-width="1.5"/>')
        f.text(left + w + 10, y + h / 2 + 5, r[3] if len(r) > 3 else f'{v:,}{unit}', 14, tone, True)
    if note: f.note(note, top + len(rows) * (h + 12) + 4)
    return f

def flow(title, boxes, desc, note='', y=64, h=58, labels=None, gap=None):
    """왼쪽에서 오른쪽으로 이어지는 상자 3~5개. box는 (이름, 작은 글, 색)."""
    n = len(boxes); gap = gap or (44 if n < 5 else 26); w = (672 - gap * (n - 1)) / n
    f = Figure(title, y + h + (74 if note else 24), desc)
    for i, (t, s, tone) in enumerate(boxes):
        x = 24 + i * (w + gap); f.box(x, y, w, h, t, sub=s, tone=tone, size=14)
        if i < n - 1: f.arrow(x + w, y + h / 2, x + w + gap, y + h / 2, (labels or {}).get(i, ''), tone='main')
    if note: f.note(note, y + h + 18)
    return f

def log(name): return (ROOT / '_실습' / '기록' / f'{name}.txt').read_text(encoding='utf-8')
def G(t): return (t, 'good')
def X(t): return (t, 'bad')
def N(t): return (t, 'rest')

# ---- 시스템 설계 교재에서 이어 쓴 모양 ----
def system(title, boxes, links, desc, height=300, note='', panels=()):
    """시스템 구성도. boxes는 {이름표: (x, y, 너비, 이름, 작은 글, 색[, 'db'])}, links는 (어디서, 어디로, 글, 색[, 점선][, 글 자리]).
    화살표는 두 상자의 마주 보는 변을 잇고, 방향은 자리로 정해요. 'db'를 붙이면 원통 모양이에요."""
    f = Figure(title, height, desc)
    for x, y, w, h, t, tone in panels: f.panel(x, y, w, h, t, tone)
    at = {}
    for k, b in boxes.items():
        x, y, w, t, sub, tone = b[:6]; kind = b[6] if len(b) > 6 else ''; h = b[7] if len(b) > 7 else 56
        at[k] = (x, y, w, h)
        if kind == 'db': cylinder(f, x, y, w, h, t, sub, tone)
        else: f.box(x, y, w, h, t, sub=sub, tone=tone, size=14, dashed=kind == 'dashed')
    for l in links:
        a, b, text, tone = l[:4]; dashed = bool(l[4]) if len(l) > 4 else False; dy = l[5] if len(l) > 5 else 0
        ax, ay, aw, ah = at[a]; bx, by, bw, bh = at[b]
        if ax + aw <= bx + 2: p = (ax + aw, ay + ah / 2 + dy, bx, by + bh / 2 + dy)
        elif bx + bw <= ax + 2: p = (ax, ay + ah / 2 + dy, bx + bw, by + bh / 2 + dy)
        else:
            cx = (max(ax, bx) + min(ax + aw, bx + bw)) / 2 + dy
            p = (cx, ay + ah, cx, by) if ay < by else (cx, ay, cx, by + bh)
        f.arrow(*p, text, tone=tone, dashed=dashed)
    if note: f.note(note)
    return f

def cylinder(f, x, y, w, h, text, sub='', tone='shared'):
    """데이터베이스를 뜻하는 원통."""
    line, fill, _ = TONES[tone]
    f.shapes.append(f'<path d="M{x:g} {y + 8:g}V{y + h - 8:g}A{w / 2:g} 8 0 0 0 {x + w:g} {y + h - 8:g}V{y + 8:g}" fill="{fill}" stroke="{line}" stroke-width="1.5"/>'
                    f'<ellipse cx="{x + w / 2:g}" cy="{y + 8:g}" rx="{w / 2:g}" ry="8" fill="{fill}" stroke="{line}" stroke-width="1.5"/>')
    if text: f.text(x + w / 2, y + h / 2 + (12 if not sub else 4), text, 14, tone, True, 'middle', room=w - 8)
    if sub: f.text(x + w / 2, y + h / 2 + 21, sub, 13, 'rest', False, 'middle', room=w - 8)

def vbars(title, groups, desc, note='', height=300, unit='', most=None, left=70):
    """세로 막대. groups는 (이름, 값, 색[, 보일 글])."""
    f = Figure(title, height + (50 if note else 0), desc)
    base, top = height - 44, 78; most = most or max(g[1] for g in groups); w = (696 - left) / len(groups)
    f.line(left - 8, base, 696, base, 'rest', width=1.5)
    for i, g in enumerate(groups):
        x = left + i * w; bh = max(2, (base - top) * g[1] / most); bw = min(76, w - 14)
        f.shapes.append(f'<rect x="{x + (w - bw) / 2:g}" y="{base - bh:g}" width="{bw:g}" height="{bh:g}" rx="4" fill="{TONES[g[2]][1]}" stroke="{TONES[g[2]][0]}" stroke-width="1.5"/>')
        f.text(x + w / 2, base - bh - 8, g[3] if len(g) > 3 else f'{g[1]:,}{unit}', 14, g[2], True, 'middle')
        f.text(x + w / 2, base + 20, g[0], 13, 'rest', anchor='middle', room=w - 2)
    if note: f.note(note)
    return f

def plot(title, series, desc, xs=None, height=310, note='', xlabel='', ylabel='', ymax=None, xticks=None, yticks=None, left=70, logx=False):
    """꺾은선. series는 (이름, [(x, y)...], 색[, 점선]). 이름은 선의 끝에 적어요."""
    import math
    f = Figure(title, height + (50 if note else 0), desc)
    pts = [p for s in series for p in s[1]]; X = [p[0] for p in pts]
    lo, hi = min(X), max(X); top, base, right = 84, height - 52, 560
    fx = (lambda v: math.log10(v)) if logx else (lambda v: v)
    ymax = ymax or max(p[1] for p in pts) * 1.08
    px = lambda v: left + (fx(v) - fx(lo)) / (fx(hi) - fx(lo)) * (right - left)
    py = lambda v: base - min(v, ymax) / ymax * (base - top)
    for v in yticks or []:
        v, t = v if isinstance(v, tuple) else (v, f'{v:,}')
        f.shapes.append(f'<path d="M{left} {py(v):g}H{right}" stroke="#E7E3DA" stroke-width="1"/>'); f.text(left - 8, py(v) + 5, t, 13, 'rest', anchor='end')
    f.line(left, base, right, base, 'rest', width=1.5)
    for v in xticks or []:
        v, t = v if isinstance(v, tuple) else (v, f'{v:,}'); f.text(px(v), base + 20, t, 13, 'rest', anchor='middle')
    if xlabel: f.text(right, base + 40, xlabel, 13, 'rest', anchor='end')
    if ylabel: f.text(24, 66, ylabel, 13, 'rest')
    ends = []
    for s in series:
        name, p, tone = s[:3]; dash = ' stroke-dasharray="6 4"' if len(s) > 3 and s[3] else ''
        f.shapes.append('<path d="M' + 'L'.join(f'{px(a):.1f} {py(b):.1f}' for a, b in p) + f'" fill="none" stroke="{TONES[tone][0]}" stroke-width="2.5" stroke-linejoin="round"{dash}/>')
        if len(p) <= 12:
            for a, b in p: f.shapes.append(f'<circle cx="{px(a):.1f}" cy="{py(b):.1f}" r="3.5" fill="{TONES[tone][0]}"/>')
        ends.append([py(p[-1][1]) + 5, name, tone])
    ends.sort()
    for i in range(1, len(ends)): ends[i][0] = max(ends[i][0], ends[i - 1][0] + 19)
    for y, name, tone in ends: f.text(right + 10, y, name, 14, tone, True, room=720 - right - 18)
    if note: f.note(note)
    return f
