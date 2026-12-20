package com.webapkbuilder.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

object Installer {
    private const val APK_MIME = "application/vnd.android.package-archive"

    private fun uri(ctx: Context, file: File): Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)

    fun install(ctx: Context, file: File) {
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(ctx, "Allow installs from WebApk Builder, then tap Install again", Toast.LENGTH_LONG).show()
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return
        }
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri(ctx, file), APK_MIME)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun share(ctx: Context, file: File) {
        val send = Intent(Intent.ACTION_SEND).setType(APK_MIME)
            .putExtra(Intent.EXTRA_STREAM, uri(ctx, file))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, "Share APK").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
