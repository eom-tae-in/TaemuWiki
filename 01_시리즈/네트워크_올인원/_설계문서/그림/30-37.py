"""30-37 장애 Kafka Broker 연결 실패. 수는 _examples/30-37에서 2026-12-25에 센 것이에요(브로커 세 대, 자전거 30대의 알림, 3번으로 가는 길만 막음)."""
from netfig import Net

f = Net("30-37", "대표", "알림 30개를 보냈어요", 330, "주소록을 받은 뒤 앱이 조각의 리더에게 직접 보내요. 3번 브로커로 가는 길만 막혀서, 거기로 갈 9개만 안 됐어요")
f.box(24, 158, 130, 70, "앱", tone="main", size=18)
for i, (name, words, tone) in enumerate([("kafka1", "7개 됨", "good"), ("kafka2", "14개 됨", "good"), ("kafka3", "9개 안 됨", "bad")]):
    y = 76 + i * 84
    if tone == "bad":
        f.line(158, 193, 400, y + 33, "bad", dashed=True); f.text(262, y + 32, "막힘", 16, "bad", True, "middle")
    else: f.arrow(158, 193, 420, y + 33, "")
    f.box(426, y, 120, 66, name, sub=f"조각 {i}", tone=tone, size=17); f.text(562, y + 39, words, 17, tone, True)
f.done()

f = Net("30-37", "맡은_브로커", "8초 동안 읽은 조각", 0, "3번으로 가는 길이 막혔을 때예요. 그룹을 맡은 브로커가 3번이면 조각 0과 1도 못 읽어요")
Y, N = ("읽음", "good"), ("못 읽음", "bad")
f.grid(100, [("1번이 맡은 그룹", [Y, Y, N]), ("2번이 맡은 그룹", [Y, Y, N]), ("3번이 맡은 그룹", [N, N, N])], heads=["조각 0", "조각 1", "조각 2"], x=190, w=490, h=44, size=16)
f.done()
