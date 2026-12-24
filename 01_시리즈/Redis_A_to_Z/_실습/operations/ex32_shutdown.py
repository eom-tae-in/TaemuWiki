"""연습문제 32. 키 두 개를 넣고 껐다 켜요. 끄는 방법과 save 설정에 따라 무엇이 남나요?"""
from ops import *

box = Box()
for i, (save, how) in enumerate((('300 100', 'SHUTDOWN'), ('300 100', 'kill -9'), ('', 'SHUTDOWN'))):
    n = f's{i}'; box.start(n, 7001, '--save', save, '--appendonly', 'no')
    box.ask(n, 'SET lab05:a 1'); box.ask(n, 'SET lab05:b 2')
    if how == 'SHUTDOWN':
        box.ask(n, how)
        while box.alive(n): time.sleep(0.02)
    else: box.signal(n, 'KILL')
    box.again(n); print(f'save "{save}", {how:<8} → 다시 켜니 키 {box.ask(n, "DBSIZE")}개'); box.signal(n, 'KILL')
