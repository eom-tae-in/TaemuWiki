"""SVG 그림 안에 Pretendard를 넣어요. 글꼴을 설치하지 않은 컴퓨터, 휴대폰, GitHub에서도 같은 글씨로 보여요.

    python3 99_가이드/도구/svg_font.py 01_시리즈/내_시리즈          # 폴더 안의 SVG를 모두 바꿔요
    python3 99_가이드/도구/svg_font.py 그림1.svg 그림2.svg          # 파일만 골라서
    python3 99_가이드/도구/svg_font.py 01_시리즈/내_시리즈 --check  # 바꾸지 않고, 글꼴이 없거나 낡은 그림만 알려줘요

그림에 쓰인 글자만 골라 넣어서 한 장에 15KB쯤 늘어요. 여러 번 돌려도 결과가 같아요.
이미지로 넣은 SVG는 노트의 글꼴을 물려받지 못해서 이렇게 해요. 코드 글씨는 고정폭 그대로 둬요.
필요한 것: pip install fonttools brotli. 글꼴은 도구/글꼴/에 있어요(SIL Open Font License 1.1).
"""
import argparse
import base64
import functools
import html
import io
import re
import sys
from pathlib import Path

FONTS = Path(__file__).resolve().parent / "글꼴"
STYLE = re.compile(r'<style id="pretendard"[^>]*>.*?</style>\n?', re.S)
FAMILY = "Pretendard,'Apple SD Gothic Neo','Noto Sans KR',system-ui,sans-serif"


@functools.lru_cache(maxsize=None)
def pick(weight, chars):
    """글꼴에서 chars에 든 글자만 뽑아 base64로 돌려줘요."""
    from fontTools import subset
    from fontTools.ttLib import TTFont
    opt = subset.Options()
    opt.flavor, opt.hinting, opt.layout_features, opt.name_IDs, opt.notdef_outline = "woff2", False, ["kern"], [], True
    font = TTFont(FONTS / f"Pretendard-{weight}.otf", lazy=True, recalcTimestamp=False)
    cut = subset.Subsetter(opt)
    cut.populate(text=chars)
    cut.subset(font)
    font.flavor, out = "woff2", io.BytesIO()
    font.save(out)
    return base64.b64encode(out.getvalue()).decode()


def embed(svg):
    """SVG 글에 글꼴을 넣어 돌려줘요. 굵은 글씨에 쓰인 글자는 굵은 글꼴에서만 뽑아요."""
    svg = STYLE.sub("", svg)
    texts = re.findall(r"<text\b([^>]*)>(.*?)</text>", svg, re.S)
    used = {"Regular": set(), "Bold": set()}
    for head, body in texts:
        word = set(html.unescape(re.sub(r"<[^>]+>", "", body))) - {"\n"}
        used["Bold" if re.search(r'font-weight[=:]\s*"?(bold|[6-9]00)', head) else "Regular"] |= word
        if "<tspan" in body and "font-weight" in body:
            used["Bold"] |= word
    if re.search(r"font-weight:\s*(bold|[6-9]00)|<g[^>]*font-weight", svg):     # 묶음이나 스타일로 굵게 했으면 모두 넣어요
        used["Bold"] |= used["Regular"]
        used["Regular"] |= used["Bold"]
    faces = "".join(f"@font-face{{font-family:Pretendard;font-weight:{n};src:url(data:font/woff2;base64,{pick(w, ''.join(sorted(used[w])))})}}"
                    for w, n in (("Regular", 400), ("Bold", 700)) if used[w])
    root = re.search(r"<svg\b[^>]*>", svg)
    head = root.group(0)
    if re.search(r'\sfont-family="', head):
        new = re.sub(r'(\sfont-family=")[^"]*"', lambda m: m[1] + FAMILY + '"', head, count=1)
    else:
        new = head[:-1] + f' font-family="{FAMILY}">'
    return svg[:root.start()] + new + f'\n<style id="pretendard">{faces}</style>' + svg[root.end():]


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("paths", nargs="+", type=Path)
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args()
    files = [f for p in a.paths for f in (sorted(p.rglob("*.svg")) if p.is_dir() else [p]) if "node_modules" not in f.parts]
    changed = 0
    for f in files:
        old = f.read_text(encoding="utf-8")
        if "<text" not in old:
            continue
        new = embed(old)
        if new != old:
            changed += 1
            print(("글꼴이 없거나 낡았어요: " if a.check else "넣었어요: ") + str(f))
            if not a.check:
                f.write_text(new, encoding="utf-8")
    print(f"SVG {len(files)}개 가운데 {changed}개를 {'바꿔야 해요' if a.check else '바꿨어요'}")
    return 1 if a.check and changed else 0


if __name__ == "__main__":
    sys.exit(main())
