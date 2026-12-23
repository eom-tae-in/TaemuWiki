#!/usr/bin/env python3
"""스프링 올인원 애니메이션 도구: 단계별 장면을 적으면 CSS 애니메이션 SVG 한 장을 만들어요.

사용법: python3 .tools/anim.py            scenes/ 의 모든 장면을 다시 만들기
        python3 .tools/anim.py 09-13     지정한 장만
장면 파일은 scenes/<장ID>-<영문>.py 이고, `S = Scene(...)`를 정의해요.
on=(a, b)는 "a단계 시작부터 b단계 끝까지 보임"(1부터), on=None은 항상 보임이에요.
"""
import runpy
import sys
from html import escape
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
C = {"flow": "#2F6FEB", "ok": "#2B8A3E", "bad": "#E03131", "warn": "#E8590C", "aux": "#868E96", "ink": "#212529"}
BG = {"flow": "#EDF2FF", "ok": "#EBFBEE", "bad": "#FFF5F5", "warn": "#FFF4E6", "aux": "#F1F3F5", "ink": "#FFFFFF"}
SANS = "'Pretendard','Apple SD Gothic Neo','Noto Sans KR','Noto Sans CJK KR','Malgun Gothic',system-ui,sans-serif"
MONO = "'JetBrains Mono','SF Mono',Menlo,Consolas,'D2Coding','Noto Sans KR','Noto Sans CJK KR',monospace"


class Scene:
    def __init__(self, title, desc, steps, h=460, hold=1.6, head=None):
        self.title, self.desc, self.h, self.head = title, desc, h, head or title
        self.steps = steps                       # [(초, 캡션), ...]
        self.t = [0.0]
        for d, _ in steps:
            self.t.append(self.t[-1] + d)
        self.t[-1] += hold
        self.total = self.t[-1]
        self.body, self.css, self.n = [], [], 0
        self._frame()

    # ---- 시간표 -------------------------------------------------------------
    def _pct(self, sec):
        return f"{max(0.0, min(100.0, sec / self.total * 100)):.2f}%"

    def _cls(self, on):
        """보였다가 사라지는 요소의 클래스. 마지막 단계에 보이는 것만 정지 화면에 남아요."""
        if on is None:
            return ""
        a, b = on
        n = len(self.steps)
        s, e, f = self.t[a - 1], self.t[b], 0.25
        self.n += 1
        k = f"a{self.n}"
        last = b >= n
        ks = []
        if a == 1:
            ks.append("0%{opacity:1}")
        else:
            ks += ["0%{opacity:0}", f"{self._pct(s)}{{opacity:0}}", f"{self._pct(s + f)}{{opacity:1}}"]
        if last:
            ks += [f"{self._pct(self.total - 0.2)}{{opacity:1}}", f"100%{{opacity:{1 if a == 1 else 0}}}"]
        else:
            ks += [f"{self._pct(e)}{{opacity:1}}", f"{self._pct(e + 0.2)}{{opacity:0}}"]
            ks += [f"{self._pct(self.total - 0.2)}{{opacity:0}}", "100%{opacity:1}"] if a == 1 else ["100%{opacity:0}"]
        self.css.append(f"@keyframes {k}{{{''.join(ks)}}}.{k}{{opacity:{1 if last else 0};animation:{k} {self.total:.1f}s linear infinite}}")
        return k

    def _put(self, inner, on):
        k = self._cls(on)
        self.body.append(f'<g class="{k}">{inner}</g>' if k else inner)
        return self

    # ---- 도형 ---------------------------------------------------------------
    @staticmethod
    def _t(x, y, s, size=13, color="#212529", anchor="middle", weight=400, mono=False, style=""):
        m = ' class="m"' if mono else ""
        return (f'<text x="{x}" y="{y}" font-size="{size}" fill="{color}" text-anchor="{anchor}" '
                f'font-weight="{weight}"{m}{style}>{escape(s)}</text>')

    def _frame(self):
        self.body.append(f'<rect x="1" y="1" width="798" height="{self.h - 2}" rx="16" fill="#FBFAF7" stroke="#E7E3DA" stroke-width="2"/>')
        self.body.append(self._t(28, 38, self.head, 18, anchor="start", weight=700))
        n = len(self.steps)
        x0 = 772 - (n - 1) * 30 - 11
        for i in range(n):
            x = x0 + i * 30
            self.body.append(f'<circle cx="{x}" cy="33" r="11" fill="#E9ECEF"/>' + self._t(x, 37.5, str(i + 1), 12, "#868E96", weight=700))
            self._put(f'<circle cx="{x}" cy="33" r="11" fill="{C["flow"]}"/>' + self._t(x, 37.5, str(i + 1), 12, "#FFFFFF", weight=700), (i + 1, i + 1))
        y = self.h - 52
        self.body.append(f'<rect x="20" y="{y}" width="760" height="36" rx="10" fill="#FFFFFF" stroke="#E7E3DA"/>')
        for i, (_, cap) in enumerate(self.steps):
            self._put(self._t(400, y + 23, cap, 14, weight=600), (i + 1, i + 1))

    def box(self, x, y, w, h, label="", sub=None, color="aux", on=None, mono=False, size=14, fill=None, dash=False, bold=True):
        cy = y + h / 2
        s = f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="10" fill="{fill or BG[color]}" stroke="{C[color]}" stroke-width="1.6"{" stroke-dasharray=" + chr(34) + "5 4" + chr(34) if dash else ""}/>'
        lines = label.split("\n") if label else []
        subs = sub.split("\n") if sub else []
        lh, sh = size + 5, 16
        top = cy - (len(lines) * lh + len(subs) * sh) / 2
        for i, l in enumerate(lines):
            s += self._t(x + w / 2, round(top + i * lh + size * 0.98, 1), l, size, weight=700 if bold else 400, mono=mono)
        for i, l in enumerate(subs):
            s += self._t(x + w / 2, round(top + len(lines) * lh + i * sh + 12, 1), l, 12, "#495057", mono=mono)
        return self._put(s, on)

    def panel(self, x, y, w, h, label, color="aux", on=None):
        s = f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="12" fill="#FFFFFF" stroke="{C[color]}" stroke-width="1.4" stroke-dasharray="5 4"/>'
        return self._put(s + self._t(x + 14, y + 21, label, 13, C[color] if color != "aux" else "#495057", "start", 700), on)

    def text(self, x, y, s, size=13, color="ink", anchor="middle", bold=False, mono=False, on=None):
        out = "".join(self._t(x, y + i * (size + 6), l, size, C.get(color, color), anchor, 700 if bold else 400, mono) for i, l in enumerate(s.split("\n")))
        return self._put(out, on)

    def arrow(self, x1, y1, x2, y2, color="flow", label=None, on=None, dash=False, dy=-8, lx=None, ly=None, size=12, mono=False, width=2.2, anchor="middle"):
        import math
        a = math.atan2(y2 - y1, x2 - x1)
        hx, hy = x2 - 9 * math.cos(a), y2 - 9 * math.sin(a)
        p = " ".join(f"{x2 - 10 * math.cos(a + d):.1f},{y2 - 10 * math.sin(a + d):.1f}" for d in (0.45, -0.45))
        s = f'<line x1="{x1}" y1="{y1}" x2="{hx:.1f}" y2="{hy:.1f}" stroke="{C[color]}" stroke-width="{width}"{" stroke-dasharray=" + chr(34) + "6 4" + chr(34) if dash else ""}/>'
        s += f'<polygon points="{x2},{y2} {p}" fill="{C[color]}"/>'
        if label:
            s += self._t(lx if lx is not None else (x1 + x2) / 2, (ly if ly is not None else (y1 + y2) / 2 + dy), label, size, C[color], anchor, 700, mono)
        return self._put(s, on)

    def line(self, x1, y1, x2, y2, color="aux", on=None, dash=False, width=1.6):
        return self._put(f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="{C[color]}" stroke-width="{width}"{" stroke-dasharray=" + chr(34) + "5 4" + chr(34) if dash else ""}/>', on)

    def bar(self, x, y, w, h, color="flow", label=None, on=None, grow=None, tcolor="#FFFFFF", size=12):
        """가로 막대. grow=단계 번호면 그 단계 동안 왼쪽에서 오른쪽으로 자라요."""
        r = f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="6" fill="{C[color]}"'
        if grow:
            self.n += 1
            k = f"g{self.n}"
            s, e = self.t[grow - 1], self.t[grow - 1] + self.steps[grow - 1][0] * 0.85
            self.css.append(f"@keyframes {k}{{0%,{self._pct(s)}{{transform:scaleX(0)}}{self._pct(e)},100%{{transform:scaleX(1)}}}}"
                            f".{k}{{transform-box:fill-box;transform-origin:left;animation:{k} {self.total:.1f}s linear infinite}}")
            r += f' class="{k}"'
        s = r + "/>"
        if label:
            s += self._t(x + w / 2, y + h / 2 + size * 0.36, label, size, tcolor, weight=700)
        return self._put(s, on)

    def dot(self, path, step, color="flow", label=None, r=8, start=0.0, end=0.9):
        """step 단계 동안 path를 따라 움직이는 점. start/end는 단계 안의 비율."""
        d0 = self.steps[step - 1][0]
        s, e = self.t[step - 1] + d0 * start, self.t[step - 1] + d0 * end
        import math
        seg = [math.dist(path[i], path[i + 1]) for i in range(len(path) - 1)]
        tot, acc, ks = sum(seg) or 1, 0, []
        for i, (x, y) in enumerate(path):
            if i:
                acc += seg[i - 1]
            ks.append((s + (e - s) * acc / tot, x, y))
        self.n += 1
        k = f"d{self.n}"
        f = f"0%{{opacity:0;transform:translate({path[0][0]}px,{path[0][1]}px)}}{self._pct(s)}{{opacity:0;transform:translate({path[0][0]}px,{path[0][1]}px)}}"
        f += f"{self._pct(s + 0.08)}{{opacity:1}}" + "".join(f"{self._pct(t)}{{transform:translate({x}px,{y}px)}}" for t, x, y in ks[1:])
        x, y = path[-1]
        f += f"{self._pct(e + 0.05)}{{opacity:1;transform:translate({x}px,{y}px)}}{self._pct(e + 0.25)},100%{{opacity:0;transform:translate({x}px,{y}px)}}"
        self.css.append(f"@keyframes {k}{{{f}}}.{k}{{opacity:0;animation:{k} {self.total:.1f}s linear infinite}}")
        inner = f'<circle r="{r}" fill="{C[color]}"/>'
        if label:
            w = sum(12 if ord(c) > 0x2E80 else 7.2 for c in label) + 16
            inner = f'<rect x="{-w / 2:.0f}" y="-12" width="{w:.0f}" height="24" rx="12" fill="{C[color]}"/>' + self._t(0, 4.5, label, 12, "#FFFFFF", weight=700)
        self.body.append(f'<g class="{k}">{inner}</g>')
        return self

    # ---- 출력 ---------------------------------------------------------------
    def svg(self):
        css = (f"text{{font-family:{SANS}}}.m{{font-family:{MONO}}}" + "".join(self.css) +
               "@media (prefers-reduced-motion:reduce){*{animation:none!important}}")
        return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 800 {self.h}" width="800" height="{self.h}" role="img" aria-labelledby="t d">'
                f'<title id="t">{escape(self.title)}</title><desc id="d">{escape(self.desc)}</desc><style>{css}</style>\n'
                + "\n".join(self.body) + "\n</svg>\n")


def main():
    want = sys.argv[1:]
    for f in sorted((ROOT / ".tools" / "scenes").glob("*.py")):
        if want and not any(f.stem.startswith(w) for w in want):
            continue
        scene = runpy.run_path(str(f))["S"]
        part = next(p for p in ROOT.glob(f.stem[:2] + "_*") if p.is_dir())
        out = part / "assets" / (f.stem + ".svg")
        out.parent.mkdir(exist_ok=True)
        out.write_text(scene.svg(), encoding="utf-8")
        print(f"{out.relative_to(ROOT)}  {scene.total:.1f}초 · {len(scene.steps)}단계")


if __name__ == "__main__":
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    main()
