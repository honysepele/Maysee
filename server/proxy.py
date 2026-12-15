#!/usr/bin/env python3
"""Authenticated TCP CONNECT SOCKS5 proxy for same-LAN Android clients.

This is an application-layer proxy, not a kernel VPN/router. It supports TCP only.
"""
import os
import socket
import socketserver
import struct
import threading

HOST = os.getenv("MAYSEE_PROXY_HOST", "0.0.0.0")
PORT = int(os.getenv("MAYSEE_PROXY_PORT", "1080"))
USERNAME = os.getenv("MAYSEE_PROXY_USER", "maysee")
PASSWORD = os.getenv("MAYSEE_PROXY_PASSWORD") or os.getenv("API_TOKEN", "")
TIMEOUT = 20

class Handler(socketserver.StreamRequestHandler):
    def handle(self):
        self.request.settimeout(TIMEOUT)
        try:
            head = self.rfile.read(2)
            if len(head) != 2 or head[0] != 5:
                return
            methods = self.rfile.read(head[1])
            if not PASSWORD or b"\x02" not in methods:
                self.wfile.write(b"\x05\xff")
                return
            self.wfile.write(b"\x05\x02")
            auth = self.rfile.read(2)
            if len(auth) != 2 or auth[0] != 1:
                return
            ulen = auth[1]
            user = self.rfile.read(ulen)
            plen_raw = self.rfile.read(1)
            if not plen_raw:
                return
            passwd = self.rfile.read(plen_raw[0])
            ok = user.decode("utf-8", "ignore") == USERNAME and passwd.decode("utf-8", "ignore") == PASSWORD
            self.wfile.write(b"\x01" + (b"\x00" if ok else b"\x01"))
            if not ok:
                return

            req = self.rfile.read(4)
            if len(req) != 4 or req[0] != 5 or req[1] != 1:
                self._reply(7)
                return
            atyp = req[3]
            if atyp == 1:
                host = socket.inet_ntop(socket.AF_INET, self.rfile.read(4))
            elif atyp == 3:
                size = self.rfile.read(1)[0]
                host = self.rfile.read(size).decode("idna")
            elif atyp == 4:
                host = socket.inet_ntop(socket.AF_INET6, self.rfile.read(16))
            else:
                self._reply(8)
                return
            port_raw = self.rfile.read(2)
            if len(port_raw) != 2:
                return
            port = struct.unpack("!H", port_raw)[0]
            if port in (0, 1080, 9090):
                self._reply(2)
                return
            try:
                upstream = socket.create_connection((host, port), timeout=TIMEOUT)
            except OSError:
                self._reply(5)
                return
            with upstream:
                upstream.settimeout(None)
                self._reply(0)
                self._relay(upstream)
        except (OSError, IndexError, UnicodeError, struct.error):
            return

    def _reply(self, code):
        self.wfile.write(b"\x05" + bytes([code]) + b"\x00\x01\x00\x00\x00\x00\x00\x00")

    def _relay(self, upstream):
        done = threading.Event()
        def pump(src, dst):
            try:
                while True:
                    data = src.recv(65536)
                    if not data:
                        break
                    dst.sendall(data)
            except OSError:
                pass
            finally:
                done.set()
                try: dst.shutdown(socket.SHUT_WR)
                except OSError: pass
        a = threading.Thread(target=pump, args=(self.connection, upstream), daemon=True)
        b = threading.Thread(target=pump, args=(upstream, self.connection), daemon=True)
        a.start(); b.start()
        done.wait()
        a.join(timeout=1); b.join(timeout=1)

class Server(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True
    request_queue_size = 32

if __name__ == "__main__":
    if not PASSWORD:
        raise SystemExit("MAYSEE_PROXY_PASSWORD atau API_TOKEN wajib diatur.")
    with Server((HOST, PORT), Handler) as server:
        print(f"Maysee authenticated SOCKS5 TCP proxy listening on {HOST}:{PORT}", flush=True)
        server.serve_forever()
