"""
자바 올인원 — 장면 기반 SVG 애니메이션 생성기
=================================================

장면(scene) 목록과 "각 요소가 어느 장면에서 보이는지 / 어디로 움직이는지"만 적으면
CSS @keyframes 퍼센트를 자동으로 계산해 Obsidian에서 바로 재생되는 SVG를 만들어요.

규칙은 _설계문서/애니메이션_가이드.md 를 따릅니다.
- 카드 배경, 제목·부제, 글꼴 스택, 색 문법(파랑=스레드 개인, 주황=힙, 보라=클래스 …)
- 하단 자막 바(🟨) + 장면 진행 점
- 장면 전환 0.5초, 마지막 장면 유지 후 처음으로
- prefers-reduced-motion 이면 애니메이션을 끄고 마지막 장면을 보여줌

사용 예
-------
    from svg_anim import Anim, C
    a = Anim(800, 480, "제목", "부제", "설명(desc)",
             scenes=[(3, "① 첫 장면 자막"), (3, "② 둘째 장면"), (4, "③ 마지막(요약)")])
    a.static(a.panel(24, 64, 300, 360, "계산"))
    a.add(a.box(40, 100, 120, 30, "orange", "Node"), show=[2, 3])
    a.add(a.box(40, 100, 120, 30, "blue", "key"), show=[1, 2, 3], pos={2: (0, 40)})
    open("out.svg", "w").write(a.render())
"""

from __future__ import annotations

from html import escape as _esc

# ── 색 문법 ─────────────────────────────────────────────────────────────
# 이름: (선/강조, 채움/배경)
C = {
    "blue":   ("#2F6FEB", "#E7F0FF"),   # 스레드 개인 영역: 스택·프레임·지역 변수·스레드
    "orange": ("#E8590C", "#FFF0E6"),   # 힙·객체: 모두가 공유
    "purple": ("#7048E8", "#F3F0FF"),   # 클래스·메타데이터·바이트코드
    "green":  ("#2B8A3E", "#EBFBEE"),   # 정상·완료·살아 있는 객체
    "yellow": ("#F59F00", "#FFF3BF"),   # 지금 이 순간·현재 위치·자막
    "red":    ("#E03131", "#FFF5F5"),   # 오류·경쟁·가비지·위험
    "gray":   ("#868E96", "#F1F3F5"),   # 비활성·지난 상태·OS/하드웨어
}
TEXT = "#1F2328"
SUB = "#4B5563"
MUTED = "#6B7280"
CARD_BG = "#FBFAF7"
CARD_STROKE = "#E7E3DA"
PANEL_BG = "#FFFFFF"
PANEL_STROKE = "#D6D2C8"

FONT = "'Pretendard','Apple SD Gothic Neo','Noto Sans KR','Noto Sans CJK KR',system-ui,sans-serif"
MONO = "'SF Mono','JetBrains Mono',Menlo,Consolas,monospace"

TRANSITION = 0.5  # 장면 전환 시간(초)


def esc(s: str) -> str:
    return _esc(str(s), quote=True)


class Anim:
    def __init__(self, width: int, height: int, title: str, subtitle: str, desc: str,
                 scenes: list[tuple[float, str]]):
        assert 3 <= len(scenes) <= 9, "장면은 3~9개"
        self.w, self.h = width, height
        self.title, self.subtitle, self.desc = title, subtitle, desc
        self.scenes = scenes
        self.n = len(scenes)
        self.starts = []
        t = 0.0
        for dur, _ in scenes:
            self.starts.append(t)
            t += dur
        self.total = t
        assert scenes[-1][0] >= 2 + TRANSITION, "마지막 장면은 2초 이상 유지"
        self._static: list[str] = []
        self._top: list[str] = []      # 애니메이션 요소보다 위에 그릴 정적 요소
        self._anim: list[tuple[str, list[tuple[bool, tuple[float, float]]]]] = []

    # ── 요소 등록 ─────────────────────────────────────────────────────
    def static(self, svg: str) -> None:
        """항상 보이고 움직이지 않는 요소"""
        self._static.append(svg)

    def top(self, svg: str) -> None:
        """항상 보이고 움직이지 않지만, 움직이는 요소(강조 띠 등)보다 위에 그려야 하는 요소"""
        self._top.append(svg)

    def add(self, svg: str, show=None, pos: dict | None = None) -> None:
        """
        show: 보이는 장면 번호들(1부터). None이면 전 장면.
        pos : {장면번호: (dx, dy)} — 그 장면에서의 이동량. 지정 안 한 장면은 직전 값 유지(처음엔 0,0).
        """
        vis = set(range(1, self.n + 1)) if show is None else set(show)
        pos = pos or {}
        states = []
        cur = (0.0, 0.0)
        for i in range(1, self.n + 1):
            if i in pos:
                cur = pos[i]
            states.append((i in vis, cur))
        if all(s == states[0] for s in states) and states[0][0] and states[0][1] == (0.0, 0.0):
            self._static.append(svg)
        else:
            self._anim.append((svg, states))

    # ── 그리기 도구 ───────────────────────────────────────────────────
    @staticmethod
    def text(x, y, s, size=13, color=TEXT, anchor="start", weight=None, mono=False, extra=""):
        w = f' font-weight="{weight}"' if weight else ""
        cls = ' class="m"' if mono else ""
        return (f'<text x="{x}" y="{y}" font-size="{size}" fill="{color}" '
                f'text-anchor="{anchor}"{w}{cls}{extra}>{esc(s)}</text>')

    @staticmethod
    def rect(x, y, w, h, fill, stroke=None, rx=7, sw=1.5, dash=None):
        s = f' stroke="{stroke}" stroke-width="{sw}"' if stroke else ""
        d = f' stroke-dasharray="{dash}"' if dash else ""
        return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="{fill}"{s}{d}/>'

    def box(self, x, y, w, h, color, label, size=12.5, mono=True, bold=False, label_color=TEXT, dash=None):
        line, fill = C[color]
        return (self.rect(x, y, w, h, fill, line, rx=7, dash=dash)
                + self.text(x + w / 2, y + h / 2 + size * 0.36, label, size=size, color=label_color,
                            anchor="middle", mono=mono, weight="700" if bold else None))

    def panel(self, x, y, w, h, label=None, label_color=MUTED):
        out = self.rect(x, y, w, h, PANEL_BG, PANEL_STROKE, rx=10)
        if label:
            out += self.text(x + 14, y + 20, label, size=12.5, color=label_color, weight="700")
        return out

    @staticmethod
    def arrow(x1, y1, x2, y2, color="gray", sw=1.8, dash=None):
        col = C[color][0] if color in C else color
        d = f' stroke-dasharray="{dash}"' if dash else ""
        mid = color if color in C else "gray"
        return (f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="{col}" stroke-width="{sw}"{d} '
                f'marker-end="url(#ar-{mid})"/>')

    @staticmethod
    def path_arrow(d, color="gray", sw=1.8, dash=None):
        col = C[color][0]
        ds = f' stroke-dasharray="{dash}"' if dash else ""
        return f'<path d="{d}" fill="none" stroke="{col}" stroke-width="{sw}"{ds} marker-end="url(#ar-{color})"/>'

    @staticmethod
    def badge(x, y, s, color="yellow", size=12):
        """작은 알약 모양 라벨"""
        line, fill = C[color]
        # 한글·이모지는 글자 폭이 거의 size, 영문·숫자·기호는 그 0.6배쯤
        w = max(26, sum(size * (0.94 if ord(ch) >= 0x1100 and not 0x2000 <= ord(ch) < 0x2E80 else 0.6) for ch in s) + 14)
        return (f'<rect x="{x}" y="{y}" width="{w:.1f}" height="{size + 10}" rx="{(size + 10) / 2}" '
                f'fill="{fill}" stroke="{line}" stroke-width="1.2"/>'
                f'<text x="{x + w / 2:.1f}" y="{y + size + 3.5}" font-size="{size}" fill="{TEXT}" '
                f'text-anchor="middle" font-weight="700">{esc(s)}</text>')

    # ── 렌더링 ────────────────────────────────────────────────────────
    def _pct(self, t: float) -> str:
        return f"{max(0.0, min(100.0, t / self.total * 100)):.2f}%"

    def _css_state(self, st):
        vis, (dx, dy) = st
        out = f"opacity:{1 if vis else 0}"
        if dx or dy:
            out += f";transform:translate({dx}px,{dy}px)"
        else:
            out += ";transform:translate(0px,0px)"
        return out

    def _keyframes(self, name, states):
        pts = [(0.0, states[0])]
        for i in range(1, self.n):
            s = self.starts[i]
            pts.append((s, states[i - 1]))
            pts.append((s + TRANSITION, states[i]))
        pts.append((self.total - TRANSITION, states[-1]))
        pts.append((self.total, states[0]))
        # 같은 퍼센트가 겹치지 않게 정리
        frames = []
        for t, st in pts:
            p = self._pct(t)
            if frames and frames[-1][0] == p:
                frames[-1] = (p, st)
            else:
                frames.append((p, st))
        # 앞뒤와 상태가 같은 중간 프레임은 보간 결과가 같으므로 생략 (파일 크기 절약)
        slim = [frames[0]]
        for k in range(1, len(frames) - 1):
            if not (frames[k][1] == frames[k - 1][1] == frames[k + 1][1]):
                slim.append(frames[k])
        slim.append(frames[-1])
        body = "".join(f"{p}{{{self._css_state(st)}}}" for p, st in slim)
        return f"@keyframes {name}{{{body}}}"

    def _captions(self):
        bar_y = self.h - 50
        out = [self.rect(24, bar_y, self.w - 48, 32, C["yellow"][1], C["yellow"][0], rx=8, sw=1.2)]
        # 진행 점 (정적 회색 + 장면별 노란 점)
        dots_x0 = self.w - 40 - (self.n - 1) * 14
        for i in range(self.n):
            out.append(f'<circle cx="{dots_x0 + i * 14}" cy="{bar_y + 16}" r="4" fill="#E7E3DA"/>')
        caps = []
        for i, (_, cap) in enumerate(self.scenes, start=1):
            caps.append((self.text(36, bar_y + 21, cap, size=13.5, color=TEXT, weight="600"), [i]))
            caps.append((f'<circle cx="{dots_x0 + (i - 1) * 14}" cy="{bar_y + 16}" r="4.5" fill="{C["yellow"][0]}"/>', [i]))
        return out, caps

    def render(self) -> str:
        markers = "".join(
            f'<marker id="ar-{k}" viewBox="0 0 10 10" refX="8.5" refY="5" markerWidth="4.2" '
            f'markerHeight="4.2" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="{v[0]}"/></marker>'
            for k, v in C.items())
        cap_static, cap_anim = self._captions()
        for svg, show in cap_anim:
            self.add(svg, show=show)

        css = [f"text{{font-family:{FONT}}}", f".m{{font-family:{MONO}}}"]
        reduced = []
        groups = []
        names: dict[tuple, str] = {}  # 상태가 같은 요소들은 클래스 하나를 같이 써요
        for svg, states in self._anim:
            key = tuple(states)
            if key not in names:
                name = f"k{len(names)}"
                names[key] = name
                css.append(self._keyframes(name, states))
                css.append(f".{name}{{{self._css_state(states[0])};"
                           f"animation:{name} {self.total:g}s ease-in-out infinite}}")
                reduced.append(f".{name}{{animation:none;{self._css_state(states[-1])}}}")
            groups.append(f'<g class="{names[key]}">{svg}</g>')
        css.append("@media (prefers-reduced-motion: reduce){" + "".join(reduced) + "}")

        head = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {self.w} {self.h}" '
                f'width="{self.w}" height="{self.h}" role="img">'
                f'<title>{esc(self.title)}</title><desc>{esc(self.desc)}</desc>'
                f'<defs>{markers}</defs><style>{"".join(css)}</style>')
        card = (self.rect(0.75, 0.75, self.w - 1.5, self.h - 1.5, CARD_BG, CARD_STROKE, rx=16)
                + self.text(28, 40, self.title, size=20, weight="700")
                + self.text(self.w - 28, 40, self.subtitle, size=13, color=MUTED, anchor="end"))
        body = "\n".join([card] + self._static + cap_static + groups + self._top)
        return f"{head}\n{body}\n</svg>\n"
