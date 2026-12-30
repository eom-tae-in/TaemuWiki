"""23-06 Kafka Producer의 전송. 값은 _examples/23-05/kk의 Load로 2026-12-24에 본 것이에요(Kafka 4.4, 서버 셋, 왕복 2ms쯤)."""
from netfig import Net

f = Net("23-06", "대표", "\"됐어요\"는 언제 오나", 372, "글은 앱 안에 잠깐 모였다가 리더로 가고, 복제본이 따라 받아요. acks=0은 보내자마자, acks=1은 리더가 적으면, acks=all은 복제본까지 받으면 됐다고 해요")
for x, name, tone in ((86, "앱", "main"), (356, "리더", "shared"), (626, "복제본", "plan")):
    f.box(x - 56, 66, 112, 34, name, tone=tone); f.line(x, 100, x, 356, "rest")
f.box(40, 116, 92, 34, "모으기", tone="main", size=14); f.arrow(88, 158, 352, 178, tone="main"); f.text(220, 158, "묶음", 14, "main", anchor="middle")
f.text(98, 190, "acks=0: 됐어요", 14, "bad", True)
f.arrow(352, 206, 90, 226, tone="shared", dashed=True); f.text(232, 238, "acks=1: 됐어요", 14, "shared", True, "middle")
f.arrow(360, 206, 622, 236, tone="plan"); f.text(496, 210, "따라 받기", 14, "plan", anchor="middle")
f.arrow(622, 256, 360, 286, tone="plan"); f.text(496, 292, "여기까지 받았어요", 14, "plan", anchor="middle")
f.arrow(352, 300, 90, 326, tone="good", dashed=True); f.text(232, 340, "acks=all: 됐어요", 14, "good", True, "middle")
f.done()

f = Net("23-06", "묶기", "글 10,000개를 보낸 양", 0, "5ms만 모으면 1,687킬로바이트예요. 50ms를 모으면 1,456킬로바이트, 거기에 lz4로 압축하면 318, zstd로 압축하면 190킬로바이트예요")
f.bars(72, [("5ms 모음(기본)", 1687, "1,687KB", "rest"), ("50ms 모음", 1456, "1,456KB", "rest"), ("50ms, lz4", 318, "318KB", "good"), ("50ms, zstd", 190, "190KB", "good")], 1687, x=150, w=440)
f.done()

f = Net("23-06", "잃음", "됐다고 들었는데 사라진 글", 0, "복제본이 3초 뒤처진 사이에 리더가 죽었어요. acks=1은 295개가 사라졌고 acks=all은 하나도 안 사라졌어요")
f.bars(72, [("acks=1", 295, "295개", "bad"), ("acks=all", 0, "0개", "good")], 295, x=110, w=480)
f.done()
