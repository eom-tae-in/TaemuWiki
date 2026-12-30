"""see.py 이름=주소…    그 자리에서 한 번씩 불러 보고 결과를 한 낱말로 적어요. 답이 3초 넘게 없으면 침묵이에요"""
import errno, socket, sys, threading, time, urllib.error, urllib.request
WORD = {errno.ECONNREFUSED: "거절", errno.EHOSTUNREACH: "길 없음", errno.ENETUNREACH: "길 없음"}
def see(url):
    try: return "됨" if urllib.request.urlopen(url, timeout=3).status == 200 else "?"
    except urllib.error.HTTPError as e: return str(e.code)
    except Exception as e:
        e = getattr(e, "reason", e)
        return "이름 없음" if isinstance(e, socket.gaierror) else "침묵" if isinstance(e, TimeoutError) else WORD.get(getattr(e, "errno", None), str(e))
asks = [a.split("=", 1) for a in sys.argv[1:]]; out = {}
for name, url in asks: threading.Thread(target=lambda n, u: out.setdefault(n, see(u)), args=(name, url), daemon=True).start()      # 한꺼번에 불러요
end = time.time() + 8
while len(out) < len(asks) and time.time() < end: time.sleep(0.05)
for name, _ in asks: print(f"{name}={out.get(name, '침묵')}")
