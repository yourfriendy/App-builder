"""Starts the project's WSGI app: access control, admin console API, database setup. Standard library only."""
import base64
import collections
import hashlib
import hmac
import importlib.util
import json
import os
import secrets
import sqlite3
import sys
import threading
import time
import traceback
from socketserver import ThreadingMixIn
from wsgiref.simple_server import WSGIRequestHandler, WSGIServer, make_server

ENTRY_FILES = ("server/app.py", "app.py", "server/main.py", "main.py")
LOG = collections.deque(maxlen=200)


class _Server(ThreadingMixIn, WSGIServer):
    daemon_threads = True


class _Quiet(WSGIRequestHandler):
    def log_message(self, format, *args):
        pass


def load_app(site):
    """Imports the first entry file and returns its WSGI callable (`app` or `application`)."""
    for name in ENTRY_FILES:
        path = os.path.join(site, name)
        if os.path.isfile(path):
            folder = os.path.dirname(path)
            for extra in (os.path.join(folder, "vendor"), site, folder):
                if extra not in sys.path:
                    sys.path.insert(0, extra)
            spec = importlib.util.spec_from_file_location("user_app", path)
            module = importlib.util.module_from_spec(spec)
            sys.modules["user_app"] = module
            spec.loader.exec_module(module)
            app = getattr(module, "app", None) or getattr(module, "application", None)
            if app is None:
                raise RuntimeError(name + " must define `app` (for example app = Flask(__name__))")
            return app
    raise RuntimeError("No server/app.py found in the project")


def verify(password, stored):
    try:
        kind, rounds, salt, digest = stored.split("$")
        made = hashlib.pbkdf2_hmac("sha256", password.encode(), bytes.fromhex(salt), int(rounds))
        return kind == "pbkdf2" and hmac.compare_digest(made.hex(), digest)
    except ValueError:
        return False


def make_hash(password):
    salt = secrets.token_bytes(16)
    return "pbkdf2$60000$%s$%s" % (salt.hex(), hashlib.pbkdf2_hmac("sha256", password.encode(), salt, 60000).hex())


class Gate:
    """WSGI middleware: the app's cookie or (for Wi-Fi visitors) the admin password, plus /__admin."""

    def __init__(self, app, site, data, token, settings):
        self.app, self.site, self.data, self.token, self.settings = app, site, data, token, settings
        self.sessions = set()
        self.failures = []
        self.basic_ok = set()

    def password_hash(self):
        path = os.path.join(self.data, "admin.hash")
        if os.path.isfile(path):
            with open(path) as f:
                return f.read().strip()
        return self.settings.get("adminHash", "")

    def set_password(self, password):
        with open(os.path.join(self.data, "admin.hash"), "w") as f:
            f.write(make_hash(password))
        self.basic_ok.clear()

    def locked_out(self):
        now = time.time()
        self.failures = [t for t in self.failures if now - t < 60]
        return len(self.failures) >= 8

    def check(self, password):
        if self.locked_out():
            return False
        ok = verify(password, self.password_hash())
        if not ok:
            self.failures.append(time.time())
        return ok

    def is_app(self, environ):
        return "__app=" + self.token in [c.strip() for c in environ.get("HTTP_COOKIE", "").split(";")]

    def basic(self, environ):
        header = environ.get("HTTP_AUTHORIZATION", "")
        if not header.startswith("Basic "):
            return False
        if header in self.basic_ok:
            return True
        try:
            password = base64.b64decode(header[6:]).decode().split(":", 1)[1]
        except Exception:
            return False
        if self.password_hash() and self.check(password):
            self.basic_ok.add(header)
            return True
        return False

    def __call__(self, environ, start_response):
        is_app = self.is_app(environ)
        if not is_app and not (self.settings.get("lan") and self.basic(environ)):
            headers = [("Content-Type", "text/plain")]
            if self.settings.get("lan"):
                headers.append(("WWW-Authenticate", 'Basic realm="admin"'))
                start_response("401 Unauthorized", headers)
            else:
                start_response("403 Forbidden", headers)
            return [b"Forbidden"]
        path = environ.get("PATH_INFO", "/")
        if path == "/__admin" or path.startswith("/__admin/"):
            return self.admin(environ, start_response, path, is_app)

        def record(status, headers, exc_info=None):
            LOG.append("%s %s %s %s" % (time.strftime("%H:%M:%S"), environ.get("REQUEST_METHOD"), path, status.split()[0]))
            return start_response(status, headers, exc_info)

        return self.app(environ, record)

    def admin(self, environ, start_response, path, is_app):
        def reply(obj, status="200 OK"):
            start_response(status, [("Content-Type", "application/json"), ("Cache-Control", "no-store")])
            return [json.dumps(obj).encode()]

        if not self.settings.get("adminConsole", True):
            return reply({"error": "The admin console is switched off"}, "404 Not Found")
        if path in ("/__admin", "/__admin/"):
            start_response("200 OK", [("Content-Type", "text/html; charset=utf-8")])
            with open(self.settings["adminPage"], "rb") as f:
                return [f.read()]
        action = path.rsplit("/", 1)[-1]
        if action == "state":
            return reply({"passwordSet": bool(self.password_hash()), "canSetup": is_app})
        length = int(environ.get("CONTENT_LENGTH") or 0)
        try:
            body = json.loads(environ["wsgi.input"].read(min(length, 200000)) or b"{}") if length else {}
        except ValueError:
            body = {}
        if action == "setup":
            if self.password_hash() or not is_app:
                return reply({"error": "A password is already set"}, "403 Forbidden")
            if len(body.get("password", "")) < 8:
                return reply({"error": "Use at least 8 characters"})
            self.set_password(body["password"])
            return reply(self.new_session())
        if action == "login":
            if self.locked_out():
                return reply({"error": "Too many attempts, wait a minute"}, "429 Too Many Requests")
            return reply(self.new_session() if self.check(body.get("password", "")) else {"error": "Wrong password"})
        if environ.get("HTTP_X_ADMIN_SESSION") not in self.sessions:
            return reply({"error": "Log in first"}, "401 Unauthorized")
        db = os.environ["APP_DB"]
        if action == "info":
            with sqlite3.connect(db) as conn:
                tables = [r[0] for r in conn.execute("SELECT name FROM sqlite_master WHERE type='table'")]
            return reply({"runtime": "python " + sys.version.split()[0], "port": self.settings.get("port"), "lan": bool(self.settings.get("lan")),
                          "database": db, "tables": tables, "env": self.settings.get("envNames", [])})
        if action == "sql":
            try:
                conn = sqlite3.connect(db)
                with conn:
                    cur = conn.execute(body.get("sql", ""))
                    columns = [d[0] for d in cur.description or []]
                    rows = [[v.hex() if isinstance(v, bytes) else v for v in r] for r in cur.fetchmany(500)]
                changes = max(cur.rowcount, 0)
                conn.close()
                return reply({"columns": columns, "rows": rows, "changes": changes})
            except (sqlite3.Error, sqlite3.Warning) as e:
                return reply({"error": str(e)})
        if action == "logs":
            return reply({"lines": list(LOG)})
        if action == "tests":
            return reply({"tests": read_tests(self.site)})
        if action == "password":
            if len(body.get("password", "")) < 8:
                return reply({"error": "Use at least 8 characters"})
            self.set_password(body["password"])
            return reply({})
        if action == "backup":
            start_response("200 OK", [("Content-Type", "application/octet-stream")])
            with open(db, "rb") as f:
                return [f.read()]
        return reply({"error": "Unknown action"}, "404 Not Found")

    def new_session(self):
        session = secrets.token_hex(24)
        self.sessions.add(session)
        return {"session": session}


def read_tests(site):
    for name in ("server/tests.json", "tests.json"):
        path = os.path.join(site, name)
        if os.path.isfile(path):
            try:
                with open(path) as f:
                    return json.load(f)
            except ValueError:
                return []
    return []


def setup_database(site, data):
    """app.db in the data folder; server/schema.sql runs on every start, so write it with IF NOT EXISTS."""
    db = os.path.join(data, "app.db")
    os.environ["APP_DB"] = db
    conn = sqlite3.connect(db)
    for name in ("server/schema.sql", "schema.sql"):
        path = os.path.join(site, name)
        if os.path.isfile(path):
            with open(path) as f:
                conn.executescript(f.read())
            break
    conn.close()


def start(site, data, port, token, settings_json="{}"):
    settings = json.loads(settings_json)
    os.environ["APP_DATA_DIR"] = data
    os.environ["HOME"] = data
    names = []
    for line in settings.get("envVars", "").splitlines():
        line = line.strip()
        if "=" in line and not line.startswith("#"):
            key, value = line.split("=", 1)
            os.environ[key] = value
            names.append(key)
    settings["envNames"] = names
    settings["port"] = int(port)
    os.chdir(data)
    try:
        setup_database(site, data)
        app = Gate(load_app(site), site, data, token, settings)
    except Exception:
        traceback.print_exc()
        raise
    host = "0.0.0.0" if settings.get("lan") else "127.0.0.1"
    server = make_server(host, int(port), app, server_class=_Server, handler_class=_Quiet)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    return server
