package com.webapkbuilder.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.webapkbuilder.app.AddonStore
import com.webapkbuilder.app.AppViewModel

/** One row: the add-on's name, and download or delete. */
@Composable
fun AddonRow(vm: AppViewModel, id: String) {
    val has = id in vm.addons
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(AddonStore.TITLES[id] ?: id, style = MaterialTheme.typography.titleSmall)
                Hint(if (has) "Downloaded" else "Not downloaded")
            }
            if (has) SoftButton("Remove", { vm.removeAddon(id) }, icon = Ico.Trash)
            else SoftButton("Download", { vm.downloadAddon(id) }, enabled = vm.addonBusy == null, icon = Ico.Download)
        }
        if (vm.addonBusy == id) LinearProgressIndicator(progress = { vm.addonProgress }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun AddonsCard(vm: AppViewModel) {
    GlassCard {
        SectionTitle(Ico.Package, "Backend add-ons", "Downloaded only if you need them")
        AddonStore.IDS.forEach { AddonRow(vm, it) }
        Hint("To use one, a project needs server/app.py (Python) or server/index.php (PHP).")
    }
}
