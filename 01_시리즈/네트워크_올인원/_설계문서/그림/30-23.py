"""30-23 장애 CORS 오류. 결과는 _examples/30-23에서 크롬으로 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("30-23", "대표", "CDN이 저장한 남의 허락", 300, "www 손님에게 준 답에는 www만 허락한다고 적혀 있어요. CDN은 그 답을 다른 화면의 손님에게도 줘요")
f.box(24, 92, 170, 60, "www의 화면", sub="먼저 부름", tone="good", size=17)
f.box(24, 206, 170, 60, "example.com", sub="나중에 부름", tone="bad", size=17)
f.panel(300, 82, 190, 194, "CDN", "shared")
f.box(316, 140, 158, 90, "저장한 답", sub="허락: www", tone="shared", size=17)
f.box(590, 150, 106, 70, "API", tone="main")
f.arrow(300, 122, 194, 122, ""); f.text(247, 108, "됨", 15, "good", True, "middle")
f.arrow(300, 236, 194, 236, ""); f.text(247, 222, "막힘", 15, "bad", True, "middle")
f.arrow(590, 185, 490, 185, ""); f.text(540, 171, "한 번만", 14, "rest", True, "middle")
f.done()

f = Net("30-23", "누가_막나", "막는 것은 브라우저예요", 0, "답은 모두 도착했어요. 다른 출처의 화면일 때만 브라우저가 허락을 확인해요")
f.grid(100, [("curl", [("200", "good"), ("읽음", "good")]), ("같은 출처의 화면", [("200", "good"), ("읽음", "good")]), ("다른 출처의 화면", [("200", "good"), ("못 읽음", "bad")])],
       heads=["도착한 답", "코드가 읽는가"], x=190, w=490, h=40, size=17)
f.done()
