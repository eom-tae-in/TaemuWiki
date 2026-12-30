"""12-13 HTTP 버전별 성능 비교. 값은 _examples/12-13/main.go의 wall, page, one 결과예요(왕복 52ms, TCP는 CUBIC). 유실 실험은 세 번 잰 가운데값이에요."""
from netfig import Net

VERSIONS = (("HTTP/1.1", "shared"), ("HTTP/2", "main"), ("HTTP/3", "good"))

# 대표
f = Net("12-13", "대표", "같은 일을 세 버전으로 (줄마다 눈금이 달라요)", 0,
        "작은 사진 36장은 312, 55, 54ms, API 요청 하나는 모두 52ms, 2%를 잃는 길의 큰 파일 여섯 개는 1227, 3893, 2973ms예요")
y = 62
for name, sub, values in (("작은 사진 36장", "이득이 큼", (312, 55, 54)), ("API 요청 하나", "차이 없음", (52, 52, 52)), ("큰 파일 6개", "2%를 잃는 길", (1227, 3893, 2973))):
    f.text(24, y + 26, name, 15, "plain", True)
    f.text(24, y + 46, sub, 13, "rest")
    for i, ((who, tone), v) in enumerate(zip(VERSIONS, values)):
        f.text(160, y + i * 23 + 15, who, 13, tone, True)
        w = v / max(values) * 340
        f.box(232, y + i * 23, w, 19, "", tone=tone)
        f.text(232 + w + 8, y + i * 23 + 15, f"{v:,}ms", 13, tone, v == min(values) and len(set(values)) > 1)
    y += 84
f.done()

# 4.1 줄 서기
f = Net("12-13", "줄_서기", "1KB 사진 36장이 도착한 때", 0,
        "HTTP/1.1은 여섯 장씩 여섯 번 오가서 312ms, HTTP/2와 HTTP/3은 한 번에 36장이 와서 55ms와 54ms예요")
f.spans(62, [("HTTP/1.1", [(i * 52, i * 52 + 52, "6장", "shared") for i in range(6)]),
             ("HTTP/2", [(0, 55, "36장", "main")]), ("HTTP/3", [(0, 54, "36장", "good")])], 312, x=110, w=580, h=36, ticks=(0, 52, 312))
f.done()

# 4.2 늦은 사진
f = Net("12-13", "늦은_사진", "패킷 하나를 버렸을 때 늦게 온 사진", 0,
        "36장 가운데 HTTP/1.1은 1장, HTTP/2는 25장, HTTP/3은 2장이 한 박자 늦어요")
for i, ((who, tone), late) in enumerate(zip(VERSIONS, (1, 25, 2))):
    x = 24 + i * 228
    f.text(x, 82, who, 15, tone, True)
    f.text(x + 204, 82, f"{late}장 늦음", 14, "bad", True, "end")
    for n in range(36):
        cx, cy = x + n % 9 * 23, 96 + n // 9 * 27
        bad = 11 <= n if late == 25 else n == 11 if late == 1 else n in (11, 12)
        if bad:
            f.empty(cx, cy, 19, 21, "")
        else:
            f.box(cx, cy, 19, 21, "", tone=tone)
f.done()

# 4.3 큰 파일
f = Net("12-13", "창의_개수", "200KB 파일 여섯 개, 2%를 잃는 길", 0,
        "HTTP/1.1은 연결 여섯이라 하나가 줄어도 다섯이 그대로여서 1227ms, HTTP/2는 연결 하나라 전부 줄어 3893ms, HTTP/3도 연결 하나라 2973ms예요")
for i, ((who, tone), v, n) in enumerate(zip(VERSIONS, (1227, 3893, 2973), (6, 1, 1))):
    y = 66 + i * 62
    f.text(24, y + 28, who, 15, tone, True)
    f.text(112, y + 20, f"창 {n}개", 13, "rest")
    for k in range(n):
        f.box(112 + k * 15, y + 26, 12 if n > 1 else 87, 16, "", tone="bad" if k == 0 else tone)
    w = v / 3893 * 390
    f.box(222, y + 8, w, 32, "", tone=tone)
    f.text(222 + w + 8, y + 29, f"{v:,}ms", 14, tone, v == 1227)
f.done()

# 4.4 연결
f = Net("12-13", "연결", "API 요청 하나에 걸린 시간", 0, "새로 연결하면 TCP 160ms, QUIC 107ms이고, 이어진 연결을 쓰면 어느 버전이든 52ms예요")
f.bars(62, [("새 연결, TCP", 160, "160ms", "bad"), ("새 연결, QUIC", 107, "107ms", "shared"), ("이어진 연결", 52, "52ms (세 버전 모두)", "good")], 160, x=140, w=400)
f.done()

# 5.2 한 서버로 쏠림
f = Net("12-13", "쏠림", "연결을 나누는 로드 밸런서 뒤에서", 0,
        "HTTP/1.1은 연결이 여럿이라 서버 셋에 나뉘고, HTTP/2는 연결이 하나라 요청이 모두 한 서버로 가요")
for x, who, tone, ends in ((24, "HTTP/1.1, 연결 셋", "shared", (0, 1, 2)), (372, "HTTP/2, 연결 하나", "main", (0, 0, 0))):
    f.panel(x, 56, 324, 176, who, tone="plain")
    f.box(x + 14, 122, 84, 44, "앱", tone=tone, size=15)
    for k in range(3):
        f.box(x + 214, 88 + k * 46, 96, 38, f"서버 {'가나다'[k]}", tone=tone if k in ends else "rest", size=14)
    for k in sorted(set(ends)):
        f.arrow(x + 100, 144, x + 212, 107 + k * 46, "", tone=tone)
f.done()
