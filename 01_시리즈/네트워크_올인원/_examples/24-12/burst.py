"""연결 200개를 한꺼번에 맺고, 답을 받기까지 걸린 시간을 세요."""
import asyncio
import time


async def one():
    t = time.perf_counter()
    try:
        r, w = await asyncio.wait_for(asyncio.open_connection("10.0.10.87", 9000), 4)
        await asyncio.wait_for(r.read(2), 4)
        w.close()
    except (OSError, asyncio.TimeoutError):
        return 4.0
    return time.perf_counter() - t


async def main():
    took = sorted(await asyncio.gather(*(one() for _ in range(200))))
    print(f"4초 안에 답을 받은 것 {sum(t < 4 for t in took)}개, 1초 안은 {sum(t < 0.9 for t in took)}개")


asyncio.run(main())
