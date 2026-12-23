package org.famille.finances.ui.components

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import org.famille.finances.android.R

data class AppInfo(
    val versionName: String,
    val versionCode: Long
)

fun lireAppInfo(context: Context): AppInfo {
    return runCatching {
        val pm = context.packageManager
        val pkg = context.packageName
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, 0)
        }
        val code = info.longVersionCode
        AppInfo(
            versionName = info.versionName ?: "?",
            versionCode = code
        )
    }.getOrElse { AppInfo(versionName = "?", versionCode = 0L) }
}

@Composable
fun AProposDialog(
    appInfo: AppInfo,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val logoPainter = remember(context) {
        val drawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
        val bitmapDrawable = drawable as? BitmapDrawable
        if (bitmapDrawable != null) {
            BitmapPainter(bitmapDrawable.bitmap.asImageBitmap())
        } else {
            val sizePx = 128
            val bitmap = createBitmap(sizePx, sizePx)
            val canvas = Canvas(bitmap)
            drawable?.setBounds(0, 0, canvas.width, canvas.height)
            drawable?.draw(canvas)
            BitmapPainter(bitmap.asImageBitmap())
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = logoPainter,
                    contentDescription = "Logo Finances Famille",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Text("À propos")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Finances Famille")
                Text("Version : ${appInfo.versionName} (${appInfo.versionCode})")
                Text("Auteur : Frédéric Brégier")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )
}