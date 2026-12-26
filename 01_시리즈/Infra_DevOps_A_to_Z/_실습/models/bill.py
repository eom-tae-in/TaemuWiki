"""58장: EKS로 옮긴 설계의 한 달 요금을 "켜 둔 값"과 "쓴 만큼"으로 갈라요. 단가는 infra/prices.json(서울). 할인, 무료 사용량, 세금은 뺐어요."""
import json, pathlib, sys
LAB = pathlib.Path(__file__).resolve().parent.parent; sys.path.insert(0, str(LAB)); from table import flush
P = json.loads((LAB / 'infra/prices.json').read_text()); H = 730

#region fixed
def fixed(nodes=3, nats=2, extended=False):                       # 손님이 0명이어도 나가요
    return {'EKS 클러스터': P['eks_extended_hour' if extended else 'eks_hour'] * H,
            '노드 (m7i.large)': nodes * P['m7i.large'] * H,
            '노드의 디스크 50GB씩': nodes * 50 * P['gp3_gb'],
            'DB 둘 (Multi-AZ), 100GB': P['db.m7g.large.multi'] * H + 100 * P['rds_gp3_gb.multi'],
            'NAT 켜 둔 값': nats * P['nat_hour'] * H,
            'ALB와 공인 주소': (P['alb_hour'] + (2 + nats) * P['ipv4_hour']) * H}
#endregion fixed
#region used
def used(rides, log_kb=2, nat_mb=1, photo_mb=1, out_mb=2, months=3):   # 대여 한 건이 쓰는 양. 로그는 요청 20번어치
    gb = lambda mb: rides * mb / 1000
    return {'인터넷으로 나감': max(0, gb(out_mb) - P['out_free_gb']) * P['out_gb'],
            '로그 받기 + 보관': gb(20 * log_kb / 1000) * (P['log_in_gb'] + P['log_keep_gb']),
            'NAT를 지남': gb(nat_mb) * P['nat_gb'],
            '영역을 건넘 (양쪽)': gb(0.5) * P['cross_az_gb'] * 2,
            '사진 석 달 보관': gb(photo_mb) * months * P['s3_gb']}
#endregion used

if __name__ == '__main__':
    sizes = (10_000, 100_000, 3_000_000); F = fixed(); U = [used(n) for n in sizes]; fmt = lambda v: f'${v:,.0f}'
    rows = [['항목', '종류'] + [f'{n // 10_000}만 건' for n in sizes]] + [[k, '켜 둔 값'] + [fmt(v)] * 3 for k, v in F.items()] + [[k, '쓴 만큼'] + [fmt(u[k]) for u in U] for k in U[0]]
    tot = [sum(F.values()) + sum(u.values()) for u in U]; rows += [['모두', ''] + [fmt(t) for t in tot], ['대여 한 건에', ''] + [f'${t / n:.4f}' for t, n in zip(tot, sizes)]]
    flush([[str(c) for c in r] for r in rows]); print('\n[대여 10만 건일 때, 이렇게 바꾸면 한 달에]')
    base = tot[1]; what = [('노드를 셋에서 넷으로', fixed(nodes=4), U[1]), ('영역마다 NAT를 하나씩 더 (둘에서 셋)', fixed(nats=3), U[1]), ('쿠버네티스 판을 연장 지원까지 미룸', fixed(extended=True), U[1]),
        ('DEBUG 로그를 켜 둠 (요청마다 2KB에서 20KB)', F, used(100_000, log_kb=20)), ('사진을 NAT로 올림 (엔드포인트 없음)', F, used(100_000, nat_mb=2)), ('연습 환경을 똑같이 하나 더, 온종일', {'a': 2 * sum(F.values())}, U[1]), ('연습 환경을 평일 낮 10시간만', {'a': sum(F.values()) + (sum(F.values()) - F['EKS 클러스터'] - F['NAT 켜 둔 값'] - F['ALB와 공인 주소']) * 217 / H + F['EKS 클러스터'] + F['NAT 켜 둔 값'] + F['ALB와 공인 주소']}, U[1])]
    flush([['바꾼 것', '더 나가는 값']] + [[n, f'+${sum(f.values()) + sum(u.values()) - base:,.0f}'] for n, f, u in what])
