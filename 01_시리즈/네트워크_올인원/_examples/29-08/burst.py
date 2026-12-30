"""새 연결을 정해진 빠르기로 맺고, 언제 무엇이 바닥나는지 봐요.   burst.py serve   |   burst.py 1초에_몇_번 연결을_쓰는_ms 몇_초 [keep]"""
import asyncio, collections, errno, sys, time

SHOP = ("198.51.100.20", 9000)


async def serve(r, w):                                   # 받은 숫자(ms)만큼 쉬었다가 답해요. 닫는 것은 손님이 먼저예요
    try:
        while line := await r.readline(): await asyncio.sleep(int(line) / 1000); w.write(b"ok\n")
    except ConnectionError: pass
    w.close()


async def main(rate, ms, sec, keep):
    ok, bad, first, start = collections.Counter(), collections.Counter(), {}, time.monotonic()
    idle = []                                            # keep일 때 다시 쓸 연결을 모아 둬요

    async def ask(k):
        w = None
        try:
            async with asyncio.timeout(ms / 1000 + 2):
                r, w = idle.pop() if idle else await asyncio.open_connection(*SHOP)
                w.write(b"%d\n" % ms); await r.readline(); ok[int(k / rate)] += 1
            if keep: idle.append((r, w)); return
        except (OSError, TimeoutError) as e:
            why = errno.errorcode.get(getattr(e, "errno", None), "시간 초과"); bad[why] += 1; first.setdefault(why, k / rate)
        if w: w.close()

    jobs = []
    for k in range(int(rate * sec)):
        await asyncio.sleep(max(0, start + k / rate - time.monotonic())); jobs.append(asyncio.create_task(ask(k)))
    await asyncio.gather(*jobs)
    print("초마다 성공:", [ok[s] for s in range(int(sec))])
    print("실패:", ", ".join(f"{w} {n}개({first[w]:.1f}초부터)" for w, n in bad.items()) or "없음", "| 맺은 연결:", len(idle) if keep else sum(ok.values()))


if sys.argv[1] == "serve":
    async def run(): await (await asyncio.start_server(serve, "0.0.0.0", 9000, backlog=1024)).serve_forever()
    asyncio.run(run())
else: asyncio.run(main(float(sys.argv[1]), int(sys.argv[2]), float(sys.argv[3]), "keep" in sys.argv))
