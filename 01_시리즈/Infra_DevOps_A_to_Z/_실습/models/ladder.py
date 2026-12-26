"""60장: 같은 앱을 다섯 가지로 켤 때의 켜 둔 값(서울, 한 달). 단가는 infra/prices.json. 할인, 쓴 만큼 나가는 값, 사람의 시간은 뺐어요."""
import json, pathlib, sys
LAB = pathlib.Path(__file__).resolve().parent.parent; sys.path.insert(0, str(LAB)); from table import flush
P = json.loads((LAB / 'infra/prices.json').read_text()); H = 730
#region parts
server  = lambda n, gb=50: n * (P['t3.medium'] * H + gb * P['gp3_gb'])      # vCPU 2, 메모리 4GB
ip      = lambda n: n * P['ipv4_hour'] * H
alb     = P['alb_hour'] * H + ip(2)
nat     = P['nat_hour'] * H + ip(1)
db_one  = P['db.t4g.small'] * H + 50 * P['rds_gp3_gb']
db_two  = P['db.t4g.small.multi'] * H + 50 * P['rds_gp3_gb.multi']          # 다른 영역에 대기 하나
fargate = lambda vcpu, gb: (vcpu * P['fargate_vcpu'] + gb * P['fargate_gb']) * H
rungs = [
    ('서버 하나에 모두',         server(1) + ip(1) + 50 * P['ebs_snap_gb'],                  '서버, 디스크, 앱',  '앱만'),
    ('서버 하나 + 관리형 DB',    server(1, 30) + ip(1) + db_one,                             '서버, 앱',          '앱, DB의 백업'),
    ('서버 둘 + ALB + DB 대기',  server(2, 30) + ip(2) + alb + db_two,                       '서버 두 대',        '앱, 서버, 영역 하나'),
    ('ECS Fargate + DB 대기',    2 * fargate(.5, 1) + fargate(.25, .5) + ip(3) + alb + db_two, '앱의 설정',       '위와 같음 + 개수'),
    ('작은 EKS + DB 대기',       P['eks_hour'] * H + server(2, 30) + nat + alb + db_two,     '클러스터와 애드온', '위와 같음 + 설정'),
]
#endregion parts
if __name__ == '__main__':
    flush([['구성', '한 달', '우리가 돌볼 것', '저절로 되살아나는 것']] + [[n, f'${v:,.0f}', care, heal] for n, v, care, heal in rungs])
    one, eks = rungs[0][1], rungs[-1][1]; print(f'\n서버 하나에서 작은 EKS로 가면 한 달에 ${eks - one:,.0f}가 더 나가요\n그 가운데 클러스터 값이 ${P["eks_hour"] * H:,.0f}, NAT가 ${nat:,.0f}예요')
