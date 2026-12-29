"""상대에게 가는 바이트를 정한 만큼 늦게 넘겨요. 순서는 그대로예요. 쓰는 법: far.py 상대 밀리초"""
import asyncio
import sys

TO, LATE = sys.argv[1], float(sys.argv[2]) / 1000


async def carry(reader, writer):
    line = asyncio.Queue()

    async def later():
        while (item := await line.get()) is not None:
            await asyncio.sleep(max(0, item[0] - asyncio.get_running_loop().time()))
            writer.write(item[1])
        writer.close()

    out = asyncio.create_task(later())
    try:
        while data := await reader.read(65536):
            line.put_nowait((asyncio.get_running_loop().time() + LATE, data))
    except ConnectionError:
        pass
    line.put_nowait(None)
    await out


async def meet(reader, writer):
    there_r, there_w = await asyncio.open_connection(TO, 5432)
    await asyncio.gather(carry(reader, there_w), carry(there_r, writer), return_exceptions=True)


async def main():
    async with await asyncio.start_server(meet, "0.0.0.0", 5432) as s:
        await s.serve_forever()


asyncio.run(main())
