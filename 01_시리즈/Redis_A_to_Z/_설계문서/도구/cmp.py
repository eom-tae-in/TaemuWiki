"""새로 돌린 기록과 지금 기록을 견줘요. 시각과 걸린 시간처럼 늘 달라지는 숫자는 지우고 견주고, 남은 차이를 보여줘요."""
import re,sys,difflib,pathlib,os
A=pathlib.Path(__file__).resolve().parents[2]/"_실습/기록"; B=pathlib.Path(os.environ.get("NEW","/tmp/again/_실습/기록"))   # NEW=새 기록 폴더
def norm(t):
    t=re.sub(r'\d{4}-\d\d-\d\dT[\d:.]+Z?','<시각>',t)
    t=re.sub(r'@[0-9a-f]{6,8}','@',t)
    t=re.sub(r'(localhost|127\.0\.0\.1):\d+','\\1:포트',t)
    return t
same=0; diff=[]
for f in sorted(B.rglob('*.txt')):
    r=f.relative_to(B); a=A/r
    if not a.exists(): print('새로 생김',r); continue
    x,y=norm(a.read_text()),norm(f.read_text())
    if x==y: same+=1; continue
    diff.append(r)
    if len(sys.argv)>1 and not any(s in str(r) for s in sys.argv[1:]): continue
    print('##',r)
    d=[l for l in difflib.unified_diff(x.splitlines(),y.splitlines(),lineterm='',n=0) if not l.startswith(('---','+++','@@'))]
    for l in d[:14]: print('  ',l[:170])
    if len(d)>14: print('   … 모두',len(d),'줄')
print('같음',same,'다름',len(diff),'아직 없음',sum(1 for f in A.rglob('*.txt') if not (B/f.relative_to(A)).exists()))
