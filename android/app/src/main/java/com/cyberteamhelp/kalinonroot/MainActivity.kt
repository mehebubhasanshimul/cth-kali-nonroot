package com.cyberteamhelp.kalinonroot
import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.*
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.*
import android.webkit.*
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.File

class MainActivity : AppCompatActivity() {
 private lateinit var web: WebView
 @SuppressLint("SetJavaScriptEnabled")
 override fun onCreate(b: Bundle?) {
  super.onCreate(b)
  web = WebView(this)
  web.settings.javaScriptEnabled = true
  web.settings.domStorageEnabled = true
  web.settings.allowFileAccess = true
  web.webViewClient = WebViewClient()
  web.addJavascriptInterface(Bridge(), "CTHNative")
  setContentView(web)
  web.loadUrl("file:///android_asset/index.html")
 }
 override fun onBackPressed() { if (web.canGoBack()) web.goBack() else super.onBackPressed() }
 private fun push(t: String) = runOnUiThread {
  web.evaluateJavascript("window.onNative && window.onNative(" + org.json.JSONObject.quote(t) + ")", null)
 }
 // ---- Root helpers (own-device diagnostics only, fixed allowlist) ----
 private fun suPaths(): List<String> = listOf("/system/bin/su","/system/xbin/su","/sbin/su","/su/bin/su","/data/adb/magisk","/data/adb/ksu","/system/app/Superuser.apk").filter { File(it).exists() }
 private fun runSu(cmd: String, timeoutSec: Long = 15): String {
  return try {
   val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
   val out = StringBuilder()
   val reader = Thread { try { p.inputStream.bufferedReader().forEachLine { if (out.length < 12000) out.append(it).append('\n') } } catch (_: Exception) {} }
   reader.start()
   val done = p.waitFor(timeoutSec, java.util.concurrent.TimeUnit.SECONDS)
   if (!done) { p.destroyForcibly(); return "⏱️ সময় শেষ — Magisk অনুমতি পপআপে Grant দিয়েছো তো?\n$out" }
   reader.join(1000)
   val code = p.exitValue(); val text = out.toString().trim()
   (if (text.isEmpty()) "(কোনো আউটপুট নেই)" else text) + "\n[exit=$code]"
  } catch (e: Exception) { "❌ su চালানো যায়নি: ${e.message}\nফোন রুট করা না থাকলে এটা স্বাভাবিক — Non-Root মোডে সব বাকি ফিচার চলবে।" }
 }
 private fun pushRoot(t: String) = runOnUiThread {
  web.evaluateJavascript("window.onRootResult && window.onRootResult(" + org.json.JSONObject.quote(t) + ")", null)
 }
 private fun need(perms: Array<String>): Boolean {
  val missing = perms.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
  if (missing.isNotEmpty()) { ActivityCompat.requestPermissions(this, missing.toTypedArray(), 42); return true }
  return false
 }
 inner class Bridge {
  @JavascriptInterface fun deviceInfo(): String {
   val am = getSystemService(ActivityManager::class.java); val mi = ActivityManager.MemoryInfo(); am.getMemoryInfo(mi)
   val st = StatFs(Environment.getDataDirectory().path)
   return "📱 ${Build.MANUFACTURER} ${Build.MODEL}\nAndroid ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nRAM ফাঁকা: ${mi.availMem/1048576} MB / মোট ${mi.totalMem/1048576} MB\nStorage ফাঁকা: ${st.availableBytes/1073741824} GB\nCPU: ${Build.SUPPORTED_ABIS.joinToString()}"
  }
  @JavascriptInterface fun rootCheck(): String {
   val paths = listOf("/system/bin/su","/system/xbin/su","/sbin/su","/data/adb/magisk","/system/app/Superuser.apk")
   val found = paths.filter { File(it).exists() }
   val tags = Build.TAGS?.contains("test-keys") == true
   return if (found.isNotEmpty() || tags) "🔐 Root সম্ভাবনা আছে: ${found.joinToString()}${if(tags) " test-keys" else ""}\nনিচের Root সেকশনে অনুমতি চেয়ে ডায়াগনস্টিক চালাতে পারো। এই অ্যাপ নিজে root করে না।"
    else "✅ Root পাওয়া যায়নি — Non-Root মোড ঠিক আছে।\nKali চলবে NetHunter Rootless (proot) দিয়ে। Monitor mode/injection/BadUSB root+kernel ছাড়া হবে না।"
  }
  @JavascriptInterface fun rootStatus(): String {
   val found = suPaths(); val tags = Build.TAGS?.contains("test-keys") == true
   val likely = found.isNotEmpty() || tags
   return org.json.JSONObject()
    .put("rootedLikely", likely)
    .put("found", org.json.JSONArray(found))
    .put("testKeys", tags)
    .put("magisk", File("/data/adb/magisk").exists())
    .toString()
  }
  @JavascriptInterface fun requestRoot(): String {
   Thread { pushRoot("🔐 Root অনুমতি পরীক্ষা (su -c id):\n" + runSu("id")) }.start()
   return "🔐 Magisk পপআপ এলে Grant দাও… (রুট না থাকলে ব্যর্থ হবে, সেটা স্বাভাবিক)"
  }
  // Fixed allowlist: key -> own-device diagnostic command. No arbitrary input reaches the shell.
  @JavascriptInterface fun rootDiag(key: String): String {
   val cmds = mapOf(
    "id" to "id",
    "getprop" to "getprop ro.product.manufacturer; getprop ro.product.model; getprop ro.build.version.release; getprop ro.build.fingerprint; getprop ro.boot.verifiedbootstate",
    "ipaddr" to "ip addr",
    "iw" to "command -v iw >/dev/null && { iw dev; echo ---; iw list 2>/dev/null | grep -A8 'Supported interface modes'; } || echo 'iw টুল এই ফোনে নেই'",
    "nhsystem" to "if [ -d /data/local/nhsystem ]; then ls /data/local/nhsystem; else echo 'NetHunter chroot পাওয়া যায়নি (/data/local/nhsystem নেই) — Full NetHunter ইনস্টল করা নেই, Rootless ব্যবহার করো'; fi",
    "magisk" to "command -v magisk >/dev/null && magisk -v || echo 'magisk কমান্ড পাওয়া যায়নি'",
    "uname" to "uname -a",
    "df" to "df -h /data /sdcard 2>/dev/null || df -h",
    "free" to "free -m 2>/dev/null || grep -E 'MemTotal|MemFree|MemAvailable' /proc/meminfo"
   )
   val cmd = cmds[key] ?: return "❌ এই কমান্ড allowlist-এ নেই। শুধু নিরাপদ ডায়াগনস্টিক কমান্ডই চলে।"
   Thread { pushRoot("$ su -c \"$cmd\"\n" + runSu(cmd)) }.start()
   return "⏳ চলছে: $key … Magisk পপআপ এলে Grant দাও"
  }
  @JavascriptInterface fun wifiMonitorCheck(): String {
   Thread {
    val out = runSu("command -v iw >/dev/null && { iw dev; echo ===MODES===; iw list 2>/dev/null | grep -A10 'Supported interface modes'; } || echo NO_IW")
    val verdict = when {
     out.contains("NO_IW") -> "⚠️ iw টুল নেই — এই ফোনে monitor mode যাচাই/চালু করা যাচ্ছে না।"
     Regex("(?m)^\\s*\\*\\s*monitor\\s*$").containsMatchIn(out) -> "✅ iw বলছে monitor mode supported (কার্নেল/ড্রাইভারে আছে)। তবু আসল injection চলবে কিনা NetHunter কার্নেলের উপর নির্ভর করে — অ্যাপ জোর করে চালু করে না।"
     out.contains("Supported interface modes") -> "❌ iw-এর তালিকায় monitor mode নেই — এই কার্নেল/ড্রাইভার সমর্থন করে না। Root থাকলেও হবে না, NetHunter কার্নেল লাগবে (সব ফোনে নেই)।"
     else -> "⚠️ নিশ্চিত হওয়া গেল না (iw list খালি/ব্যর্থ)। সম্ভবত ড্রাইভার monitor mode দেয় না।"
    }
    pushRoot("📡 WiFi Monitor Capability Check:\n$verdict\n\n--- iw আউটপুট ---\n$out")
   }.start()
   return "📡 যাচাই চলছে… Magisk পপআপ এলে Grant দাও"
  }
  @JavascriptInterface fun wifiInfo(): String {
   val wm = applicationContext.getSystemService(WifiManager::class.java)
   if (!wm.isWifiEnabled) return "📶 WiFi বন্ধ আছে। চালু করে আবার দেখো।"
   @Suppress("DEPRECATION") val i = wm.connectionInfo
   val ip = i.ipAddress; val ipStr = "${ip and 255}.${ip shr 8 and 255}.${ip shr 16 and 255}.${ip shr 24 and 255}"
   return "📶 SSID: ${i.ssid}\nBSSID: ${i.bssid}\nSignal: ${i.rssi} dBm\nLink speed: ${i.linkSpeed} Mbps\nIP: $ipStr\nFrequency: ${i.frequency} MHz"
  }
  @JavascriptInterface fun wifiScan(): String {
   if (need(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))) return "📍 Location অনুমতি দাও, তারপর আবার WiFi স্ক্যান চাপো। (Android নিয়ম)"
   val wm = applicationContext.getSystemService(WifiManager::class.java)
   val recv = object : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
     unregisterReceiver(this)
     try {
      @Suppress("MissingPermission") val list = wm.scanResults.sortedByDescending { it.level }.take(20)
      push("📡 কাছের WiFi (${list.size}):\n" + list.joinToString("\n") { "• ${it.SSID.ifEmpty{"(hidden)"}}  ${it.level} dBm  ch${(it.frequency-2412)/5+1}  ${it.capabilities}" })
     } catch (e: Exception) { push("স্ক্যান ব্যর্থ: ${e.message}") }
    }
   }
   registerReceiver(recv, IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION))
   @Suppress("DEPRECATION") val ok = wm.startScan()
   return if (ok) "📡 স্ক্যান চলছে… একটু অপেক্ষা করো" else "স্ক্যান শুরু হয়নি (throttle হতে পারে), কিছুক্ষণ পর চেষ্টা করো।"
  }
  @JavascriptInterface fun bluetoothInfo(): String {
   if (Build.VERSION.SDK_INT >= 31 && need(arrayOf(Manifest.permission.BLUETOOTH_CONNECT))) return "🔵 Bluetooth অনুমতি দাও, তারপর আবার চাপো।"
   val bm = getSystemService(BluetoothManager::class.java); val ad: BluetoothAdapter? = bm?.adapter
   if (ad == null) return "Bluetooth এই ফোনে নেই।"
   if (!ad.isEnabled) return "🔵 Bluetooth বন্ধ আছে।"
   return try {
    @Suppress("MissingPermission") val bonded = ad.bondedDevices
    "🔵 Bluetooth চালু\nPaired ডিভাইস (${bonded.size}):\n" + bonded.joinToString("\n") { "• ${it.name}  ${it.address}" }
   } catch (e: Exception) { "Bluetooth পড়া যায়নি: ${e.message}" }
  }
  @JavascriptInterface fun openTermux(): String {
   val intent = packageManager.getLaunchIntentForPackage("com.termux")
   return if (intent != null) { startActivity(intent); "⌨️ Termux খুললাম। Kali: nethunter  |  Desktop: nethunter kex &" }
    else "Termux নেই। F-Droid থেকে Termux ইনস্টল করো (Play Store সংস্করণ পুরনো)। তারপর অ্যাপের ইনস্টল ধাপগুলো করো।"
  }
  @JavascriptInterface fun batteryInfo(): String {
   val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    ?: return org.json.JSONObject().put("percent", -1).toString()
   val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
   val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
   val percent = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
   val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
   val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
   val plugged = when (i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) {
    BatteryManager.BATTERY_PLUGGED_AC -> "AC চার্জার"
    BatteryManager.BATTERY_PLUGGED_USB -> "USB"
    BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
    else -> ""
   }
   val health = when (i.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
    BatteryManager.BATTERY_HEALTH_GOOD -> "ভালো (Good)"
    BatteryManager.BATTERY_HEALTH_OVERHEAT -> "⚠️ অতিরিক্ত গরম (Overheat)"
    BatteryManager.BATTERY_HEALTH_DEAD -> "⚠️ নষ্ট (Dead)"
    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "⚠️ Over voltage"
    BatteryManager.BATTERY_HEALTH_COLD -> "ঠান্ডা (Cold)"
    else -> "অজানা"
   }
   return org.json.JSONObject()
    .put("percent", percent)
    .put("charging", charging)
    .put("temperature", i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0)
    .put("voltage", i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) / 1000.0)
    .put("health", health)
    .put("plugged", plugged)
    .put("technology", i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "")
    .toString()
  }
  @JavascriptInterface fun copyText(t: String): String {
   val cm = getSystemService(ClipboardManager::class.java)
   cm.setPrimaryClip(ClipData.newPlainText("cmd", t)); return "কপি হয়েছে"
  }
  @JavascriptInterface fun toast(t: String): String { runOnUiThread { Toast.makeText(this@MainActivity, t, Toast.LENGTH_SHORT).show() }; return "ok" }
 }
}
