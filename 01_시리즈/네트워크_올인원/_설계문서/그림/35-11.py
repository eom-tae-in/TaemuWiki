"""35-11 종합 모의 면접"""
from netfig import Net

f = Net("35-11", "대표", "한 질문이 네 번 내려가요", 0, "무엇인가요에서 시작해 왜, 깨지면, 우리 서비스라면으로 내려가요")
for i, (a, b, tone) in enumerate((("무엇인가요?", "아는지", "main"), ("왜 그런가요?", "이해했는지", "shared"), ("깨지면요?", "겪어 봤는지", "bad"), ("우리라면요?", "고를 수 있는지", "good"))):
    f.box(24 + i * 172, 78 + i * 44, 156, 52, a, tone=tone, size=16); f.text(102 + i * 172, 150 + i * 44, b, 14, tone, True, "middle")
f.done()


def path(name, title, steps, desc):
    f = Net("35-11", name, title, 0, desc)
    for i, (s, tone) in enumerate(steps):
        r, c = divmod(i, 5); x, y = 24 + c * 138, 70 + r * 84
        f.box(x, y, 118, 52, s, tone=tone, size=15)
        if c < 4: f.arrow(x + 119, y + 26, x + 136, y + 26, tone="rest")
    f.done()


path("깊이", "한 요청을 따라 내려가요", [("주소창", "main"), ("DNS", "main"), ("세 번 오가기", "main"), ("TLS", "main"), ("200의 뜻", "shared"), ("스레드", "shared"), ("다 찬 스레드", "bad"), ("시간 초과", "bad"), ("멱등 키", "good"), ("Redis 고장", "bad")],
     "주소창에서 시작해 DNS, TCP, TLS, 200의 뜻, 스레드, 시간 초과, 멱등 키, Redis 고장까지 이어져요")
path("장애", "저녁 8시의 5초를 따라가요", [("첫 확인", "main"), ("한가한 CPU", "main"), ("줄 서는 곳", "shared"), ("풀 늘리기", "shared"), ("계산", "plan"), ("가끔 502", "bad"), ("시간의 순서", "good"), ("TIME_WAIT", "shared"), ("재시도", "bad"), ("재발 방지", "good")],
     "첫 확인에서 시작해 풀의 줄, 계산, 502, TIME_WAIT, 재시도, 재발 방지까지 이어져요")
path("설계", "10만 명에게 위치를 보내요", [("되묻기", "main"), ("방식 고르기", "main"), ("숫자", "plan"), ("대수", "plan"), ("서버 사이", "shared"), ("잃은 소식", "bad"), ("배포", "shared"), ("앞의 문", "shared"), ("지하철", "bad"), ("되돌아보기", "good")],
     "되묻기에서 시작해 방식, 숫자, 서버 사이의 길, 유실, 배포, 문, 끊김, 되돌아보기까지 이어져요")
