"""37장. 지역으로 묶을 때와 자전거로 묶을 때, 노드마다 키와 메모리가 얼마나 다른가요?"""
from ops import *

for title, tag in (('{A} 하나로 묶기', lambda i: f'{{A}}:B{i}'), ('자전거마다 {A:Bn}', lambda i: f'{{A:B{i}}}')):
    box = Box(); names = ('N1', 'N2', 'N3'); cluster(box, names)
    rows = ''.join(f'SET lab05:{tag(i)}:rev 7\r\nSET lab05:{tag(i)}:snap 7:{"x" * 200}\r\n' for i in range(10_000))
    sh('docker', 'exec', '-i', box.id, 'sh', '-c', 'redis-cli -c -p 7001 > /dev/null', text=rows)
    print(title + ', 자전거 10,000대')
    for n in names: print(f'   {n} 키 {comma(box.ask(n, "DBSIZE")):>6}개, 자료 {mb(int(box.info(n, "used_memory_dataset"))):>6}, 받은 SET {comma(re.search(r"cmdstat_set:calls=(\d+)", box.ask(n, "INFO commandstats") + "cmdstat_set:calls=0")[1]):>6}번')
    sh('docker', 'rm', '-f', box.id)
