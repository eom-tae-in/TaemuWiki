"""13-11 TLS 종료 위치. 값은 _examples/13-11 실습에서 2026-12-24에 본 것이에요(nginx 1.29.8)."""
from netfig import Net

def road(f, y, name, a, b, edge, tone):
    """손님, 앞, 뒤를 한 줄로. a와 b는 두 구간이 잠겼는지예요."""
    f.text(24, y + 32, name, 15, "plain", True)
    f.box(150, y, 90, 50, "손님", tone="plain", size=15); f.box(376, y, 124, 50, "로드밸런서", sub=edge, tone=tone, size=14); f.box(606, y, 90, 50, "서버", tone="plain", size=15)
    for x1, x2, locked in ((244, 372, a), (504, 602, b)):
        f.arrow(x1, y + 28, x2, y + 28, "잠김" if locked else "평문", tone="good" if locked else "bad")

f = Net("13-11", "대표", "어디에서 푸느냐에 따라 달라져요", 0, "앞에서 풀면 뒤쪽 길이 평문이에요. 다시 잠그면 두 길이 모두 잠기지만 로드밸런서는 내용을 봐요. 그대로 넘기면 로드밸런서도 못 봐요")
road(f, 70, "앞에서 풀기", True, False, "내용을 봄", "shared"); road(f, 136, "다시 잠그기", True, True, "내용을 봄", "shared"); road(f, 202, "그대로 넘기기", True, True, "못 봄", "good")
f.done()

f = Net("13-11", "뒤쪽_길", "뒤쪽 길을 엿보면", 0, "손님이 쿠키 session=secret-42를 보냈어요. 앞에서 풀면 뒤쪽 길에서 그대로 읽히고, 다시 잠그거나 그대로 넘기면 읽히지 않아요")
f.match(72, [("앞에서 풀기", "[[session=secret-42]]", "읽힘", "bad"), ("다시 잠그기", "없음", "안 읽힘", "good"), ("그대로 넘기기", "없음", "안 읽힘", "good")], ("", "뒤쪽 길에서 찾은 쿠키", ""), (170, 320, 130))
f.done()

f = Net("13-11", "뒤쪽이_아는_것", "뒤쪽 서버는 앞의 일을 몰라요", 0, "손님은 172.28.69.100에서 https로 왔지만, 뒤쪽 서버가 직접 본 것은 172.28.69.20에서 온 http예요. 나머지는 머리말로 적어 줘야 알아요")
f.match(72, [("손님의 주소", "172.28.69.[[20]]", "172.28.69.100", "main"), ("방식", "[[http]]", "https", "main")], ("", "직접 본 것", "머리말로 들은 것"), (130, 230, 230))
f.done()

f = Net("13-11", "확인하지_않는_뒤쪽", "잠갔다고 확인한 것은 아니에요", 0, "뒤쪽이 가짜 인증서를 내밀어도 nginx의 기본값은 그냥 연결해요. proxy_ssl_verify를 켜면 502로 멈춰요")
f.match(72, [("가짜 뒤쪽", "proxy_ssl_verify [[off]];   기본값", "연결됨", "bad"), ("가짜 뒤쪽", "proxy_ssl_verify [[on]];", "502", "good")], ("", "nginx", ""), (130, 370, 100))
f.done()

f = Net("13-11", "종단간", "TLS와 끝에서 끝 암호화는 달라요", 0, "TLS는 우리 서버에서 풀려서 서버가 내용을 읽어요. 종단 간 암호화는 받는 사람의 기기에서만 풀려서 서버도 읽지 못해요")
for y, name, mid, tone, what in ((70, "TLS", "우리 서버", "shared", "내용을 읽음"), (142, "종단 간 암호화", "우리 서버", "good", "못 읽음")):
    f.text(24, y + 34, name, 15, "plain", True); f.box(170, y, 120, 54, "보낸 사람", tone="plain", size=15); f.box(370, y, 130, 54, mid, sub=what, tone=tone, size=15); f.box(576, y, 120, 54, "받는 사람", tone="plain", size=15)
    f.arrow(294, y + 27, 366, y + 27, "", tone="good"); f.arrow(504, y + 27, 572, y + 27, "", tone="good")
f.done()

f = Net("13-11", "합친_그림", "무엇이 필요한가부터 물어요", 0, "경로로 나누거나 방화벽이 내용을 봐야 하면 앞에서 풀어요. 규정이나 믿지 못하는 망이면 다시 잠가요. 앞에도 보이면 안 되면 그대로 넘겨요")
for y, ask, do, cost, tone in ((70, "경로로 나누기, 캐시, 방화벽", "앞에서 풀기", "뒤쪽 길이 평문", "main"), (134, "그것에 더해 뒤쪽 길도 못 믿음", "다시 잠그기", "뒤쪽 인증서도 돌보기", "shared"), (198, "앞에도 보이면 안 됨, 뒤에서 mTLS", "그대로 넘기기", "경로로 못 나눔", "good")):
    f.box(24, y, 290, 50, ask, tone="plain", size=15); f.arrow(318, y + 25, 346, y + 25, "", tone=tone); f.box(350, y, 150, 50, do, tone=tone, size=16); f.box(512, y, 184, 50, cost, tone="rest", size=14)
f.done()
