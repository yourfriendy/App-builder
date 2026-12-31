package com.webapkbuilder.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.webapkbuilder.app.AppViewModel
import com.webapkbuilder.core.Extras
import com.webapkbuilder.core.NavTab
import kotlin.math.roundToInt

private val shape = RoundedCornerShape(14.dp)

@Composable
private fun Field(value: String, label: String, onChange: (String) -> Unit, hint: String? = null, type: KeyboardType = KeyboardType.Text, lines: Int = 1) {
    OutlinedTextField(
        value, onChange, label = { Text(label) }, singleLine = lines == 1, minLines = lines, shape = shape,
        keyboardOptions = KeyboardOptions(keyboardType = type), modifier = Modifier.fillMaxWidth(),
        supportingText = if (hint == null) null else ({ Text(hint) }),
    )
}

/** Toolbar, bottom tabs, floating button. */
@Composable
fun MenuCards(vm: AppViewModel) {
    val f = vm.form
    val x = f.extras
    fun set(e: Extras) { f.extras = e }
    fun setTab(i: Int, t: NavTab) = set(f.extras.copy(tabs = f.extras.tabs.mapIndexed { n, old -> if (n == i) t else old }))

    GlassCard {
        SectionTitle(Ico.Layers, "Bars", "Native navigation around the web page")
        SettingRow("Top toolbar", "Back, title, refresh and share", x.toolbar) { set(f.extras.copy(toolbar = it)) }
        SettingRow("Confirm before exit", "Ask when the back button would close the app", x.confirmExit) { set(f.extras.copy(confirmExit = it)) }
    }
    GlassCard {
        SectionTitle(Ico.Sliders, "Bottom tabs", "Up to five. Links can be relative, like /cart")
        x.tabs.forEachIndexed { i, tab ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    var open by remember { mutableStateOf(false) }
                    Box {
                        SoftButton(tab.icon, { open = true }, icon = Ico.ChevronDown)
                        DropdownMenu(open, { open = false }) {
                            Extras.TAB_ICONS.forEach { name -> DropdownMenuItem(text = { Text(name) }, onClick = { open = false; setTab(i, tab.copy(icon = name)) }) }
                        }
                    }
                    Text("Tab ${i + 1}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    SoftButton("", { set(f.extras.copy(tabs = f.extras.tabs.filterIndexed { n, _ -> n != i })) }, icon = Ico.Trash)
                }
                Field(tab.title, "Title", { setTab(i, tab.copy(title = it)) })
                Field(tab.url, "Link", { setTab(i, tab.copy(url = it)) }, type = KeyboardType.Uri)
            }
        }
        SoftButton(
            "Add tab",
            { set(f.extras.copy(tabs = f.extras.tabs + NavTab(if (x.tabs.isEmpty()) "Home" else "", if (x.tabs.isEmpty()) "/" else "", if (x.tabs.isEmpty()) "home" else "globe"))) },
            Modifier.fillMaxWidth(), enabled = x.tabs.size < 5, icon = Ico.Plus,
        )
    }
    GlassCard {
        SectionTitle(Ico.Chat, "Floating button", "One tap to contact you")
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            ChipRow(listOf("none" to "Off", "whatsapp" to "WhatsApp", "phone" to "Call", "email" to "Email", "link" to "Link"), x.fabType) { set(f.extras.copy(fabType = it, fabValue = "")) }
        }
        if (x.fabType != "none") {
            val label = when (x.fabType) { "whatsapp" -> "Number with country code"; "phone" -> "Phone number"; "email" -> "Email address"; else -> "Link" }
            Field(x.fabValue, label, { set(f.extras.copy(fabValue = it)) }, type = if (x.fabType == "email") KeyboardType.Email else if (x.fabType == "link") KeyboardType.Uri else KeyboardType.Phone)
        }
    }
}

/** Server settings, shown when the chosen project has a backend. */
@Composable
fun BackendCard(vm: AppViewModel, runtime: String) {
    val f = vm.form
    val x = f.extras
    GlassCard {
        SectionTitle(Ico.Sliders, "Server settings", if (runtime == "php") "PHP backend" else "Python backend")
        Field(
            if (x.port == 0) "" else x.port.toString(), "Port (empty = automatic)",
            { v -> f.extras = f.extras.copy(port = v.filter { it.isDigit() }.take(5).toIntOrNull() ?: 0) }, type = KeyboardType.Number,
        )
        Field(x.startPath, "Start page", { f.extras = f.extras.copy(startPath = it) }, "For example / or /dashboard")
        OutlinedTextField(
            f.adminPassword, { f.adminPassword = it }, label = { Text("Admin password") }, singleLine = true, shape = shape,
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
            supportingText = {
                Text(
                    if (x.adminHash.isNotEmpty() && f.adminPassword.isEmpty()) "Keeping the password set before"
                    else "8+ characters. Empty: chosen in the app on first use",
                )
            },
        )
        SettingRow("Admin console", "Status, SQL, API tester, tests, logs and backup at /__admin", x.adminConsole) { f.extras = f.extras.copy(adminConsole = it) }
        SettingRow("Server button", "Shows the addresses and opens the console", x.serverButton) { f.extras = f.extras.copy(serverButton = it) }
        SettingRow("Allow Wi-Fi devices", "Others on the same network can open the server with the password", x.lan) { f.extras = f.extras.copy(lan = it) }
        if (x.lan) Hint("Wi-Fi traffic is plain HTTP: use this only on networks you trust.")
        Field(x.envVars, "Environment variables", { f.extras = f.extras.copy(envVars = it) }, "NAME=value, one per line. Anyone can read them from the APK", lines = 3)
        Hint("Database: server/schema.sql creates the tables. Tests: server/tests.json, run from the admin console.")
    }
}

/** App lock, deep links, rating and update prompts. */
@Composable
fun NativeCard(vm: AppViewModel) {
    val f = vm.form
    val x = f.extras
    GlassCard {
        SectionTitle(Ico.Fingerprint, "Native extras", "Sharing and printing are always on")
        SettingRow("SQL database", "Pages can use AppDB.query(sql, params), stored on the phone", x.sqlite) { f.extras = f.extras.copy(sqlite = it) }
        SettingRow("App lock", "Ask for the phone's screen lock or fingerprint", x.appLock) { f.extras = f.extras.copy(appLock = it) }
        if (!f.fromProject) {
            SettingRow("Open my domain's links in the app", "Users may need to allow it in Android's app settings", x.deepLinks) { f.extras = f.extras.copy(deepLinks = it) }
        }
        SettingRow("Ask for a rating", "Now and then, until rated or declined", x.ratePrompt) { f.extras = f.extras.copy(ratePrompt = it) }
        Field(
            x.updateUrl, "Update and announcement file (optional)", { f.extras = f.extras.copy(updateUrl = it) },
            "https link to JSON: {\"version\":\"1.1\",\"url\":\"…apk\",\"message\":\"…\"}", KeyboardType.Uri,
        )
    }
}

@Composable
fun EarnCards(vm: AppViewModel) {
    val f = vm.form
    val x = f.extras
    GlassCard {
        SectionTitle(Ico.Rocket, "AdMob ads", "Native banner and full-screen ads")
        SettingRow("Test ads", "Google's sample ads. Use these while trying the app", x.testAds) { f.extras = f.extras.copy(testAds = it) }
        if (!x.testAds) {
            Field(x.admobAppId, "AdMob app ID", { f.extras = f.extras.copy(admobAppId = it.trim()) }, "ca-app-pub-…~…")
            Field(x.bannerAdId, "Banner ad unit ID", { f.extras = f.extras.copy(bannerAdId = it.trim()) }, "Leave empty for no banner")
            Field(x.interstitialAdId, "Full-screen ad unit ID", { f.extras = f.extras.copy(interstitialAdId = it.trim()) }, "Leave empty for none")
        }
        if (x.nativeAds) {
            Text("Banner position", style = MaterialTheme.typography.titleSmall)
            PillChoice(listOf(false to "Bottom", true to "Top"), x.bannerTop, { f.extras = f.extras.copy(bannerTop = it) })
            Text("Full-screen ad every ${x.interstitialEvery} pages", style = MaterialTheme.typography.bodyMedium)
            Slider(x.interstitialEvery.toFloat(), { f.extras = f.extras.copy(interstitialEvery = it.roundToInt()) }, valueRange = 2f..10f, steps = 7)
            Text("At least ${x.interstitialGapSeconds} seconds apart", style = MaterialTheme.typography.bodyMedium)
            Slider(x.interstitialGapSeconds.toFloat(), { f.extras = f.extras.copy(interstitialGapSeconds = (it / 30f).roundToInt() * 30) }, valueRange = 30f..300f, steps = 8)
            SettingRow("EU/UK consent form", "Shown where the law requires it", x.adConsent) { f.extras = f.extras.copy(adConsent = it) }
        }
    }
    GlassCard {
        SectionTitle(Ico.Globe, "AdSense on your website", "Lets your site's own AdSense ads work inside the app")
        SettingRow("Enable for this app", "Registers the page with Google's ads SDK", x.adsenseWebView) { f.extras = f.extras.copy(adsenseWebView = it) }
        Hint(
            "Your website must already carry AdSense code; this does not work for offline projects. " +
                "You are responsible for following AdSense and AdMob policies. Never tap your own live ads. " +
                "Apps that are not listed in a store may get limited ads.",
        )
    }
}

@Composable
fun ContentCard(vm: AppViewModel) {
    val f = vm.form
    val x = f.extras
    GlassCard {
        SectionTitle(Ico.Edit, "Page content", "Adjust how the site looks inside the app")
        Field(x.hideSelectors, "Hide elements (CSS selectors)", { f.extras = f.extras.copy(hideSelectors = it) }, "One per line, e.g. .cookie-banner or #footer", lines = 2)
        Text("Text size ${x.textZoom}%", style = MaterialTheme.typography.bodyMedium)
        Slider(x.textZoom.toFloat(), { f.extras = f.extras.copy(textZoom = (it / 10f).roundToInt() * 10) }, valueRange = 70f..150f, steps = 7)
        Field(x.offlineMessage, "Offline message (optional)", { f.extras = f.extras.copy(offlineMessage = it) })
    }
}
