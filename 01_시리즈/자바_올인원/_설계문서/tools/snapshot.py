"""
애니메이션 SVG 검수용: 각 장면의 끝 무렵 화면을 PNG로 찍어요.
사용: python3 snapshot.py <svg파일> <출력폴더> <장면1길이> <장면2길이> ...
"""
import sys, pathlib
from playwright.sync_api import sync_playwright

svg = pathlib.Path(sys.argv[1]).resolve()
out = pathlib.Path(sys.argv[2]); out.mkdir(parents=True, exist_ok=True)
durs = [float(x) for x in sys.argv[3:]]
times, t = [], 0.0
for d in durs:
    times.append(t + d - 0.7)
    t += d

with sync_playwright() as p:
    b = p.chromium.launch(executable_path="/opt/pw-browsers/chromium-1194/chrome-linux/chrome",
                          args=["--no-sandbox"])
    pg = b.new_page(viewport={"width": 800, "height": 600}, device_scale_factor=1.5)
    pg.goto(svg.as_uri())
    pg.wait_for_timeout(300)
    for i, tm in enumerate(times, start=1):
        pg.evaluate(f"document.getAnimations().forEach(a => {{ a.pause(); a.currentTime = {tm * 1000}; }})")
        pg.wait_for_timeout(80)
        pg.screenshot(path=str(out / f"{svg.stem}_s{i}.png"), full_page=False,
                      clip={"x": 0, "y": 0, "width": 800,
                            "height": float(pg.evaluate("document.documentElement.getAttribute('height')"))})
        print("scene", i, "t=", round(tm, 2))
    b.close()
