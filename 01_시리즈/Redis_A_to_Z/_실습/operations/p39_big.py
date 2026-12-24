"""39장. 필드가 50만 개인 Hash 하나와 500개씩 나눈 1,000개. 다른 노드로 옮기는 동안 가장 오래 멈춘 시간은?"""
from ops import *
import threading

port, *_ = ports = free_ports(2); box = Box(ports)
for n, p in zip(('from', 'to'), ports): box.start(n, p, '--save', '', '--appendonly', 'no', '--protected-mode', 'no')
def fill(split):
    rows = []
    for i in range(1000):
        key = f'lab05:{{A:S1}}:log:{i}' if split else 'lab05:{A:S1}:log'
        rows.append(f'HSET {key} ' + ' '.join(f'{i}-{j} {"x" * 50}' for j in range(500)) + '\r\n')
    sh('docker', 'exec', '-i', box.id, 'redis-cli', '-p', str(port), '--pipe', text=''.join(rows))
for split in (False, True):
    fill(split); keys = box.ask('from', 'KEYS *').split('\n')                # 일회용 서버라 KEYS를 써요
    worst = [0.0]; stop = threading.Event()
    def ping():
        w = Wire(port, 30)
        while not stop.is_set(): t = time.monotonic(); w.ask('PING'); worst[0] = max(worst[0], time.monotonic() - t); time.sleep(0.0005)
    th = threading.Thread(target=ping); th.start(); time.sleep(0.2); worst[0] = 0; w = Wire(port, 60); t = time.monotonic()
    for k in keys: check(w.ask('MIGRATE', '127.0.0.1', ports[1], k, 0, 30000) == 'OK', k)
    took = time.monotonic() - t; stop.set(); th.join()
    print(f'{"500개씩 나눈 Hash 1,000개" if split else "필드 50만 개인 Hash 하나"}: 옮기는 데 {took:.1f}초, 그동안 PING이 가장 오래 기다린 시간 {worst[0] * 1000:,.0f}ms')
