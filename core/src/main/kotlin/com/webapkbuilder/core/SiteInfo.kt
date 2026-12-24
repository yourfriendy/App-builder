package com.webapkbuilder.core

import java.net.URI

/** Name, theme color and icon candidates read from a web page ("magic fill"). */
class SiteInfo(val title: String?, val themeColor: String?, val icons: List<String>) {
    companion object {
        private val TAG = Regex("<(meta|link)\\b[^>]*>", RegexOption.IGNORE_CASE)
        private val ATTR = Regex("([a-zA-Z_:-]+)\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s\"'>]+))")
        private val TITLE = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)

        fun parse(html: String, baseUrl: String): SiteInfo {
            var theme: String? = null
            var siteName: String? = null
            val icons = ArrayList<Pair<Int, String>>()
            for (tag in TAG.findAll(html)) {
                val a = ATTR.findAll(tag.value).associate { m ->
                    m.groupValues[1].lowercase() to (m.groups[3]?.value ?: m.groups[4]?.value ?: m.groups[5]?.value ?: "")
                }
                if (tag.groupValues[1].equals("meta", true)) {
                    if (a["name"].equals("theme-color", true) && theme == null) theme = a["content"]?.let(::hexColor)
                    if (a["property"].equals("og:site_name", true) || a["name"].equals("application-name", true)) siteName = siteName ?: a["content"]
                } else {
                    val rel = a["rel"]?.lowercase() ?: continue
                    val href = a["href"] ?: continue
                    if (!rel.contains("icon") || href.startsWith("data:") || href.lowercase().substringBefore('?').endsWith(".svg")) continue
                    val declared = a["sizes"]?.substringBefore('x')?.toIntOrNull() ?: 0
                    val score = if (rel.contains("apple-touch")) maxOf(declared, 180) else maxOf(declared, 16)
                    resolve(baseUrl, href)?.let { icons.add(score to it) }
                }
            }
            resolve(baseUrl, "/favicon.ico")?.let { icons.add(0 to it) }
            val title = (siteName ?: TITLE.find(html)?.groupValues?.get(1))?.let(::unescape)?.trim()
                ?.split(" | ", " - ", " — ", " – ", ": ")?.first()?.trim()?.take(30)?.ifBlank { null }
            return SiteInfo(title, theme, icons.sortedByDescending { it.first }.map { it.second }.distinct())
        }

        private fun resolve(base: String, href: String): String? = try {
            val u = URI(if (URI(base).path.isNullOrEmpty()) "$base/" else base).resolve(href.trim().replace(" ", "%20"))
            u.toString().takeIf { it.startsWith("http") }
        } catch (_: Exception) {
            null
        }

        private fun hexColor(s: String): String? {
            val v = s.trim()
            if (Regex("#[0-9a-fA-F]{6}").matches(v)) return v.uppercase()
            if (Regex("#[0-9a-fA-F]{3}").matches(v)) return "#" + v.drop(1).map { "$it$it" }.joinToString("").uppercase()
            return null
        }

        private fun unescape(s: String) = s.replace("&amp;", "&").replace("&#39;", "'").replace("&quot;", "\"").replace("&#x27;", "'")
            .replace("&lt;", "<").replace("&gt;", ">").replace("&#8211;", "–").replace("&ndash;", "–").replace(Regex("\\s+"), " ")
    }
}
