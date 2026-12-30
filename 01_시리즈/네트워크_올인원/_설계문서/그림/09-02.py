"""09-02 TCP 헤더와 옵션. 바이트는 _examples/09-02/TcpHeader.java의 예시와 09-01 실습망의 캡처예요."""
from netfig import Net

f = Net("09-02", "대표", "데이터 앞에 붙는 20바이트", 0, "포트는 누구 것인지, 순서 번호는 몇 번째인지, 확인 번호는 어디까지 받았는지, 창은 얼마나 더 받을 수 있는지를 적어요")
for i, (n, say, t) in enumerate((("포트", "누구 것", "rest"), ("순서 번호", "몇 번째 바이트", "main"), ("확인 번호", "다음에 받을 것", "good"), ("창", "더 받을 양", "shared"))):
    f.box(24 + i * 126, 80, 120, 66, n, say, tone=t, size=17)
f.box(532, 80, 164, 66, "데이터", tone="plan", size=18)
f.done()

f = Net("09-02", "헤더", "TCP 기본 헤더 20바이트", 0, "한 줄이 32비트이고 다섯 줄이에요. 포트 두 개, 순서 번호, 확인 번호, 오프셋과 예약과 플래그와 창, 체크섬과 긴급 포인터예요")
f.fields(86, [[("출발지 포트", 16, "", "rest"), ("목적지 포트", 16, "", "rest")], [("순서 번호", 32, "", "main")], [("확인 번호", 32, "", "good")], [("오프셋", 4, "", "plain"), ("예약", 4, "", "plain"), ("플래그 8개", 8, "", "bad"), ("창", 16, "", "shared")], [("체크섬", 16, "", "plain"), ("긴급 포인터", 16, "", "rest")]])
f.done()

f = Net("09-02", "MSS", "MTU 1,500의 안쪽", 0, "IP 헤더 20, TCP 헤더 20, 데이터 1,460바이트이고, 타임스탬프를 쓰면 데이터가 1,448바이트예요")
f.box(24, 76, 62, 56, "IP 20", tone="rest", size=15); f.box(90, 76, 66, 56, "TCP 20", tone="main", size=15); f.box(160, 76, 536, 56, "MSS 1,460", tone="good", size=19)
f.box(24, 142, 62, 56, "IP 20", tone="rest", size=15); f.box(90, 142, 66, 56, "TCP 20", tone="main", size=15); f.box(160, 142, 62, 56, "시각 12", tone="plan", size=15); f.box(226, 142, 470, 56, "데이터 1,448", tone="good", size=19)
f.done()

f = Net("09-02", "배율", "win 63의 진짜 크기", 0, "적힌 값 63에 배율 2의 10제곱인 1,024를 곱하면 64,512바이트예요")
f.box(24, 80, 170, 60, "63", "적힌 값", tone="shared", size=20); f.text(220, 118, "×", 22, "plain", True, "middle")
f.box(246, 80, 190, 60, "1,024", "SYN에서 정한 배율", tone="plan", size=20); f.text(462, 118, "=", 22, "plain", True, "middle")
f.box(488, 80, 208, 60, "64,512바이트", "실제 창", tone="good", size=20)
f.done()

f = Net("09-02", "SACK", "3을 잃었을 때 받는 쪽의 말", 0, "받은 것은 1, 2, 4, 5, 6, 7이에요. ACK만 있으면 3을 기다린다고만 하고, SACK이 있으면 4부터 7까지 받았다고도 알려요")
f.text(24, 103, "받은 것", 16, "plain", True)
for i in range(1, 8):
    if i == 3: f.empty(120 + (i - 1) * 82, 76, 74, 44, "")
    else: f.box(120 + (i - 1) * 82, 76, 74, 44, str(i), tone="good" if i > 3 else "main", size=18)
f.text(24, 163, "ACK", 16, "plain", True); f.box(284, 138, 74, 40, "3 주세요", tone="bad", size=14)
f.text(24, 215, "SACK", 16, "plain", True); f.box(366, 190, 320, 40, "4에서 7은 받았어요", tone="good", size=16)
f.done()
