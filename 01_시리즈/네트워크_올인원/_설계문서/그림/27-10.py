"""27-10 진입 경로 비교. 시간은 _examples/27-10에서 2026-12-25에 본 것이에요(왕복은 정해 둔 값: 손님과 서울 240ms, 손님과 엣지 10ms, 엣지와 서울 220ms)."""
from netfig import Net

f = Net("27-10", "대표", "프랑크푸르트에서 서울에 처음 물으면", 0, "답의 첫 글자까지 걸린 시간. 바로 가면 727ms, CloudFront에 저장된 것이면 36ms")
f.bars(74, [("바로 서울로", 727, "727ms", "bad"), ("Global Accelerator", 697, "697ms", "shared"), ("CloudFront", 257, "257ms", "main"), ("CloudFront(저장됨)", 36, "36ms", "good")], most=727, x=190, w=430, h=32, gap=12)
f.done()

f = Net("27-10", "왕복", "무엇을 어디서 끝내나", 0, "TCP와 TLS와 요청이 각각 한 번씩 오가요. CloudFront는 앞의 둘을 가까운 엣지에서 끝내요")
f.spans(74, [("서울로", [(0, 240, "TCP", "rest"), (240, 485, "TLS", "plan"), (485, 727, "요청", "main")]),
             ("Accelerator", [(0, 10, "", "rest"), (10, 465, "TLS", "plan"), (465, 697, "요청", "main")]),
             ("CloudFront", [(0, 10, "", "rest"), (10, 24, "", "plan"), (24, 257, "요청", "main")])], end=727, x=130, w=566, h=38, gap=12, ticks=[0, 257, 485, 727], grid=True)
f.done()

f = Net("27-10", "전환", "서울이 멈춘 뒤 답이 없던 시간", 0, "이름의 답을 바꾸는 쪽은 7.3초, 주소를 그대로 두고 뒤에서 바꾸는 쪽은 4.5초였어요")
f.bars(74, [("Route 53", 7.3, "7.3초", "bad"), ("Global Accelerator", 4.5, "4.5초", "good")], most=7.3, x=190, w=430, h=34, gap=14)
f.done()
