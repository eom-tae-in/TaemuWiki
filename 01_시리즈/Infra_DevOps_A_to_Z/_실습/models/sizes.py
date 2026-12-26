"""용량과 비용 계산표. 값을 바꿔서 다시 셈해요:  python3 models/sizes.py peak=1200 pool=8"""
import pathlib, sys
from math import ceil, floor
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent.parent)); sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from table import flush
import bill

#region inputs
IN = dict(
    peak=390, cpu_ms=2.0,                       # 혼잡할 때 초당 요청, 요청 하나가 쓰는 CPU(밀리초)
    request_m=250, target=65, low=2,            # Pod의 CPU 요청(m), HPA의 목표(%), 최소 개수
    limit_mb=512, heap=50, beside_mb=170,       # 메모리 한도, 그 가운데 힙(%), 힙 밖에서 쓰는 양
    conns=200, keep=56, pool=12,                # DB의 연결 한도, 남길 것, Pod마다의 풀
    surge=1, leaving=1,                         # 배포 때 더 뜨는 Pod, 아직 끝나는 중인 Pod
    node_m=1930, others_m=900,                  # 노드가 나눠 줄 수 있는 CPU, 앱 말고 쓰는 CPU
    goal=99.9, month=1_000_000,                 # 목표(%), 한 달 요청
    db_gb=50, restore_mb=100, check_min=10,     # 되살릴 DB의 크기, 1초에 되살리는 양, 맞대는 시간(분)
    rides=100_000,                              # 한 달 대여
)
#endregion inputs

#region how
def size(v):
    need_m = v['peak'] * v['cpu_ms']                                       # 초당 요청 × 밀리초 = 밀리코어
    want = max(v['low'], ceil(need_m / (v['request_m'] * v['target'] / 100)))
    room = floor((v['conns'] - v['keep']) / v['pool'])                     # 함께 켜져도 되는 Pod
    most = room - v['surge'] - v['leaving']                                # HPA의 최대로 적을 값
    heap = v['limit_mb'] * v['heap'] / 100
    busy = (min(want, most) + v['surge'] + v['leaving']) * v['request_m'] + v['others_m']
    nodes = ceil(busy / v['node_m']) + 1                                   # 하나가 꺼져도 되게 하나 더
    cost = sum(bill.fixed(nodes=nodes).values()) + sum(bill.used(v['rides']).values())
    return dict(need_m=need_m, want=want, room=room, most=most, ceiling=(most + v['surge'] + v['leaving']) * v['pool'],
                heap=heap, spare=v['limit_mb'] - heap - v['beside_mb'], nodes=nodes, budget=v['month'] * (100 - v['goal']) / 100,
                down=30 * 24 * 60 * (100 - v['goal']) / 100, rto=v['db_gb'] * 1000 / v['restore_mb'] / 60 + v['check_min'], cost=cost, each=cost / v['rides'])
#endregion how

SHOW = [('CPU가 쓸 양', 'need_m', '{:,.0f}m'), ('그 요청을 받을 Pod', 'want', '{}개'), ('DB가 허락하는 Pod', 'room', '{}개'), ('HPA의 최대로 적을 값', 'most', '{}개'), ('그때 연결의 천장', 'ceiling', '{}개'),
        ('자바의 힙', 'heap', '{:.0f}MB'), ('메모리 한도까지 남음', 'spare', '{:.0f}MB'), ('노드 (하나 여유)', 'nodes', '{}대'), ('한 달에 틀려도 되는 요청', 'budget', '{:,.0f}번'), ('한 달에 멈춰도 되는 시간', 'down', '{:.0f}분'),
        ('DB를 되살려 여는 시간', 'rto', '{:.0f}분'), ('한 달 값', 'cost', '${:,.0f}'), ('대여 한 건의 값', 'each', '${:.4f}')]

if __name__ == '__main__':
    mine = dict(IN)
    for a in sys.argv[1:]:
        k, _, x = a.partition('=')
        if k not in IN: sys.exit(f'{k}는 없는 이름이에요. 쓸 수 있는 이름: ' + ', '.join(IN))
        mine[k] = type(IN[k])(float(x))
    cols = [IN] + ([mine] if mine != IN else []); got = [size(c) for c in cols]
    flush([['셈한 값', '책의 값', '바꾼 값'][:1 + len(cols)]] + [[n] + [f.format(g[k]) for g in got] for n, k, f in SHOW]); print()
    g = got[-1]; bad = []
    if g['want'] > g['most']: bad.append(f"Pod가 {g['want']}개 필요한데 DB는 {g['most']}개까지만 받아 줘요. HPA의 최대만 올리면 연결이 모자라요")
    if g['spare'] < 50: bad.append(f"메모리가 {g['spare']:.0f}MB만 남아요. 힙을 줄이거나 한도를 올려요")
    print('\n'.join(bad) or '모두 안에 들어와요')
