"""MCP 서버를 자식 프로세스로 띄우고 요청을 보내는 최소 클라이언트예요."""
import json
import os
import subprocess
import sys

from .mcp_server import META, VERSION


class McpClient:
    def __init__(self, command=None, region="CITY_A", version=VERSION):
        env = {**os.environ, "GARAM_REGION": region, "PYTHONIOENCODING": "utf-8"}
        self.proc = subprocess.Popen(command or [sys.executable, "-m", "garam.mcp_server"],
                                     stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                     stderr=subprocess.DEVNULL, env=env, encoding="utf-8")
        self.version = version
        self._id = 0

    def request(self, method, **params):
        """요청마다 버전과 클라이언트 정보를 함께 보내요. 악수(handshake)는 없어요."""
        self._id += 1
        params["_meta"] = {META + "protocolVersion": self.version,
                           META + "clientInfo": {"name": "garam-host", "version": "1.0.0"},
                           META + "clientCapabilities": {}}
        self.proc.stdin.write(json.dumps({"jsonrpc": "2.0", "id": self._id,
                                          "method": method, "params": params}) + "\n")
        self.proc.stdin.flush()
        reply = json.loads(self.proc.stdout.readline())
        assert reply["id"] == self._id
        return reply

    def close(self):
        self.proc.stdin.close()  # 입력을 닫는 것이 종료 신호예요
        self.proc.wait(timeout=5)
        self.proc.stdout.close()
