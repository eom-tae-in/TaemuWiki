"""03-06 Wi-Fi 세대별 특징. 속도는 _examples/03-06/WifiRate.java의 결과예요."""
from netfig import Net

f = Net("03-06", "대표", "AX3000 공유기에서 내 휴대전화까지", 0, "상자의 3000은 두 대역의 합, 5GHz는 2402, 80MHz 휴대전화는 1201, 실제는 어림잡아 600이에요")
f.bars(66, [("상자의 숫자", 3000, "3000", "rest"), ("5GHz 하나", 2402, "2402", "main"), ("80MHz 휴대전화", 1201, "1201", "shared"), ("실제(어림)", 600, "600Mbit/s", "good")], 3000)
f.done()

f = Net("03-06", "OFDMA", "작은 짐 셋을 한 번에 실어요", 0, "Wi-Fi 5까지는 기기마다 차례를 얻어 채널 전체를 쓰고, Wi-Fi 6은 한 차례에 채널을 셋으로 나눠 함께 써요")
T = ("main", "shared", "plan")
for x, n in ((24, "Wi-Fi 5까지"), (372, "Wi-Fi 6 OFDMA")): f.text(x, 82, n, 16, "plain", True); f.line(x, 222, x + 320, 222, "rest"); f.text(x + 320, 242, "시간", 13, "rest", anchor="end")
for i, t in enumerate(T):
    f.empty(24 + i * 106, 96, 38, 120, ""); f.box(64 + i * 106, 96, 62, 120, f"기기 {i + 1}", tone=t, size=15); f.box(412, 96 + i * 41, 62, 38, f"기기 {i + 1}", tone=t, size=15)
f.empty(372, 96, 38, 120, ""); f.text(24, 242, "빗금은 기다림", 13, "bad"); f.text(490, 160, "두 번을 아꼈어요", 15, "good", True)
f.done()

f = Net("03-06", "계산", "2,402Mbit/s가 나오는 식", 0, "부반송파 1,960개에 10비트씩, 5/6만 데이터, 스트림 둘, 13.6마이크로초마다 보내면 2,402Mbit/s예요")
x = 24
for v, s, t, op in (("1,960", "부반송파", "main", "x"), ("10", "비트", "main", "x"), ("5/6", "부호율", "rest", "x"), ("2", "스트림", "main", "÷"), ("13.6", "µs", "shared", "=")):
    f.box(x, 78, 86, 60, v, s, tone=t, size=18); f.text(x + 98, 115, op, 18, "plain", True, "middle"); x += 110
f.box(x, 78, 122, 60, "2,402", "Mbit/s", tone="good", size=20)
f.done()

f = Net("03-06", "세대", "안테나 두 갈래짜리 기기의 최고 속도", 0, "Wi-Fi 5 80MHz는 867, Wi-Fi 6 80MHz는 1201, 160MHz는 2402, Wi-Fi 7 320MHz는 5765Mbit/s예요")
f.bars(66, [("Wi-Fi 5, 80MHz", 866.7, "867", "rest"), ("Wi-Fi 6, 80MHz", 1201, "1201", "main"), ("Wi-Fi 6, 160MHz", 2402, "2402", "main"), ("Wi-Fi 7, 320MHz", 5764.7, "5765", "good")], 5764.7)
f.done()
