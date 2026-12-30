"""09-06 TCP 상태 기계. 시각은 _examples/09-06/watch.sh가 왕복 800ms의 실습망에서 적은 기록이에요."""
from netfig import Net

f = Net("09-06", "대표", "한 연결의 양쪽 상태, a가 먼저 끝냄", 0, "a는 SYN-SENT, ESTAB, FIN-WAIT-1, FIN-WAIT-2, TIME-WAIT를 지나고, b는 SYN-RECV, ESTAB, CLOSE-WAIT, LAST-ACK를 지나요")
f.spans(66, [("a", [(0, 0.82, "SYN-SENT", "rest"), (0.82, 2.01, "ESTAB", "good"), (2.01, 2.86, "FIN-WAIT-1", "main"), (2.86, 3.81, "FIN-WAIT-2", "main"), (3.81, 4.7, "TIME-WAIT", "rest")]),
             ("b", [(0.42, 1.22, "SYN-RECV", "rest"), (1.22, 2.40, "ESTAB", "good"), (2.40, 3.42, "CLOSE-WAIT", "bad"), (3.42, 4.22, "LAST-ACK", "shared")])], 4.7, x=60, w=636, h=46, ticks=(0, 1, 2, 3, 4), unit="초")
f.done()

f = Net("09-06", "길", "네 가지 길", 0, "거는 쪽은 SYN_SENT에서, 받는 쪽은 LISTEN과 SYN_RECV에서 ESTABLISHED로 가고, 먼저 끝내는 쪽은 FIN_WAIT_1, FIN_WAIT_2, TIME_WAIT로, 나중에 끝내는 쪽은 CLOSE_WAIT, LAST_ACK, CLOSED로 가요")
for r, (n, cells) in enumerate((("연결을 거는 쪽", (("CLOSED", "rest"), ("SYN_SENT", "main"), ("ESTABLISHED", "good"))), ("받는 쪽", (("LISTEN", "rest"), ("SYN_RECV", "main"), ("ESTABLISHED", "good"))),
                               ("먼저 끝내는 쪽", (("FIN_WAIT_1", "main"), ("FIN_WAIT_2", "shared"), ("TIME_WAIT", "rest"))), ("나중에 끝내는 쪽", (("CLOSE_WAIT", "bad"), ("LAST_ACK", "main"), ("CLOSED", "rest"))))):
    y = 70 + r * 54 + (14 if r > 1 else 0); f.text(24, y + 27, n, 15, "plain", True)
    for i, (s, t) in enumerate(cells):
        f.box(176 + i * 178, y, 154, 42, s, tone=t, size=16)
        if i: f.arrow(176 + i * 178 - 23, y + 21, 176 + i * 178 - 2, y + 21, "", tone="rest")
f.done()

f = Net("09-06", "동시", "두 FIN이 길에서 엇갈릴 때", 0, "a와 b가 2.20초에 함께 FIN을 보내 FIN-WAIT-1이 되고, 0.4초 뒤 상대의 FIN을 받아 CLOSING이 되고, 다시 0.4초 뒤 TIME-WAIT가 돼요")
f.lanes("a", "b", 62, 276, 1.0, head=90, xl=170, xr=550)
f.send(0, 60, "FIN", "main", where=0.2); f.send(0, 60, "FIN", "shared", back=True, where=0.2); f.send(68, 60, "ACK", "main", where=0.2); f.send(68, 60, "ACK", "shared", back=True, where=0.2)
for t, s, c in ((0, "FIN-WAIT-1", "main"), (62, "CLOSING", "bad"), (128, "TIME-WAIT", "rest")): f.mark(t, s, "left", c, True); f.mark(t, s, "right", c, True)
f.done()
