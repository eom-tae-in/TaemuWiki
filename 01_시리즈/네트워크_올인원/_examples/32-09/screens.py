"""screens.py 화면수 초 [area]    지도를 켠 화면을 이만큼 붙이고, 그동안 받은 글을 세요. area를 주면 화면마다 자기 칸(60칸 가운데 하나)만 들어요"""
import asyncio, base64, os, ssl, sys, time
n, sec, area = int(sys.argv[1]), float(sys.argv[2]), len(sys.argv) > 3
CTX = ssl.create_default_context(cafile="/c/bike.pem"); got = [0] * n; size = [0] * n; first = []

async def screen(i, gate):
    async with gate:
        r, w = await asyncio.open_connection("api.bike.test", 443, ssl=CTX)
        key = base64.b64encode(os.urandom(16)).decode()
        w.write(f"GET /ws{f'?area={i % 60}' if area else ''} HTTP/1.1\r\nHost: api.bike.test\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\n\r\n".encode())
        head = await r.readuntil(b"\r\n\r\n"); assert b" 101 " in head, head[:80]
    while True:
        a, b = await r.readexactly(2); length = b & 127
        if length == 126: length = int.from_bytes(await r.readexactly(2))
        body = await r.readexactly(length)
        if a & 15 == 1:
            got[i] += 1; size[i] += length
            if not first: first.append(body.decode())

async def main():
    gate = asyncio.Semaphore(50); jobs = [asyncio.create_task(screen(i, gate)) for i in range(n)]
    await asyncio.sleep(3); base = sum(got), sum(size); print("붙음", flush=True); await asyncio.sleep(sec)
    m, b = sum(got) - base[0], sum(size) - base[1]
    bad = [j.exception() for j in jobs if j.done()]
    print(f"화면 {n - len(bad)}개, 1초에 보낸 글 {m / sec:,.0f}개, {b * 8 / sec / 1000:,.0f}kbps, 화면 하나에 1초 {m / sec / n:.1f}개"); print("받은 글:", *first, bad[:1] or "")
    for j in jobs: j.cancel()
asyncio.run(main())
