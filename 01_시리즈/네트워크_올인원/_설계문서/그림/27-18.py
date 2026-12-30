"""27-18 AWS 서비스 아키텍처 설계. 검사와 고장 시험의 값은 _examples/27-18에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("27-18", "대표", "AZ 하나가 멈춰도 남는 설계", 0, "손님은 CloudFront와 ALB를 지나 두 AZ의 앱으로 들어와요. AZ마다 NAT Gateway와 앱 7대가 있고, RDS는 한쪽이 주 서버, 다른 쪽이 대기예요. S3는 엔드포인트로 가요")
f.box(24, 74, 110, 44, "손님", tone="rest"); f.box(194, 74, 190, 44, "CloudFront, WAF", tone="plan"); f.arrow(136, 96, 191, 96, "", tone="main")
f.panel(24, 142, 672, 330, "VPC", "rest")
f.box(194, 160, 332, 44, "ALB", tone="main"); f.arrow(289, 120, 289, 157, "", tone="main")
for x, az, db, tone in ((44, "AZ a", "RDS 주 서버", "shared"), (370, "AZ c", "RDS 대기", "rest")):
    f.panel(x, 222, 306, 236, az, "good")
    f.box(x + 20, 256, 266, 44, "NAT Gateway", tone="rest")
    f.box(x + 20, 322, 266, 44, "앱 7대", tone="good")
    f.box(x + 20, 394, 126, 44, db, tone=tone); f.box(x + 160, 394, 126, 44, "Redis", tone="shared")
f.done()

f = Net("27-18", "층", "층마다 열린 방향", 0, "공개 층은 인터넷과 양쪽으로 돼요. 앱 층은 들어오지 못하고 NAT로만 나가요. 데이터 층은 둘 다 막혀 있어요")
f.grid(78, heads=["인터넷에서 들어옴", "인터넷으로 나감"], rows=[("공개: ALB", [("됨", "good"), ("됨", "good")]), ("앱: 서버, Pod", [("막힘", "rest"), ("NAT로만", "shared")]), ("데이터: DB, Redis", [("막힘", "rest"), ("막힘", "rest")])], x=190, w=506, h=44, size=15)
f.done()

f = Net("27-18", "시험", "급하게 만든 설계와 고친 설계", 0, "평소에는 둘 다 손님 20번과 결제사 5번이 모두 성공해요. AZ a를 멈추면 급하게 만든 설계는 모두 실패하고 고친 설계는 모두 성공해요")
f.grid(78, heads=["평소 손님", "평소 결제사", "AZ 멈춤 손님", "AZ 멈춤 결제사"], rows=[("급하게", [("20/20", "good"), ("5/5", "good"), ("0/20", "bad"), ("0/5", "bad")]), ("고친 뒤", [("20/20", "good"), ("5/5", "good"), ("20/20", "good"), ("5/5", "good")])], x=110, w=586, h=46, size=15)
f.done()
