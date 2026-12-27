#!/usr/bin/env python3
"""
Local loopback-only staging update server for SATURN.
Mimics GitHub's `/repos/mayurdocs/Saturn/releases/latest` API strictly on 127.0.0.1
so you can test the complete in-app updater over `adb reverse` without publishing
any public GitHub Release or modifying v1.0.0 assets.
"""

import argparse
import hashlib
import json
import os
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

DEFAULT_PORT = 8787
DEFAULT_APK = r"C:\Users\Mayur\AndroidStudioProjects\Saturn\release-assets\v1.0.1\Saturn-v1.0.1-universal.apk"
DEFAULT_SUMS = r"C:\Users\Mayur\AndroidStudioProjects\Saturn\release-assets\v1.0.1\SHA256SUMS.txt"


def sha256_file(path: str) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest().lower()


def build_handler(apk_path: str, sums_path: str, port: int, tag: str, version_name: str, bad_sha: bool):
    apk_name = os.path.basename(apk_path)
    apk_size = os.path.getsize(apk_path)
    real_sha = sha256_file(apk_path)
    advertised_sha = ("0" * 64) if bad_sha else real_sha
    published_at = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")

    payload = {
        "tag_name": tag,
        "name": f"SATURN {tag} — Local Staging Test",
        "draft": False,
        "prerelease": False,
        "published_at": published_at,
        "html_url": "https://github.com/mayurdocs/Saturn/releases",
        "body": (
            f"### Local Staging Update Test ({tag})\n"
            "- Verifies update detection, progress bar, SHA-256 integrity check, "
            "and Android official package installer.\n"
            "- Served strictly from 127.0.0.1 via adb reverse (not a public release).\n\n"
            f"SHA-256: `{advertised_sha}`"
        ),
        "assets": [
            {
                "name": apk_name,
                "size": apk_size,
                "content_type": "application/vnd.android.package-archive",
                "browser_download_url": f"http://127.0.0.1:{port}/assets/{apk_name}",
                "digest": f"sha256:{advertised_sha}",
            },
            {
                "name": "SHA256SUMS.txt",
                "size": os.path.getsize(sums_path) if os.path.exists(sums_path) else 0,
                "content_type": "text/plain",
                "browser_download_url": f"http://127.0.0.1:{port}/assets/SHA256SUMS.txt",
            },
        ],
    }
    payload_bytes = json.dumps(payload, indent=2).encode("utf-8")

    class Handler(BaseHTTPRequestHandler):
        protocol_version = "HTTP/1.1"

        def log_message(self, fmt, *args):
            print(f"[staging] {self.address_string()} - {fmt % args}", flush=True)

        def _send_common(self, content_type: str, length: int):
            self.send_response(200)
            self.send_header("Content-Type", content_type)
            self.send_header("Content-Length", str(length))
            self.send_header("Connection", "close")
            self.end_headers()

        def do_GET(self):
            path = self.path.split("?", 1)[0]
            if path in ("/repos/mayurdocs/Saturn/releases/latest", "/latest"):
                self._send_common("application/json; charset=utf-8", len(payload_bytes))
                self.wfile.write(payload_bytes)
                return

            if path == f"/assets/{apk_name}":
                self._send_common("application/vnd.android.package-archive", apk_size)
                with open(apk_path, "rb") as f:
                    for chunk in iter(lambda: f.read(65536), b""):
                        self.wfile.write(chunk)
                self.wfile.flush()
                return

            if path == "/assets/SHA256SUMS.txt":
                if os.path.exists(sums_path) and not bad_sha:
                    data = open(sums_path, "rb").read()
                else:
                    data = f"{advertised_sha}  {apk_name}\n".encode("utf-8")
                self._send_common("text/plain; charset=utf-8", len(data))
                self.wfile.write(data)
                return

            self.send_response(404)
            self.send_header("Content-Length", "0")
            self.send_header("Connection", "close")
            self.end_headers()

        def do_HEAD(self):
            path = self.path.split("?", 1)[0]
            if path == f"/assets/{apk_name}":
                self._send_common("application/vnd.android.package-archive", apk_size)
                return
            self.send_response(404)
            self.send_header("Content-Length", "0")
            self.send_header("Connection", "close")
            self.end_headers()

    return Handler, advertised_sha, apk_size


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", default=DEFAULT_APK)
    parser.add_argument("--sums", default=DEFAULT_SUMS)
    parser.add_argument("--port", type=int, default=DEFAULT_PORT)
    parser.add_argument("--tag", default="v1.0.1")
    parser.add_argument("--version", default="1.0.1")
    parser.add_argument("--simulate-bad-sha", action="store_true")
    args = parser.parse_args()

    if not os.path.exists(args.apk):
        raise SystemExit(f"APK not found: {args.apk}")

    handler, sha, size = build_handler(args.apk, args.sums, args.port, args.tag, args.version, args.simulate_bad_sha)
    print(f"SATURN Staging Update Server listening on http://127.0.0.1:{args.port}")
    print(f"  Endpoint: http://127.0.0.1:{args.port}/repos/mayurdocs/Saturn/releases/latest")
    print(f"  APK:      {args.apk} ({size} bytes)")
    print(f"  SHA-256:  {sha}{' (SIMULATED BAD SHA!)' if args.simulate_bad_sha else ''}")
    print("  Press Ctrl+C to stop.", flush=True)
    ThreadingHTTPServer(("127.0.0.1", args.port), handler).serve_forever()


if __name__ == "__main__":
    main()
