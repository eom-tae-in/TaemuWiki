"""가게의 하루 기록을 만들어요. 진짜 손님의 기록이 아니라 늘 같은 모양으로 지어낸 것이에요.  day.py > day.log
손님 200명, 한 주소를 함께 쓰는 직원 60명, 그리고 13시부터 mina의 계정을 노린 한 사람이 있어요"""
import json, random

R, rows = random.Random(28), []


def put(t, ip, who, device, do, ok=True): rows.append((t, {"t": f"{int(t) // 3600:02}:{int(t) // 60 % 60:02}:{int(t) % 60:02}", "ip": ip, "who": who, "device": device, "do": do, "ok": ok}))


def visit(t, ip, who, device, views, miss):
    for _ in range(miss): put(t, ip, who, device, "login", False); t += R.uniform(4, 15)
    put(t, ip, who, device, "login")
    for _ in range(views): t += R.uniform(5, 90); put(t, ip, who, device, "order")


for n in range(200):                                                 # 손님. 하루 한두 번, 주문을 몇 개 봐요. 스무 명 가운데 하나는 새 기기예요
    who = "mina" if n == 0 else f"guest{n}"
    for _ in range(R.choice((1, 1, 2))): visit(R.uniform(7, 23) * 3600, f"198.51.100.{n % 250 + 1}", who, "new-" + who if R.random() < 0.05 else "phone-" + who, R.randint(1, 8), R.choices((0, 1, 2), (90, 8, 2))[0])
for n in range(60): visit(9 * 3600 + R.uniform(0, 540), "203.0.113.200", f"staff{n}", f"pc-staff{n}", R.randint(5, 25), R.choices((0, 1, 2), (70, 22, 8))[0])   # 직원. 9시에 한 주소로 몰려와요
t = 13 * 3600
for k in range(8): put(t, f"192.0.2.{66 + k % 6}", "mina", "unknown", "login", False); t += R.uniform(50, 110)                                         # 주소 여섯 개로 나눠 천천히 틀려요
put(t, "192.0.2.70", "mina", "unknown", "login")
for _ in range(240): t += 2; put(t, "192.0.2.70", "mina", "unknown", "order")
put(t + 5, "192.0.2.70", "mina", "unknown", "email")
for _, row in sorted(rows, key=lambda r: r[0]): print(json.dumps(row))
