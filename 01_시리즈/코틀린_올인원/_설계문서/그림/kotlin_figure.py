"""코틀린 올인원의 설명 그림에서 자주 쓰는 모양이에요. 색과 글자 규칙은 99_가이드/도구/wiki_figure.py가 지켜요.

파트마다 코틀린_그림_NN.py에 그림을 적고, 시리즈 폴더에서 이렇게 다시 만들어요.
    python3 _설계문서/그림/코틀린_그림_30.py
"""
import sys
from pathlib import Path

SERIES = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(SERIES.parents[1] / "99_가이드" / "도구"))
from wiki_figure import Figure, text_width  # noqa: E402


class Part:
    """파트 하나의 그림을 모아 만들어요. 그림 이름은 NN-MM_영문-슬러그예요."""

    def __init__(self, folder):
        self.assets = SERIES / folder / "assets"

    def save(self, figure, name):
        figure.save(self.assets / f"{name}.svg")
        print("그림:", name)

    def chain(self, name, title, items, note, desc, labels=(), height=64):
        """왼쪽에서 오른쪽으로 이어지는 상자 2~4개. items는 (글, 작은 글, 색), labels는 화살표의 글이에요."""
        count = len(items)
        gap = {2: 200, 3: 104, 4: 62}[count]
        width = (672 - gap * (count - 1)) / count
        figure = Figure(title, height=64 + height + 24 + 64, desc=desc)
        for i, (text, sub, tone) in enumerate(items):
            x = 24 + i * (width + gap)
            figure.box(x, 64, width, height, text, sub=sub, tone=tone)
            if i:
                label = labels[i - 1] if labels else ""
                figure.arrow(x - gap, 64 + height / 2, x, 64 + height / 2, label, tone="main")
        figure.note(note)
        self.save(figure, name)

    def compare(self, name, title, sides, note, desc):
        """왼쪽과 오른쪽을 같은 배치로 견줘요. sides는 (제목, 색, 줄 목록) 둘이고, 줄이 `로 시작하면 코드예요."""
        rows = max(len(lines) for _, _, lines in sides)
        height = 44 + rows * 24 + 8
        figure = Figure(title, height=60 + height + 16 + 64, desc=desc)
        for i, (head, tone, lines) in enumerate(sides):
            x = 24 + i * 344
            figure.panel(x, 60, 328, height, head, tone=tone)
            for k, line in enumerate(lines):
                y = 60 + 52 + k * 24
                if line.startswith("`"):
                    figure.code(x + 14, y, line[1:], tone, room=304)
                elif line:
                    figure.text(x + 14, y, line, 14, "plain", room=304)
        figure.note(note)
        self.save(figure, name)

    def timeline(self, name, title, lanes, end, note, desc, unit="ms", step=None, label=112):
        """시간이 길이인 막대. lanes는 (이름, [(시작, 끝, 글, 색), …])이고, 끝이 None이면 그 순간의 점이에요."""
        left, right = 24 + label, 696
        scale = (right - left) / end
        lane_height = 46
        figure = Figure(title, height=62 + lane_height * len(lanes) + 34 + 64, desc=desc)
        at = lambda t: left + t * scale
        bottom = 62 + lane_height * len(lanes)
        step = step or end / 4
        ticks = [step * i for i in range(int(end / step) + 1)]
        for t in ticks:
            figure.line(at(t), 58, at(t), bottom, dashed=True, width=1)
            anchor = "end" if t == ticks[-1] and at(t) > 680 else "middle"
            figure.text(at(t), bottom + 18, f"{t:g}{unit if t == ticks[-1] else ''}", 13, "rest", anchor=anchor)
        for i, (who, spans) in enumerate(lanes):
            y = 62 + i * lane_height
            figure.text(24, y + 26, who, 14, "plain", bold=True, room=label - 6)
            for start, stop, text, tone in spans:
                if stop is None:
                    figure.shapes.append(f'<circle cx="{at(start):g}" cy="{y + 21:g}" r="6" fill="{COLOR[tone]}"/>')
                    if text:
                        figure.text(at(start) + 10, y + 26, text, 13, tone)
                elif tone == "empty":
                    figure.empty(at(start), y + 5, (stop - start) * scale, 32, text)
                else:
                    figure.box(at(start), y + 5, (stop - start) * scale, 32, text, tone=tone, size=13, bold=False)
        figure.note(note)
        self.save(figure, name)

    def pairs(self, name, title, rows, note, desc, widths=(146, 336, 142)):
        """한 일 → 코드 → 결과. rows는 (한 일, 코드, 결과, 색) 또는 끝에 '없어서 문제인 것'을 더한 것이에요."""
        def draw(height):
            figure = Figure(title, height=height, desc=desc)
            y = 60
            for action, code, result, tone, *miss in rows:
                y = figure.pair(y, "", action, code, result, tone=tone, miss=miss[0] if miss else "", widths=widths)
            return figure, y
        _, y = draw(2000)
        figure, _ = draw(int(y + 64))
        figure.note(note)
        self.save(figure, name)

    def rows(self, name, title, rows, note, desc, left=190):
        """이름과 설명이 한 줄씩. rows는 (이름, 설명, 색)이에요. 위에서 아래로 읽는 차례나 층에 써요."""
        figure = Figure(title, height=60 + 50 * len(rows) + 8 + 64, desc=desc)
        for i, (head, text, tone) in enumerate(rows):
            y = 60 + i * 50
            figure.box(24, y, left, 40, head, tone=tone, size=14)
            figure.box(24 + left + 8, y, 672 - left - 8, 40, "")
            figure.text(24 + left + 22, y + 25, text, 14, "plain", room=672 - left - 32)
        figure.note(note)
        self.save(figure, name)

    def branch(self, name, title, question, answers, note, desc):
        """물음 하나에 갈림길 2~4개. answers는 (조건, 고를 것, 작은 글, 색)이에요."""
        count = len(answers)
        width = (672 - 16 * (count - 1)) / count
        figure = Figure(title, height=60 + 44 + 58 + 66 + 16 + 64, desc=desc)
        figure.box(170, 60, 380, 44, question, tone="plan")
        for i, (when, pick, sub, tone) in enumerate(answers):
            x = 24 + i * (width + 16)
            middle = x + width / 2
            start = 190 + (340 / max(count - 1, 1)) * i
            figure.arrow(start, 104, middle, 162, tone="rest")
            figure.box(x, 162, width, 66, pick, sub=f"{when}\n{sub}" if sub else when, tone=tone)
        figure.note(note)
        self.save(figure, name)


COLOR = {"main": "#2F6FEB", "shared": "#E8590C", "plan": "#7048E8", "good": "#2B8A3E", "bad": "#E03131", "now": "#F59F00", "rest": "#868E96", "plain": "#1F2328"}
