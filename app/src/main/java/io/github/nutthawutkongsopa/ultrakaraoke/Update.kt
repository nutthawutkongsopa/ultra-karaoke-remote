package io.github.nutthawutkongsopa.ultrakaraoke

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

private const val LATEST = "https://api.github.com/repos/nutthawutkongsopa/ultra-karaoke-remote/releases/latest"
private const val APK = "ultra-karaoke-remote.apk"

class Release(val tag: String, val page: String, val apk: String)

/** `1.10.0` > `v1.9.3`; pre-release suffixes are ignored. The same rule as the player's (src/update.rs). */
fun newer(remote: String, local: String): Boolean {
    fun parts(v: String) = v.trimStart('v', 'V').split('.', '-', '+').map { it.toIntOrNull() ?: 0 }.let { p -> List(3) { p.getOrElse(it) { 0 } } }
    return parts(remote).zip(parts(local)).firstOrNull { it.first != it.second }?.let { it.first > it.second } ?: false
}

/** The release in GitHub's answer if it is newer than `version`, else null. */
fun releaseOf(m: JSONObject, version: String): Release? {
    val tag = m.getString("tag_name")
    if (!newer(tag, version)) return null
    val assets = m.getJSONArray("assets")
    val apk = (0 until assets.length()).map(assets::getJSONObject).find { it.getString("name") == APK } ?: throw IOException("$tag: no $APK")
    return Release(tag, m.getString("html_url"), apk.getString("browser_download_url"))
}

private fun <T> fetch(url: String, read: (InputStream) -> T): T {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 10_000
    c.readTimeout = 30_000
    c.setRequestProperty("User-Agent", "ultra-karaoke-update-check")
    try {
        if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
        return c.inputStream.use(read)
    } finally {
        c.disconnect()
    }
}

/** Ask GitHub for a newer release (blocking). */
fun checkUpdate(version: String) = releaseOf(JSONObject(fetch(LATEST) { it.bufferedReader().readText() }), version)

/** Download the update straight into the system's installer, which then asks the user (blocking, see InstallAnswer). */
fun installUpdate(context: Context, release: Release) {
    val installer = context.packageManager.packageInstaller
    val id = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
    try {
        installer.openSession(id).use { session ->
            session.openWrite("apk", 0, -1).use { out -> fetch(release.apk) { it.copyTo(out) } }
            val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0 // the system adds the answer
            session.commit(PendingIntent.getBroadcast(context, 0, Intent(context, InstallAnswer::class.java), PendingIntent.FLAG_UPDATE_CURRENT or mutable).intentSender)
        }
    } catch (e: Exception) {
        runCatching { installer.abandonSession(id) }
        throw e
    }
}

/** What the system says about an update. Not exported: it opens the screen it is told to. */
class InstallAnswer : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION ->
                intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            PackageInstaller.STATUS_SUCCESS, PackageInstaller.STATUS_FAILURE_ABORTED -> {}
            else -> Toast.makeText(context, "ติดตั้งรุ่นใหม่ไม่สำเร็จ: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}", Toast.LENGTH_LONG).show()
        }
    }
}

/** The version in use, and a button to look for a newer one. */
@Composable
fun VersionRow(m: RemoteModel) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text("รุ่น ${m.version}", Modifier.weight(1f), color = Muted)
    TextButton({ m.checkUpdate(asked = true) }, enabled = !m.updating) { Text(if (m.updating) "กำลังดาวน์โหลดรุ่นใหม่…" else "ตรวจสอบรุ่นใหม่", softWrap = false) }
}

@Composable
fun UpdateDialog(m: RemoteModel) {
    val release = m.release ?: return
    val links = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = { m.release = null },
        title = { Text("มีรุ่นใหม่ ${release.tag}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("รุ่นที่ใช้อยู่ ${m.version}")
                TextButton({ links.openUri(release.page) }) { Text("ดูรายละเอียดของรุ่นนี้") }
            }
        },
        confirmButton = { TextButton({ m.installUpdate(release) }) { Text("ดาวน์โหลดและติดตั้ง") } },
        dismissButton = { TextButton({ m.release = null }) { Text("ภายหลัง") } },
    )
}
