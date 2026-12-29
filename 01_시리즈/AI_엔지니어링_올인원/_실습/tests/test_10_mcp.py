"""10장: MCP 응답이 직접 호출과 같은 값을 주고, 지역 경계를 지키는지 봐요."""
import unittest

from garam.app import ask
from garam.mcp_client import McpClient


class Mcp(unittest.TestCase):
    def setUp(self):
        self.c = McpClient()
        self.addCleanup(self.c.close)

    def find(self, client=None, **extra):
        args = {"origin": "GARAM_EXIT_2", "max_walk_m": 500, "min_bikes": 2, **extra}
        return (client or self.c).request("tools/call", name="find_station",
                                          arguments=args)["result"]

    def test_discover_and_list(self):
        found = self.c.request("server/discover")["result"]
        self.assertIn("2026-07-28", found["supportedVersions"])
        a = self.c.request("tools/list")["result"]["tools"]
        b = self.c.request("tools/list")["result"]["tools"]
        self.assertEqual(a, b)  # 순서가 늘 같아야 캐시할 수 있어요

    def test_same_value_as_direct_call(self):
        direct, _, _ = ask()
        self.assertEqual(self.find()["structuredContent"]["station_id"],
                         direct.station["station_id"])

    def test_region_is_fixed_by_the_host(self):
        self.assertTrue(self.find(region="CITY_B")["isError"])
        other = McpClient(region="CITY_C")
        self.addCleanup(other.close)
        self.assertEqual(self.find(other)["structuredContent"], {"status": "no_match", "unverified": 0})

    def test_protocol_errors(self):
        gone = self.c.request("tools/call", name="delete_all", arguments={})
        self.assertEqual(gone["error"]["code"], -32602)
        self.assertEqual(self.c.request("ping")["error"]["code"], -32601)
        self.c.version = "2025-11-25"
        old = self.c.request("tools/list")
        self.assertEqual(old["error"]["code"], -32022)


if __name__ == "__main__":
    unittest.main()
