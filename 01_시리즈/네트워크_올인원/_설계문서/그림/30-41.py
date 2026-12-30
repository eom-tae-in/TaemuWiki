"""30-41 장애 Kubernetes DNS. 수와 시간은 _examples/30-41에서 2026-12-25에 잰 것이에요(k3s 1.37, CoreDNS 1.15 하나에 CPU 0.03, 바깥 이름을 1초에 200번)."""
from netfig import Net

f = Net("30-41", "대표", "이름 하나에 나가는 질문", 262, "바깥 이름을 그냥 쓰면 검색 도메인 셋을 붙여 여섯 번 헛걸음하고 나서 찾아요. 끝에 점을 찍으면 두 번이에요")
f.text(24, 92, "pay.example.com", 18, "plain", True, code=True)
for i in range(8): f.box(24 + i * 84, 106, 76, 44, "없음" if i < 6 else "있음", tone="bad" if i < 6 else "good", size=16)
f.text(24, 194, "pay.example.com.", 18, "plain", True, code=True)
for i in range(2): f.box(24 + i * 84, 208, 76, 44, "있음", tone="good", size=16)
f.text(204, 236, "끝에 점 하나", 16, "good", True)
f.done()

f = Net("30-41", "함께_무너짐", "같은 때, 다른 앱이 bikes를 10번 찾으면", 0, "바깥 이름을 많이 찾는 앱 하나 때문에, 1초에 5번만 찾는 안쪽 이름 bikes도 함께 실패해요")
f.grid(100, [("그냥 부르면", [("10번 찾음", "good"), ("9번", "shared"), ("2번", "bad"), ("1번", "bad")]),
             ("점을 찍으면", [("10번 찾음", "good")] + [("10번", "good")] * 3)], heads=["처음", "2초 뒤", "4초 뒤", "6초 뒤"], x=130, w=556, h=46, size=17)
f.done()

f = Net("30-41", "고치기", "이름 하나를 찾는 데 걸린 시간", 0, "질문을 줄이면 CoreDNS 하나로도 돼요. CoreDNS만 늘리면 여섯이 있어야 다시 빨라져요")
f.grid(100, [("그대로", [("1개", "plain"), ("거의 실패", "bad")]), ("CoreDNS 늘리기", [("4개", "plain"), ("1.3초", "bad")]), ("CoreDNS 늘리기", [("6개", "plain"), ("0.2초", "good")]), ("ndots: 2", [("1개", "plain"), ("0.07초", "good")])],
       heads=["CoreDNS", "6초 뒤"], x=190, w=496, h=44, size=17)
f.done()
