"""03-02 주파수 대역폭과 채널 용량. 값은 _examples/03-02/ChannelCapacity.java와 ITU의 자유 공간 손실 식으로 계산했어요."""
from netfig import Net

f = Net("03-02", "대표", "세게 말하기보다 길을 넓히기", 0, "폭 20MHz에 SNR 30dB면 199Mbit/s, 폭을 두 배로 하면 399, 세기를 열 배로 하면 266이에요")
f.bars(66, [("그대로", 199, "199Mbit/s", "rest"), ("세기를 10배로", 266, "266", "shared"), ("폭을 2배로", 399, "399", "good")], 400)
f.done()

f = Net("03-02", "사다리", "dB는 더하고 빼면 돼요", 0, "20dBm으로 보낸 신호가 80dB를 잃어 -60dBm이 되고, 잡음 -90dBm과의 차이가 SNR 30dB예요")
Y = lambda dbm: 78 + (20 - dbm) * 1.8
f.line(150, Y(20), 150, Y(-90), "rest", False, 2)
for d, a, t in ((20, "공유기가 보냄", "main"), (-60, "노트북이 받음", "good"), (-90, "잡음", "bad")):
    f.dot(150, Y(d), 6, t); f.text(136, Y(d) + 6, f"{d}dBm", 16, t, True, "end"); f.text(166, Y(d) + 6, a, 16, t, True)
f.arrow(330, Y(20), 330, Y(-60) - 3, tone="shared"); f.text(344, Y(-20) + 5, "거리와 벽: -80dB", 16, "shared", True)
f.arrow(330, Y(-60) + 5, 330, Y(-90), tone="good"); f.text(344, Y(-75) + 5, "SNR 30dB = 1,000배", 16, "good", True)
f.done()

f = Net("03-02", "손실", "멀수록, 주파수가 높을수록 약해져요", 0, "2.4GHz 10m를 100으로 보면 거리가 두 배면 25, 5.5GHz는 20이에요")
f.bars(66, [("2.4GHz, 10m", 100, "100", "good"), ("2.4GHz, 20m", 25, "25 (-6dB)", "shared"), ("5.5GHz, 10m", 19.6, "20 (-7dB)", "bad")], 100)
f.done()

f = Net("03-02", "폭", "2.4GHz에는 넓은 길을 낼 자리가 없어요", 0, "2.4GHz 대역 전체가 약 80MHz인데 Wi-Fi 7의 채널 하나는 320MHz예요")
f.bars(66, [("2.4GHz 대역 전체", 80, "약 80MHz", "bad"), ("Wi-Fi 7의 채널", 320, "320MHz", "good")], 320)
f.done()

f = Net("03-02", "변조", "신호가 약해지면 모양을 줄여요", 0, "공유기 옆에서는 1024-QAM 10비트, 멀어지면 16-QAM 4비트, 아주 멀면 QPSK 2비트를 써요")
for i, (a, b, n, t) in enumerate((("공유기 옆", "1024-QAM", 10, "good"), ("옆방", "16-QAM", 4, "shared"), ("먼 방", "QPSK", 2, "bad"))):
    y = 70 + i * 50; f.text(24, y + 25, a, 16, t, True); f.text(130, y + 25, b, 15, "rest")
    for k in range(n): f.box(240 + k * 40, y, 36, 36, "", tone=t)
    f.text(250 + n * 40, y + 25, f"{n}비트", 15, t, True)
f.done()

f = Net("03-02", "한계", "폭은 곱절로, 세기는 조금씩", 0, "SNR이 10dB 오를 때마다 20MHz에서는 약 66Mbit/s씩만 늘지만 폭을 두 배로 하면 정확히 두 배예요")
f.grid(82, [("SNR 10dB", [("69", "rest"), ("138", "rest"), ("277", "rest"), ("554", "rest")]), ("20dB", [("133", "shared"), ("266", "shared"), ("533", "shared"), ("1,065", "shared")]), ("30dB", [("199", "good"), ("399", "good"), ("797", "good"), ("1,595", "good")])], ["20MHz", "40MHz", "80MHz", "160MHz"], 130, 566, 40)
f.done()
