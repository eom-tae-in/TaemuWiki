"""노트 하나를 통째로 화면으로 만들어 옆으로 붙여요. python3 shotnote.py 노트이름 나올.png"""
import glob, re, subprocess, sys
from pathlib import Path
from PIL import Image
B = Path(__file__).resolve().parents[2]; n, out = sys.argv[1], sys.argv[2]
T = next((p/'99_가이드'/'도구' for p in Path(__file__).resolve().parents if (p/'99_가이드'/'도구'/'note_preview.mjs').exists()), Path('/home/user/rd/tools'))   # 위키의 도구
tmp = B / '_shotnote.md'; tmp.write_text(re.sub(r' \^[\w-]+$', '', (B / f'{n}.md').read_text(encoding='utf-8'), flags=re.M), encoding='utf-8')
d = '/tmp/shotnote'; subprocess.run(['rm', '-rf', d]); r = subprocess.run(['node', 'note_preview.mjs', str(tmp), d], cwd=T, capture_output=True, text=True); tmp.unlink()
print(r.stdout[:300] or r.stderr[:300]); ims = [Image.open(x) for x in sorted(glob.glob(d + '/*.png'))]
c = Image.new('RGB', (sum(i.width for i in ims), max(i.height for i in ims)), 'white'); x = 0
for i in ims: c.paste(i, (x, 0)); x += i.width
c.save(out); print(out, c.size)
