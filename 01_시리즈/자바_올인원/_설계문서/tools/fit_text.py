"""
자바 올인원 — 그림 글자 키우기
================================

`svg_anim.py`로 만든 SVG에서 12px보다 작은 글자를, **칸을 넘거나 다른 글자·화살표와 겹치지 않는 범위에서**
최대 12px까지 키워요. 글자 너비는 짐작하지 않고 크롬(headless)이 실제로 그린 값을 재요.

- 장면마다 무엇이 보이고 어디로 옮겨졌는지 @keyframes에서 읽어, 같은 장면에 함께 보이는 것끼리만 비교해요.
- 같은 줄·같은 열에 있는 같은 모양의 글자는 한 묶음으로 같은 크기를 써요(들쭉날쭉하지 않게).
- 이미 12px 이상인 글자는 건드리지 않아요. 여러 번 실행해도 결과가 같아요.

사용법 (자바_올인원 폴더에서)
    python3 _설계문서/tools/fit_text.py 10_*/assets/10-15_heap.svg    # 파일 하나
    python3 _설계문서/tools/fit_text.py                               # 전부
    python3 _설계문서/tools/fit_text.py --dry-run                     # 바꾸지 않고 통계만

크롬 위치는 자동으로 찾고, 못 찾으면 환경 변수 CHROME 으로 알려 줘요. 한글 글꼴이 설치되어 있어야 너비가 맞아요.
"""

import json
import os
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor

ROOT = pathlib.Path(__file__).resolve().parents[2]      # 자바_올인원 폴더
TARGET = 12.0

JS = r"""
const TARGET = %TARGET%, SIZES = [12, 11.8, 11.5, 11.2, 11, 10.8, 10.5, 10.2, 10, 9.8, 9.5];
function fit(svg) {
  // 1) 장면별 상태: @keyframes를 읽어 모든 요소가 멈춰 있는 순간들을 찾음
  const css = [...svg.querySelectorAll('style')].map(s => s.textContent).join('');
  const kf = {};
  for (const m of css.matchAll(/@keyframes (k\d+)\{((?:[\d.]+%\{[^}]*\})+)\}/g))
    kf[m[1]] = [...m[2].matchAll(/([\d.]+)%\{opacity:([\d.]+);transform:translate\((-?[\d.]+)px,(-?[\d.]+)px\)\}/g)]
        .map(f => [+f[1], +f[2], +f[3], +f[4]]);
  const at = (fr, p) => { let i = 0; while (i + 1 < fr.length && fr[i + 1][0] <= p) i++; const a = fr[i], b = fr[Math.min(i + 1, fr.length - 1)];
    return a[1] === b[1] && a[2] === b[2] && a[3] === b[3] ? [a[1], a[2], a[3]] : null; };
  const pts = [...new Set([0, 100, ...Object.values(kf).flat().map(f => f[0])])].sort((a, b) => a - b);
  const scenes = [];
  for (let i = 0; i + 1 < pts.length; i++) { const p = (pts[i] + pts[i + 1]) / 2, st = {}; let ok = true;
    for (const k in kf) { st[k] = at(kf[k], p); if (!st[k]) { ok = false; break; } }
    if (ok) scenes.push(st); }
  if (!scenes.length) scenes.push({});
  svg.querySelectorAll('style').forEach(s => s.textContent = s.textContent.replace(/@keyframes k\d+\{(?:[\d.]+%\{[^}]*\})+\}/g, '').replace(/\.k\d+\{[^}]*\}/g, '').replace(/@media.*$/s, ''));

  // 2) 요소마다 위치
  const o = svg.getBoundingClientRect(), D = [];
  const tbox = (el, s) => { const r = el.getBoundingClientRect(), y = +el.getAttribute('y'); return [r.left - o.left, y - 0.80 * s, r.right - o.left, y + 0.20 * s]; };
  svg.querySelectorAll('text,rect,circle,line,path,polyline').forEach(el => {
    if (el.closest('defs')) return;
    const g = el.closest('g[class]'), k = g ? g.getAttribute('class') : null, tag = el.tagName;
    const d = { el, k, tag };
    if (tag === 'text') { d.s = +el.getAttribute('font-size'); d.y = +el.getAttribute('y'); d.x = +el.getAttribute('x'); d.box = tbox(el, d.s); d.orig = d.s; }
    else if (tag === 'rect' || tag === 'circle') { const r = el.getBoundingClientRect(); d.box = [r.left - o.left, r.top - o.top, r.right - o.left, r.bottom - o.top]; }
    else { const L = el.getTotalLength(), n = Math.max(2, Math.ceil(L / 2)); d.pts = []; for (let i = 0; i <= n; i++) { const p = el.getPointAtLength(L * i / n); d.pts.push([p.x, p.y]); } }
    D.push(d);
  });
  const off = (d, st) => d.k && st[d.k] ? st[d.k] : [1, 0, 0];
  const mv = (b, f) => [b[0] + f[1], b[1] + f[2], b[2] + f[1], b[3] + f[2]];
  const over = (a, b) => a[0] < b[2] - .2 && b[0] < a[2] - .2 && a[1] < b[3] - .2 && b[1] < a[3] - .2;
  const inside = (a, b) => a[0] >= b[0] - .5 && a[1] >= b[1] - .5 && a[2] <= b[2] + .5 && a[3] <= b[3] + .5;

  function ok(t, B, N) {                                   // 글자 t의 상자가 B → N 이 되어도 괜찮은가
    for (const st of scenes) { const ft = off(t, st); if (ft[0] < .5) continue; const b = mv(B, ft), n = mv(N, ft);
      for (const e of D) { if (e === t) continue; const fe = off(e, st); if (fe[0] < .5) continue;
        if (e.pts) { const q = e.pts, dx = fe[1], dy = fe[2]; let had = false, has = false;
          for (const [x, y] of q) { const X = x + dx, Y = y + dy; if (X > b[0] && X < b[2] && Y > b[1] && Y < b[3]) { had = true; break; } if (X > n[0] - 1 && X < n[2] + 1 && Y > n[1] && Y < n[3]) has = true; }
          if (!had && has) return false; continue; }
        const E = mv(e.box, fe);
        if (e.tag === 'text') { if (over(b, E)) continue; const gap = Math.min(3, Math.max(0, Math.max(E[0] - b[2], b[0] - E[2]))); const vg = Math.min(2, Math.max(0, E[1] - b[3], b[1] - E[3])); if (over([n[0] - gap, n[1] - vg, n[2] + gap, n[3] + vg], E)) return false; }
        else if (inside(b, E)) { const h = Math.min(4, b[0] - E[0], E[2] - b[2]), v = Math.min(1.5, b[1] - E[1], E[3] - b[3]);
          if (n[0] < E[0] + h - .01 || n[2] > E[2] - h + .01 || n[1] < E[1] + v - .01 || n[3] > E[3] - v + .01) return false; }
        else if (!over(b, E) && over(n, E)) return false; } }
    return true; }

  // 3) 같은 모양 + 같은 줄/열이면 한 묶음
  const T = D.filter(d => d.tag === 'text' && d.s && d.s < TARGET && !d.el.hasAttribute('transform'));
  const par = T.map((_, i) => i), find = i => par[i] === i ? i : (par[i] = find(par[i]));
  const sig = d => d.s + '|' + d.el.getAttribute('class') + '|' + d.el.getAttribute('font-weight') + '|' + d.el.getAttribute('text-anchor');
  for (let i = 0; i < T.length; i++) for (let j = 0; j < i; j++)
    if (sig(T[i]) === sig(T[j]) && T[i].k === T[j].k && (T[i].y === T[j].y || T[i].x === T[j].x)) par[find(i)] = find(j);
  let groups = Object.values(T.reduce((m, d, i) => { (m[find(i)] ??= []).push(d); return m; }, {}));

  function tryGroup(g) {
    for (const s of SIZES) { if (s <= g[0].s) return false; const saved = g.map(d => [d.s, d.box, d.y]);
      g.forEach(d => { d.el.setAttribute('font-size', s); });
      const nb = g.map(d => { const y = d.y + (s - d.s) * .36; const r = d.el.getBoundingClientRect(); return [[r.left - o.left, y - .8 * s, r.right - o.left, y + .2 * s], y]; });
      const old = g.map(d => d.box); g.forEach((d, i) => { d.box = nb[i][0]; });
      let good = true;
      for (let i = 0; i < g.length && good; i++) { good = ok(g[i], old[i], nb[i][0]); }
      if (good) { g.forEach((d, i) => { d.s = s; d.y = nb[i][1]; }); return true; }
      g.forEach((d, i) => { [d.s, d.box, d.y] = saved[i]; d.el.setAttribute('font-size', d.s); }); }
    return false; }
  groups.sort((a, b) => a[0].s - b[0].s);
  groups.forEach(tryGroup);
  T.filter(d => d.s < 11.5).sort((a, b) => a.s - b.s).forEach(d => tryGroup([d]));      // 묶음으로 안 된 작은 글자는 하나씩이라도

  // 4) 결과: 문서 순서의 글자 번호 → 새 크기·y
  const all = [...svg.querySelectorAll('text')], out = {};
  D.forEach(d => { if (d.tag === 'text' && d.s !== d.orig) out[all.indexOf(d.el)] = [d.s, +d.y.toFixed(2)]; });
  return { scenes: scenes.length, change: out, left: D.filter(d => d.tag === 'text' && d.s && d.s < TARGET).map(d => [d.s, d.el.textContent]) };
}
document.fonts.ready.then(() => { const res = {};
  document.querySelectorAll('div[data-name]').forEach(h => { try { res[h.dataset.name] = fit(h.shadowRoot.querySelector('svg')); } catch (e) { res[h.dataset.name] = { error: String(e) }; } });
  document.getElementById('out').textContent = JSON.stringify(res); });
"""


def chrome():
    for c in [os.environ.get("CHROME"), "google-chrome", "chromium", "chromium-browser",
              "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"]:
        if c and (shutil.which(c) or os.path.exists(c)):
            return c
    sys.exit("크롬을 못 찾았어요. 환경 변수 CHROME 에 실행 파일 위치를 적어 주세요.")


def measure(files):
    hosts = "".join(f'<div data-name="{i}" style="margin:0"><template shadowrootmode="open">'
                    f'{re.sub(r"<metadata>.*?</metadata>", "", p.read_text(encoding="utf-8"), flags=re.S)}</template></div>'
                    for i, p in enumerate(files))
    html = f'<!doctype html><meta charset="utf-8"><body>{hosts}<pre id="out"></pre><script>{JS.replace("%TARGET%", str(TARGET))}</script>'
    with tempfile.TemporaryDirectory() as d:
        page = pathlib.Path(d, "p.html")
        page.write_text(html, encoding="utf-8")
        dom = subprocess.run([chrome(), "--headless", "--no-sandbox", "--disable-gpu", f"--user-data-dir={d}/u",
                              "--virtual-time-budget=100000", "--dump-dom", page.as_uri()],
                             capture_output=True, text=True, timeout=300).stdout
    raw = re.search(r'<pre id="out">(.*?)</pre>', dom, re.S).group(1)
    raw = raw.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
    return {files[int(k)]: v for k, v in json.loads(raw).items()}


def apply(path, change):
    svg = path.read_text(encoding="utf-8")
    n = -1

    def one(m):
        nonlocal n
        n += 1
        if str(n) not in change:
            return m.group(0)
        size, y = change[str(n)]
        tag = re.sub(r'font-size="[\d.]+"', f'font-size="{size:g}"', m.group(0))
        return re.sub(r' y="-?[\d.]+"', f' y="{y:g}"', tag)

    new = re.sub(r"<text\b[^>]*>", one, svg)
    path.write_text(new, encoding="utf-8")


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    dry = "--dry-run" in sys.argv
    files = [pathlib.Path(a).resolve() for a in args] or sorted(ROOT.glob("*/assets/*.svg"))
    files = [p for p in files if "@keyframes k0" in p.read_text(encoding="utf-8")]      # svg_anim.py로 만든 그림만
    chunks = [files[i::4] for i in range(4) if files[i::4]]
    res = {}
    with ThreadPoolExecutor(4) as ex:
        for r in ex.map(measure, chunks):
            res.update(r)
    up = left = 0
    for p in files:
        r = res[p]
        if "error" in r:
            print("⚠️", p.name, r["error"])
            continue
        up += len(r["change"])
        left += len(r["left"])
        print(f'{p.name}: 장면 {r["scenes"]} · 키움 {len(r["change"])} · 아직 12px 미만 {len(r["left"])}'
              + (f' (가장 작은 {min(s for s, _ in r["left"]):g}px)' if r["left"] else ""))
        if not dry and r["change"]:
            apply(p, r["change"])
    print(f"그림 {len(files)}개 · 키운 글자 {up}개 · 아직 12px 미만 {left}개" + (" (바꾸지 않음)" if dry else ""))
    return res


if __name__ == "__main__":
    main()
