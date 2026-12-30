"""틀린 로그인을 세 가지 모양으로 60번 넣어 한도가 몇 번째에 멈추는지 봐요.  wrong.py one|list|spread
  one: 주소 하나가 mina에게 60번, list: 주소 하나가 계정 60개에 한 번씩, spread: 주소 30개가 mina에게 두 번씩"""
import http.client, sys

for i in range(60):
    source, user = ("203.0.113.66" if sys.argv[1] != "spread" else f"203.0.113.{100 + i % 30}"), (f"user{i}" if sys.argv[1] == "list" else "mina")
    c = http.client.HTTPConnection("api.example.com", 443, timeout=2, source_address=(source, 0)); c.request("POST", "/login", f"user={user}&password=wrong{i}"); c.getresponse().read(); c.close()
