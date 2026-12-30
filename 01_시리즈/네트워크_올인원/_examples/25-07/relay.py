"""한쪽에서 연결을 받아 다른 쪽으로 새 연결을 맺고 글자를 옮겨요.  python3 relay.py tcp:127.0.0.1:8080 unix:/tmp/in.sock"""
import asyncio, sys

def split(where): kind, rest = where.split(":", 1); return kind, rest
async def connect(where):
    kind, rest = split(where)
    if kind == "unix": return await asyncio.open_unix_connection(rest)
    host, port = rest.rsplit(":", 1); return await asyncio.open_connection(host, int(port))
async def move(reader, writer):
    try:
        while data := await reader.read(65536): writer.write(data); await writer.drain()
    finally: writer.close()
async def main(listen, target):
    async def client(reader, writer):
        try: r, w = await connect(target)
        except OSError: return writer.close()
        await asyncio.gather(move(reader, w), move(r, writer), return_exceptions=True)
    kind, rest = split(listen)
    if kind == "unix": server = await asyncio.start_unix_server(client, rest)
    else: host, port = rest.rsplit(":", 1); server = await asyncio.start_server(client, host, int(port))
    async with server: await server.serve_forever()
asyncio.run(main(*sys.argv[1:]))
