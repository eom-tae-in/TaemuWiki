"""연습문제 38. INCR이 제대로 안 된 것 같아서 한 번 더 보냈어요. 값은 얼마가 되나요?"""
from ops import *

box = Box(); names = ('N1', 'N2', 'N3'); cluster(box, names); KEY = 'lab05:{A:B17}:count'
print('# MOVED를 받고 알려 준 곳에 다시'); box.type('N1', f'INCR {KEY}'); box.type('N3', f'INCR {KEY}', f'DEL {KEY}')
print('# 시간 안에 답을 못 받고 다시. N3이 1초 멈춰 있었어요')
box.signal('N3', 'STOP'); print(f'$ timeout 0.3 redis-cli -p 7003 INCR {KEY}'); box.run(f"timeout 0.3 redis-cli -p 7003 INCR '{KEY}'"); print('(답 없음)'); box.signal('N3', 'CONT'); time.sleep(0.3)
box.type('N3', f'INCR {KEY}')
