"""접근 기록 5,000줄(1MB쯤)을 JSON으로 만들어요. 씨앗을 정해 두어서 늘 같아요."""
import json, random

random.seed(27)
for i in range(5000):
    print(json.dumps({"time": f"2026-12-25T09:{i // 60 % 60:02}:{i % 60:02}.{random.randrange(1000):03}Z", "level": "INFO", "service": "shop-api",
                      "path": f"/bikes/{random.randrange(1, 500)}", "status": random.choice([200, 200, 200, 200, 304, 404]), "ms": random.randrange(3, 180),
                      "user": f"u{random.randrange(100000):05}", "trace": f"{random.getrandbits(64):016x}"}))
