"""17-08 Zero Copy. 값은 _examples/17-08 실습에서 2026-12-24에 본 것이에요(Linux 6.18, nginx 1.29.8)."""
from netfig import Net

f = Net("17-08", "대표", "1MB 사진을 보낼 때 CPU가 나르는 양", 330, "read와 write로 보내면 페이지 캐시에서 앱으로, 앱에서 소켓 버퍼로 1MB씩 두 번 복사해요. sendfile은 위치만 적어서 네트워크 카드가 페이지 캐시에서 바로 읽어요")
for x, name, tone in ((24, "read + write: 2MB", "bad"), (372, "sendfile: 0MB", "good")):
    f.text(x + 162, 78, name, 17, tone, True, "middle")
    f.box(x + 92, 96, 140, 48, "앱", tone="main" if tone == "bad" else "rest"); f.line(x, 160, x + 324, 160)
    f.box(x, 184, 118, 54, "페이지 캐시", sub="bike.jpg", tone="shared", size=15); f.box(x + 206, 184, 118, 54, "소켓 버퍼", sub="1MB" if tone == "bad" else "위치만", tone="shared" if tone == "bad" else "rest", size=15)
    f.box(x + 206 if tone == "bad" else x, 274, 118 if tone == "bad" else 324, 40, "네트워크 카드", tone="plan", size=15)
f.arrow(72, 182, 118, 146, "", tone="bad"); f.arrow(258, 146, 300, 182, "", tone="bad"); f.text(62, 150, "복사", 14, "bad", True, "middle"); f.text(314, 150, "복사", 14, "bad", True, "middle")
f.arrow(289, 240, 289, 272, "", tone="plan"); f.arrow(431, 240, 431, 272, "", tone="good"); f.text(442, 262, "바로 읽어요", 14, "good", True)
f.done()

f = Net("17-08", "가리키기", "보낸 뒤에 가격표를 고쳤어요", 0, "1,000원이 적힌 파일을 보낸 뒤 손님이 읽기 전에 9,000원으로 덮어썼어요. 복사해 보냈으면 1,000원, sendfile이면 9,000원이 가요")
f.grid(72, [("read+write", [("1,000원", "main"), ("9,000원", "shared"), ("1,000원", "good")]), ("sendfile", [("1,000원", "main"), ("9,000원", "shared"), ("9,000원", "bad")])], ("보낼 때 파일", "덮어쓴 뒤 파일", "손님이 읽은 값"), 120, 576, h=50)
f.done()

f = Net("17-08", "이득", "1GB를 보내는 데 쓴 CPU 시간", 0, "C에서 4KB씩 복사하면 614ms, 64KB씩은 403ms, sendfile은 408ms예요. 자바에서 8KB씩 복사하면 570ms, 64KB씩은 460ms, transferTo는 320ms예요")
f.bars(72, [("C, 4KB씩 복사", 614, "614ms", "main"), ("C, 64KB씩 복사", 403, "403ms", "main"), ("C, sendfile", 408, "408ms", "good"), ("자바, 8KB씩 복사", 570, "570ms", "shared"), ("자바, 64KB씩 복사", 460, "460ms", "shared"), ("자바, transferTo", 320, "320ms", "good")], 614, x=180, w=400)
f.done()

f = Net("17-08", "못_쓰는_때", "내용을 바꿔야 하면 앱이 읽어요", 0, "nginx가 1MB 파일을 보낼 때, HTTP는 sendfile 한 번, HTTPS는 pread64 31번과 write 65번, gzip은 pread64 31번과 writev 31번이에요")
f.grid(72, [("그대로", [("없음", "good"), ("sendfile 1번", "good")]), ("HTTPS", [("31번 읽음", "shared"), ("암호문 write 65번", "bad")]), ("gzip", [("31번 읽음", "shared"), ("압축본 writev 31번", "bad")])], ("앱으로 읽기", "보내기"), 120, 576, h=44)
f.done()

f = Net("17-08", "모아_보내기", "머리글과 본문이 따로 있을 때", 0, "write를 두 번 부르면 38바이트와 3바이트 패킷 둘, writev 한 번이면 41바이트 패킷 하나예요")
f.match(68, [("따로", "[[write]](s, 머리글); [[write]](s, 본문)", "패킷 둘: 38, 3바이트", "bad"), ("모아서", "[[writev]](s, {머리글, 본문}, 2)", "패킷 하나: 41바이트", "good")], ("", "부른 것", "회선에 나간 것"), (70, 372, 230), True)
f.done()
