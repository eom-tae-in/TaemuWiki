"""그림 코드가 함께 쓰는 도우미예요. 그리는 도구는 위키의 99_가이드/도구/wiki_figure.py예요.

    python3 tools/figures/draw.py          # 모든 파트의 그림을 다시 그려요
    python3 tools/figures/draw.py 18       # 18번만
"""
import os
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve()
OUT = HERE.parents[2] / "parts" / "assets"
for top in [Path(os.environ.get("WIKI_TOOLS", "/없음")), *(p / "99_가이드" / "도구" for p in HERE.parents)]:
    if (top / "wiki_figure.py").exists():
        sys.path.insert(0, str(top)); break
from wiki_figure import Figure, TONES, text_width  # noqa: E402


class Fig(Figure):
    """파트 번호를 이름 앞에 붙여 저장하고, 자주 쓰는 모양을 더해요."""

    def put(self, name):
        self.save(OUT / f"cs{name}.svg"); p = OUT / f"cs{name}.svg"      # ==, -> 같은 글자가 하나로 합쳐 보이지 않게 해요
        p.write_text(re.sub(r'<text (?![^>]*style=)(?=[^>]*(?:class="code"|SF Mono))', '<text style="font-variant-ligatures:none" ', p.read_text("utf-8")), "utf-8")

    def note(self, text, y=None):
        """맨 아래 결론 줄. y를 주면 그림 높이를 거기에 맞춰요"""
        if y is not None: self.h = y + 56
        super().note(text, y)

    def end(self, y):
        """결론 줄이 없을 때 그림의 끝. y는 마지막 모양의 아래쪽이에요"""
        self.h = y + 22

    def cross(self, x, y, r=8, tone="bad"):
        """여기서 끊겼다는 표시"""
        self.line(x - r, y - r, x + r, y + r, tone, width=3); self.line(x - r, y + r, x + r, y - r, tone, width=3)

    def bar(self, x, y, w, h, tone="main", text="", dashed=False, inside=True):
        """값에 비례하는 막대. text는 막대 안(inside)이나 오른쪽에 적어요."""
        line, fill, _ = TONES[tone]
        dash = ' stroke-dasharray="4 3"' if dashed else ""
        self.shapes.append(f'<rect x="{x:g}" y="{y:g}" width="{max(w, 1.5):g}" height="{h:g}" rx="3" fill="{fill if tone != "main" else "#BBD2FF"}" stroke="{line}" stroke-width="1.3"{dash}/>')
        if text: self.text(x + w / 2 if inside else x + w + 8, y + h / 2 + 5, text, 14, tone, True, "middle" if inside else "start")

    def bars(self, x, y, rows, scale, h=26, gap=12, label=170):
        """이름과 길이로 비교하는 가로 막대. rows = [(이름, 값, 색, 오른쪽 글)]"""
        for i, (name, value, tone, text) in enumerate(rows):
            at = y + i * (h + gap)
            self.text(x, at + h / 2 + 5, name, 14, "plain")
            self.bar(x + label, at, value * scale, h, tone); self.text(x + label + max(value * scale, 2) + 8, at + h / 2 + 5, text, 14, tone, True)

    def table(self, x, y, widths, rows, h=30, size=14, code=False):
        """작은 표. rows의 칸은 글자거나 (글자, 색)이에요. 첫 줄은 머리글이에요."""
        for r, row in enumerate(rows):
            at = x
            for w, cell in zip(widths, row):
                text, tone = cell if isinstance(cell, tuple) else (cell, "plain")
                line, fill, _ = TONES[tone]
                if r == 0: line, fill = "#D6D2C8", "#EFECE4"
                self.shapes.append(f'<rect x="{at:g}" y="{y + r * h:g}" width="{w:g}" height="{h:g}" fill="{fill}" stroke="{line}" stroke-width="1.2"/>')
                if text: self.text(at + w / 2, y + r * h + h / 2 + 5, text, size if r else 13, "rest" if r == 0 else tone, r > 0 and tone != "plain", "middle", code and r > 0, room=w - 6)
                at += w

    def ticks(self, x, y, marks, px, unit="", up=6):
        """시간 눈금. marks = [값]"""
        self.line(x, y, x + marks[-1] * px, y, "rest", width=1.2)
        for m in marks: self.line(x + m * px, y - up, x + m * px, y, "rest", width=1.2); self.text(x + m * px, y + 18, f"{m:g}{unit}", 13, "rest", anchor="middle")


def pairs(name, title, desc, rows, note, heads=("한 일", "실제 코드", "결과"), widths=(146, 336, 142)):
    """한 일 → 실제 코드나 기록 → 결과를 한 줄씩 놓은 그림. rows = [(번호, 한 일, 코드, 결과, 색, 덧붙임)]
    코드의 [[이곳]]에 밑줄이 가요. 덧붙임은 {"sub": 한 일 아래 글, "miss": 없어서 문제가 된 것}이에요."""
    f = Fig(title, 2000, desc); a, c, r = widths; gap = (f.w - 48 - a - c - r) / 2
    for x, t in zip((24, 24 + a + gap, 24 + a + c + gap * 2), heads): f.text(x, 68, t, 13, "rest")
    y = 78
    for n, act, code, out, tone, *more in rows: y = f.pair(y, n, act, code, out, tone, widths=widths, **(more[0] if more else {}))
    f.note(note, int(y + 2)) if note else f.end(int(y - 10)); f.put(name)


def seq(name, title, desc, who, msgs, note, step=40, tones=None):
    """누가 누구에게 어떤 순서로 말했는지. who = [이름], msgs = [(보낸 쪽, 받은 쪽, 글, 색, 모양)]
    모양: "" 실선, "답" 점선, "사라짐" 가다가 끊김. 보낸 쪽과 받은 쪽이 같으면 그 자리에서 한 일이에요. 보낸 쪽이 None이면 시간의 흐름을 적은 띠예요."""
    f = Fig(title, 2000, desc); n = len(who); gap = 672 / n; xs = {w: 24 + gap * (i + .5) for i, w in enumerate(who)}
    top, y = 60, 60 + 38 + 34; end = y + step * len(msgs) - 14
    for i, w in enumerate(who):
        f.line(xs[w], top + 38, xs[w], end, "rest", True, 1.3)
        f.box(xs[w] - min(gap - 16, 150) / 2, top, min(gap - 16, 150), 38, w, tone=(tones or {}).get(w, "main"))
    for a, b, text, *more in msgs:
        tone = more[0] if more else "main"; how = more[1] if len(more) > 1 else ""
        if a is None:
            f.shapes.append(f'<rect x="24" y="{y - 20:g}" width="672" height="26" rx="6" fill="#EFECE4"/>'); f.text(360, y - 2, text, 13, "rest", True, "middle")
        elif a == b:
            w = min(230, gap * 1.6); x = min(max(xs[a] - w / 2, 24), 696 - w); f.box(x, y - 22, w, 30, text, tone=tone, size=14, bold=False)
        else:
            x1, x2 = xs[a], xs[b]
            if how == "사라짐": x2 = x1 + (x2 - x1) * .72
            w = text_width(text, 14, False) + 8; mid = (xs[a] + xs[b]) / 2
            f.shapes.append(f'<rect x="{mid - w / 2:g}" y="{y - 22:g}" width="{w:g}" height="19" fill="#FBFAF7"/>')   # 세로선이 글자를 지나지 않게
            f.text(mid, y - 8, text, 14, tone, anchor="middle", room=abs(xs[b] - xs[a]) - 10)
            f.arrow(x1, y, x2, y, tone=tone, dashed=how in ("답", "사라짐"))
            if how == "사라짐": f.cross(x2 + (10 if x2 > x1 else -10), y)
        y += step
    f.note(note, int(end + 14)) if note else f.end(int(end)); f.put(name)
