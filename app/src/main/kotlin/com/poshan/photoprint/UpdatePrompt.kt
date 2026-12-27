package com.poshan.photoprint

import androidx.core.net.toUri
import android.app.Application
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.File
import java.net.URL
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*
import org.json.JSONObject

private const val releases = "https://github.com/yashwantmandal26/PoshanPhotoPrint/releases"
private data class Asset(val name: String, val bytes: Long, val sha: String) {
    init {
        require(name.matches(Regex("[a-zA-Z0-9_-]+[.](apk|ppp)")))
        require(bytes in 1..150_000_000L && sha.matches(Regex("[a-f0-9]{64}")))
    }
    val mb get() = String.format(Locale.US, "%.2f MB", bytes / 1000000.0)
}

private fun JSONObject.asset() = Asset(getString("name"), getLong("bytes"), getString("sha256"))
private data class Release(val code: Long, val version: String, val apk: Asset, val patch: Asset?)
private enum class Step { OFFER, WORKING, READY, PERMISSION, FAILED, FULL }

private fun <T> fetch(path: String, read: (java.io.InputStream) -> T): T {
    val connection = URL("$releases/$path").openConnection() as HttpsURLConnection
    try {
        connection.connectTimeout = 12000
        connection.readTimeout = 30000
        connection.useCaches = false
        connection.setRequestProperty("User-Agent", "PoshanPhotoPrint-Android")
        check(connection.responseCode == 200)
        return connection.inputStream.use(read)
    } finally { connection.disconnect() }
}

@Suppress("DEPRECATION")
private fun PackageInfo.signers() = if (Build.VERSION.SDK_INT >= 28)
    signingInfo?.apkContentsSigners?.toSet().orEmpty() else signatures?.toSet().orEmpty()

@Suppress("DEPRECATION")
private class UpdateModel(app: Application) : AndroidViewModel(app) {
    private val pm = app.packageManager
    private val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    private val installed = pm.getPackageInfo(app.packageName, flags)
    private val source = File(app.applicationInfo.sourceDir)
    private val dir = File(app.cacheDir, "updates")
    val target = File(dir, "PoshanPhotoPrint.apk")
    var release by mutableStateOf<Release?>(null)
    var step by mutableStateOf(Step.OFFER)
    var progress by mutableIntStateOf(0)
    var full by mutableStateOf(false)
    private var lastCheck = -1L
    private var checking = false
    private var downloadJob: Job? = null
    private var dismissed = 0L

    fun checkLatest() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (checking || release != null || (lastCheck >= 0 && now - lastCheck < 900000)) return
        lastCheck = now
        checking = true
        viewModelScope.launch {
            try {
                val next = withContext(Dispatchers.IO) {
                    dir.mkdirs()
                    val data = fetch("latest/download/update.json") { input ->
                        val raw = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(4096)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            require(raw.size() + n <= 65536)
                            raw.write(buffer, 0, n)
                        }
                        JSONObject(raw.toString("UTF-8"))
                    }
                    val code = data.getLong("code")
                    if (code <= PackageInfoCompat.getLongVersionCode(installed)) {
                        target.delete()
                        return@withContext null
                    }
                    val version = data.getString("version")
                    require(version.matches(Regex("[0-9]+([.][0-9]+){1,3}")))
                    val apk = data.getJSONObject("apk").asset()
                    val patches = data.optJSONObject("patches")
                    val delta = if (patches != null && patches.length() > 0)
                        patches.optJSONObject(source.digest256())?.asset()?.takeIf { it.bytes < apk.bytes } else null
                    Release(code, version, apk, delta)
                }
                if (next != null && next.code != dismissed) {
                    full = next.patch == null
                    step = Step.OFFER
                    release = next
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Offline use never depends on an update check. */ }
            finally { checking = false }
        }
    }

    fun later() {
        downloadJob?.cancel()
        dismissed = release?.code ?: 0
        release = null
    }

    private fun verify(file: File, next: Release) {
        check(file.length() == next.apk.bytes && file.digest256() == next.apk.sha)
        val info = checkNotNull(pm.getPackageArchiveInfo(file.path, flags))
        check(info.packageName == installed.packageName && PackageInfoCompat.getLongVersionCode(info) == next.code)
        check(info.signers().isNotEmpty() && info.signers() == installed.signers())
    }

    fun download(next: Release) {
        if (step == Step.WORKING) return
        val asset = if (full) next.apk else next.patch ?: next.apk
        step = Step.WORKING
        progress = 0
        downloadJob = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (target.isFile && runCatching { verify(target, next) }.isSuccess) return@withContext
                    target.delete()
                    val part = File(dir, "update.part")
                    val candidate = File(dir, "candidate.apk")
                    try {
                        fetch("download/v" + next.version + "/" + asset.name) { input ->
                            part.outputStream().buffered().use { out ->
                                val buf = ByteArray(65536)
                                var count = 0L
                                while (true) {
                                    ensureActive()
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    count += n
                                    require(count <= asset.bytes)
                                    out.write(buf, 0, n)
                                    progress = (100 * count / asset.bytes).toInt()
                                }
                                check(count == asset.bytes)
                            }
                        }
                        if (asset == next.apk) check(part.renameTo(candidate))
                        else {
                            check(part.digest256() == asset.sha)
                            applyPatch(source, part, candidate, next.apk.bytes)
                        }
                        verify(candidate, next)
                        check(candidate.renameTo(target))
                    } finally { part.delete(); candidate.delete() }
                }
                step = Step.READY
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                step = if (full) Step.FAILED else Step.FULL
                full = true
            }
        }
    }
}

@Composable
fun UpdatePrompt(hi: Boolean) {
    val context = LocalContext.current
    val model = viewModel<UpdateModel> { UpdateModel(context.applicationContext as Application) }
    LifecycleResumeEffect(Unit) {
        model.checkLatest()
        if (model.step == Step.PERMISSION && Build.VERSION.SDK_INT >= 26 &&
            context.packageManager.canRequestPackageInstalls()) model.step = Step.READY
        onPauseOrDispose { }
    }
    val next = model.release ?: return
    val step = model.step
    val size = (if (model.full) next.apk else next.patch ?: next.apk).mb
    fun label(h: String, e: String) = if (hi) h else e
    val busy = step == Step.WORKING
    val fraction by androidx.compose.animation.core.animateFloatAsState(
        model.progress / 100f, androidx.compose.animation.core.tween(150), label = "download")
    val action = when (step) {
        Step.READY -> label("इंस्टॉल करें", "Install")
        Step.PERMISSION -> label("सेटिंग्स खोलें", "Open settings")
        Step.FAILED -> label("फिर कोशिश करें", "Retry")
        else -> label("डाउनलोड करें", "Download")
    }
    AlertDialog(onDismissRequest = { if (!busy) model.later() },
        title = { Text(label("नया अपडेट उपलब्ध है", "Update available")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(label("वर्जन ", "Version ") + next.version + " · " + size, fontSize = 17.sp)
                Text(when (step) {
                    Step.OFFER -> if (model.full) label("नया ऐप डाउनलोड करें?", "Download the updated app?")
                        else label("सिर्फ बदला हुआ हिस्सा डाउनलोड होगा।", "Only the changes will be downloaded.")
                    Step.WORKING -> if (model.progress == 100) label("अपडेट जाँच रहे हैं…", "Verifying update…")
                        else label("डाउनलोड हो रहा है", "Downloading") + " " + model.progress + "%"
                    Step.FULL -> label("छोटा अपडेट नहीं लगा। पूरी फ़ाइल डाउनलोड करें?", "Patch failed. Download the full app instead?")
                    Step.READY -> label("अपडेट तैयार है। Android पर इंस्टॉल की पुष्टि करें।", "Ready. Confirm installation in Android.")
                    Step.FAILED -> label("अपडेट नहीं हुआ। इंटरनेट और खाली जगह जाँचें।", "Update failed. Check your connection and free space.")
                    Step.PERMISSION -> label("इस ऐप से अपडेट लगाने की अनुमति दें और वापस आएँ।", "Allow installs from this app, then return here.")
                })
                if (busy) LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            if (!busy) Button(onClick = {
                try {
                    when (step) {
                        Step.READY -> {
                            if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                                model.step = Step.PERMISSION
                            } else {
                                val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", model.target)
                                context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                                model.later()
                            }
                        }
                        Step.PERMISSION -> if (Build.VERSION.SDK_INT >= 26) context.startActivity(
                            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, ("package:" + context.packageName).toUri()))
                        else -> model.download(next)
                    }
                } catch (_: Exception) { model.step = Step.FAILED }
            }) { Text(action) }
        },
        dismissButton = { TextButton({ model.later() }) {
            Text(if (busy) label("रोकें", "Cancel") else label("बाद में", "Later"))
        } })
}
