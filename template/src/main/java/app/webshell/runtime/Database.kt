package app.webshell.runtime

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject

object ServerCookie {
    const val NAME = "__app"
}

/** Runs the SQL that pages send through window.AppDB. */
class Database(private val ctx: Context) {
    private val db: SQLiteDatabase by lazy { ctx.openOrCreateDatabase("app.db", Context.MODE_PRIVATE, null) }

    fun run(sql: String, params: String): String = try {
        val a = JSONArray(params)
        val args = Array<Any?>(a.length()) { i -> if (a.isNull(i)) null else a.get(i).let { if (it is Boolean) (if (it) 1 else 0) else it } }
        val verb = sql.trimStart().take(8).uppercase()
        if (verb.startsWith("SELECT") || verb.startsWith("PRAGMA") || verb.startsWith("WITH")) {
            // rawQuery only binds text; SQLite converts it for numeric columns
            db.rawQuery(sql, args.map { it?.toString() }.toTypedArray()).use { JSONObject().put("rows", rows(it)).toString() }
        } else {
            db.execSQL(sql, args)
            db.rawQuery("SELECT changes(), last_insert_rowid()", null).use { c ->
                c.moveToFirst()
                JSONObject().put("changes", c.getLong(0)).put("lastId", c.getLong(1)).put("rows", JSONArray()).toString()
            }
        }
    } catch (e: Exception) {
        error(e.message ?: "SQL error")
    }

    private fun rows(c: Cursor): JSONArray {
        val out = JSONArray()
        while (c.moveToNext() && out.length() < 5000) {
            val row = JSONObject()
            for (i in 0 until c.columnCount) {
                row.put(
                    c.getColumnName(i),
                    when (c.getType(i)) {
                        Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                        Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                        Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                        Cursor.FIELD_TYPE_BLOB -> android.util.Base64.encodeToString(c.getBlob(i), android.util.Base64.NO_WRAP)
                        else -> c.getString(i)
                    },
                )
            }
            out.put(row)
        }
        return out
    }

    companion object {
        fun error(message: String): String = JSONObject().put("error", message).toString()
    }
}
