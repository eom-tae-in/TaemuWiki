"""23-02 Redis 파이프라이닝과 메시징. 값은 _examples/23-01의 Pipe와 Talk로 2026-12-24에 본 것이에요(Redis 8.4, 왕복 2ms쯤)."""
from netfig import Net

f = Net("23-02", "대표", "숫자를 2,000번 올리기", 0, "하나씩 보내고 답을 기다리면 4.1초, 100개씩 묶으면 0.04초, 한꺼번에 보내면 0.005초예요")
f.bars(72, [("하나씩", 4100, "4.1초", "bad"), ("10개씩 묶어", 420, "0.42초", "shared"), ("100개씩 묶어", 40, "0.04초", "good"), ("한꺼번에", 5, "0.005초", "good")], 4100, x=140, w=460)
f.done()

f = Net("23-02", "왕복", "INCR 세 번이 오가는 길", 330, "하나씩 보내면 왕복이 세 번이에요. 묶어 보내면 셋이 함께 가고 답 셋이 함께 와서 왕복이 한 번이에요")
for name, xl, xr, tone in (("하나씩", 60, 300, "bad"), ("묶어서", 420, 660, "good")):
    f.lanes("앱", "Redis", 92, 312, 27, xl=xl, xr=xr, head=70)
    f.text((xl + xr) / 2, 80, name, 15, tone, True, "middle")
    if name == "하나씩":
        for i in range(3): f.send(i * 2 + 0.1, 0.9, "", "main"); f.send(i * 2 + 1.1, 0.9, "", "good", back=True)
    else:
        for i in range(3): f.send(0.1 + i * 0.3, 0.9, "", "main"); f.send(1.1 + i * 0.3, 0.9, "", "good", back=True)
f.done()

f = Net("23-02", "끊김", "듣는 쪽의 연결이 잠깐 끊기면", 0, "방송은 끊긴 동안의 50번부터 54번까지를 잃어요. 기록은 다시 이어진 뒤 50번부터 마저 읽어서 100개를 모두 받아요")
f.spans(76, [("보낸 글", [(0, 100, "1부터 100까지", "main")]), ("방송(Pub/Sub)", [(0, 49, "49개", "good"), (49, 56, "", "wait"), (56, 100, "46개", "good")]),
             ("기록(Stream)", [(0, 49, "49개", "good"), (56, 100, "51개", "good")])], 100, x=140, w=540, grid=False)
f.text(140 + 540 * 0.525, 222, "끊김", 14, "bad", True, "middle")
f.done()

f = Net("23-02", "이어받기", "일꾼 하나가 도중에 죽으면", 0, "첫 일꾼이 글 열 개를 받아 네 개만 확인하고 죽었어요. 남은 여섯 개는 기록에 남아 둘째 일꾼이 이어받아요")
for y, name, tone in ((66, "w1이 죽은 순간", "bad"), (150, "w2가 이어받은 뒤", "shared")):
    f.text(24, y + 26, name, 14, "plain", True)
    for i in range(10): f.box(160 + i * 53, y, 47, 44, str(i + 1), tone="good" if i < 4 else tone, size=15)
    f.text(160 + 2 * 53 - 3, y + 64, "확인함", 13, "good", True, "middle"); f.text(160 + 7 * 53 - 3, y + 64, "받고 확인 안 함" if tone == "bad" else "w2의 것", 13, tone, True, "middle")
f.done()
