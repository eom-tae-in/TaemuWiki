"""37장. 네 키의 슬롯, 같은 슬롯의 스크립트, CROSSSLOT, MOVED를 실제 응답으로 봐요."""
from ops import *

box = Box(); cluster(box, ('N1', 'N2', 'N3'))
print('# 중괄호 안의 글자만으로 번호가 정해져요')
got = [box.type('N1', f'CLUSTER KEYSLOT {k}') for k in ('lab05:{A:B17}:rev', 'lab05:{A:B17}:snap', 'lab05:{B:B17}:snap', 'lab05:{A:B18}:rev')]
check(got == [f'(integer) {n}' for n in (15526, 15526, 4724, 3401)], '슬롯 번호')
print('# 같은 슬롯이라 두 키를 함께 쓰는 스크립트가 돼요. 15526번은 N3이 맡아요')
sh('docker', 'cp', 'standalone/scripts/guard.lua' if __import__('os').path.exists('standalone/scripts/guard.lua') else '../standalone/scripts/guard.lua', box.id + ':/tmp/guard.lua')
def guard(*args):
    line = 'redis-cli -p 7003 --eval guard.lua lab05:{A:B17}:rev lab05:{A:B17}:snap , ' + ' '.join(args)
    out = box.run('cd /tmp && ' + line.replace('lab05:{', "'lab05:{").replace('}:rev', "}:rev'").replace('}:snap', "}:snap'")); print(f'guard {" ".join(args):<17} → {out}'); return out
guard('seed', '7'); guard('fill', '7', 'AVAILABLE'); guard('advance', '8'); check(guard('fill', '7', 'AVAILABLE') == 'STALE', '늦은 채우기')
box.type('N3', 'MGET lab05:{A:B17}:rev lab05:{A:B17}:snap')
print('# 다른 자전거와 함께 물으면')
check('CROSSSLOT' in box.type('N3', 'MGET lab05:{A:B17}:rev lab05:{B:B17}:snap'), 'CROSSSLOT')
print('# 맡지 않은 노드에 물으면')
check('MOVED 15526' in box.type('N1', 'GET lab05:{A:B17}:rev'), 'MOVED')
print('# 클러스터를 아는 클라이언트(-c)는 알려 준 곳으로 가요')
box.show("redis-cli -c -p 7001 GET 'lab05:{A:B17}:rev'")
print('# 중괄호가 둘이면 첫 { 뒤의 첫 }까지만 봐요. A만 쓴 것과 같아요')
got = [box.type('N1', f'CLUSTER KEYSLOT {k}') for k in ('lab05:{A}{B17}', 'lab05:{A}:B17')]; check(got[0] == got[1], '같은 번호')
print('# 비어 있으면 키 전체로 셈해요. 묶이지 않아요')
got = [box.type('N1', f'CLUSTER KEYSLOT {k}') for k in ('lab05:{}:A:B17:rev', 'lab05:{}:A:B17:snap')]; check(got[0] != got[1], '다른 번호')
