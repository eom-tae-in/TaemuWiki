"""10-06 QUIC 연결과 스트림. 시각, 연결 이름, 한도는 _examples/10-05/main.go의 실습 결과예요(한쪽 25ms)."""
from netfig import Net

# 대표
f = Net("10-06", "대표", "주소가 바뀌어도, 서버에게는 같은 연결이에요", 0,
        "와이파이 주소 10.99.0.10에서 이름 8d9ca7ba로, LTE 주소 10.99.0.11에서 이름 96b06415로 보내도 서버의 연결 하나로 모이고, 그 안의 스트림 셋은 따로 움직여요")
f.box(24, 70, 170, 56, "와이파이", sub="10.99.0.10", tone="rest")
f.box(24, 156, 170, 56, "LTE", sub="10.99.0.11", tone="main")
f.panel(400, 56, 296, 172, "서버의 연결 하나", tone="shared")
f.arrow(196, 98, 398, 98, tone="rest", dashed=True)
f.arrow(196, 184, 398, 184, tone="main")
f.text(297, 88, "이름 8d9ca7ba", 14, "rest", anchor="middle")
f.text(297, 174, "이름 96b06415", 14, "main", anchor="middle")
for i, (name, parts) in enumerate((("사진 1", 2), ("사진 2", 4), ("사진 3", 4))):
    y = 90 + i * 44
    f.text(416, y + 22, name, 14, "plain", True)
    for k in range(parts):
        f.box(474 + k * 52, y, 46, 34, "", tone="good")
    if parts < 4:
        f.empty(474 + parts * 52, y, 98, 34, "기다림")
f.done()

# 4.1 줄
f = Net("10-06", "줄", "사진 1의 첫 조각만 사라졌을 때", 0,
        "TCP는 세 사진이 모두 97ms까지 멈추고, QUIC은 사진 1만 88ms까지 멈추고 나머지는 36ms와 46ms부터 제때 와요")
X, K = 146, 3.72
def pic(y, name, wait, pieces, first=0):
    f.text(84, y + 20, name, 14, "plain", True)
    f.empty(X + first * K, y, (wait - first) * K - 3, 30, "기다림") if wait else None
    for at, text in pieces:
        f.box(X + at * K, y, {"1~3": 58, "1~2": 35}.get(text, 24), 30, text, tone="good" if not wait else "shared", size=14)
f.text(24, 78, "TCP", 16, "plain", True)
pic(58, "사진 1", 97, ((97, "1~3"), (117, "4")))
pic(94, "사진 2", 97, ((97, "1~3"), (127, "4")))
pic(130, "사진 3", 97, ((97, "1~2"), (107, "3"), (138, "4")))
f.line(24, 172, 696, 172, "rest")
f.text(24, 204, "QUIC", 16, "plain", True)
pic(184, "사진 1", 88, ((88, "1~3"), (117, "4")))
pic(220, "사진 2", 0, ((36, "1"), (67, "2"), (97, "3"), (127, "4")))
pic(256, "사진 3", 0, ((46, "1"), (77, "2"), (107, "3"), (138, "4")))
for t in (0, 50, 100):
    f.text(X + t * K, 306, str(t), 13, "rest", anchor="middle")
f.text(690, 306, "145ms", 13, "rest", anchor="end")
f.done()

# 4.3 이름
f = Net("10-06", "이름", "주소가 바뀐 뒤, 서버는 무엇으로 연결을 찾나요?", 0,
        "TCP는 네 값이 하나라도 다르면 없는 연결이고, QUIC은 이름 96b06415로 같은 연결을 찾아요")
f.match(62, [("TCP", "[[10.99.0.11:59525]] > 10.99.0.80:4433\n주소와 포트 네 값이 모두 같아야 함", "모르는 연결\n거절", "bad"),
             ("QUIC", "이름 [[96b06415]]\n주소는 보지 않음", "아까 그 연결\n이어서 처리", "good")], heads=("", "찾는 값", "결과"), widths=(90, 380, 150))
f.done()

# 4.4 이동
f = Net("10-06", "이동", "새 길을 확인하는 왕복 한 번 뒤에 옮겨요", 0,
        "0ms에 새 주소로 확인을 보내고 52ms에 답을 받은 뒤, 새 주소로 물음을 보내 104ms에 답을 받아요")
f.lanes("클라이언트", "서버", 56, 344, 2.0, xl=190, xr=560)
f.send(0, 26, "이 숫자를 되돌려 주세요")
f.send(27, 25, "그 숫자예요. 저도 확인할게요", tone="good", back=True)
f.send(53, 26, "확인 답, 이어지는 물음")
f.send(79, 25, "답", tone="good", back=True)
f.mark(0, "LTE에서 보냄", dy=5)
f.mark(52, "52ms, 옮김", dy=5)
f.mark(104, "104ms", dy=5)
f.done()

# 5.1 한도
f = Net("10-06", "한도", "읽지 않는 스트림 둘이 연결의 한도를 다 썼어요", 0,
        "연결 한도 768KB 가운데 첫 스트림이 512KB, 둘째 스트림이 256KB를 차지해 물음이 들어갈 자리가 없어요")
f.spans(60, [("연결 한도", [(0, 768, "768KB", "rest")]),
             ("쓴 만큼", [(0, 512, "읽지 않는 스트림, 512KB에서 막힘", "shared"), (512, 768, "또 하나, 256KB", "bad")])], 900, x=124, w=566)
f.empty(124 + 768 * 566 / 900 + 2, 104, 78, 34, "물음")
f.done()

# 5.2 분산
f = Net("10-06", "분산", "주소로 나누면, 옮긴 뒤에 다른 서버로 가요", 0,
        "주소로 나누는 로드 밸런서는 주소가 바뀌면 서버 2로 보내 연결을 잃고, 이름을 읽는 로드 밸런서는 서버 1로 계속 보내요")
for x, name, rule, ok in ((24, "주소로 나눔", "주소를 섞어 계산", False), (368, "이름으로 나눔", "이름 속 서버 번호", True)):
    f.text(x, 72, name, 15, "plain", True)
    f.box(x, 116, 84, 48, "LTE", sub="새 주소", tone="main", size=14)
    f.box(x + 112, 116, 78, 48, "분산", tone="rest", size=14)
    f.box(x + 218, 84, 92, 44, "서버 1", sub="연결 있음", tone="good" if ok else "rest", size=14)
    f.box(x + 218, 152, 92, 44, "서버 2", sub="모르는 연결", tone="rest" if ok else "bad", size=14)
    f.arrow(x + 86, 140, x + 110, 140, tone="main")
    f.arrow(x + 192, 136 if ok else 144, x + 216, 108 if ok else 172, tone="good" if ok else "bad")
f.done()
