"""31-07 OpenTelemetry와 추적 도구. 값은 _examples/31-07에서 2026-12-25에 잰 것이에요."""
from netfig import Net

f = Net("31-07", "대표", "1,000번 빌리는 동안 느렸던 10번의 추적", 0, "시작할 때 10%를 고르면 92개를 남기고도 느린 것은 하나도 없었어요. 끝난 뒤에 고르면 50개만 남겼는데 느린 10개가 모두 있어요")
f.text(596, 84, "남긴 추적", 14, "rest", False, "middle")
for y, name, tone, word, total in ((98, "시작할 때 10%", "bad", "없음", "92개"), (152, "끝난 뒤 골라서", "good", "있음", "50개")):
    f.text(24, y + 23, name, 15, "plain", True)
    for i in range(10): f.box(170 + i * 37, y, 32, 36, "", tone="good" if tone == "good" else "plain")
    if tone == "good":
        for i in range(10): f.shapes.append(f'<path d="M{178 + i * 37} {y + 18}l5 6l10 -12" stroke="#1b7f3b" stroke-width="3" fill="none" stroke-linecap="round" stroke-linejoin="round"/>')
    else:
        for i in range(10): f.shapes.append(f'<path d="M{180 + i * 37} {y + 12}l12 12m0 -12l-12 12" stroke="#c62828" stroke-width="2.5" fill="none" stroke-linecap="round"/>')
    f.box(560, y, 72, 36, total, tone=tone, size=15)
f.done()

f = Net("31-07", "수집기", "앱은 수집기 한 곳만 알아요", 236, "앱은 정해진 모양(OTLP)으로 수집기에 보내고, 수집기가 고르고 나눠서 저장하는 제품으로 보내요")
f.box(30, 84, 130, 48, "대여 앱", tone="main", size=16); f.box(30, 160, 130, 48, "결제 앱", tone="main", size=16)
f.panel(262, 72, 196, 146, "수집기", "shared")
for i, s in enumerate(("받기", "고르기", "내보내기")): f.box(280, 106 + i * 35, 160, 30, s, tone="shared", size=14)
f.box(560, 84, 130, 48, "Jaeger", tone="good", size=16); f.box(560, 160, 130, 48, "Zipkin", tone="good", size=16)
f.arrow(164, 108, 258, 130, ""); f.arrow(164, 184, 258, 162, ""); f.arrow(462, 130, 556, 108, ""); f.arrow(462, 162, 556, 184, "")
f.text(212, 98, "OTLP", 14, "main", True, "middle")
f.done()

f = Net("31-07", "두_방식", "같은 빌리기에서 보이는 구간", 0, "스프링의 추적에는 DB 질의가 없고, 자바 에이전트를 붙이면 코드를 안 고쳐도 DB 질의가 보여요")
f.text(24, 84, "스프링 부트의 추적", 15, "main", True)
end = f.spans(96, rows=[("대여", [(0, 58, "빌리기", "main")]), ("대여", [(8, 55, "결제 부름", "main")]), ("결제", [(13, 54, "결제", "shared")])], end=72, x=110, w=560, h=28, gap=6)
f.text(24, 226, "자바 에이전트", 15, "good", True)
f.spans(238, rows=[("대여", [(0, 72, "빌리기", "main")]), ("DB 질의", [(15, 17, "", "good")]), ("대여", [(17, 63, "결제 부름", "main")]), ("결제", [(23, 64, "결제", "shared")])], end=72, x=110, w=560, h=28, gap=6)
f.text(250, 293, "SELECT shop.bike", 14, "good", True)
f.done()

f = Net("31-07", "깃발", "10%라고 적은 곳에 따라 남은 추적", 0, "앞문이 깃발을 켜서 번호를 붙이면 앱의 10%는 무시돼요. 앞문에 적어야 줄어요")
f.bars(78, [("앱에 적으면", 1000, "1,000개 모두", "bad"), ("앞문에 적으면", 92, "92개", "good")], most=1000, x=150, w=410, h=34, gap=12)
f.done()

f = Net("31-07", "꺼진_수집기", "수집기를 40초 꺼 둔 동안 300번", 0, "손님의 요청은 모두 성공했고, 추적은 하나도 안 남았어요")
f.bars(78, [("성공한 빌리기", 300, "300번", "good"), ("남은 추적", 0, "0개", "bad")], most=300, x=150, w=410, h=34, gap=12)
f.done()
