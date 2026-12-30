"""rent.py 손님수    손님마다 한 번씩, 자전거 100대 가운데 하나를 빌려요"""
import http.client, sys
people, c = int(sys.argv[1]), http.client.HTTPConnection("open", 8080, timeout=20)
for user in range(1, people + 1):
    plan = "hourly" if user % 10 < 7 else "daily" if user % 10 < 9 else "monthly"
    c.request("POST", f"/rentals/{user % 100 + 1}?plan={plan}&user={user}"); r = c.getresponse(); r.read()
print(f"빌리기 {people:,}번, 마지막 상태 {r.status}")
