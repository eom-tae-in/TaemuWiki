"""해설의 모든 정답은 통과하고, 모든 오답은 걸리는지"""
import re, subprocess, pathlib
LAB = pathlib.Path(__file__).resolve().parents[1]
t=(LAB.parent / '연습문제' / 'DB_연습문제_해설.md').read_text(); n=bad=0; half=[]
for pre,b in re.findall(r'(?m)^(>? ?)```sql\n((?:.*\n)*?)(?:>? ?)```',t):
    b='\n'.join(re.sub(r'^> ?','',x) if pre else x for x in b.split('\n')); m=re.match(r'-- \[(W\d-(\d\d)(\w?))\] (\S+)',b)
    if not m or int(m[2]) in (29,32,33): continue
    for e,name in(('mysql','MySQL'),('pg','PostgreSQL')):
        if m[4] not in('공통',name): continue
        pathlib.Path('/tmp/ans.sql').write_text(b)
        r=subprocess.run([str(LAB / 'lab.sh'),'check',m[2],'/tmp/ans.sql',e],capture_output=True,text=True); n+=1
        wrong=m[3] in('x','y') or m[1]=='W1-01c'
        if (r.returncode==0)==wrong: bad+=1; print('예상밖',m[1],e,r.stdout[:200],r.stderr[-300:])
        if wrong and '맞았어요' in r.stdout: half.append(f'{m[1]} {e}: '+r.stdout.split('\n')[0]+' / '+r.stdout.split('\n')[1])
print('채점',n,'예상과 다름',bad); print('\n'.join(half))
