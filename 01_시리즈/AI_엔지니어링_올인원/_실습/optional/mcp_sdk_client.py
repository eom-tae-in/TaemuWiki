"""10장 선택 실습: 공식 Python SDK 클라이언트로 garam.mcp_server에 붙어요.

_실습 폴더에서 실행해요.
  python3 -m venv .venv && .venv/bin/pip install mcp==2.4.1
  .venv/bin/python optional/mcp_sdk_client.py
"""
import asyncio
import os
import sys

from mcp import Client, StdioServerParameters, stdio_client


async def main():
    params = StdioServerParameters(command=sys.executable, args=["-m", "garam.mcp_server"],
                                   env={**os.environ, "GARAM_REGION": "CITY_A"},
                                   cwd=os.getcwd())
    async with Client(stdio_client(params)) as client:
        print("버전:", client.protocol_version, "서버:", client.server_info.name)
        listed = await client.list_tools()
        print("도구:", [t.name for t in listed.tools])
        r = await client.call_tool("find_station", {
            "origin": "GARAM_EXIT_2", "max_walk_m": 500, "min_bikes": 2})
        print("결과:", r.structured_content["station_id"], "오류 여부:", r.is_error)


asyncio.run(main())
