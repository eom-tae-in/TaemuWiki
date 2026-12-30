"""34-06 면접 Level 2 이름, HTTP, TLS, 캐시의 내부"""
from netfig import Net

f = Net("34-06", "대표", "질문은 네 약속 가운데 하나를 물어요", 0, "이름에는 위임과 없다는 답과 자바의 기억, HTTP에는 청크와 섞기와 버전 고르기, TLS에는 왕복과 전방 비밀성과 중간 인증서, 브라우저와 캐시에는 SameSite와 Vary와 몰림이 있어요")
for i, (name, tone, items) in enumerate((("이름", "plan", ["위임", "없다는 답", "자바의 기억"]), ("HTTP", "main", ["청크", "섞어 보내기", "버전 고르기"]), ("TLS", "good", ["왕복 한 번", "전방 비밀성", "중간 인증서"]), ("브라우저, 캐시", "shared", ["SameSite", "Vary", "몰림"]))):
    x = 24 + i * 172; f.panel(x, 72, 148, 146, name, tone)
    for j, t in enumerate(items): f.text(x + 14, 130 + j * 32, t, 16, "plain")
    if i < 3: f.arrow(x + 149, 145, x + 170, 145, "", tone="rest")
f.done()

f = Net("34-06", "세_헤더", "이름은 닮았지만 하는 일이 달라요", 0, "max-age=60은 저장하고 60초 동안 안 물어요. no-cache는 저장하고 쓸 때마다 물어요. no-store는 저장하지 않아요")
f.grid(76, [("max-age=60", [("함", "good"), ("60초 뒤부터", "main")]), ("no-cache", [("함", "good"), ("쓸 때마다", "shared")]), ("no-store", [("안 함", "bad"), ("늘 새로 받음", "bad")])], ["저장", "서버에 물음"], 170, 500, 46, 16)
f.done()
