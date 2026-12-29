"""python3 _설계문서/그림/글자_수.py [이름앞부분…] : 그림마다 코드가 아닌 글자 수를 세요. 160자를 넘으면 알려 줘요"""
import re,html,sys
from pathlib import Path
for f in sorted((Path(__file__).resolve().parents[2]/'assets').glob('*.svg')):
    if sys.argv[1:] and not any(f.name.startswith(a) for a in sys.argv[1:]): continue
    t=re.findall(r"<text\b([^>]*)>(.*?)</text>",f.read_text(),re.S)
    n=sum(len(re.sub(r"\s","",html.unescape(re.sub(r"<[^>]+>","",x)))) for h,x in t if 'class="code"' not in h)
    print('넘침' if n>160 else '좋음',n,f.name)
