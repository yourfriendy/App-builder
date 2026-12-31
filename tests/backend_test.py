#!/usr/bin/env python3
"""End to end tests of the Python and PHP backend add-ons on a desktop. Needs flask and/or php-cli (with sqlite3).
usage: tests/backend_test.py [python] [php]"""
import base64, hashlib, json, os, shutil, socket, subprocess, sys, tempfile, time, urllib.error, urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ADMIN = os.path.join(ROOT, "template/src/server/assets/admin.html")
PASSWORD = "correct-horse"
FAILED = []


def stored(password):
    salt = os.urandom(16)
    return "pbkdf2$60000$%s$%s" % (salt.hex(), hashlib.pbkdf2_hmac("sha256", password.encode(), salt, 60000).hex())


def check(name, ok):
    print(("  ok   " if ok else "  FAIL ") + name)
    if not ok:
        FAILED.append(name)


def free_port():
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        return s.getsockname()[1]


class Client:
    def __init__(self, port):
        self.base = "http://127.0.0.1:%d" % port

    def call(self, path, method=None, body=None, cookie=True, headers=None):
        h = dict(headers or {})
        if cookie:
            h["Cookie"] = "__app=secret"
        data = None
        if body is not None:
            data = body.encode() if isinstance(body, str) else json.dumps(body).encode()
            h["Content-Type"] = "application/x-www-form-urlencoded" if isinstance(body, str) else "application/json"
        req = urllib.request.Request(self.base + path, data=data, headers=h, method=method or ("POST" if data else "GET"))
        try:
            with urllib.request.urlopen(req, timeout=15) as r:
                return r.status, r.read()
        except urllib.error.HTTPError as e:
            return e.code, e.read()

    def api(self, action, body=None, session="", cookie=True):
        code, raw = self.call("/__admin/api/" + action, body=body, cookie=cookie, headers={"X-Admin-Session": session})
        return code, json.loads(raw or b"{}")


def start(runtime, data, port, settings):
    site = os.path.join(data, "site")
    shutil.copytree(os.path.join(ROOT, "samples", runtime), site)
    store = os.path.join(data, "appdata")
    os.mkdir(store)
    if runtime == "python":
        code = "import sys,time;sys.path.insert(0,%r);import bootstrap;bootstrap.start(%r,%r,%d,'secret',%r);time.sleep(600)" % (
            os.path.join(ROOT, "server-python/src/main/python"), site, store, port, json.dumps(settings))
        p = subprocess.Popen([sys.executable, "-c", code], stdout=subprocess.DEVNULL, stderr=subprocess.PIPE)
    else:
        docroot = os.path.join(site, "server")
        env = dict(os.environ, APP_TOKEN="secret", APP_DATA_DIR=store, APP_SETTINGS=json.dumps(dict(settings, port=port)))
        p = subprocess.Popen(["php", "-S", "127.0.0.1:%d" % port, "-t", docroot, os.path.join(ROOT, "server-php/src/main/assets/router.php")],
                             cwd=docroot, env=env, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    for _ in range(100):
        try:
            socket.create_connection(("127.0.0.1", port), 0.2).close()
            return p
        except OSError:
            time.sleep(0.1)
    p.kill()
    raise SystemExit("%s server did not start: %s" % (runtime, p.stderr.read().decode()[-800:] if p.stderr else ""))


def run(runtime):
    print(runtime)
    data = tempfile.mkdtemp()
    port = free_port()
    p = start(runtime, data, port, {"lan": True, "adminHash": stored(PASSWORD), "adminPage": ADMIN, "envVars": "SHOP_NAME=Demo\n# comment"})
    try:
        c = Client(port)
        check("stranger is asked for a password", c.call("/", cookie=False)[0] == 401)
        basic = {"Authorization": "Basic " + base64.b64encode(("admin:" + PASSWORD).encode()).decode()}
        check("Wi-Fi visitor with the password gets in", c.call("/", cookie=False, headers=basic)[0] == 200)
        check("app cookie gets the home page", c.call("/")[0] == 200)
        check("admin page is served", b"Backend admin" in c.call("/__admin")[1])
        check("api needs a login", c.api("info")[0] == 401)
        check("wrong password rejected", "session" not in c.api("login", {"password": "nope-nope"})[1])
        check("preset password cannot be replaced by setup", c.api("setup", {"password": "another-one"})[0] == 403)
        session = c.api("login", {"password": PASSWORD})[1].get("session", "")
        check("login works", bool(session))
        check("info lists the schema's table", "notes" in c.api("info", session=session)[1].get("tables", []))
        r = c.api("sql", {"sql": "INSERT INTO notes (text) VALUES ('from-sql')"}, session)[1]
        check("sql insert", r.get("changes") == 1)
        r = c.api("sql", {"sql": "SELECT text FROM notes"}, session)[1]
        check("sql select", r.get("columns") == ["text"] and ["from-sql"] in r.get("rows", []))
        check("sql errors are reported", "error" in c.api("sql", {"sql": "SELECT nope FROM nothing"}, session)[1])
        check("request log", any(" GET /" in l for l in c.api("logs", session=session)[1].get("lines", [])))
        check("database backup", c.call("/__admin/api/backup", headers={"X-Admin-Session": session})[1].startswith(b"SQLite"))
        for t in c.api("tests", session=session)[1].get("tests", []):
            code, body = c.call(t.get("path", "/"), t.get("method"), t.get("body"))
            check("tests.json: " + t["name"], code == t.get("status", 200) and t.get("contains", "").encode() in body)
        for hidden in ("/schema.sql", "/tests.json"):
            check("project file %s is not downloadable" % hidden, b"CREATE TABLE" not in c.call(hidden)[1] and b"from-test" not in c.call(hidden)[1])
        c.api("password", {"password": "brand-new-pass"}, session)
        check("changed password works", "session" in c.api("login", {"password": "brand-new-pass"})[1])
        check("old password stops working", "session" not in c.api("login", {"password": PASSWORD})[1])
        for _ in range(10):
            c.api("login", {"password": "guess-guess"})
        check("guessing is rate limited", c.api("login", {"password": "guess-guess"})[0] == 429)
    finally:
        p.kill()

    # no preset password, no Wi-Fi access: first-run setup from inside the app only
    data = tempfile.mkdtemp()
    port = free_port()
    p = start(runtime, data, port, {"adminPage": ADMIN})
    try:
        c = Client(port)
        check("without Wi-Fi access strangers are refused", c.call("/", cookie=False)[0] == 403)
        check("first run setup", "session" in c.api("setup", {"password": "chosen-by-user"})[1])
    finally:
        p.kill()


if __name__ == "__main__":
    for runtime in sys.argv[1:] or ["python", "php"]:
        run(runtime)
    print("FAILED: %d" % len(FAILED) if FAILED else "ALL PASSED")
    sys.exit(1 if FAILED else 0)
