"""10장: MCP 서버를 띄워 탐색, 목록, 호출, 오류를 차례로 확인해요."""
import json

from garam.mcp_client import McpClient


def show(title, reply):
    body = reply.get("result") or reply["error"]
    print(f"[{title}]", json.dumps(body, ensure_ascii=False)[:230])


if __name__ == "__main__":
    c = McpClient()
    show("server/discover", c.request("server/discover"))
    tools = c.request("tools/list")
    print("[tools/list]", [t["name"] for t in tools["result"]["tools"]])
    ok = c.request("tools/call", name="find_station", arguments={
        "origin": "GARAM_EXIT_2", "max_walk_m": 500, "min_bikes": 2})
    print("[tools/call]", ok["result"]["structuredContent"], "isError =", ok["result"]["isError"])
    bad = c.request("tools/call", name="find_station", arguments={
        "origin": "GARAM_EXIT_2", "max_walk_m": 500, "min_bikes": 2, "region": "CITY_B"})
    print("[지역을 인자로]", bad["result"]["structuredContent"], "isError =", bad["result"]["isError"])
    show("없는 도구", c.request("tools/call", name="delete_all", arguments={}))
    c.version = "2025-11-25"
    show("예전 버전", c.request("tools/list"))
    c.close()
