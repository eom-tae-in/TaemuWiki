import re,sys
from pathlib import Path
R=Path(__file__).resolve().parents[2]; L=R/'_실습'
import unicodedata
w=lambda s:sum(2 if unicodedata.east_asian_width(c) in 'WF' else 1 for c in s)
def find(p):
    for q in (L/p, L/'scripts'/p):
        if q.exists(): return q
for f in sys.argv[1:]:
    T=(R/f).read_text().splitlines()
    for i,l in enumerate(T,1):
        m=re.match(r'```(\w+) (src|out)=(\S+?)(?:#(\S+))?(?: lines=(\d+)(?:-(\d+))?)?\s*$',l)
        if not m: continue
        lang,kind,p,reg,a,b=m.groups()
        if kind=='out': q=L/'기록'/(p+'.txt')
        else: q=find(p)
        if not q or not q.exists(): print(f'{f[:5]}:{i} 없음 {p}'); continue
        X=q.read_text().splitlines()
        if reg:
            s=next((k for k,x in enumerate(X) if re.search(r'#region '+re.escape(reg)+r'$',x.strip())),None)
            if s is None: print(f'{f[:5]}:{i} region 없음 {p}#{reg}'); continue
            e=next(k for k in range(s,len(X)) if '#endregion' in X[k]); X=X[s+1:e]
        n=len(X); a1=int(a or 1); b1=int(b or a or n)
        sel=X[a1-1:b1]; wide=[k for k,x in enumerate(sel,a1) if w(x)>84]; bad=''
        if b1>n: bad+=f' 끝은 {n}'
        if wide: bad+=f' 넓음 {wide}'
        if kind=='src' and len(sel)>20 or kind=='out' and len(sel)>12: bad+=f' 길이 {len(sel)}'
        if sel and (not sel[0].strip() or not sel[-1].strip()): bad+=' 빈 줄로 시작하거나 끝남'
        if kind=='out' and b1<n: bad+=f' (전체 {n})'
        if bad: print(f'{f[:5]}:{i} {p}#{reg} {a}-{b}:{bad}')
