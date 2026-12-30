"""20-09 Nginx와 Apache와 HAProxy와 Envoy. 값은 _examples/20-09 실습에서 2026-12-24에 본 것이에요(nginx 1.30, HAProxy 3.4, httpd 2.4.72, Envoy 1.40.2, CPU 4개)."""
from netfig import Net

f = Net("20-09", "대표", "1초 걸리는 요청 2,000개가 0.5초 사이에 몰리면", 0, "모두 답하기까지 nginx, HAProxy, Envoy는 1.5초 안팎, Apache는 9초가 걸렸다.")
f.bars(76, [("nginx", 1.6, "1.6초", "good"), ("HAProxy", 1.5, "1.5초", "good"), ("Envoy", 1.5, "1.5초", "good"), ("Apache", 9.0, "9.0초", "bad")], 9, x=120, w=500)
f.done()

f = Net("20-09", "속", "일꾼을 두는 네 가지 모양", 0, "nginx는 프로세스 네 개가 일한다. Apache는 프로세스마다 스레드 25개가 요청을 하나씩 맡는다. HAProxy와 Envoy는 프로세스 하나 안의 스레드 네 개가 일한다.")
def grid(x, y, cols, rows, w, h, gap, tone):
    for r in range(rows):
        for c in range(cols): f.box(x + c * (w + gap), y + r * (h + gap), w, h, "", tone=tone)
L, R, T, B, W, H = 24, 368, 62, 206, 328, 130
f.panel(L, T, W, H, "nginx"); f.panel(R, T, W, H, "Apache"); f.panel(L, B, W, H, "HAProxy"); f.panel(R, B, W, H, "Envoy")
for k in range(4): f.box(L + 16 + k * 76, T + 44, 68, 60, "일꾼", tone="main", size=14)
for k in range(4):
    f.box(R + 16 + k * 76, T + 44, 68, 60, "", tone="plain")
    for r in range(5):
        for c in range(5): f.box(R + 16 + k * 76 + 6 + c * 12, T + 49 + r * 11, 7, 6, "", tone="shared")
f.box(L + 16, B + 40, 296, 68, "", tone="plain")
for k in range(4): f.box(L + 26 + k * 72, B + 54, 62, 40, "일꾼", tone="main", size=14)
f.box(R + 16, B + 40, 296, 68, "", tone="plain")
f.box(R + 24, B + 54, 56, 40, "설정", tone="plan", size=14)
for k in range(4): f.box(R + 88 + k * 55, B + 54, 48, 40, "일꾼", tone="main", size=13)
f.done()

f = Net("20-09", "바꾸기", "켜 둔 채로 설정을 바꾸면", 0, "nginx는 새 일꾼을 띄우고 옛 일꾼은 하던 요청을 마친 뒤 꺼진다. Envoy는 같은 프로세스가 새 서버 목록을 바로 쓴다.")
f.spans(76, [("nginx 옛 일꾼", [(0, 1, "일함", "main"), (1, 3, "하던 요청만 마저", "rest")]), ("nginx 새 일꾼", [(1, 4, "새 설정으로 일함", "good")]), ("Envoy", [(0, 1, "옛 목록", "main"), (1, 4, "같은 프로세스가 새 목록으로", "good")])], 4, x=140, w=540)
f.done()
