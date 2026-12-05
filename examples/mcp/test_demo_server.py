import unittest
from demo_server import dispatch


class DemoServerTest(unittest.TestCase):
    def call(self, method, params=None):
        return dispatch({"jsonrpc": "2.0", "id": 1, "method": method, "params": params or {}})

    def test_initialize(self):
        self.assertEqual("2025-11-25", self.call("initialize", {"protocolVersion": "2025-11-25"})["result"]["protocolVersion"])

    def test_list(self):
        self.assertEqual(["add", "word_count"], [tool["name"] for tool in self.call("tools/list")["result"]["tools"]])

    def test_add(self):
        result = self.call("tools/call", {"name": "add", "arguments": {"a": 2, "b": 3}})["result"]
        self.assertEqual("5", result["content"][0]["text"])
        self.assertFalse(result["isError"])

    def test_count(self):
        self.assertEqual("2", self.call("tools/call", {"name": "word_count", "arguments": {"text": "один два"}})["result"]["content"][0]["text"])

    def test_invalid_args(self):
        self.assertTrue(self.call("tools/call", {"name": "add", "arguments": {"a": True, "b": 3}})["result"]["isError"])

    def test_notification(self):
        self.assertIsNone(dispatch({"jsonrpc": "2.0", "method": "notifications/initialized"}))


if __name__ == "__main__":
    unittest.main()
