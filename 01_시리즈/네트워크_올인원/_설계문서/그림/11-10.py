"""11-10 Route 53과 CoreDNS. 질문 수와 답은 _examples/11-10의 클러스터에서 본 값이에요."""
from netfig import Net

# 대표
f = Net("11-10", "대표", "앱은 한 번 찾았는데 질문은 네 번 가요", 0,
        "api.example.com을 찾으면 클러스터의 이름을 붙인 세 번은 없는 이름이고, 네 번째에야 주소가 나와요")
f.match(70, [("이름 공간", "api.example.com.[[shop.svc.cluster.local]]", "없음", "bad"),
             ("서비스 전체", "api.example.com.[[svc.cluster.local]]", "없음", "bad"),
             ("클러스터 전체", "api.example.com.[[cluster.local]]", "없음", "bad"),
             ("적은 그대로", "api.example.com.", "198.51.100.20", "good")], heads=("덧붙인 것", "CoreDNS가 받은 질문", "답"))
f.done()

# 4.1 누가 답하나
f = Net("11-10", "세곳", "모르는 이름은 다음 곳에 넘겨요", 0,
        "앱은 CoreDNS에 묻고, CoreDNS는 VPC 리졸버에, VPC 리졸버는 Route 53의 공개 구역에 물어요")
for i, (name, sub, tone) in enumerate((("앱", "Pod", "rest"), ("CoreDNS", "클러스터 안", "main"), ("VPC 리졸버", "10.0.0.2", "shared"), ("Route 53", "공개 구역", "plan"))):
    x = 24 + i * 176
    f.box(x, 62, 144, 56, name, sub=sub, tone=tone)
    if i:
        f.arrow(x - 30, 90, x - 3, 90, tone="rest")
for x, t in ((272, "web.shop"), (448, "사설 구역의 이름"), (624, "www.example.com")):
    f.text(x, 142, t, 13, "rest", False, "middle")
f.done()

# 4.2 별칭
f = Net("11-10", "별칭", "별칭은 Route 53이 대신 찾아 주소로 답해요", 0,
        "CNAME은 다른 이름을 주어 다시 찾게 하고, 별칭은 처음부터 주소를 줘요")
f.match(70, [("CNAME", "[[CNAME]]  lb-1.elb.example.net.", "이름을 줌\n한 번 더 찾기", "bad"),
             ("별칭(A)", "[[A]]      203.0.113.10", "주소를 줌\n끝", "good")], heads=("적은 것", "묻는 쪽이 받는 답", "그다음"))
f.done()

# 5.1 서비스 두 가지
f = Net("11-10", "서비스", "서비스의 종류에 따라 주소의 수가 달라요", 0,
        "보통 서비스는 가상 주소 하나를, 헤드리스 서비스는 Pod 셋의 주소를 모두 줘요")
f.match(70, [("보통 서비스", "web.shop       A  [[10.43.156.62]]", "가상 주소 1개", "main"),
             ("헤드리스", "web-each.shop  A  [[10.42.0.6 .7 .8]]", "Pod 주소 3개", "shared")], heads=("종류", "CoreDNS의 답", "뜻"))
f.done()

# 6.1 질문 수
f = Net("11-10", "질문수", "1,001번 찾을 때 CoreDNS가 받은 질문", 0,
        "기본값에서는 4,004개, 점을 찍거나 ndots를 2로 낮추면 1,001개예요")
f.bars(62, [("기본값 (ndots 5)", 4004, "4,004개", "bad"), ("끝에 점을 찍음", 1001, "1,001개", "good"), ("ndots 2", 1001, "1,001개", "good")], 4004, w=360)
f.done()

# 6.2 안팎
f = Net("11-10", "안팎", "같은 이름인데 안과 밖의 답이 달라요", 0,
        "사설 구역에 있는 api는 사설 주소가 나오고, 사설 구역에 없는 www는 밖에 있어도 없는 이름이 돼요")
f.match(70, [("밖에서", "api 198.51.100.20   www 198.51.100.10", "둘 다 있음", "good"),
             ("안에서", "api [[10.0.5.20]]       www [[NXDOMAIN]]", "www가 사라짐", "bad")], heads=("묻는 곳", "example.com의 답", "결과"))
f.done()
