"""네트워크 올인원의 그림을 그리는 도구예요. 위키 공통 도구(99_가이드/도구/wiki_figure.py)에 네트워크 그림 여섯 가지를 더했어요.

    fields  비트 수에 비례하는 헤더 칸          lanes / send  두 컴퓨터 사이의 시간표(위에서 아래로 시간이 흘러요)
    spans   누가 언제 일하고 기다리는지 막대     bars          값에 비례하는 막대
    match   한 일, 실제 코드, 결과를 한 줄로 짝지은 칸
    message HTTP 메시지처럼 위에서 아래로 읽는 글을 부분마다 색칠하고 이름을 붙인 것

장마다 `NN-MM.py` 하나를 두고, 시리즈 폴더에서 `python3 _설계문서/그림/NN-MM.py`로 다시 만들어요.
그림은 그 장이 있는 폴더의 assets/에 `네트워크_NN-MM_이름.svg`로 저장돼요.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]                      # 시리즈 폴더
for top in Path(__file__).resolve().parents:
    if (top / "99_가이드" / "도구" / "wiki_figure.py").exists():
        sys.path.insert(0, str(top / "99_가이드" / "도구"))
        break
else:
    sys.exit("99_가이드/도구/wiki_figure.py를 못 찾았어요")
from wiki_figure import Figure, TONES, text_width  # noqa: E402


class Net(Figure):
    """f = Net("10-01", "헤더", "제목", height=300, desc="그림을 못 보는 사람을 위한 설명") ... f.done()"""

    def __init__(self, no, name, title, height, desc):
        super().__init__(title, height or 900, desc)             # 0이면 넉넉히 잡고, done()이 그린 것에 맞춰 줄여요
        folder = next(p for p in ROOT.glob(f"{no[:2]}_*") if p.is_dir())
        self.path = folder / "assets" / f"네트워크_{no}_{name}.svg"

    def done(self):
        self.h = self.bottom() + 22                             # 높이는 그린 것에 맞춰 저절로 정해요
        self.labels = [re.sub(r'<text (?![^>]*style=)([^>]*>[^<]*0x[0-9a-fA-F])',      # 0x의 x가 곱하기 기호로 바뀌지 않게 해요
                              r'<text style="font-variant-ligatures:none" \1', one) for one in self.labels]
        self.save(self.path)
        print("그림:", self.path.relative_to(ROOT))

    def bottom(self):
        """지금까지 그린 것의 가장 아래 y예요."""
        at = [0.0]
        for shape in self.shapes:
            for y, h in re.findall(r'<rect [^>]*?y="([\d.]+)" [^>]*?height="([\d.]+)"', shape):
                at.append(float(y) + float(h))
            for path in re.findall(r'<path d="([^"]+)"', shape):
                for command, value in re.findall(r"([MLV])\s*((?:-?[\d.]+[ ,]?)+)", path):
                    at.append(float(re.findall(r"-?[\d.]+", value)[-1]))
        return max(at + [float(y) + 4 for y in re.findall(r'<text [^>]*?y="([\d.]+)"', "".join(self.labels))])

    # ---- 신호의 물결: 꺾은선과 점 ----
    def curve(self, points, tone="main", width=2, dashed=False):
        """points = [(x, y), ...]를 이어요."""
        dash = ' stroke-dasharray="5 4"' if dashed else ""
        d = "L".join(f"{x:.1f} {y:.1f}" for x, y in points)
        self.shapes.append(f'<path d="M{d}" stroke="{TONES[tone][0]}" stroke-width="{width}" fill="none" stroke-linejoin="round"{dash}/>')

    def dot(self, x, y, r=4, tone="main"):
        self.shapes.append(f'<circle cx="{x:g}" cy="{y:g}" r="{r:g}" fill="{TONES[tone][0]}"/>')

    def steps(self, x, y, unit, h, levels, tone="main", width=2.5):
        """levels = [0에서 1 사이의 높이, ...]를 unit 폭의 계단으로 그려요. y는 위쪽이에요."""
        points = []
        for i, level in enumerate(levels):
            at = y + h * (1 - level)
            points += [(x + i * unit, at), (x + (i + 1) * unit, at)]
        self.curve(points, tone, width)

    # ---- 헤더: 한 줄이 bits비트, 칸의 너비가 비트 수에 비례해요 ----
    def fields(self, y, rows, x=24, w=672, bits=32, h=46, ruler=True):
        """rows = [[(이름, 비트 수, 값 또는 "", 색), ...], ...]. 이름에 \\n을 쓰면 두 줄이에요."""
        unit = w / bits
        if ruler:
            for b in range(0, bits + 1, 8):
                self.text(min(max(x + b * unit, x + 4), x + w - 8), y - 6, str(b), 13, "rest", anchor="middle")
        for row in rows:
            at = x
            for name, n, value, tone in row:
                self.box(at + 1, y, n * unit - 2, h, name, sub=value, tone=tone, size=14)
                at += n * unit
            y += h + 4
        return y

    # ---- 두 컴퓨터 사이의 시간표 ----
    def lanes(self, left, right, y, bottom, scale, xl=150, xr=570, start=0, tones=("main", "shared"), head=180):
        """세로줄 둘. scale은 1ms가 몇 px인지예요. 그 뒤 send와 mark가 ms로 자리를 잡아요."""
        self.xl, self.xr, self.y0, self.scale, self.t0 = xl, xr, y + 52, scale, start
        self.box(xl - head / 2, y, head, 32, left, tone=tones[0])
        self.box(xr - head / 2, y, head, 32, right, tone=tones[1])
        self.line(xl, y + 32, xl, bottom, "rest", width=2)
        self.line(xr, y + 32, xr, bottom, "rest", width=2)

    def at(self, t):
        return self.y0 + (t - self.t0) * self.scale

    def send(self, t, took, text="", tone="main", back=False, lost=False, dy=0, where=0.5, dashed=False):
        """t(ms)에 떠나 took(ms) 뒤에 도착해요. lost면 가운데에서 끊기고 X가 붙어요. back이면 오른쪽에서 왼쪽이에요."""
        a, b = (self.xr, self.xl) if back else (self.xl, self.xr)
        y1, y2 = self.at(t), self.at(t + took)
        if lost:
            a2, y2 = a + (b - a) * 0.55, y1 + (y2 - y1) * 0.55
            self.line(a, y1, a2, y2, "bad", dashed=True)
            for d in (-1, 1):
                self.line(a2 - 6, y2 - 6 * d, a2 + 6, y2 + 6 * d, "bad", width=3)
            tone = "bad"
        else:
            self.arrow(a + (3 if a < b else -3), y1, b + (-4 if a < b else 4), y2, tone=tone, dashed=dashed)
        if text:
            x = a + (b - a) * (0.27 if lost else where)
            y = y1 + (self.at(t + took) - y1) * (0.27 if lost else where)
            w = text_width(text, 14) + 8
            y -= max(0, w / 2 * abs(self.at(t + took) - y1) / abs(self.xr - self.xl) - 4)      # 기울어진 선에 글자가 닿지 않게 올려요
            self.shapes.append(f'<rect x="{x - w / 2:g}" y="{y - 22 + dy:g}" width="{w:g}" height="18" fill="#FBFAF7" opacity=".9"/>')
            self.text(x, y - 8 + dy, text, 14, tone, anchor="middle")

    def mark(self, t, text, side="left", tone="rest", bold=False, size=14, dy=5):
        """세로줄 옆에 시각이나 상태를 적어요."""
        left = side == "left"
        x = self.xl if left else self.xr
        self.shapes.append(f'<circle cx="{x:g}" cy="{self.at(t):g}" r="4" fill="{TONES[tone][0]}"/>')
        self.text(x - 10 if left else x + 10, self.at(t) + dy, text, size, tone, bold, "end" if left else "start")

    def hold(self, t1, t2, text="", side="left", tone="bad"):
        """세로줄 위의 굵은 막대. 기다린 시간이에요."""
        x = self.xl if side == "left" else self.xr
        self.empty(x - 6, self.at(t1), 12, (t2 - t1) * self.scale)
        if text:
            self.text(x - 14 if side == "left" else x + 14, (self.at(t1) + self.at(t2)) / 2 + 5, text, 14, tone,
                      True, "end" if side == "left" else "start")

    # ---- 가로 시간표 막대 ----
    def spans(self, y, rows, end, x=150, w=546, h=34, gap=10, ticks=(), unit="ms", grid=True):
        """rows = [(이름, [(시작, 끝, 글, 색 또는 "wait"), ...]), ...]. 길이가 시간에 비례해요."""
        k = w / end
        top = y
        for name, parts in rows:
            self.text(24, y + h / 2 + 5, name, 14, "plain", True, room=x - 30)
            for a, b, text, tone in parts:
                if tone == "wait":
                    self.empty(x + a * k, y, (b - a) * k, h, text)
                else:
                    self.box(x + a * k + 1, y, (b - a) * k - 2, h, text, tone=tone, size=14)
            y += h + gap
        for t in ticks:
            if grid:
                self.shapes.insert(0, f'<path d="M{x + t * k:g} {top - 6:g}V{y - gap + 6:g}" stroke="#D6D2C8" stroke-width="1"/>')
            self.text(min(x + t * k, 690), y + 12, f"{t:g}{unit if t == ticks[-1] else ''}", 13, "rest", anchor="middle" if t != ticks[-1] else "end")
        return y + 22

    # ---- 한 일, 실제 코드나 상태, 결과를 한 줄로 짝지어요 ----
    def grid(self, y, rows, heads, x, w, h=42, size=15):
        """이름마다 칸을 늘어놓은 표. rows=[(이름, [(글, 색), …])], heads는 칸의 제목"""
        n = len(heads); cw = (w - 10 * (n - 1)) / n
        for i, head in enumerate(heads): self.text(x + i * (cw + 10) + cw / 2, y, head, 14, "plain", True, "middle")
        for r, (name, cells) in enumerate(rows):
            yy = y + 14 + r * (h + 10); self.text(24, yy + h / 2 + 5, name, size, "plain", True)
            for i, (text, tone) in enumerate(cells): self.box(x + i * (cw + 10), yy, cw, h, text, tone=tone, size=size)

    def match(self, y, rows, heads=("한 일", "실제 명령", "결과"), widths=(146, 336, 142), mono=True):
        """rows = [(한 일, 코드, 결과, 색[, 코드에 '없어서' 문제가 된 것]), ...]. 코드와 결과는 \\n으로 줄을 나누고, [[볼 곳]]에 밑줄이 그어져요.
        글에서는 번호가 아니라 '한 일'의 이름으로 불러요. 가운데가 코드가 아니라 말이면 mono=False예요."""
        gap = (self.w - 48 - sum(widths)) / 2
        for x, head in zip((24, 24 + widths[0] + gap, 24 + widths[0] + widths[1] + gap * 2), heads):
            self.text(x, y, head, 13, "rest")
        y += 10
        for action, code, result, tone, *miss in rows:
            action, _, sub = action.partition("\n")
            before = len(self.labels)
            y = self.pair(y, "", action, code, result, tone=tone, sub=sub, miss=miss[0] if miss else "", widths=widths)
            if not mono:
                self.labels[before:] = [re.sub(r' font-family="[^"]*"', "", t).replace(' class="code"', "").replace('font-size="13"', 'font-size="14"') for t in self.labels[before:]]
        return y

    # ---- 메시지를 부분으로 나눠 이름을 붙여요 ----
    def message(self, y, parts, x=24, w=440):
        """parts = [(이름, 보조 설명, 코드, 색), ...]. 코드는 \\n으로 줄을 나누고, [[볼 곳]]에 밑줄이 그어져요."""
        for name, sub, code, tone in parts:
            lines = code.split("\n")
            h = max(44 if sub else 34, 14 + 20 * len(lines))
            self.box(x, y, w, h, "", tone=tone)
            for i, line in enumerate(lines):
                self.code(x + 14, y + (h - 20 * len(lines)) / 2 + 15 + 20 * i, line, tone, room=w - 24)
            two = bool(sub)
            self.text(x + w + 18, y + h / 2 + (-3 if two else 5), name, 15, tone, True, room=690 - x - w - 18)
            if two:
                self.text(x + w + 18, y + h / 2 + 15, sub, 13, "rest", room=690 - x - w - 18)
            y += h + 6
        return y

    # ---- 값에 비례하는 가로 막대 ----
    def bars(self, y, rows, most, x=190, w=420, h=30, gap=12):
        """rows = [(이름, 값, 막대 끝에 적을 글, 색), ...]"""
        for name, value, text, tone in rows:
            self.text(24, y + h / 2 + 5, name, 14, "plain", True, room=x - 32)
            self.box(x, y, max(3, value / most * w), h, "", tone=tone)
            self.text(x + max(3, value / most * w) + 8, y + h / 2 + 5, text, 14, tone, True)
            y += h + gap
        return y
