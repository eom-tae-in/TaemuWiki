"""stay.py 화면수 초 now|몇초     지도 화면을 붙여 두고, 끊기면 다시 붙어요. 다시 붙은 수, 비었던 시간, 놓친 소식을 세요"""
import asyncio, base64, collections, os, random, ssl, sys, time
n, sec, wait = int(sys.argv[1]), float(sys.argv[2]), 0 if sys.argv[3] == "now" else float(sys.argv[3])
CTX = ssl.create_default_context(cafile="/c/bike.pem"); got = [set() for _ in range(n)]; again, codes = collections.Counter(), collections.Counter(); gaps, cut, t0 = [], set(), 0

async def join(gate):
    async with gate:
        r, w = await asyncio.open_connection("api.bike.test", 443, ssl=CTX); key = base64.b64encode(os.urandom(16)).decode()
        w.write(f"GET /ws HTTP/1.1\r\nHost: api.bike.test\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\n\r\n".encode())
        if b" 101 " not in await r.readuntil(b"\r\n\r\n"): w.close(); raise ConnectionError("거절")
        return r, w

async def screen(i, gate):
    r, w = await join(gate)
    while True:
        try:
            a, b = await r.readexactly(2); length = b & 127
            if length == 126: length = int.from_bytes(await r.readexactly(2))
            body = await r.readexactly(length)
            if a & 15 == 1: got[i].add(body); continue
            if a & 15 != 8: continue
            codes[int.from_bytes(body[:2])] += 1
        except (asyncio.IncompleteReadError, OSError): codes["말없이 끊김"] += 1
        w.close(); lost = time.monotonic(); await asyncio.sleep(random.random() * wait)
        while True:
            again[int(time.monotonic() - t0)] += 1
            try: r, w = await join(gate); break
            except (asyncio.IncompleteReadError, OSError): await asyncio.sleep(0.2 + random.random() * wait)
        gaps.append(time.monotonic() - lost); cut.add(i)

async def main():
    global t0
    gate = asyncio.Semaphore(200); jobs = [asyncio.create_task(screen(i, gate)) for i in range(n)]
    await asyncio.sleep(3); t0 = time.monotonic(); await asyncio.sleep(sec + 5); every = set().union(*got); gaps.sort(); miss = sorted(len(every - got[i]) for i in cut); kept = [len(every - got[i]) for i in range(n) if i not in cut]
    print("끊긴 까닭:", dict(codes), "  1초에 다시 붙은 수(초: 수):", dict(sorted(again.items())))
    if gaps: print(f"비었던 시간 가운데 {gaps[len(gaps) // 2]:.2f}초, 가장 긴 {gaps[-1]:.2f}초.  소식 {len(every)}개 가운데 놓친 수: 끊긴 화면 평균 {sum(miss) / len(miss):.1f}개, 가장 많이 {miss[-1]}개, 안 끊긴 화면 평균 {sum(kept) / max(1, len(kept)):.1f}개")
    for j in jobs: j.cancel()
asyncio.run(main())
