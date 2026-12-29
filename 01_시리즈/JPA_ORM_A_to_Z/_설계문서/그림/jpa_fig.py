"""JPA 교재 그림의 공통 모양이에요. 색과 글자 크기는 위키의 wiki_figure.py를 그대로 써요.

    cd 01_시리즈/JPA_ORM_A_to_Z && python3 _설계문서/그림/part8.py        # 8부의 그림을 모두 다시 만들어요
    python3 _설계문서/그림/part8.py jpa-30-1                              # 이름이 맞는 그림만 만들어요

자바 객체는 obj(), 표의 행은 table(), 시간은 bar()로 그려요. 값은 본문과 _실습/기록/의 실행 결과에서 옮겨 적어요.
"""
import sys
from pathlib import Path

HERE = Path(__file__).resolve()
ROOT = HERE.parents[2]
for _p in [*(p / '99_가이드' / '도구' for p in HERE.parents), Path('/mnt/project-files/writing-rules/도구')]:
    if (_p / 'wiki_figure.py').exists():
        sys.path.insert(0, str(_p)); break
from wiki_figure import Figure, TONES, text_width  # noqa: E402

DRAWN = []

def figure(name):
    """@figure('jpa-30-1_이름')를 붙인 함수는 Figure를 돌려주고, 이름이 고른 것과 맞으면 저장돼요."""
    def wrap(make):
        want = sys.argv[1:]
        if not want or any(name.startswith(w) for w in want):
            make().save(ROOT / 'assets' / f'{name}.svg'); DRAWN.append(name); print('그림', name)
        return make
    return wrap

def table(f, x, y, cols, rows, name='', tone='rest', tones=None, h=30, head=True):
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
                f.text(at + 9, yy + h / 2 + 5, '빈 칸', 13, 'bad', room=w - 12)
            else:
                f.shapes.append(f'<rect x="{at:g}" y="{yy:g}" width="{w:g}" height="{h:g}" fill="{fill}" stroke="{line if t != "plain" else "#CED4DA"}"/>')
                f.text(at + 9, yy + h / 2 + 5, str(value), 14, t, t != 'plain', room=w - 12)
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

def mark(f, x, y, ok, text='', size=14):
    """✓와 ✕. 색을 못 봐도 구분돼요."""
    f.text(x, y, ('✓ ' if ok else '✕ ') + text, size, 'good' if ok else 'bad', True)


def pairs(title, desc, heads, items, note='', widths=(146, 336, 142)):
    """'한 일 → 실제로 나간 코드나 SQL → 결과'를 줄마다 놓은 그림이에요. items: (번호, 한 일, 코드, 결과, 색, 없어서 문제인 것)"""
    f = Figure(title, 2000, desc)
    a, c, r = widths; gap = (f.w - 48 - a - c - r) / 2
    for x, t in zip((24, 24 + a + gap, 24 + a + c + gap * 2), heads): f.text(x, 68, t, 13, 'rest')
    y = 78
    for n, action, code, result, *rest in items:
        action, _, sub = action.partition('\n')
        y = f.pair(y, n, action, code, result, tone=rest[0] if rest else 'good', sub=sub, miss=rest[1] if len(rest) > 1 else '', widths=widths)
    if note: f.note(note, y + 2); y += 54
    f.h = int(y + 6)
    return f


def end(f, y, note=''):
    """결론 줄이 있으면 놓고 그림의 높이를 거기에 맞춰요. 높이를 넉넉히(2000) 잡고 시작한 그림에 써요."""
    if note: f.note(note, y); y += 54
    f.h = int(y + 6) if not note else int(y)
    return f
