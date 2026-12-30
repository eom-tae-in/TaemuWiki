"""09-18 연결 하나의 일생. 시각과 번호는 _examples/09-18/Life.java의 연결을 양쪽에서 잡은 값이에요."""
from netfig import Net

f = Net("09-18", "대표", "연결 하나의 265ms", 0, "악수, 인사, 주문서, 유실 복구, 종료에 왕복 하나씩 약 52ms가 걸렸어요")
f.spans(66, [("왕복", [(0, 52, "악수", "main"), (54, 105, "인사", "good"), (108, 160, "주문서", "good"), (160, 212, "유실 복구", "bad"), (213, 265, "종료", "rest")])], end=265, x=70, w=616, h=48, ticks=(0, 52, 105, 160, 212, 265))
f.done()

f = Net("09-18", "번호", "양쪽이 쓰는 번호", 0, "a는 SYN 0, HELLO 1부터 5, 주문서 6부터 7245, FIN 7246을 쓰고, b는 SYN 0, READY 1부터 6, OK 7부터 14, FIN 15를 써요")
for y, who, cells, end in ((72, "a", (("SYN", "0", 80, "rest"), ("HELLO", "1~5", 110, "main"), ("주문서", "6~7245", 190, "main"), ("FIN", "7246", 80, "rest")), "ack 7247"), (142, "b", (("SYN", "0", 80, "rest"), ("READY", "1~6", 110, "good"), ("OK 7240", "7~14", 190, "good"), ("FIN", "15", 80, "rest")), "ack 16")):
    f.text(24, y + 34, who, 18, "plain", True); x = 54
    for name, no, w, t in cells: f.box(x, y, w, 54, name, no, tone=t); x += w + 5
    f.arrow(x, y + 27, x + 36, y + 27, ""); f.text(x + 44, y + 32, end, 16, "shared", True)
f.done()


def lanes(name, title, desc, bottom, scale, sends, marks, start=0):
    f = Net("09-18", name, title, 0, desc)
    f.lanes("a", "b", 66, bottom, scale, xl=210, xr=520, tones=("main", "good"), head=120, start=start)
    for t, took, text, tone, back, lost in sends: f.send(t, took, text, tone, back=back, lost=lost)
    for t, text, side, tone in marks: f.mark(t, text, side, tone, True)
    f.done()


lanes("악수", "악수", "a는 SYN+ACK를 받은 52ms에, b는 ACK를 받은 78ms에 ESTABLISHED가 돼요", 300, 2.1,
      [(0, 25, "SYN", "main", False, False), (26, 25, "SYN+ACK", "good", True, False), (53, 25, "ACK", "main", False, False)],
      [(52, "ESTABLISHED", "left", "main"), (78, "ESTABLISHED", "right", "good")])
lanes("인사", "인사", "HELLO를 받은 b의 커널이 바로 ACK를 보내고, 프로그램이 이어서 READY로 답해요", 268, 2.1,
      [(0, 25, "HELLO", "main", False, False), (25.5, 25, "ack 6", "rest", True, False), (37, 25, "READY", "good", True, False)],
      [(26, "커널이 확인", "right", "rest"), (37, "프로그램이 답함", "right", "good")])
lanes("유실", "주문서", "첫 조각이 사라지고 나머지 네 조각이 도착하자 b가 ack 6과 SACK을 세 번 보내고, a가 첫 조각을 다시 보내 ack 7246을 받아요", 420, 2.4,
      [(0, 25, "첫 조각 6~1453", "main", False, True), (17, 25, "나머지 네 조각", "main", False, False), (43, 25, "ack 6 + SACK, 세 번", "shared", True, False), (69, 25, "첫 조각 다시", "main", False, False), (95, 25, "ack 7246", "good", True, False)],
      [(42, "6이 없음", "right", "shared"), (69, "빠른 재전송", "left", "bad"), (94, "다 모임", "right", "good")])
lanes("종료", "종료", "a가 FIN을 보내고, b가 FIN과 ACK를 한 패킷으로 보내고, a가 마지막 ACK를 보내요", 300, 2.1,
      [(0, 25, "FIN 7246", "main", False, False), (26, 25, "FIN 15, ack 7247", "good", True, False), (53, 25, "ack 16", "main", False, False)],
      [(0, "FIN_WAIT_1", "left", "main"), (26, "LAST_ACK", "right", "good"), (53, "TIME_WAIT", "left", "main"), (78, "CLOSED", "right", "good")])

f = Net("09-18", "상태", "두 컴퓨터의 상태, 편도 100ms", 0, "a는 0ms에 SYN-SENT, 207ms에 ESTAB, 799ms에 FIN-WAIT-1, 1007ms에 TIME-WAIT이고, b는 90ms에 SYN-RECV, 297ms에 ESTAB, 912ms에 LAST-ACK, 1116ms에 사라져요")
f.spans(66, [("a", [(0, 207, "SYN-SENT", "shared"), (207, 799, "ESTAB", "main"), (799, 1007, "FIN-WAIT-1", "shared"), (1007, 1240, "TIME-WAIT", "rest")]), ("b", [(90, 297, "SYN-RECV", "shared"), (297, 912, "ESTAB", "good"), (912, 1116, "LAST-ACK", "shared")])], end=1240, x=60, w=630, h=42, gap=12, ticks=(0, 207, 799, 1007))
f.done()
