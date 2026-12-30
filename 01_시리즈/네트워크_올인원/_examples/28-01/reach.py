"""이 컴퓨터에서 어느 문까지 닿는지 하나씩 두드려 봐요. 연결만 해 보고 바로 끊어요.   reach.py web"""
import concurrent.futures, socket, sys

ME = sys.argv[1]
DOORS = ["web:443", "web:22", "app:8080", "app:9090", "app:22", "redis:6379", "redis:22", "db:3306", "db:22", "mystery:443"]


def knock(door):
    host, port = door.split(":")
    try: socket.create_connection((host, int(port)), timeout=0.7).close(); return True
    except OSError: return False


mine = [d for d in DOORS if d.split(":")[0] != ME and not (ME in ("guest", "stranger", "office") and d.startswith("mystery"))]
with concurrent.futures.ThreadPoolExecutor(10) as pool: ok = [d for d, y in zip(mine, pool.map(knock, mine)) if y]
print(f"{ME}에서 닿는 문 {len(ok)}/{len(mine)}: {' '.join(ok) or '없음'}")
