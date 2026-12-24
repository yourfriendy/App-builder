package app.webshell.runtime

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.net.URL

/** The optional native chrome around the web page: top toolbar, bottom tabs and floating contact button. */
class Shell(private val activity: Activity, private val cfg: AppConfig) {
    private val accent: Int = color(cfg.statusBarColor)?.takeIf { Color.luminance(it) < 0.6f } ?: 0xFF4F56D3.toInt()
    private var title: TextView? = null
    private var back: View? = null
    private val tabViews = ArrayList<Pair<String, LinearLayout>>()
    private var idle = 0xFF7A7D87.toInt()
    private var selected = accent

    private fun dp(v: Int) = (v * activity.resources.displayMetrics.density).toInt()
    private fun color(s: String): Int? = try { if (s.isBlank()) null else Color.parseColor(s) } catch (_: IllegalArgumentException) { null }
    private fun on(bg: Int) = if (Color.luminance(bg) > 0.5f) 0xFF1B1C22.toInt() else Color.WHITE

    private fun icon(name: String): Int = when (name) {
        "home" -> R.drawable.nav_home
        "search" -> R.drawable.nav_search
        "cart" -> R.drawable.nav_cart
        "user" -> R.drawable.nav_user
        "heart" -> R.drawable.nav_heart
        "info" -> R.drawable.nav_info
        "bell" -> R.drawable.nav_bell
        "chat" -> R.drawable.nav_chat
        "grid" -> R.drawable.nav_grid
        "settings" -> R.drawable.nav_settings
        "star" -> R.drawable.nav_star
        "phone" -> R.drawable.nav_phone
        "mail" -> R.drawable.nav_mail
        "link" -> R.drawable.nav_link
        "back" -> R.drawable.nav_back
        "refresh" -> R.drawable.nav_refresh
        "share" -> R.drawable.nav_share
        else -> R.drawable.nav_globe
    }

    private fun button(name: String, label: String, tint: Int, onClick: () -> Unit) = ImageView(activity).apply {
        setImageResource(icon(name))
        setColorFilter(tint)
        contentDescription = label
        setPadding(dp(12), dp(12), dp(12), dp(12))
        val out = TypedValue()
        activity.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, out, true)
        setBackgroundResource(out.resourceId)
        isClickable = true
        setOnClickListener { onClick() }
    }

    fun toolbar(onBack: () -> Unit, onRefresh: () -> Unit, onShare: () -> Unit): View {
        val bg = color(cfg.statusBarColor) ?: Color.WHITE
        val fg = on(bg)
        return LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(bg)
            elevation = dp(2).toFloat()
            minimumHeight = dp(54)
            setPadding(dp(4), 0, dp(4), 0)
            val b = button("back", "Back", fg, onBack)
            b.visibility = View.INVISIBLE
            back = b
            addView(b, LinearLayout.LayoutParams(dp(48), dp(48)))
            val t = TextView(activity).apply {
                textSize = 17f
                setTextColor(fg)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                text = cfg.name
                setPadding(dp(8), 0, dp(8), 0)
            }
            title = t
            addView(t, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(button("refresh", "Refresh", fg, onRefresh), LinearLayout.LayoutParams(dp(48), dp(48)))
            addView(button("share", "Share", fg, onShare), LinearLayout.LayoutParams(dp(48), dp(48)))
        }
    }

    fun tabBar(onTab: (String) -> Unit): View {
        val bg = color(cfg.navigationBarColor) ?: Color.WHITE
        if (Color.luminance(bg) <= 0.5f) { idle = 0xFFB4B6C0.toInt(); selected = Color.WHITE }
        return LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(bg)
            elevation = dp(8).toFloat()
            for (tab in cfg.tabs.take(5)) {
                val url = resolve(tab.url)
                val item = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(0, dp(8), 0, dp(8))
                    isClickable = true
                    setOnClickListener { onTab(url) }
                    addView(ImageView(activity).apply { setImageResource(icon(tab.icon)) }, LinearLayout.LayoutParams(dp(22), dp(22)))
                    addView(TextView(activity).apply { text = tab.title; textSize = 11f; maxLines = 1; gravity = Gravity.CENTER; setPadding(dp(2), dp(3), dp(2), 0) })
                }
                tabViews.add(url to item)
                addView(item, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            }
        }.also { onUrl(cfg.startUrl) }
    }

    /** A link relative to the start page, or absolute. */
    fun resolve(link: String): String = try { URL(URL(cfg.startUrl), link.trim()).toString() } catch (_: Exception) { link }

    fun fab(onOpen: (String) -> Unit): View? {
        val value = cfg.fabValue.trim()
        if (value.isEmpty()) return null
        val (name, url, bg) = when (cfg.fabType) {
            "whatsapp" -> Triple("chat", "https://wa.me/" + value.filter { it.isDigit() }, 0xFF1FAF54.toInt())
            "phone" -> Triple("phone", "tel:$value", accent)
            "email" -> Triple("mail", "mailto:$value", accent)
            "link" -> Triple("link", resolve(value), accent)
            else -> return null
        }
        return ImageView(activity).apply {
            setImageResource(icon(name))
            setColorFilter(Color.WHITE)
            contentDescription = "Contact"
            setPadding(dp(15), dp(15), dp(15), dp(15))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(bg) }
            elevation = dp(6).toFloat()
            setOnClickListener { onOpen(url) }
            layoutParams = FrameLayout.LayoutParams(dp(56), dp(56), Gravity.BOTTOM or Gravity.END).apply { setMargins(dp(16), dp(16), dp(16), dp(18)) }
        }
    }

    fun onPage(pageTitle: String?, canGoBack: Boolean) {
        if (!pageTitle.isNullOrBlank() && !pageTitle.startsWith("http")) title?.text = pageTitle
        back?.visibility = if (canGoBack) View.VISIBLE else View.INVISIBLE
    }

    /** Highlights the tab whose address matches the page best. */
    fun onUrl(url: String?) {
        if (url == null) return
        val clean = url.substringBefore('#').trimEnd('/')
        val best = tabViews.filter { clean.startsWith(it.first.substringBefore('#').trimEnd('/')) }.maxByOrNull { it.first.length }
        for ((tabUrl, item) in tabViews) {
            val tint = if (best?.first == tabUrl) selected else idle
            (item.getChildAt(0) as ImageView).setColorFilter(tint)
            (item.getChildAt(1) as TextView).setTextColor(tint)
        }
    }
}
