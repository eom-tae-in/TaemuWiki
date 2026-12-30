"""토큰은 mina의 것인데 X-User에는 jun이라고 적어 보내요.  fake.py 문으로|바로 자전거번호"""
import sys, urllib.request, uuid
sys.path.insert(0, "/ex/32-01")
import api
way, bike = sys.argv[1], sys.argv[2]
head = {"X-User": "jun", "Idempotency-Key": str(uuid.uuid4())}
if way == "문으로": p = api.Phone("mina"); r = p.call("POST", f"/rentals?bike={bike}", "", p.login() | head)[1]
else: import json; r = json.loads(urllib.request.urlopen(urllib.request.Request(f"http://rental:8080/rentals?bike={bike}", b"", head)).read())
print(r["id"])
