"""장 하나만 화면으로 만들어요. python3 shot.py 00 나올.png  (여러 장이면 붙여서 한 장)"""
import glob, re, subprocess, sys, os
from pathlib import Path
from PIL import Image
B = Path(__file__).resolve().parents[2]; n, out = sys.argv[1], sys.argv[2]
TOOLS = next(p for p in [*(q / '99_가이드/도구' for q in B.parents), Path('/home/user/infra/tools'), Path('/mnt/project-files/writing-rules/도구')] if (p / 'note_preview.mjs').exists())   # 화면을 그리는 도구가 있는 폴더
for f in B.glob('IF-*부_*.md'):
    m = re.search(rf'^## {n}장\..*?(?=^## \d\d장|\Z)', f.read_text(encoding='utf-8'), re.S | re.M)
    if m: break
tmp = B / f'_shot{n}.md'; tmp.write_text(re.sub(r' \^if-\d\d$', '', m[0], flags=re.M).rstrip().removesuffix('---'), encoding='utf-8')
d = f'/tmp/shot{n}'; subprocess.run(['rm', '-rf', d])
r = subprocess.run(['node', 'note_preview.mjs', str(tmp), d], cwd=TOOLS, capture_output=True, text=True); tmp.unlink()
print(r.stdout.splitlines()[0] if r.stdout else r.stderr); print('\n'.join(l for l in r.stdout.splitlines() if '작음' in l))
ims = [Image.open(x) for x in sorted(glob.glob(d + '/*.png'))]
if len(sys.argv) > 3:   # 옆으로 붙이기: 눈으로 볼 때
    c = Image.new('RGB', (sum(i.width for i in ims), max(i.height for i in ims)), 'white'); x = 0
    for i in ims: c.paste(i, (x, 0)); x += i.width
else:
    c = Image.new('RGB', (ims[0].width, sum(i.height for i in ims)), 'white'); y = 0
    for i in ims: c.paste(i, (0, y)); y += i.height
c.save(out); print(out, c.size)
