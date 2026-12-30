"""31-03 TCP와 커널 지표. 값은 _examples/31-03에서 2026-12-25에 잰 것이에요(대여 서버에서 결제로 1초에 40번)."""
from netfig import Net

f = Net("31-03", "대표", "1초에 40번 부르는 대여 서버의 연결", 0, "지금 연결된 수는 거의 같아요. 새로 연 횟수와 TIME_WAIT를 봐야 차이가 보여요")
f.grid(100, [("연결을 다시 씀", [("19", "plain"), ("0.4", "good"), ("5", "good")]), ("매번 새로 엶", [("23", "plain"), ("40", "bad"), ("2,457", "bad")])],
       heads=["지금 연결된 수", "1초에 새로 연 수", "TIME_WAIT"], x=150, w=536, h=54, size=20)
f.done()

z = ("0", "plain")
f = Net("31-03", "상태", "고장마다 불어난 상태", 0, "말없이 버려지면 SYN_SENT, 안 닫으면 CLOSE_WAIT, 매번 새로 열면 TIME_WAIT가 쌓여요")
f.grid(100, [("평소", [("19", "plain"), z, z, ("5", "plain")]), ("말없이 버려짐", [("20", "plain"), ("780", "bad"), z, ("2", "plain")]),
             ("안 닫는 코드", [("14", "plain"), z, ("814", "bad"), ("1", "plain")]), ("매번 새로 엶", [("23", "plain"), z, z, ("2,457", "shared")])],
       heads=["ESTABLISHED", "SYN_SENT", "CLOSE_WAIT", "TIME_WAIT"], x=140, w=546, h=44, size=18)
f.done()

f = Net("31-03", "묽어짐", "결제로 가는 패킷만 5%를 잃을 때", 0, "서버 전체의 재전송 비율은 0.8%로만 보여요. 다른 상대에게 보낸 패킷까지 함께 나누기 때문이에요")
f.bars(78, [("결제로 가는 길", 5, "5%를 잃음", "bad"), ("서버 전체의 비율", 0.8, "0.8%", "shared")], most=5, x=180, w=400, h=38, gap=12)
f.done()

T = [(128, 6), (132, 119), (136, 279), (140, 439), (144, 599), (148, 759), (152, 919), (156, 1080), (160, 1240), (164, 1397), (168, 1556), (172, 1712), (176, 1877), (180, 2036), (184, 2198), (188, 2357), (192, 2462), (196, 2459), (200, 2455), (204, 2299), (208, 2135), (212, 1971), (216, 1806), (220, 1642), (224, 1483), (228, 1318), (232, 1157), (236, 989), (240, 828), (244, 661), (248, 499), (252, 419), (256, 254), (260, 89), (264, 11)]
f = Net("31-03", "언덕", "70초 동안 매번 새로 연결했을 때의 TIME_WAIT", 310, "1분까지 1초에 40개씩 늘다가 평평해지고, 멈추면 1분에 걸쳐 사라져요")
X, Y, W, H = 80, 262, 600, 172
px = lambda t: X + (t - 129) / 135 * W
py = lambda v: Y - v / 3000 * H
for v in (0, 1200, 2400):
    f.shapes.append(f'<path d="M{X} {py(v):.0f}H{X + W}" stroke="#d9d9d4" fill="none"/>'); f.text(X - 10, py(v) + 5, f"{v:,}", 13, "rest", False, "end")
f.shapes.append('<path d="M' + "L".join(f"{px(max(t, 129)):.1f} {py(v):.1f}" for t, v in T) + '" stroke="#c2570c" stroke-width="3" fill="none" stroke-linejoin="round"/>')
f.text(px(158), py(1450), "1초에 +40", 15, "shared", True, "end")
f.text(px(196), py(2462) - 10, "40 × 60초", 15, "shared", True, "middle")
for t in (0, 60, 120): f.text(px(129 + t), Y + 24, f"{t}초", 13, "plain", False, "middle")
f.done()

C = [(0, 0), (4, 46), (8, 206), (20, 686), (32, 1166), (44, 1648), (56, 2128), (68, 2608), (80, 3088), (92, 3568)]
T = [(0, 0), (4, 46), (8, 206), (20, 686), (32, 1166), (44, 1647), (56, 2126), (60, 2286), (64, 2432), (72, 2424), (80, 2416), (92, 2405)]
f = Net("31-03", "새는_것", "1초에 40번 연결하는 두 코드", 320, "TIME_WAIT는 1분 뒤 2,400개에서 멈추고, 안 닫아서 생긴 CLOSE_WAIT는 멈추지 않아요")
X, Y, W, H = 80, 272, 600, 186
px = lambda t: X + t / 100 * W
py = lambda v: Y - v / 4000 * H
for v in (0, 2000, 4000):
    f.shapes.append(f'<path d="M{X} {py(v):.0f}H{X + W}" stroke="#d9d9d4" fill="none"/>'); f.text(X - 10, py(v) + 5, f"{v:,}", 13, "rest", False, "end")
for rows, color in ((C, "#c62828"), (T, "#1f4fd8")):
    f.shapes.append('<path d="M' + "L".join(f"{px(t):.1f} {py(v):.1f}" for t, v in rows) + f'" stroke="{color}" stroke-width="3" fill="none" stroke-linejoin="round"/>')
f.text(px(76), py(3250), "CLOSE_WAIT", 15, "bad", True, "end")
f.text(px(92), py(2405) - 10, "TIME_WAIT", 15, "main", True, "end")
for t in (0, 30, 60, 90): f.text(px(t), Y + 24, f"{t}초", 13, "plain", False, "middle")
f.done()
