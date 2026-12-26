import re,pathlib
t=open('/tmp/spec.md',encoding='utf-8').read()
out=pathlib.Path('/home/user/infra/Infra_DevOps_A_to_Z/_실습/lab08')
n=0
for m in re.finditer(r'^\*\*`([^`\n]+)`\*\*\n\n```\w*\n(.*?)^```$',t,re.S|re.M):
    f=out/m[1]; f.parent.mkdir(parents=True,exist_ok=True); f.write_text(m[2],encoding='utf-8'); n+=1; print(m[1],len(m[2]))
print(n)
