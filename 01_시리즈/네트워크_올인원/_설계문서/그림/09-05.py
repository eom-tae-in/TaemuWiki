"""09-05 연결 종료와 Half Close. 시각은 _examples/09-01 실습망(왕복 100ms)의 캡처예요."""
from netfig import Net

f = Net("09-05", "대표", "두 방향을 따로 끝내요", 0, "먼저 끝내는 쪽이 FIN을 보내면 상대가 ACK로 답하고, 남은 데이터를 보낸 뒤 자기 FIN을 보내면 다시 ACK로 답해요")
f.lanes("먼저 끝내는 쪽", "나중에 끝내는 쪽", 62, 392, 1.25)
f.send(0, 40, "FIN: 저는 끝", "main"); f.send(45, 40, "ACK: 알았어요", "rest", back=True); f.send(88, 40, "남은 데이터", "shared", back=True)
f.send(131, 40, "FIN: 저도 끝", "shared", back=True); f.send(176, 40, "ACK: 알았어요", "rest")
f.hold(88, 171, "듣기만", "left", "shared")
f.done()

f = Net("09-05", "합침", "보낼 것이 없을 때", 0, "FIN을 받은 쪽이 ACK와 FIN을 한 패킷에 담아 보내서 세 번으로 끝나요")
f.lanes("a", "b", 62, 306, 1.25, head=90)
f.send(0, 45, "FIN", "main"); f.send(52, 45, "ACK + FIN", "shared", back=True); f.send(104, 45, "ACK", "main")
f.done()

f = Net("09-05", "반열림", "b가 꺼졌다 켜진 뒤", 0, "a의 연결은 ESTAB인데 b에는 기록이 없어서, a가 데이터를 보내면 b가 RST로 답해요")
f.lanes("a: ESTAB", "b: 기록 없음", 62, 252, 1.25, tones=("main", "rest"))
f.send(0, 45, "데이터", "main"); f.send(52, 45, "RST", "bad", back=True); f.mark(97, "이제야 앎", "left", "bad", True)
f.done()

f = Net("09-05", "뒷정리", "close()가 돌아온 뒤에 커널이 하는 일", 0, "남은 데이터를 보내고, FIN을 보내고, 확인을 받고, 상대의 FIN을 기다린 다음 TIME_WAIT가 돼요")
for i, (n, s, t) in enumerate((("남은 데이터", "보내기", "main"), ("FIN", "보내기", "main"), ("ACK", "기다리기", "shared"), ("상대의 FIN", "기다리기", "shared"), ("TIME_WAIT", "60초", "rest"))):
    f.box(24 + i * 137, 74, 124, 62, n, s, tone=t, size=16)
    if i: f.arrow(24 + i * 137 - 13, 105, 24 + i * 137 - 1, 105, "", tone="rest")
f.done()

f = Net("09-05", "업로드", "올리기는 끝, 받기는 계속", 0, "클라이언트가 파일과 FIN을 보내면 서버의 read가 -1을 돌려주고, 서버가 저장한 뒤 결과와 FIN을 보내요")
f.lanes("클라이언트", "서버", 62, 352, 1.25)
f.send(0, 40, "파일 + FIN", "main"); f.mark(0, "shutdownOutput()", "left", "main", size=13); f.mark(40, "read가 -1", "right", "shared")
f.hold(50, 115, "저장", "right", "shared"); f.send(120, 40, "결과 + FIN", "shared", back=True); f.mark(120, "close()", "right", "shared", size=13); f.mark(160, "읽고 닫기", "left", "main")
f.done()
