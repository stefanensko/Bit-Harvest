package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.ui.components.TactileBevelButton
import com.example.ui.components.TactileGamePlaque
import com.example.ui.components.TactileGameProgressBar
import com.example.ui.theme.BioEmerald
import com.example.ui.theme.BioEmeraldLip
import com.example.ui.theme.CrispFrost
import com.example.ui.theme.GoldJackpot
import com.example.ui.theme.MutedSage
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OverclockCrimson
import com.example.ui.theme.PlaqueBottomSurface
import com.example.ui.theme.PlaqueTopSurface
import com.example.ui.theme.ShardCyan
import com.example.ui.theme.ShardCyanLip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class RemoteUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String
)

object AppUpdater {
    private const val VERSION_JSON_URL =
        "https://raw.githubusercontent.com/stefanensko/Bit-Harvest/apk-builds/version.json"

    suspend fun checkForUpdate(context: Context): RemoteUpdateInfo? = withContext(Dispatchers.IO) {
        try {
            // Clean up any leftover update APK if we're starting fresh
            val updatesDir = File(context.cacheDir, "updates")
            val conn = (URL(VERSION_JSON_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 6_000
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                conn.disconnect()
                return@withContext null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)
            val remoteCode = json.optInt("versionCode", 0)
            val remoteName = json.optString("versionName", "1.0")
            val apkUrl = json.optString("apkUrl", "")
            val notes = json.optString("notes", "Miglioramenti e nuove funzionalità.")
            if (remoteCode > BuildConfig.VERSION_CODE && apkUrl.startsWith("https://")) {
                RemoteUpdateInfo(remoteCode, remoteName, apkUrl, notes)
            } else {
                // Already up to date -> clear cached APKs
                updatesDir.deleteRecursively()
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, "BitHarvest-update.apk")
        val tmp = File(dir, "BitHarvest-update.apk.part")
        val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("Download fallito (HTTP ${conn.responseCode})")
            }
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                FileOutputStream(tmp).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var readTotal = 0L
                    var lastReport = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        readTotal += n
                        if (total > 0L && (readTotal - lastReport >= 128 * 1024L || readTotal == total)) {
                            lastReport = readTotal
                            onProgress((readTotal.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            onProgress(1f)
            target
        } finally {
            conn.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

@Composable
fun AutoUpdateWatcher() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var updateInfo by remember { mutableStateOf<RemoteUpdateInfo?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var needsPermissionHint by remember { mutableStateOf(false) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(Unit) {
        updateInfo = AppUpdater.checkForUpdate(context)
    }

    val info = updateInfo ?: return
    if (dismissed) return

    Dialog(
        onDismissRequest = { if (!downloading) dismissed = true },
        properties = DialogProperties(dismissOnBackPress = !downloading, dismissOnClickOutside = !downloading)
    ) {
        TactileGamePlaque(
            cornerRadius = 20.dp,
            accentRim = ShardCyan,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "NUOVO AGGIORNAMENTO v${info.versionName}",
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldJackpot,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = info.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = CrispFrost
                )
                Text(
                    text = "I tuoi progressi e salvataggi restano intatti.",
                    style = MaterialTheme.typography.labelSmall,
                    color = BioEmerald,
                    fontWeight = FontWeight.SemiBold
                )

                if (downloading) {
                    val pct = (progress * 100f).toInt().coerceIn(0, 100)
                    Text(
                        text = "Download aggiornamento… $pct%",
                        style = MaterialTheme.typography.labelMedium,
                        color = ShardCyan,
                        fontWeight = FontWeight.Bold
                    )
                    TactileGameProgressBar(
                        progress = progress,
                        fillTop = ShardCyan,
                        fillBottom = ShardCyanLip,
                        barHeight = 8.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (needsPermissionHint) {
                    Text(
                        text = "Abilita 'Installa app sconosciute' per BitHarvest, poi torna indietro e premi Installa.",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldJackpot
                    )
                }

                errorMsg?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = OverclockCrimson
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!downloading) {
                        TactileBevelButton(
                            onClick = { dismissed = true },
                            topColor = PlaqueTopSurface,
                            bottomColor = PlaqueBottomSurface,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text(
                                text = "Più tardi",
                                style = MaterialTheme.typography.labelLarge,
                                color = MutedSage,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    TactileBevelButton(
                        enabled = !downloading,
                        onClick = {
                            errorMsg = null
                            if (!AppUpdater.canInstallPackages(context)) {
                                needsPermissionHint = true
                                AppUpdater.openInstallPermissionSettings(context)
                                return@TactileBevelButton
                            }
                            needsPermissionHint = false
                            val readyFile = downloadedApk
                            if (readyFile != null && readyFile.exists()) {
                                AppUpdater.launchApkInstaller(context, readyFile)
                                return@TactileBevelButton
                            }
                            downloading = true
                            progress = 0f
                            scope.launch {
                                try {
                                    val file = AppUpdater.downloadApk(context, info.apkUrl) { p ->
                                        progress = p
                                    }
                                    downloadedApk = file
                                    downloading = false
                                    AppUpdater.launchApkInstaller(context, file)
                                } catch (t: Throwable) {
                                    downloading = false
                                    errorMsg = t.message ?: "Errore durante il download."
                                }
                            }
                        },
                        topColor = BioEmerald,
                        bottomColor = BioEmeraldLip,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(46.dp)
                    ) {
                        Text(
                            text = when {
                                downloading -> "Scaricando…"
                                downloadedApk != null -> "Installa Ora"
                                else -> "Aggiorna Ora"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = ObsidianVoid,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}
