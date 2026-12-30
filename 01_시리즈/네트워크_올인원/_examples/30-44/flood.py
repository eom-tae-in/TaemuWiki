"""문자 하나에 연결 하나씩 열어 붙잡고 있어요.  flood.py 받는곳 개수 붙잡을초   연결이 된 수와 안 된 수를 보여 줘요"""
import concurrent.futures, socket, sys, time
host, n, hold = sys.argv[1], int(sys.argv[2]), float(sys.argv[3])


def one(_):
    try: return socket.create_connection((host, 443), timeout=2)
    except OSError as e: return e


with concurrent.futures.ThreadPoolExecutor(n) as p: got = list(p.map(one, range(n)))
bad = [g for g in got if isinstance(g, OSError)]
print(f"배치: 연결 {n - len(bad)}개 됨, {len(bad)}개 안 됨" + (f" ({bad[0]})" if bad else ""), flush=True)
time.sleep(hold)
