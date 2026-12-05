"""Small stateless Streamable HTTP MCP demo; local only, no external dependencies."""
import json
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

TOOLS = [
    {"name": "add", "description": "Add two integers", "inputSchema": {
        "type": "object", "properties": {"a": {"type": "integer"}, "b": {"type": "integer"}},
        "required": ["a", "b"], "additionalProperties": False}},
    {"name": "word_count", "description": "Count whitespace-separated words", "inputSchema": {
        "type": "object", "properties": {"text": {"type": "string"}},
        "required": ["text"], "additionalProperties": False}},
]
VERSIONS = {"2025-03-26", "2025-06-18", "2025-11-25"}


def dispatch(message):
    if not isinstance(message, dict) or message.get("jsonrpc") != "2.0":
        return {"jsonrpc": "2.0", "id": None, "error": {"code": -32600, "message": "Invalid request"}}
    if "id" not in message:  # notification: no response body
        return None
    response = {"jsonrpc": "2.0", "id": message["id"]}
    method = message.get("method")
    params = message.get("params") or {}
    if not isinstance(params, dict):
        return dict(response, error={"code": -32602, "message": "Invalid params"})
    if method == "initialize":
        version = params.get("protocolVersion")
        result = {"protocolVersion": version if version in VERSIONS else "2025-03-26",
                  "capabilities": {"tools": {"listChanged": False}},
                  "serverInfo": {"name": "mishai-demo", "version": "1.0.0"}}
    elif method == "ping":
        result = {}
    elif method == "tools/list":
        result = {"tools": TOOLS}
    elif method == "tools/call":
        args = params.get("arguments") or {}
        name = params.get("name")
        error = False
        if (name == "add" and isinstance(args, dict) and set(args) == {"a", "b"}
                and type(args["a"]) is int and type(args["b"]) is int):
            value = str(args["a"] + args["b"])
        elif (name == "word_count" and isinstance(args, dict) and set(args) == {"text"}
              and isinstance(args["text"], str)):
            value = str(len(args["text"].split()))
        else:
            value, error = "Unknown tool or invalid arguments", True
        result = {"content": [{"type": "text", "text": value}], "isError": error}
    else:
        return dict(response, error={"code": -32601, "message": "Method not found"})
    return dict(response, result=result)


class Handler(BaseHTTPRequestHandler):
    def respond(self, status, value=None):
        data = b"" if value is None else json.dumps(value, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        if data:
            self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        if data:
            self.wfile.write(data)

    def do_POST(self):
        if self.path != "/mcp":
            return self.respond(404)
        # Deny browser origins and unexpected Host headers to limit DNS rebinding.
        if self.headers.get("Origin") or self.headers.get("Host") not in ("127.0.0.1:8765", "localhost:8765"):
            return self.respond(403)
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if not 0 < length <= 65536:
                return self.respond(413)
            message = json.loads(self.rfile.read(length))
            result = dispatch(message)
        except (ValueError, TypeError, UnicodeError):
            return self.respond(400, {"jsonrpc": "2.0", "id": None, "error": {"code": -32700, "message": "Invalid JSON"}})
        return self.respond(202 if result is None else 200, result)

    def do_GET(self):
        self.respond(405 if self.path == "/mcp" else 404)

    def do_DELETE(self):
        self.respond(405 if self.path == "/mcp" else 404)


if __name__ == "__main__":
    with ThreadingHTTPServer(("127.0.0.1", 8765), Handler) as server:
        print("MCP demo: http://127.0.0.1:8765/mcp", flush=True)
        server.serve_forever()
