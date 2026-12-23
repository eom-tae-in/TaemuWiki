from anim import Scene

S = Scene(
    "구독자가 달라고 한 만큼만 흐르는 배압",
    "구독자가 구독하면 발행자가 구독 리모컨을 건넨다. 세 개를 요청하면 세 개만 흐르고 멈춘다. 처리한 뒤 두 개를 더 요청하면 두 개가 온다. "
    "취소하면 흐름이 끊긴다. 발행자에게 더 있어도 요청이 없으면 나오지 않는다.",
    [(3.0, "① 구독할게요! → 발행자가 Subscription(리모컨)을 건네요"),
     (4.2, "② request(3): 딱 3개만 오고 멈춰요. 상자에 더 있어도요"),
     (3.8, "③ 다 처리했으니 request(2): 이번엔 2개"),
     (3.0, "④ cancel()로 그만! (다 보냈다면 onComplete로 끝나요)")],
    h=470, head="달라고 한 만큼만")

S.panel(24, 74, 240, 320, "발행자 (Publisher)")
S.panel(536, 74, 240, 320, "구독자 (Subscriber)")
S.text(144, 120, "보낼 것", 13, "aux")
for k in range(8):
    x, y = 44 + (k % 4) * 52, 134 + (k // 4) * 52
    gone = 2 if k < 3 else 3 if k < 5 else 5
    S.box(x, y, 42, 42, str(k + 1), None, "flow", on=(1, gone - 1) if gone < 5 else (1, 4), size=15)
    if gone < 5:
        S.box(x, y, 42, 42, "", None, "aux", on=(gone, 4), dash=True)
S.box(44, 262, 200, 54, "남은 요청 수: 0", "가만히 기다려요", "aux", on=(1, 1), size=14)
S.box(44, 262, 200, 54, "남은 요청 수: 3 → 0", "0이 되면 멈춤", "warn", on=(2, 2), size=14)
S.box(44, 262, 200, 54, "남은 요청 수: 2 → 0", "0이 되면 멈춤", "warn", on=(3, 3), size=14)
S.box(44, 262, 200, 54, "취소됨", "더 보내지 않아요", "bad", on=(4, 4), size=14)
S.text(144, 356, "6 · 7 · 8은 안 보냈어요", 13, "bad", bold=True, on=(4, 4))
S.box(556, 110, 200, 54, "Subscription", "request · cancel", "aux", on=(1, 4), size=14)
S.text(656, 200, "받은 것", 13, "aux")
for k in range(5):
    S.box(556 + k * 41, 214, 36, 42, str(k + 1), None, "ok", on=(2, 4) if k < 3 else (3, 4), size=15)
S.box(556, 292, 200, 60, "아직 아무것도 안 받음", None, "aux", on=(1, 1), size=13)
S.box(556, 292, 200, 60, "3개 처리하는 중", "더는 못 받아요", "flow", on=(2, 2), size=14)
S.box(556, 292, 200, 60, "2개 처리하는 중", None, "flow", on=(3, 3), size=14)
S.box(556, 292, 200, 60, "충분해요", None, "ok", on=(4, 4), size=14)
S.dot([(536, 330), (264, 330)], 1, "flow", "subscribe", start=0.05, end=0.45)
S.dot([(264, 137), (556, 137)], 1, "ok", "Subscription", start=0.52, end=0.92)
S.dot([(536, 330), (264, 300)], 2, "warn", "request(3)", start=0.0, end=0.25)
for k in range(3):
    S.dot([(264, 200), (556 + k * 41, 235)], 2, "ok", str(k + 1), start=0.3 + k * 0.16, end=0.56 + k * 0.16)
S.dot([(536, 330), (264, 300)], 3, "warn", "request(2)", start=0.0, end=0.28)
for k in range(2):
    S.dot([(264, 200), (679 + k * 41, 235)], 3, "ok", str(k + 4), start=0.36 + k * 0.2, end=0.66 + k * 0.2)
S.dot([(536, 330), (264, 300)], 4, "bad", "cancel()", start=0.1, end=0.6)
