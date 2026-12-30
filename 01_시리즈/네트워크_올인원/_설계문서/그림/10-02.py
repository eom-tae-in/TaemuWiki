"""10-02 TCP와 UDP 선택 기준. 시간은 모두 _examples/10-02/Race.java의 실습 결과예요(한쪽 25ms, 3번을 잃게 함)."""
from netfig import Net

SENT = {"UDP": [0, 21, 41, 62, 83, 103], "TCP": [0, 21, 41, 61, 82, 102]}
TCP = [26, 47, 139, 139, 140, 140]
UDP = [26, 47, None, 88, 109, 129]

# 대표
f = Net("10-02", "대표", "20ms마다 보낸 여섯 개 가운데 3번을 잃었을 때", 486,
        "UDP는 3번만 빠지고 나머지는 26ms씩 걸려 도착해요. TCP는 3번을 다시 받을 때까지 4, 5, 6번도 기다려 139~140ms에 한꺼번에 도착해요")
k, x0 = 4.1, 90
for top, name, arrive in ((62, "UDP", UDP), (240, "TCP", TCP)):
    f.text(24, top + 14, name, 16, "plain", True)
    for i, (s, r) in enumerate(zip(SENT[name], arrive)):
        y = top + i * 26
        f.text(78, y + 15, str(i + 1), 14, "rest", anchor="end") if i else None
        if r is None:
            f.empty(x0 + s * k, y, 150, 20, "사라짐. 다시 안 보냄")
        elif r - s < 30:
            f.box(x0 + s * k, y, (r - s) * k, 20, f"{r - s}ms", tone="main", size=13)
        else:
            f.box(x0 + s * k, y, (r - s) * k, 20, f"{r - s}ms", tone="shared", size=13)
f.text(78, 77, "1", 14, "rest", anchor="end")
f.text(78, 255, "1", 14, "rest", anchor="end")
f.line(24, 226, 696, 226, "plain", width=1)
for t in (0, 50, 100, 140):
    f.text(x0 + t * k, 414, f"{t}" + ("ms" if t == 140 else ""), 13, "rest", anchor="middle")
f.done()

# 4.1 데이터가 쓸모 있는 시간
f = Net("10-02", "쓸모", "늦게 와도 쓸모가 있나요?", 300,
        "게임 위치와 음성은 늦으면 쓸모가 없어 UDP, 주문과 파일은 늦어도 꼭 와야 해서 TCP가 맞다는 비교")
for i, (name, sub, tail, tone) in enumerate((
        ("게임 캐릭터의 위치", "다음 위치가 곧 와요", "늦으면 버려도 돼요", "main"),
        ("통화의 목소리", "말할 차례가 지나가요", "늦으면 버려도 돼요", "main"),
        ("웹 페이지, 파일", "한 바이트도 빠지면 안 돼요", "늦어도 꼭 와야 해요", "shared"),
        ("주문, 결제", "빠지면 돈이 틀려요", "늦어도 꼭 와야 해요", "shared"))):
    y = 58 + i * 44
    f.box(24, y, 330, 38, name + ": " + sub, tone=tone, size=14)
    f.arrow(354, y + 19, 420, y + 19, tone=tone)
    f.box(424, y, 180, 38, tail, tone=tone, size=14)
f.box(616, 58, 80, 82, "UDP", tone="main")
f.box(616, 146, 80, 82, "TCP", tone="shared")
f.done()

# 4.2 묻고 답하기
f = Net("10-02", "묻고_답하기", "한 번 묻고 답을 받을 때까지 (한쪽 25ms)", 232,
        "UDP는 물음과 답 한 번 왕복으로 52ms, TCP는 연결 왕복이 더해져 103ms")
f.spans(66, [("UDP", [(0, 52, "물음과 답", "main")]), ("TCP", [(0, 51.5, "연결 맺기", "wait"), (51.5, 103, "물음과 답", "main")])],
        110, x=90, w=600, ticks=(0, 52, 103))
f.note("이미 맺어 둔 TCP 연결로 물으면 UDP와 같은 52ms예요.", y=176)
f.done()

# 5.1 누가 맡나
f = Net("10-02", "누가_맡나", "같은 일을 커널이 하느냐, 프로그램이 하느냐", 344,
        "TCP는 커널이 연결, 순서, 재전송, 흐름, 혼잡 제어를 맡고 UDP는 프로그램이 필요한 것만 직접 만들어요")
for x, name, tone in ((24, "TCP를 쓰면", "shared"), (372, "UDP를 쓰면", "main")):
    f.text(x, 76, name, 16, tone, True)
f.panel(24, 90, 324, 66, "프로그램", "plan")
f.text(140, 115, "메시지의 경계", 14, "plain")
f.text(140, 139, "그 밖에는 할 일이 적어요", 14, "rest")
f.panel(24, 164, 324, 96, "커널", "shared")
f.text(140, 189, "연결, 순서, 중복 제거", 14, "plain")
f.text(140, 213, "재전송", 14, "plain")
f.text(140, 237, "흐름 제어, 혼잡 제어", 14, "plain")
f.panel(372, 90, 324, 116, "프로그램", "main")
f.text(488, 115, "필요한 것만 골라서", 14, "plain", True)
f.text(488, 139, "순서, 중복 제거, 재전송", 14, "plain")
f.text(488, 163, "속도 조절, 암호화", 14, "plain")
f.text(488, 187, "버릴지 말지도 내가 정해요", 14, "rest")
f.panel(372, 214, 324, 46, "커널", "rest")
f.text(488, 239, "포트, 검사합", 14, "plain")
f.done()

# 6.2 한 서비스 안에서 섞기
f = Net("10-02", "섞어_쓰기", "한 게임에서도 데이터마다 다르게 보내요", 316,
        "위치와 총알은 신뢰하지 않는 전송으로 최신 것만, 아이템 구매와 채팅은 신뢰하는 전송으로 보내고, 계정과 결제는 HTTPS로 보내요")
for i, (what, how, why, tone) in enumerate((
        ("위치 (초당 수십 번)", "UDP, 다시 안 보냄", "다음 위치가 덮어써요", "main"),
        ("채팅, 아이템 줍기", "UDP 위의 재전송", "빠지면 안 되고 순서도 필요해요", "plan"),
        ("로그인, 결제", "TCP (HTTPS)", "안전하고 검증된 길이 있어요", "shared"))):
    y = 60 + i * 62
    f.box(24, y, 200, 50, what, tone=tone)
    f.arrow(224, y + 25, 270, y + 25, tone=tone)
    f.box(274, y, 190, 50, how, tone=tone)
    f.text(480, y + 30, why, 14, "rest", room=216)
f.done()
