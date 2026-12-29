"""기존 조회 도구를 MCP로 감싼 최소 서버예요. 명세 2026-07-28의 stdio 방식이에요.

학습용이라 tools만 다뤄요. 실제 서비스에서는 공식 SDK를 쓰세요.
지역은 모델 인자가 아니라 서버를 띄운 쪽이 환경 변수로 정해요.
"""
import json
import os
import sys

from .context import demo_context
from .events import EventLog
from .services import PolicyService, StationService
from .tools import ToolCall, ToolExecutor, read_tools

VERSION = "2026-07-28"
META = "io.modelcontextprotocol/"
INFO = {META + "serverInfo": {"name": "garam-bike", "version": "1.0.0"}}


class RpcError(Exception):
    def __init__(self, code, message, data=None):
        super().__init__(message)
        self.body = {"code": code, "message": message} | ({"data": data} if data else {})


class McpServer:
    def __init__(self, ctx):
        self.ctx = ctx
        self.log = EventLog(ctx, sink=lambda line: print(line, file=sys.stderr))
        self.tools = ToolExecutor(read_tools(StationService(), PolicyService()), self.log)

    def handle(self, msg):
        """요청 하나를 받아 응답 하나를 돌려줘요. 알림이면 None이에요."""
        if "id" not in msg:
            return None
        try:
            result = self._dispatch(msg.get("method"), msg.get("params") or {}, msg["id"])
            return {"jsonrpc": "2.0", "id": msg["id"],
                    "result": {"resultType": "complete", "_meta": INFO, **result}}
        except RpcError as e:
            return {"jsonrpc": "2.0", "id": msg["id"], "error": e.body}

    def _dispatch(self, method, params, request_id):
        meta = params.get("_meta") or {}
        asked = meta.get(META + "protocolVersion")
        if asked is None or META + "clientCapabilities" not in meta:
            raise RpcError(-32602, "요청마다 _meta의 버전과 기능 정보가 필요해요")
        if asked != VERSION:
            raise RpcError(-32022, "Unsupported protocol version",
                           {"supported": [VERSION], "requested": asked})
        cache = {"ttlMs": 300_000, "cacheScope": "private"}
        if method == "server/discover":
            return {"supportedVersions": [VERSION], "capabilities": {"tools": {}},
                    "instructions": "가람 지역의 자전거 재고와 초과요금을 조회해요.", **cache}
        if method == "tools/list":
            return {"tools": [self._describe(d["function"])
                              for d in self.tools.definitions()], **cache}
        if method == "tools/call":
            return self._call(params, request_id)
        raise RpcError(-32601, f"Method not found: {method}")

    @staticmethod
    def _describe(f):
        return {"name": f["name"], "description": f["description"],
                "inputSchema": f["parameters"],
                "annotations": {"readOnlyHint": True}}

    def _call(self, params, request_id):
        r = self.tools.execute(self.ctx, ToolCall(
            f"mcp-{request_id}", params.get("name", ""),
            json.dumps(params.get("arguments") or {})))
        if r.data.get("error") == "unknown_tool":
            raise RpcError(-32602, f"Unknown tool: {params.get('name')}")
        return {"content": [{"type": "text", "text": json.dumps(r.data, ensure_ascii=False)}],
                "structuredContent": r.data, "isError": not r.ok}


def main():
    server = McpServer(demo_context(region=os.environ.get("GARAM_REGION", "CITY_A")))
    for line in sys.stdin:  # 메시지 하나가 한 줄이에요
        try:
            reply = server.handle(json.loads(line))
        except ValueError:
            reply = {"jsonrpc": "2.0", "id": None,
                     "error": {"code": -32700, "message": "Parse error"}}
        if reply is not None:
            print(json.dumps(reply, ensure_ascii=False), flush=True)


if __name__ == "__main__":
    main()
