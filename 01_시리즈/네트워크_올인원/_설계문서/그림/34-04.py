"""34-04 면접 Level 1 기초 개념 3"""
from netfig import Net

f = Net("34-04", "대표", "질문은 네 자리 가운데 하나를 물어요", 0, "브라우저에는 출처와 CORS와 쿠키, 가는 길에는 CDN과 프록시, 앱에는 인증과 REST와 큐, 인프라에는 컨테이너와 Service와 서브넷이 있어요")
for i, (name, tone, items) in enumerate((("브라우저", "plan", ["동일 출처", "OPTIONS", "쿠키"]), ("가는 길", "main", ["CDN", "프록시", "로드밸런서"]), ("앱", "good", ["인증과 인가", "REST", "메시지 큐"]), ("인프라", "shared", ["컨테이너의 IP", "Service", "서브넷"]))):
    x = 24 + i * 172; f.panel(x, 72, 148, 146, name, tone)
    for j, t in enumerate(items): f.text(x + 14, 130 + j * 32, t, 16, "plain")
    if i < 3: f.arrow(x + 149, 145, x + 170, 145, "", tone="rest")
f.done()

f = Net("34-04", "Service", "Pod이 바뀌어도 부르는 이름은 같아요", 0, "주문 Pod은 bike라는 이름만 불러요. 10.42.0.7이 사라지고 10.42.0.31이 생겨도 Service의 명단만 바뀌어요")
f.box(24, 112, 130, 60, "주문 Pod", "", tone="main", size=17)
f.arrow(156, 142, 246, 142, "bike", tone="main")
f.box(250, 112, 150, 60, "Service", "10.43.5.20", tone="plan", size=17)
for i, (ip, sub, tone) in enumerate((("10.42.0.7", "사라짐", "rest"), ("10.42.1.9", "", "good"), ("10.42.0.31", "새로 생김", "good"))):
    y = 70 + i * 58
    if i: f.arrow(402, 142, 516, y + 24, "", tone="good")
    f.box(520, y, 176, 48, ip, sub, tone=tone, size=16)
f.done()

f = Net("34-04", "평균", "열 번 가운데 한 번이 910ms예요", 0, "아홉 번은 10ms, 한 번은 910ms가 걸려 평균은 100ms예요. 그런데 100ms가 걸린 손님은 한 명도 없어요")
f.bars(74, [("아홉 번", 10, "10ms", "good"), ("한 번", 910, "910ms", "bad"), ("평균", 100, "100ms", "rest")], 910, 100, 460, 26, 14)
f.done()
