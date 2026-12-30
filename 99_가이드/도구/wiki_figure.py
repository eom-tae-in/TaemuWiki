"""위키의 설명 그림(SVG)을 만드는 작은 도구예요. 글씨는 Pretendard이고, 저장할 때 그림 안에 넣어요(svg_font.py).
글꼴을 넣는 데만 fonttools와 brotli가 필요해요: pip install fonttools brotli

색, 글자 크기, 카드 배경이 정해져 있어서 어느 시리즈에서 만들어도 같은 모양이 나와요.
글자가 상자나 화면을 벗어나거나 서로 겹치면 저장하지 않고 오류를 내요.

    from wiki_figure import Figure
    f = Figure("요청은 서버를 거쳐 데이터베이스에 닿아요", height=150, desc="앱, 서버, DB가 차례로 이어진 그림")
    f.box(24, 70, 150, 60, "앱", sub="버튼을 누름", tone="main")
    f.box(285, 70, 150, 60, "서버")
    f.arrow(174, 100, 285, 100, "요청", tone="main")
    f.save("assets/예시.svg")
"""
import re
import unicodedata
from html import escape
from pathlib import Path

WIDTH = 720          # Obsidian 기본 본문 너비(700px)와 거의 같아서 글자가 줄어들지 않아요
MIN_SIZE = 13        # 이보다 작은 글자는 못 써요
FONT = "Pretendard,'Apple SD Gothic Neo','Noto Sans KR',system-ui,sans-serif"
CODE = "'SF Mono',Menlo,'JetBrains Mono',Consolas,monospace,Pretendard"

# 이름: (선, 채움, 글자). 색에는 늘 뜻이 있어요
TONES = {
    "main":   ("#2F6FEB", "#E7F0FF", "#1D4FB8"),  # 지금 따라가는 것: 요청, 데이터, 주인공
    "shared": ("#E8590C", "#FFF0E6", "#B8440A"),  # 여럿이 함께 쓰는 것, 특히 볼 곳
    "plan":   ("#7048E8", "#F3F0FF", "#5532C4"),  # 규칙, 설정, 설계도
    "good":   ("#2B8A3E", "#EBFBEE", "#23713A"),  # 정상, 완료
    "bad":    ("#E03131", "#FFF5F5", "#C92A2A"),  # 실패, 낭비, 위험
    "now":    ("#F59F00", "#FFF3BF", "#1F2328"),  # 지금 이 순간, 한 줄 결론
    "rest":   ("#868E96", "#F1F3F5", "#4B5563"),  # 배경, 지난 상태
    "plain":  ("#D6D2C8", "#FFFFFF", "#1F2328"),  # 뜻을 따로 주지 않은 상자
}


def text_width(text, size, code=False):
    """Pretendard의 글자 너비를 조금 넉넉히 잡은 값이에요."""
    total = 0.0
    for ch in text:
        if code:
            total += 1.0 if unicodedata.east_asian_width(ch) in "WF" else 0.61
        elif unicodedata.east_asian_width(ch) in "WFA":
            total += 0.88
        elif ch == " ":
            total += 0.27
        elif ch.isupper() or ch in "mMW@%":
            total += 0.72
        elif ch in "ijl.,:;'|!()[]·":
            total += 0.34
        else:
            total += 0.59
    return total * size


class Figure:
    def __init__(self, title, height, desc, width=WIDTH):
        self.title, self.desc, self.w, self.h = title, desc, width, height
        self.shapes, self.labels, self.boxes = [], [], []
        self.text(24, 40, title, size=19, bold=True)

    # ---- 글자 ----
    def text(self, x, y, text, size=15, tone="plain", bold=False, anchor="start", code=False, room=None):
        """(x, y)는 글자의 밑줄 자리예요. room을 주면 그 너비 안에 들어가는지 확인해요."""
        text = text.replace("✕", "×")      # Pretendard에 없는 글자예요
        if size < MIN_SIZE:
            raise ValueError(f"글자가 너무 작아요({size}): {text}")
        w = text_width(text, size, code)
        if room is not None and w > room:
            raise ValueError(f"글자가 상자보다 넓어요({w:.0f} > {room:.0f}): {text}")
        left = {"start": x, "middle": x - w / 2, "end": x - w}[anchor]
        if left < 8 or left + w > self.w - 8 or y > self.h - 8:
            raise ValueError(f"글자가 그림 밖으로 나가요: {text}")
        self.boxes.append((left, y - size * 0.8, left + w, y + size * 0.15, text))
        weight = ' font-weight="700"' if bold else ""
        family = f' class="mono" font-family="{CODE}" style="font-variant-ligatures:none"' if code else ""
        self.labels.append(f'<text x="{x:g}" y="{y:g}" font-size="{size}" fill="{TONES[tone][2]}" '
                           f'text-anchor="{anchor}"{weight}{family}>{escape(text)}</text>')

    # ---- 모양 ----
    def box(self, x, y, w, h, text="", sub="", tone="plain", size=15, code=False, dashed=False, bold=True):
        """상자. text는 이름, sub는 아래의 작은 설명이에요. 줄은 \\n으로 나눠요."""
        line, fill, _ = TONES[tone]
        dash = ' stroke-dasharray="5 4"' if dashed else ""
        self.shapes.append(f'<rect x="{x:g}" y="{y:g}" width="{w:g}" height="{h:g}" rx="8" fill="{fill}" '
                           f'stroke="{line}" stroke-width="1.5"{dash}/>')
        rows = [(t, size, bold, tone) for t in text.split("\n") if t]
        small = [t for t in sub.split("\n") if t]
        fits = all(text_width(t, 14) <= w - 12 for t in small) and sum(s * 1.35 for _, s, _, _ in rows) + 18.9 * len(small) <= h - 4
        rows += [(t, 14 if fits else 13, False, "rest") for t in small]      # 자리가 되면 14, 아니면 13
        tall = sum(s * 1.35 for _, s, _, _ in rows)
        if tall > h:
            raise ValueError(f"상자가 낮아요({tall:.0f} > {h}): {text}")
        at = y + (h - tall) / 2
        for t, s, b, color in rows:
            self.text(x + w / 2, at + s * 1.02, t, s, color, b, "middle", code, room=w - 8)
            at += s * 1.35

    def empty(self, x, y, w, h, text=""):
        """비어 있거나 낭비되는 자리. 빗금이라 색을 못 봐도 구분돼요."""
        self.shapes.append(f'<rect x="{x:g}" y="{y:g}" width="{w:g}" height="{h:g}" rx="4" fill="url(#hatch)" '
                           f'stroke="{TONES["bad"][0]}" stroke-dasharray="4 3"/>')
        if text:
            self.text(x + w / 2, y + h / 2 + 5, text, 14, "bad", True, "middle", room=w - 6)

    def panel(self, x, y, w, h, title="", tone="plain"):
        """여러 상자를 묶는 큰 틀. 제목은 왼쪽 위에 적어요."""
        line = TONES[tone][0]
        self.shapes.append(f'<rect x="{x:g}" y="{y:g}" width="{w:g}" height="{h:g}" rx="10" fill="#FFFFFF" '
                           f'stroke="{line}" stroke-width="1.5"/>')
        if title:
            self.text(x + 14, y + 25, title, 15, tone, True, room=w - 28)

    def line(self, x1, y1, x2, y2, tone="rest", dashed=False, width=2):
        dash = ' stroke-dasharray="5 4"' if dashed else ""
        self.shapes.append(f'<path d="M{x1:g} {y1:g}L{x2:g} {y2:g}" stroke="{TONES[tone][0]}" '
                           f'stroke-width="{width}" fill="none"{dash}/>')

    def arrow(self, x1, y1, x2, y2, text="", tone="rest", dashed=False, above=True):
        """화살표. 라벨은 선 위(above=False면 아래)에 적어요."""
        dash = ' stroke-dasharray="5 4"' if dashed else ""
        self.shapes.append(f'<path d="M{x1:g} {y1:g}L{x2:g} {y2:g}" stroke="{TONES[tone][0]}" stroke-width="2" '
                           f'fill="none" marker-end="url(#tip-{tone})"{dash}/>')
        if text:
            if abs(x2 - x1) < abs(y2 - y1):    # 세로 화살표는 오른쪽에
                self.text(max(x1, x2) + 8, (y1 + y2) / 2 + 5, text, 14, tone)
            else:
                self.text((x1 + x2) / 2, min(y1, y2) + (-8 if above else 20), text, 14, tone, anchor="middle")

    # ---- 코드와 결과를 짝짓기 ----
    def code(self, x, y, text, tone="plain", size=13, room=None):
        """고정폭 글 한 줄. [[이렇게]] 감싼 곳만 굵고 진하게 나와서 볼 곳이 보여요."""
        parts = re.split(r"\[\[(.+?)\]\]", text)
        self.text(x, y, "".join(parts), size, "plain", code=True, room=room)
        spans = "".join(f'<tspan font-weight="700" fill="{TONES[tone][2]}" text-decoration="underline">{escape(p)}</tspan>'
                        if i % 2 else f'<tspan fill="{TONES["rest"][2]}">{escape(p)}</tspan>'
                        for i, p in enumerate(parts) if p)
        head = self.labels[-1].split(">", 1)[0]
        self.labels[-1] = f'{head.replace("mono", "code", 1)} xml:space="preserve">{spans}</text>'

    def pair(self, y, n, action, code, result, tone="good", sub="", miss="", widths=(146, 336, 142)):
        """한 줄에 '한 일 → 실제로 나간 코드나 SQL → 결과'를 놓아요. code와 result는 \\n으로 줄을 나눠요.
        n은 차례를 나타내는 번호예요. 차례가 뜻이 없으면 ""로 비워요. miss에는 코드에 '없어서' 문제가 된 것을 적어요.
        다음 줄의 y를 돌려줘요."""
        lines, outs = code.split("\n"), result.split("\n")
        h = max(54, 20 + 20 * (len(lines) + bool(miss)), 16 + 21 * len(outs))
        a, c, r = widths
        gap = (self.w - 48 - a - c - r) / 2
        x1, x2, x3 = 24, 24 + a + gap, 24 + a + c + gap * 2
        self.box(x1, y, a, h, f"{n} {action}".strip(), sub=sub)
        self.box(x2, y, c, h, "")
        top = y + (h - 20 * (len(lines) + bool(miss))) / 2
        for i, line in enumerate(lines):
            self.code(x2 + 12, top + 15 + 20 * i, line, tone, room=c - 20)
        if miss:
            self.text(x2 + 12, top + 15 + 20 * len(lines), miss, 13, "bad", bold=True, room=c - 20)
        self.box(x3, y, r, h, outs[0], sub="\n".join(outs[1:]), tone=tone)
        self.arrow(x1 + a, y + h / 2, x2, y + h / 2)
        self.arrow(x2 + c, y + h / 2, x3, y + h / 2, tone=tone)
        return y + h + 12

    def note(self, text, y=None):
        """맨 아래의 한 줄. 그림만 보면 잘못 읽을 수 있을 때만 넣어요. 제목과 같은 말이면 넣지 않아요."""
        y = self.h - 60 if y is None else y
        line, fill, _ = TONES["now"]
        self.shapes.append(f'<rect x="24" y="{y:g}" width="{self.w - 48}" height="40" rx="8" fill="{fill}" stroke="{line}"/>')
        self.text(40, y + 25, text, 15, "now", True, room=self.w - 80)

    # ---- 저장 ----
    def save(self, path):
        for i, a in enumerate(self.boxes):
            for b in self.boxes[i + 1:]:
                if a[0] < b[2] and b[0] < a[2] and a[1] < b[3] and b[1] < a[3]:
                    raise ValueError(f"글자가 겹쳐요: {a[4]!r} 와 {b[4]!r}")
        tips = "".join(f'<marker id="tip-{k}" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" '
                       f'orient="auto-start-reverse"><path d="M0 0L10 5L0 10z" fill="{v[0]}"/></marker>'
                       for k, v in TONES.items() if f"tip-{k})" in "".join(self.shapes))
        hatch = ('<pattern id="hatch" width="7" height="7" patternUnits="userSpaceOnUse" patternTransform="rotate(45)">'
                 '<rect width="7" height="7" fill="#FFF5F5"/><path d="M0 0V7" stroke="#E03131" stroke-width="1.6" '
                 'opacity=".45"/></pattern>')
        out = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {self.w} {self.h}" role="img" '
               f'aria-labelledby="t d" font-family="{FONT}">',
               f'<title id="t">{escape(self.title)}</title>', f'<desc id="d">{escape(self.desc)}</desc>',
               f'<defs>{tips}{hatch}</defs>',
               f'<rect x="1" y="1" width="{self.w - 2}" height="{self.h - 2}" rx="16" fill="#FBFAF7" '
               f'stroke="#E7E3DA" stroke-width="1.5"/>', *self.shapes, *self.labels, "</svg>"]
        path = Path(path)
        path.parent.mkdir(parents=True, exist_ok=True)
        svg = "\n".join(out) + "\n"
        try:
            from svg_font import embed
            svg = embed(svg)
        except ImportError:
            print("글꼴을 그림에 넣지 못했어요. pip install fonttools brotli 뒤에 svg_font.py를 돌려 주세요:", path)
        path.write_text(svg, encoding="utf-8")
        return path
