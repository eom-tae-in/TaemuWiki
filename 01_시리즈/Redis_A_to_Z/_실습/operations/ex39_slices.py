"""연습문제 39. 재고 100개를 열 조각으로 나눴어요. 100명이 저마다 한 조각을 골라 하나씩 가져가요."""
from ops import *
import random

box = Box(); box.start('app', 7001, '--save', '', '--appendonly', 'no'); r = random.Random(39)
TAKE = "local n = tonumber(redis.call('GET', KEYS[1])) if n > 0 then redis.call('DECR', KEYS[1]) return 1 end return 0"
def sell(tries):
    for i in range(10): box.ask('app', f'SET lab05:stock:{i} 10')
    order = [r.sample(range(10), 10)[:tries] for _ in range(100)]; sold = asked = 0
    out = sh('docker', 'exec', '-i', box.id, 'redis-cli', '-p', '7001', text='SCRIPT LOAD "' + TAKE + '"\n'); sha = out.strip().strip('"')
    for picks in order:
        for i in picks:
            asked += 1
            if box.ask('app', f'EVALSHA {sha} 1 lab05:stock:{i}') == '1': sold += 1; break
    left = sum(int(box.ask('app', f'GET lab05:stock:{i}')) for i in range(10)); return sold, left, asked
for title, tries in (('한 조각만 보고 품절이라고 함', 1), ('비었으면 다른 조각도 봄', 10)):
    s, l, a = sell(tries); print(f'{title}: 팔린 것 {s}개, 남은 것 {l}개, 물어본 횟수 {a}번')
