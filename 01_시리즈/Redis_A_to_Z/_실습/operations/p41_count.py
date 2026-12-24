"""서버의 적중 수와 놓침 수는 무엇을 셀까요? 명령을 하나씩 치고 늘어난 만큼만 봐요."""
from ops import *

box = Box(); box.start('R', 6379, '--save', '', '--appendonly', 'no')
for i in (1, 2, 3): box.ask('R', f'SET lab05:{{A:S{i}}}:bikes 1{i}')
box.ask('R', 'SET lab05:{A:S99}:bikes "{\\"none\\":true}" EX 30'); box.ask('R', 'HSET lab05:{A:S1}:info name A역')

def now(): return [int(x) for x in box.info('R', 'keyspace_hits', 'keyspace_misses')]
def width(s): return sum(2 if ord(c) > 0x1100 else 1 for c in s)
def one(what, line):
    a = now(); box.ask('R', line); b = now()
    print(f"{what}{' ' * (38 - width(what))}적중 +{b[0] - a[0]}  놓침 +{b[1] - a[1]}")

one('GET, 있는 키', 'GET lab05:{A:S1}:bikes')
one('GET, 없는 키', 'GET lab05:{A:S7}:bikes')
one('GET, "없다"고 적어 둔 키', 'GET lab05:{A:S99}:bikes')
one('MGET 다섯 개, 그중 둘이 없음', 'MGET lab05:{A:S1}:bikes lab05:{A:S2}:bikes lab05:{A:S3}:bikes lab05:{A:S7}:bikes lab05:{A:S8}:bikes')
one('HGET, 키는 있고 필드가 없음', 'HGET lab05:{A:S1}:info phone')
one('EXISTS, 있는 키', 'EXISTS lab05:{A:S1}:bikes')
one('TTL, 있는 키', 'TTL lab05:{A:S1}:bikes')
one('스크립트 하나가 GET 두 번', "EVAL \"redis.call('GET',KEYS[1]) return redis.call('GET',KEYS[2])\" 2 lab05:{A:S1}:bikes lab05:{A:S1}:none")
one('SET', 'SET lab05:{A:S1}:bikes 12')
one('INCR', 'INCR lab05:{A:S1}:bikes')
a = now(); print(f'\n지금까지 적중 {a[0]}, 놓침 {a[1]}')
box.ask('R', 'SHUTDOWN NOSAVE'); until(lambda: not box.alive('R')); box.again('R'); a = now(); print(f'다시 켠 뒤 적중 {a[0]}, 놓침 {a[1]}')
