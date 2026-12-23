"""위키의 설명 그림(SVG)을 만드는 작은 도구예요. 파이썬 표준 라이브러리만 써요.

색, 글자 크기, 카드 배경이 정해져 있어서 어느 시리즈에서 만들어도 같은 모양이 나와요.
글자가 상자나 화면을 벗어나거나 서로 겹치면 저장하지 않고 오류를 내요.

    from wiki_figure import Figure
    f = Figure("요청은 서버를 거쳐 데이터베이스에 닿아요", height=200, desc="앱, 서버, DB가 차례로 이어진 그림")
    f.box(24, 70, 150, 60, "앱", sub="버튼을 누름", tone="main")
    f.box(285, 70, 150, 60, "서버")
    f.arrow(174, 100, 285, 100, "① 요청", tone="main")
    f.note("화살표의 번호가 일어나는 순서예요.")
    f.save("assets/예시.svg")
"""
import unicodedata
from html import escape
from pathlib import Path

WIDTH = 720          # Obsidian 기본 본문 너비(700px)와 거의 같아서 글자가 줄어들지 않아요
MIN_SIZE = 13        # 이보다 작은 글자는 못 써요
FONT = "'Pretendard','Apple SD Gothic Neo','Noto Sans KR',system-ui,sans-serif"
CODE = "'SF Mono','JetBrains Mono',Menlo,Consolas,'Apple SD Gothic Neo',monospace"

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
    """글꼴이 달라도 넘치지 않게 조금 넉넉히 잡은 글자 너비예요."""
    total = 0.0
    for ch in text:
        if code:
            total += 1.0 if unicodedata.east_asian_width(ch) in "WF" else 0.61
        elif unicodedata.east_asian_width(ch) in "WFA":
            total += 0.92
        elif ch == " ":
            total += 0.27
        elif ch.isupper() or ch in "MW@%":
            total += 0.70
        elif ch in "il.,:;'|!()[]":
            total += 0.33
        else:
            total += 0.59
    return total * size


class Figure:
    def __init__(self, title, height, desc, width=WIDTH):
        self.title, self.desc, self.w, self.h = title, desc, width, height
        self.shapes, self.labels, self.boxes = [], [], []
        self.text(24, 38, title, size=18, bold=True)

    # ---- 글자 ----
    def text(self, x, y, text, size=15, tone="plain", bold=False, anchor="start", code=False, room=None):
        """(x, y)는 글자의 밑줄 자리예요. room을 주면 그 너비 안에 들어가는지 확인해요."""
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
        family = f' font-family="{CODE}"' if code else ""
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
        rows += [(t, 13, False, "rest" if tone == "plain" else tone) for t in sub.split("\n") if t]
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

    def note(self, text, y=None):
        """맨 아래의 한 줄 결론. 그림에서 하나만 가져간다면 이것이에요."""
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
        path.write_text("\n".join(out) + "\n", encoding="utf-8")
        return path
