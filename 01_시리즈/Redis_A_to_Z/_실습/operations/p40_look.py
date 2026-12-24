"""느린 까닭을 서버에게 물어요. 처음부터 켜져 있는 것과 꺼져 있는 것이 있어요."""
from ops import *

box = Box(); box.start('R', 6379, '--save', '', '--appendonly', 'no')
R = lambda *lines: box.type('R', *lines, prompt='')
fill = "EVAL \"for i = 1, 300000 do redis.call('HSET', 'lab05:rides:all', i, 'B' .. (i % 500)) end\" 0"
box.ask('R', fill); box.ask('R', 'SLOWLOG RESET'); box.ask('R', 'CONFIG RESETSTAT')

print('# 처음 상태')
R('CONFIG GET slowlog-log-slower-than', 'CONFIG GET latency-monitor-threshold')
box.run("redis-cli -n 0 HGETALL lab05:rides:all > /dev/null")
R('SLOWLOG LEN', 'LATENCY LATEST')

print('# 지연 기록을 켜고 한 번 더')
R('CONFIG SET latency-monitor-threshold 10')
box.run("printf 'CLIENT SETNAME night-report\\nHGETALL lab05:rides:all\\n' | redis-cli > /dev/null")
R('LATENCY LATEST', 'SLOWLOG GET 1')

print('# 명령마다의 분포')
box.run('redis-benchmark -q -n 20000 -c 10 -t get > /dev/null')
print('> INFO latencystats'); print('\n'.join(l for l in box.ask('R', 'INFO latencystats').splitlines() if re.search('_(get|hgetall):', l)))
print('> INFO commandstats'); print('\n'.join(l for l in box.ask('R', 'INFO commandstats').splitlines() if re.search('_(get|hgetall):', l)))
box.show('timeout 5 redis-cli --intrinsic-latency 2 | tail -3')
print('> LATENCY DOCTOR'); print(box.ask('R', 'LATENCY DOCTOR'))
