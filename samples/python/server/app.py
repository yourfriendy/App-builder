"""Example backend: Flask + SQLite. Build it with the Python add-on."""
import os
import sqlite3

from flask import Flask, redirect, request

app = Flask(__name__)
DB = os.path.join(os.environ.get("APP_DATA_DIR", "."), "notes.db")


def db():
    conn = sqlite3.connect(DB)
    conn.execute("CREATE TABLE IF NOT EXISTS notes (id INTEGER PRIMARY KEY, text TEXT)")
    return conn


@app.get("/")
def home():
    with db() as conn:
        items = "".join(f"<li>{t}</li>" for (t,) in conn.execute("SELECT text FROM notes ORDER BY id DESC"))
    return (
        "<meta name=viewport content='width=device-width'><h1>Python notes</h1>"
        "<form method=post action=/add><input name=text required><button>Add</button></form>"
        f"<ul>{items}</ul>"
    )


@app.post("/add")
def add():
    from markupsafe import escape

    with db() as conn:
        conn.execute("INSERT INTO notes (text) VALUES (?)", (str(escape(request.form["text"])),))
    return redirect("/")
