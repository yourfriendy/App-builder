package com.webapkbuilder.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.webapkbuilder.app.ui.ApkActions
import com.webapkbuilder.app.ui.ApksScreen
import com.webapkbuilder.app.ui.AppBackdrop
import com.webapkbuilder.app.ui.BuildScreen
import com.webapkbuilder.app.ui.IdeScreen
import com.webapkbuilder.app.ui.WebApkTheme
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { WebApkTheme { AppRoot(viewModel()) } }
    }
}

private val tabs = listOf("Build", "Studio", "My APKs")

@Composable
private fun tabIcon(i: Int) {
    Icon(when (i) { 0 -> Icons.Default.Build; 1 -> Icons.Default.Create; else -> Icons.Default.List }, tabs[i])
}

@Composable
private fun AppRoot(vm: AppViewModel) {
    val ctx = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    var saveTarget by remember { mutableStateOf<File?>(null) }
    val saveAs = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri ->
        val f = saveTarget
        if (uri != null && f != null) vm.copyApkTo(f, uri)
    }
    val exportKey = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri -> if (uri != null) vm.exportKey(uri) }
    val importKey = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importKey(uri) }

    val actions = remember {
        ApkActions(
            install = { Installer.install(ctx, it) },
            share = { Installer.share(ctx, it) },
            saveAs = { saveTarget = it; saveAs.launch(it.name) },
            delete = { vm.deleteApk(it) },
        )
    }

    LaunchedEffect(vm.message) {
        vm.message?.let { snackbar.showSnackbar(it); vm.message = null }
    }
    BackHandler(enabled = vm.tab == 1 && vm.openProject != null) { vm.closeProject() }

    AppBackdrop(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 760.dp
            Row(Modifier.fillMaxSize()) {
                if (wide) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEachIndexed { i, label -> NavigationRailItem(vm.tab == i, { vm.tab = i }, { tabIcon(i) }, label = { Text(label) }) }
                    }
                }
                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbar) },
                    bottomBar = {
                        if (!wide) {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                tabs.forEachIndexed { i, label -> NavigationBarItem(vm.tab == i, { vm.tab = i }, { tabIcon(i) }, label = { Text(label) }) }
                            }
                        }
                    },
                ) { padding ->
                    Box(Modifier.fillMaxSize().padding(padding)) {
                        AnimatedContent(
                            targetState = vm.tab,
                            transitionSpec = { (fadeIn() + slideInVertically { it / 24 }) togetherWith fadeOut() },
                            label = "tabs",
                        ) { tab ->
                            when (tab) {
                                0 -> BuildScreen(vm, actions)
                                1 -> IdeScreen(vm)
                                else -> ApksScreen(vm, actions, onExportKey = { exportKey.launch("webapk-builder-key.bin") }, onImportKey = { importKey.launch(arrayOf("*/*")) })
                            }
                        }
                    }
                }
            }
        }
    }
}
