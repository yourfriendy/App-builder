"""Starts the project's WSGI app on 127.0.0.1. Kept dependency free: it uses the standard library server."""
import importlib.util
import os
import sys
import threading
import traceback
from socketserver import ThreadingMixIn
from wsgiref.simple_server import WSGIRequestHandler, WSGIServer, make_server

ENTRY_FILES = ("server/app.py", "app.py", "server/main.py", "main.py")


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


def protect(app, token):
    """Only requests carrying the app's cookie are served."""
    wanted = "__app=" + token

    def guarded(environ, start_response):
        cookies = [c.strip() for c in environ.get("HTTP_COOKIE", "").split(";")]
        if wanted not in cookies:
            start_response("403 Forbidden", [("Content-Type", "text/plain")])
            return [b"Forbidden"]
        return app(environ, start_response)

    return guarded


def start(site, data, port, token):
    os.environ["APP_DATA_DIR"] = data
    os.environ["HOME"] = data
    os.chdir(data)
    try:
        app = protect(load_app(site), token)
    except Exception:
        traceback.print_exc()
        raise
    server = make_server("127.0.0.1", int(port), app, server_class=_Server, handler_class=_Quiet)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    return server
