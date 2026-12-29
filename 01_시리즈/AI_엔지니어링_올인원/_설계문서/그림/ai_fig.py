"""이 시리즈의 그림을 만드는 공통 부품이에요. 위키의 wiki_figure.py 위에 자주 쓰는 모양을 더했어요.

그림마다 높이를 손으로 계산하지 않아요. 부품을 위에서 아래로 쌓고 done()을 부르면 높이가 정해져요.
장마다 AI_그림_NN.py가 있고, `python3 ../ai_tools.py figures`가 모두 다시 만들어요.
"""
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve()
SERIES = HERE.parents[2]
for up in HERE.parents:                       # 위키 맨 위의 99_가이드/도구를 찾아요
    if (up / "99_가이드" / "도구" / "wiki_figure.py").exists():
        sys.path.insert(0, str(up / "99_가이드" / "도구"))
        break
from wiki_figure import TONES, Figure, text_width  # noqa: E402

LEFT, FULL = 24, 672
SAVED = []


class Fig(Figure):
    """self.y가 다음 부품이 들어갈 높이예요."""

    def __init__(self, title, desc):
        super().__init__(title, 4000, desc)
        self.y = 60
        self.areas = []

    def box(self, x, y, w, h, text="", *args, **kw):
        super().box(x, y, w, h, text, *args, **kw)
        self.areas.append((x, y, x + w, y + h, text))

    def save(self, path):
        """상자끼리 일부만 겹치면 오류예요. 안에 완전히 들어가는 것은 괜찮아요."""
        for i, a in enumerate(self.areas):
            for b in self.areas[i + 1:]:
                cross = a[0] < b[2] - 1 and b[0] < a[2] - 1 and a[1] < b[3] - 1 and b[1] < a[3] - 1
                inside = any(p[0] <= q[0] + 1 and p[1] <= q[1] + 1 and p[2] >= q[2] - 1 and p[3] >= q[3] - 1
                             for p, q in ((a, b), (b, a)))
                if cross and not inside:
                    raise ValueError(f"상자가 겹쳐요: {a[4]!r} 와 {b[4]!r}")
        return super().save(path)

    # ---- 작은 부품 ----
    def fit(self, x, y, text, room, size=15, tone="plain", bold=False, anchor="start", code=False):
        """자리에 맞게 15, 14, 13으로 줄여 봐요. 그래도 안 들어가면 오류예요."""
        while size > 13 and text_width(text, size, code) > room:
            size -= 1
        self.text(x, y, text, size, tone, bold, anchor, code, room)

    def even(self, cells, size=15):
        """한 표의 글자 크기를 하나로 맞춰요. cells는 (글자, 자리)예요. 모두 들어가는 가장 큰 크기를 돌려줘요."""
        while size > 13 and any(text_width(t, size) > room for t, room in cells):
            size -= 1
        return size

    def num(self, x, y, n, tone="main"):
        """차례를 알려 주는 동그라미. (x, y)는 한가운데예요. 글에서는 이 번호로 부르지 않고 이름으로 불러요."""
        self.shapes.append(f'<circle cx="{x:g}" cy="{y:g}" r="11" fill="{TONES[tone][0]}"/>')
        self.labels.append(f'<text x="{x:g}" y="{y + 5:g}" font-size="14" font-weight="700" fill="#FFFFFF" '
                           f'text-anchor="middle">{n}</text>')

    def cap(self, text, tone="rest", x=LEFT, size=14, bold=False, gap=24):
        """한 줄 글. 부품 사이의 소제목이나 설명이에요."""
        self.text(x, self.y + 14, text, size, tone, bold, room=self.w - x - 24)
        self.y += gap

    def skip(self, n=10):
        self.y += n

    def cols(self, n, gap=16):
        w = (FULL - gap * (n - 1)) / n
        return [(LEFT + i * (w + gap), w) for i in range(n)]

    # ---- 표 모양: 행이 곧 데이터 한 줄 ----
    def rows(self, rows, widths, head=None, tones=None, h=32, gap=5, x=LEFT, size=14, right=(), code=()):
        """widths는 칸 너비. tones는 {행 번호: 톤}이고 첫 칸의 글에만 색을 줘요. right는 오른쪽 정렬할 칸, code는 고정폭 칸이에요."""
        tones = tones or {}
        total = sum(widths)
        size = self.even([(c, widths[i] - 14) for cells in rows for i, c in enumerate(cells) if c and i not in code], size)

        def line(cells, y, tone, bold, small):
            at = x
            for i, cell in enumerate(cells):
                w = widths[i]
                if cell:
                    strong = bold or i == 0
                    color = tone if i == 0 or tone == "rest" else "plain"
                    if i in right:
                        self.fit(at + w - 10, y, cell, w - 14, small, color, strong, "end")
                    else:
                        self.fit(at + 10, y, cell, w - 14, small, color, strong, code=i in code and cells is not head)
                at += w
        if head:
            line(head, self.y + 14, "rest", False, 13)
            self.y += 22
        for n, cells in enumerate(rows):
            tone = tones.get(n, "plain")
            edge, fill, _ = TONES[tone]
            self.shapes.append(f'<rect x="{x:g}" y="{self.y:g}" width="{total:g}" height="{h}" rx="7" fill="{fill}" '
                               f'stroke="{edge}" stroke-width="1.5"/>')
            line(cells, self.y + h / 2 + 5, tone, False, size)
            self.y += h + gap
        self.y += 5

    # ---- 위에서 아래로 가는 순서 ----
    def steps(self, items, h=46, gap=14, x=LEFT, w=FULL, name_w=190, start=1):
        """items: (이름, 설명, 톤). 번호와 아래 화살표를 붙여요."""
        big = self.even([(name, name_w - 6) for name, _, _ in items])
        small = self.even([(sub, w - name_w - 52) for _, sub, _ in items if sub], 14)
        for i, (name, sub, tone) in enumerate(items):
            edge, fill, _ = TONES[tone]
            self.shapes.append(f'<rect x="{x:g}" y="{self.y:g}" width="{w:g}" height="{h}" rx="8" fill="{fill}" '
                               f'stroke="{edge}" stroke-width="1.5"/>')
            self.num(x + 22, self.y + h / 2, start + i, tone if tone != "plain" else "rest")
            self.fit(x + 42, self.y + h / 2 + 5, name, name_w - 6, big, tone, True)
            if sub:
                self.fit(x + 42 + name_w, self.y + h / 2 + 5, sub, w - name_w - 52, small, "plain")
            self.y += h
            if i < len(items) - 1:
                self.arrow(x + 22, self.y, x + 22, self.y + gap)
                self.y += gap
        self.y += 12

    # ---- 왼쪽에서 오른쪽으로 가는 흐름 ----
    def flow(self, items, h=58, labels=(), x=LEFT, w=FULL, gap=None, back=None):
        """items: (이름, 설명, 톤). labels는 화살표 위의 글."""
        n = len(items)
        gap = gap if gap is not None else (56 if labels else 28)
        bw = (w - gap * (n - 1)) / n
        for i, (name, sub, tone) in enumerate(items):
            bx = x + i * (bw + gap)
            self.box(bx, self.y, bw, h, name, sub=sub, tone=tone)
            if i:
                self.arrow(bx - gap, self.y + h / 2, bx, self.y + h / 2, labels[i - 1] if labels else "", tone="main")
        self.y += h + 14
        return bw

    # ---- 길이가 값에 비례하는 막대 ----
    def bars(self, items, top, label_w=150, h=28, gap=10, unit="", x=LEFT, w=FULL, value_w=110):
        """items: (이름, 값, 톤, [값 글자]). top은 막대가 가득 찼을 때의 값이에요."""
        room = w - label_w - value_w
        for it in items:
            name, value, tone = it[:3]
            shown = it[3] if len(it) > 3 else f"{value:,}{unit}"
            edge, fill, _ = TONES[tone]
            self.fit(x, self.y + h / 2 + 5, name, label_w - 8, 14, "plain", True)
            bw = max(room * value / top, 2)
            self.shapes.append(f'<rect x="{x + label_w:g}" y="{self.y:g}" width="{bw:g}" height="{h}" rx="4" '
                               f'fill="{edge}" fill-opacity=".85"/>')
            self.fit(x + label_w + bw + 8, self.y + h / 2 + 5, shown, w - label_w - bw - 8, 14, tone, True)
            self.y += h + gap
        self.y += 4

    def stack(self, parts, total=None, h=46, x=LEFT, w=FULL, scale=None):
        """한 줄에 쌓은 막대. parts: (글자, 값, 톤). 톤이 empty면 빗금이에요."""
        total = total or sum(p[1] for p in parts)
        at = x
        for text, value, tone in parts:
            pw = w * value / total
            name, _, sub = text.partition("\n")
            if tone == "empty":
                self.empty(at, self.y, pw, h, name)
            else:
                self.box(at, self.y, pw, h, name, sub=sub, tone=tone, size=14)
            at += pw
        self.y += h + 8

    # ---- 시간표 ----
    def lanes(self, lanes, t0, t1, ticks=(), unit="", label_w=100, h=34, gap=10, x=LEFT, w=FULL):
        """lanes: (이름, [(시작, 끝, 글자, 톤)]). 눈금은 맨 아래에 그려요. 시각을 x좌표로 바꾸는 함수를 돌려줘요."""
        left, room = x + label_w, w - label_w

        def at(t):
            return left + room * (t - t0) / (t1 - t0)
        top = self.y
        for name, segs in lanes:
            self.fit(x, self.y + h / 2 + 5, name, label_w - 8, 14, "plain", True)
            for a, b, text, tone in segs:
                if tone == "empty":
                    self.empty(at(a), self.y, at(b) - at(a), h, text)
                else:
                    self.box(at(a), self.y, at(b) - at(a), h, text, tone=tone, size=14)
            self.y += h + gap
        if ticks:
            self.line(left, self.y, left + room, self.y, width=1.5)
            for t in ticks:
                value, shown = t if isinstance(t, tuple) else (t, f"{t:g}{unit}")
                self.line(at(value), self.y, at(value), self.y + 5, width=1.5)
                anchor = "start" if value == t0 else "end" if value == t1 else "middle"
                self.text(at(value), self.y + 20, shown, 13, "rest", anchor=anchor)
            self.y += 30
        self.lane_top = top
        return at

    def mark(self, x, y1, y2, text="", tone="bad", side="start"):
        """시간표를 가로지르는 세로선이에요."""
        self.line(x, y1, x, y2, tone, dashed=True)
        if text:
            self.text(x + (6 if side == "start" else -6), y1 + 4, text, 13, tone, True, anchor=side)

    # ---- 나란히 비교 ----
    def compare(self, panels, line_h=24, gap=16, pad=14):
        """panels: (제목, 톤, [줄]). 줄은 글자 또는 (글자, 톤)이에요. 칸 높이는 가장 긴 쪽에 맞춰요."""
        h = 44 + line_h * max(len(p[2]) for p in panels) + pad - 6
        room = self.cols(len(panels), gap)[0][1] - 2 * pad
        size = self.even([(t[0] if isinstance(t, tuple) else t, room) for p in panels for t in p[2]], 14)
        for (x, w), (title, tone, lines) in zip(self.cols(len(panels), gap), panels):
            edge, fill, _ = TONES[tone]
            self.shapes.append(f'<rect x="{x:g}" y="{self.y:g}" width="{w:g}" height="{h}" rx="10" fill="#FFFFFF" '
                               f'stroke="{edge}" stroke-width="1.5"/>')
            self.shapes.append(f'<path d="M{x:g} {self.y + 36:g}V{self.y + 10:g}a10 10 0 0 1 10-10H{x + w - 10:g}'
                               f'a10 10 0 0 1 10 10V{self.y + 36:g}z" fill="{fill}" stroke="{edge}" stroke-width="1.5"/>')
            self.fit(x + pad, self.y + 24, title, w - 2 * pad, 15, tone, True)
            for i, line in enumerate(lines):
                text, t = line if isinstance(line, tuple) else (line, "plain")
                self.fit(x + pad, self.y + 58 + i * line_h, text, w - 2 * pad, size, t, t != "plain")
        self.y += h + 14

    def pairs(self, items, heads=("한 일", "실제로 나간 코드", "결과"), widths=(146, 336, 142), words=False):
        """한 일, 코드, 결과를 한 줄에 짝지어요. items: (한 일, 코드, 결과, 톤, [없어서 문제가 된 것]).
        가운데가 코드가 아니라 말이면 words=True로 그려요."""
        if words:
            self.code = lambda x, y, text, tone="plain", size=15, room=None: self.text(x, y, text, 15, "plain", room=room)
        gap = (FULL - sum(widths)) / 2
        for head, x in zip(heads, (LEFT, LEFT + widths[0] + gap, LEFT + widths[0] + widths[1] + 2 * gap)):
            self.text(x, self.y + 12, head, 13, "rest")
        self.y += 22
        for action, code, result, tone, *miss in items:
            name, _, sub = action.partition("\n")
            self.y = self.pair(self.y, "", name, code, result, tone, sub, miss[0] if miss else "", widths)

    # ---- 주고받는 순서 ----
    def seq(self, actors, msgs, row=40, box_h=36):
        """actors: (이름, 톤). msgs: (보낸 쪽, 받는 쪽, 글, 종류). 종류는 ask, answer, bad, lost이고,
        보낸 쪽과 받는 쪽이 같으면 그 자리에서 하는 일을 상자로 그려요. 글 앞에 번호를 붙이려면 '1|글'."""
        n = len(actors)
        w = FULL / n
        mid = [LEFT + w * (i + .5) for i in range(n)]
        for i, (name, tone) in enumerate(actors):
            self.box(mid[i] - w / 2 + 6, self.y, w - 12, box_h, name, tone=tone, size=14)
        top, slot = self.y + box_h, len(self.shapes)
        self.y = top + 12
        order = {name: i for i, (name, _) in enumerate(actors)}
        for a, b, text, kind in msgs:
            a, b = order.get(a, a), order.get(b, b)
            num, _, body = text.rpartition("|")
            tone = {"ask": "main", "answer": "rest", "bad": "bad", "lost": "bad", "good": "good", "plan": "plan"}[kind]
            if a == b:
                tw = max(text_width(p, 13) for p in body.split("/")) + (44 if num else 22)
                lines = body.split("/")
                bh = 12 + 18 * len(lines)
                x = min(max(mid[a] - tw / 2, LEFT), LEFT + FULL - tw)
                edge, fill, _ = TONES[tone]
                self.shapes.append(f'<rect x="{x:g}" y="{self.y:g}" width="{tw:g}" height="{bh}" rx="7" '
                                   f'fill="{fill}" stroke="{edge}" stroke-width="1.5"/>')
                for k, part in enumerate(lines):
                    self.text(x + (32 if num else 11), self.y + 19 + k * 18, part, 13, tone)
                if num:
                    self.num(x + 16, self.y + bh / 2, num, tone)
                self.y += bh + 12
                continue
            y = self.y + 22
            x1, x2 = mid[a], mid[b]
            stop = x2 if kind != "lost" else (x1 + x2) / 2
            self.arrow(x1 + (3 if x2 > x1 else -3), y, stop + (-3 if x2 > x1 else 3), y, tone=tone, dashed=kind in ("answer", "lost"))
            if kind == "lost":
                self.text(stop + (12 if x2 > x1 else -12), y + 6, "×", 18, "bad", True, anchor="middle")
            tw = text_width(body, 13) + (26 if num else 0)
            cx = min(max((x1 + stop) / 2, LEFT + tw / 2), LEFT + FULL - tw / 2)
            left = cx - tw / 2
            self.text(left + (26 if num else 0), y - 8, body, 13, tone if tone != "rest" else "plain")
            self.labels[-1] = self.labels[-1].replace("<text ", '<text stroke="#FBFAF7" stroke-width="6" stroke-linejoin="round" paint-order="stroke" ', 1)
            if num:
                self.num(left + 11, y - 12, num, tone)
            self.y += row
        end = self.y + 2
        lines = [f'<path d="M{m:g} {top:g}V{end:g}" stroke="#D6D2C8" stroke-width="2"/>' for m in mid]
        self.shapes[slot:slot] = lines
        self.y = end + 12

    # ---- 측정값 그래프 ----
    def chart(self, series, xs, ymax, h=190, x=70, w=600, yticks=(), xlabel="", unit="", names=True, shown=None):
        """series: (이름, [값], 톤). xs는 가로축 글자예요. 점마다 값을 적어요."""
        top, base = self.y + 14, self.y + 14 + h
        step = (w - 60) / max(len(xs) - 1, 1)

        def px(i):
            return x + 30 + i * step

        def py(v):
            return base - h * v / ymax
        for t in yticks:
            self.line(x, py(t), x + w, py(t), "plain", width=1)
            self.text(x - 8, py(t) + 5, f"{t:,}{unit}", 13, "rest", anchor="end")
        self.line(x, base, x + w, base, width=1.5)
        for i, name in enumerate(xs):
            self.text(px(i), base + 20, str(name), 13, "rest", anchor="middle")
        for name, values, tone in series:
            pts = [(px(i), py(v)) for i, v in enumerate(values)]
            path = "L".join(f"{a:g} {b:g}" for a, b in pts)
            self.shapes.append(f'<path d="M{path}" stroke="{TONES[tone][0]}" stroke-width="3" fill="none"/>')
            for i, (a, b) in enumerate(pts):
                self.shapes.append(f'<circle cx="{a:g}" cy="{b:g}" r="4.5" fill="{TONES[tone][0]}"/>')
                if shown is None or i in shown:
                    self.text(a, b - 11, f"{values[i]:,}", 13, tone, True, anchor="middle")
            if names:
                self.text(pts[-1][0], pts[-1][1] - 28, name, 13, tone, True, anchor="end")
        self.y = base + 28
        if xlabel:
            self.text(x + w / 2, self.y + 12, xlabel, 13, "rest", anchor="middle")
            self.y += 24
        return px, py

    # ---- 저장 ----
    def done(self, name, note=""):
        """그 노트 옆 assets/에 저장해요. 이름은 AI-NN_뜻이에요(홈은 AI_홈_, 실습 안내는 AI_실습_). note는 그림만 보면 잘못 읽을 수 있을 때만 넣어요."""
        if note:
            self.note(note, self.y + 2)
            self.h = self.y + 62
        else:
            self.h = self.y + 14
        if name.startswith("AI_홈"):
            folder = SERIES
        elif name.startswith("AI_실습"):
            folder = SERIES / "_실습"
        else:
            folder = next(p.parent for p in SERIES.glob("*/AI-*.md") if p.name[:5] == name[:5])
        (folder / "assets").mkdir(exist_ok=True)
        self.save(folder / "assets" / f"{name}.svg")
        SAVED.append(name)


def numbers(text):
    return re.findall(r"\d[\d,]*(?:\.\d+)?", text)
