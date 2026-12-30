"""09-14 RST와 Connection Reset과 Broken Pipe와 타임아웃. 시간은 09-01 실습망(왕복 50ms)에서 잰 값이에요."""
from netfig import Net

f = Net("09-14", "대표", "무엇이 왔나, 언제였나", 0, "연결할 때 RST가 오면 refused, 아무것도 안 오면 connect timed out, 연결된 뒤 RST가 오면 reset이나 broken pipe, 아무것도 안 오면 read timed out이에요")
f.text(265, 84, "RST가 왔어요", 16, "bad", True, "middle"); f.text(560, 84, "아무것도 안 왔어요", 16, "shared", True, "middle")
for y, name, a, b in ((98, "연결할 때", "Connection refused", "Connect timed out"), (164, "연결된 뒤", "Connection reset", "Read timed out")):
    f.text(24, y + 32, name, 16, "plain", True)
    f.box(125, y, 280, 54, a, "Broken pipe" if y > 100 else "", tone="bad", size=16); f.box(420, y, 276, 54, b, tone="shared", size=16)
f.done()

f = Net("09-14", "한박자", "상대가 닫은 연결에 두 번 쓰면", 0, "첫 write는 성공하지만 RST가 돌아오고, 두 번째 write에서 Broken pipe가 나요")
f.lanes("앱", "닫은 서버", 66, 330, 2, xl=230, xr=560, tones=("main", "rest"))
f.send(0, 24, "FIN", "rest", back=True); f.send(36, 24, "데이터", "main"); f.send(64, 24, "RST", "bad", back=True)
f.mark(36, "write 성공", "left", "main", True); f.mark(60, "받을 사람 없음", "right", "bad", True); f.mark(100, "write: Broken pipe", "left", "bad", True)
f.done()

f = Net("09-14", "조각", "읽기 타임아웃 5초, 조각은 4초마다", 0, "read마다 4초만 기다려서 20초가 지나도 타임아웃이 나지 않아요")
f.spans(66, [("read마다", [(i * 4, i * 4 + 4, "4초", "main") for i in range(5)]), ("응답 전체", [(0, 20, "20초째 타임아웃 없음", "bad")])], end=20, x=110, w=570, h=36, gap=12, ticks=(0, 4, 8, 12, 16, 20), unit="초")
f.done()

f = Net("09-14", "강제종료", "서버 프로세스가 kill -9로 죽으면", 0, "안 읽은 데이터가 있으면 RST가 가서 Connection reset, 비어 있으면 FIN이 가서 -1이에요")
f.match(70, [("안 읽은 3바이트", "RST", "Connection reset", "bad"), ("비어 있음", "FIN", "-1 (스트림의 끝)", "good")], heads=("수신 버퍼", "커널이 보냄", "상대의 read"), widths=(210, 160, 250), mono=False)
f.done()

f = Net("09-14", "시간", "포기하거나 실패하기까지", 0, "닫힌 포트는 0.05초, 없는 주소는 133초가 걸렸어요")
f.bars(70, [("닫힌 포트", .05, "0.05초 (refused)", "bad"), ("없는 주소", 133, "133초 (timed out)", "shared")], 133, x=110, w=430, h=36, gap=12)
f.done()
