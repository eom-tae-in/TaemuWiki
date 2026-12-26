"""17장과 19장: 만든 네트워크의 한 달 요금을 항목으로 셈해요. 단가는 infra/prices.json(서울, 공개 가격표). 할인, 무료 사용량, 세금은 뺐어요."""
import json, pathlib, sys
LAB = pathlib.Path(__file__).resolve().parent.parent; sys.path.insert(0, str(LAB)); from table import flush
P = json.loads((LAB / 'infra/prices.json').read_text()); H = 730                                    # 한 달을 730시간으로 봐요
#region cost
def month(zones=2, nats=2, s3_gb=500, endpoint=True, multi=True, apps=4, out_gb=500, lcu=1):
    far = s3_gb / zones * (zones - nats) if not endpoint else 0     # 다른 영역의 NAT까지 건너가는 양
    m = '.multi' if multi else ''
    return {
        '앱 서버 (t3.medium)': apps * P['t3.medium'] * H,
        'DB (db.m7g.large, 100GB)': P['db.m7g.large' + m] * H + 100 * P['rds_gp3_gb' + m],
        'NAT 켜 둔 값': nats * P['nat_hour'] * H,
        'NAT를 지나간 값': 0 if endpoint else s3_gb * P['nat_gb'],
        '영역을 건넌 값': far * P['cross_az_gb'] * 2,                # 보내는 쪽과 받는 쪽 모두
        'ALB': (P['alb_hour'] + lcu * P['alb_lcu_hour']) * H,
        '공인 주소': (max(2, zones) + nats) * P['ipv4_hour'] * H,
        '인터넷으로 나간 값': max(0, out_gb - P['out_free_gb']) * P['out_gb']}
#endregion cost
cases = [('이 책의 설계', month()), ('S3도 NAT로', month(endpoint=False)), ('NAT 하나, S3도 NAT로', month(nats=1, endpoint=False)), ('영역 하나, 대기 DB 없음', month(zones=1, nats=1, multi=False, apps=2))]
print('[한 달 요금, 달러. 사진 500GB를 S3에서 읽고 500GB가 인터넷으로 나갈 때]')
flush([['항목'] + [n for n, _ in cases]] + [[k] + [f'{c[k]:.2f}' for _, c in cases] for k in cases[0][1]] + [['모두'] + [f'{sum(c.values()):.2f}' for _, c in cases]])
