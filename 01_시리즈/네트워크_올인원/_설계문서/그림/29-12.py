"""29-12 SLI와 SLO와 Error Budget. 알림 그림은 _examples/29-12/show.py(promtool 3.17.0)의 결과. 2026-12-25."""
from netfig import Net

f = Net("29-12", "대표", "99.9%를 약속하면 30일에 43분까지 실패할 수 있어요", 0, "배포 실수로 12분, DB 멈춤으로 20분을 써서 이번 달에 11분이 남았어요")
f.panel(24, 84, 672, 84, "", "plain")
x, unit = 40, 640 / 43.2
for name, minutes, tone in [("배포 실수", 12, "shared"), ("DB 멈춤", 20, "bad"), ("남은 예산", 11.2, "good")]:
    f.box(x, 100, minutes * unit - 4, 52, f"{name} {minutes:.0f}분", tone=tone, size=16); x += minutes * unit
f.done()

f = Net("29-12", "세기", "요청 1,000개 가운데 좋은 것", 0, "성공했고 300ms 안에 끝난 것만 좋은 요청이에요. 98.7%가 이 서비스의 SLI예요")
f.bars(80, [("좋은 요청", 987, "987개 (98.7%)", "good"), ("늦음", 9, "9개", "shared"), ("실패", 4, "4개", "bad")], most=987, x=120, w=420, h=32, gap=12)
f.done()

f = Net("29-12", "빠르기", "남은 예산", 0, "소진 속도가 1이면 30일, 2면 15일, 10이면 3일에 예산이 바닥나요")
x0, w, y0, y1 = 90, 560, 92, 262
f.line(x0, y1, x0 + w, y1, "rest", width=1); f.line(x0, y0, x0, y1, "rest", width=1)
for d in (0, 3, 15, 30): f.text(x0 + w * d / 30, y1 + 24, "0" if d == 0 else f"{d}일", 14, "rest", anchor="middle")
f.text(x0 - 10, y0 + 6, "100%", 14, "rest", anchor="end"); f.text(x0 - 10, y1 + 4, "0%", 14, "rest", anchor="end")
for rate, tone, tx, ty in [(1, "good", 440, 172), (2, "shared", 300, 206), (10, "bad", 154, 246)]:
    f.line(x0, y0, x0 + w / rate, y1, tone, width=3); f.text(tx, ty, f"{rate}배" + (" (딱 맞게 씀)" if rate == 1 else ""), 15, tone, True)
f.done()

f = Net("29-12", "알림", "실패의 모양마다 울린 알림", 0, "1%를 넘으면 울리는 알림은 1분의 튐에 깨우고, 6일 동안 예산을 다 써도 조용해요. 소진 속도로 거는 알림은 반대예요")
f.grid(100, [("쓴 예산", [("0.5%", "plain"), ("46%", "plain"), ("4%", "plain"), ("100%", "plain")]), ("5분에 1% 초과", [("울림", "bad"), ("울림", "good"), ("울림", "good"), ("조용", "bad")]), ("소진 속도", [("조용", "good"), ("깨움", "good"), ("깨움", "good"), ("14시간 뒤", "good")])], heads=["1분 동안 20%", "20분 동안 100%", "1시간 동안 3%", "6일 동안 0.5%"], x=150, w=530, h=42, size=16)
f.done()

f = Net("29-12", "세_이름", "한 달의 성공률", 0, "지금 잰 값 99.95%, 우리의 목표 99.9%, 손님과 맺은 약속 99.5%. 목표를 약속보다 높게 둬요")
x0, w, y = 70, 580, 170
at = lambda v: x0 + w * (v - 99.4) / .6
f.line(x0, y, x0 + w, y, "rest", width=2)
f.line(at(99.5), y, at(99.9), y, "shared", width=8)
for v, name, sub, tone, up in [(99.5, "SLA 99.5%", "아래면 돈을 돌려줘요", "bad", False), (99.9, "SLO 99.9%", "아래면 배포를 멈춰요", "shared", False), (99.95, "SLI 99.95%", "지금 잰 값", "good", True)]:
    f.line(at(v), y - 14, at(v), y + 14, tone, width=3)
    yy = y - 52 if up else y + 40
    f.text(at(v), yy, name, 16, tone, True, "middle"); f.text(at(v), yy + 22, sub, 13, "rest", anchor="middle")
f.done()
