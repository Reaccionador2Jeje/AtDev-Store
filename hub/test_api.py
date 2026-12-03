"""Basic API tests for AtDev Store Hub (python3 -m unittest discover -s hub)."""
import json
import os
import tempfile
import threading
import unittest
from http.server import ThreadingHTTPServer
from urllib.request import Request, urlopen
from urllib.error import HTTPError

from server import HubHandler


class HubApiTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        os.environ["ATDEV_STORE_DB"] = os.path.join(self.tmp.name, "test.sqlite3")
        os.environ["ATDEV_STORE_ADMIN_TOKEN"] = "test-only-token"
        import server
        server.DB_PATH = __import__("pathlib").Path(os.environ["ATDEV_STORE_DB"])
        server.ADMIN_TOKEN = os.environ["ATDEV_STORE_ADMIN_TOKEN"]
        self.httpd = ThreadingHTTPServer(("127.0.0.1", 0), HubHandler)
        self.thread = threading.Thread(target=self.httpd.serve_forever, daemon=True)
        self.thread.start()
        self.base = f"http://127.0.0.1:{self.httpd.server_port}"

    def tearDown(self):
        self.httpd.shutdown()
        self.httpd.server_close()
        self.thread.join(timeout=2)
        self.tmp.cleanup()

    def request(self, method, path, body=None, token=None):
        headers = {}
        data = None
        if body is not None:
            data = json.dumps(body).encode()
            headers["Content-Type"] = "application/json"
        if token:
            headers["Authorization"] = f"Bearer {token}"
        req = Request(self.base + path, data=data, headers=headers, method=method)
        try:
            with urlopen(req) as response:
                return response.status, json.loads(response.read())
        except HTTPError as exc:
            return exc.code, json.loads(exc.read())

    def sample(self):
        return {
            "id": "sample-app",
            "name": "Sample App",
            "description": "Test listing",
            "category": "other",
            "platforms": ["Linux"],
            "repository": "https://github.com/example/sample-app",
        }

    def test_health(self):
        status, data = self.request("GET", "/api/v1/health")
        self.assertEqual(status, 200)
        self.assertTrue(data["ok"])

    def test_admin_requires_token(self):
        status, data = self.request("PUT", "/api/v1/admin/apps/sample-app", self.sample())
        self.assertEqual(status, 401)
        self.assertEqual(data["error"], "unauthorized")

    def test_create_read_delete(self):
        status, _ = self.request("PUT", "/api/v1/admin/apps/sample-app", self.sample(), "test-only-token")
        self.assertEqual(status, 200)
        status, data = self.request("GET", "/api/v1/apps/sample-app")
        self.assertEqual(status, 200)
        self.assertEqual(data["id"], "sample-app")
        status, _ = self.request("DELETE", "/api/v1/admin/apps/sample-app", token="test-only-token")
        self.assertEqual(status, 200)
        status, _ = self.request("GET", "/api/v1/apps/sample-app")
        self.assertEqual(status, 404)

    def test_rejects_http_links(self):
        app = self.sample()
        app["repository"] = "http://example.com/repo"
        status, data = self.request("PUT", "/api/v1/admin/apps/sample-app", app, "test-only-token")
        self.assertEqual(status, 422)
        self.assertEqual(data["error"], "invalid_app")


if __name__ == "__main__":
    unittest.main()
