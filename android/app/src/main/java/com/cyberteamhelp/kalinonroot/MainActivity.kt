package com.cyberteamhelp.kalinonroot
import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.hardware.ConsumerIrManager
import android.hardware.usb.UsbManager
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.NdefMessage
import android.nfc.tech.Ndef
import android.content.*
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.*
import android.webkit.*
import android.widget.Toast
import android.widget.FrameLayout
import android.widget.TextView
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.provider.Settings
import android.net.ConnectivityManager
import android.net.Uri
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraCharacteristics
import android.media.AudioManager
import androidx.appcompat.app.AppCompatActivity
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.util.Base64
import java.io.*
import java.security.MessageDigest
import java.security.SecureRandom
import java.net.*
import java.util.concurrent.*

class MainActivity : AppCompatActivity() {
 private lateinit var web: WebView
 @Volatile private var terminalProcess: java.lang.Process? = null
 @Volatile private var terminalWriter: BufferedWriter? = null
 @Volatile private var terminalRoot = false
 @Volatile private var torchOn = false
 @Volatile private var nfcReading = false
 @Volatile private var bleScanning = false
 private val terminalLock = Any()
 @SuppressLint("SetJavaScriptEnabled")
 override fun onCreate(b: Bundle?) {
  super.onCreate(b)
  web = WebView(this)
  web.settings.javaScriptEnabled = true
  web.settings.domStorageEnabled = true
  web.settings.allowFileAccess = true
  // Size fix: respect <meta viewport width=device-width> so content fills phone width
  web.settings.useWideViewPort = true
  web.settings.loadWithOverviewMode = false
  web.settings.textZoom = 100
  web.settings.layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
  web.settings.setSupportZoom(false)
  web.settings.builtInZoomControls = false
  web.settings.displayZoomControls = false
  web.setInitialScale(0)
  web.webViewClient = WebViewClient()
  web.addJavascriptInterface(Bridge(), "CTHNative")
  // Fullscreen immersive mobile app + splash
  val frame = FrameLayout(this)
  frame.addView(web, FrameLayout.LayoutParams(-1, -1))
  val splash = TextView(this).apply {
   text = "🐉\nCTH KALI\nMEHEBUB HASAN SHIMUL · CYBER TEAM HELP"
   gravity = Gravity.CENTER; textSize = 26f; setTextColor(Color.WHITE)
   setBackgroundColor(Color.rgb(2, 11, 24))
  }
  frame.addView(splash, FrameLayout.LayoutParams(-1, -1))
  setContentView(frame)
  hideSystemBars()
  web.webViewClient = object : WebViewClient() {
   override fun onPageFinished(view: WebView?, url: String?) {
    splash.animate().alpha(0f).setDuration(450).withEndAction { frame.removeView(splash) }.start()
    hideSystemBars()
   }
  }
  web.loadUrl("file:///android_asset/index.html")
 }
 private fun hideSystemBars() {
  try {
   if (Build.VERSION.SDK_INT >= 30) {
    window.setDecorFitsSystemWindows(false)
    window.insetsController?.let {
     it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
     it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
   } else {
    @Suppress("DEPRECATION")
    window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
     or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
     or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
   }
  } catch (_: Exception) {}
 }
 override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); if (hasFocus) hideSystemBars() }
 override fun onBackPressed() { if (web.canGoBack()) web.goBack() else super.onBackPressed() }
 override fun onPause() {
  super.onPause()
  if (nfcReading) { try { NfcAdapter.getDefaultAdapter(this)?.disableReaderMode(this) } catch (_: Exception) {}; nfcReading = false }
 }
 override fun onDestroy() { stopTerminalInternal(); super.onDestroy() }
 // ---- Real in-app terminal: persistent Android sh, or su when rooted ----
 private fun pushTerminal(t: String) = runOnUiThread {
  if (::web.isInitialized) web.evaluateJavascript(
   "window.onTerminalData && window.onTerminalData(" + org.json.JSONObject.quote(t) + ")", null)
 }
 private fun pushTerminalState(t: String) = runOnUiThread {
  if (::web.isInitialized) web.evaluateJavascript(
   "window.onTerminalState && window.onTerminalState(" + org.json.JSONObject.quote(t) + ")", null)
 }
 private fun stopTerminalInternal() {
  synchronized(terminalLock) {
   try { terminalWriter?.close() } catch (_: Exception) {}
   val proc = terminalProcess
   terminalWriter = null; terminalProcess = null
   if (proc != null) {
    try { proc.destroy() } catch (_: Exception) {}
    try {
     if (!proc.waitFor(700, TimeUnit.MILLISECONDS) && Build.VERSION.SDK_INT >= 26) proc.destroyForcibly()
    } catch (_: Exception) {}
   }
  }
 }
 private fun startTerminalInternal(root: Boolean): String {
  synchronized(terminalLock) {
   val alive = terminalProcess?.isAlive == true
   if (alive && terminalRoot == root && terminalWriter != null) return "✅ টার্মিনাল আগেই চালু আছে (${if (root) "su" else "sh"})"
   stopTerminalInternal()
   terminalRoot = root
   return try {
    val pb = if (root) ProcessBuilder("su") else ProcessBuilder("/system/bin/sh")
    pb.directory(filesDir)
    pb.redirectErrorStream(true)
    val env = pb.environment()
    env["HOME"] = filesDir.absolutePath
    env["TERM"] = "xterm-256color"
    env["PS1"] = "cth@kali:\\w\\$ "
    env["CTH_KALI"] = "1.9.0"
    env["PATH"] = "/system/bin:/system/xbin:/vendor/bin:" + (env["PATH"] ?: "")
    val proc = pb.start()
    terminalProcess = proc
    terminalWriter = BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8))
    Thread {
     try {
      val input = proc.inputStream
      val buf = ByteArray(4096)
      while (true) {
       val n = input.read(buf)
       if (n < 0) break
       if (n > 0) pushTerminal(String(buf, 0, n, Charsets.UTF_8))
      }
     } catch (_: Exception) {
     } finally {
      if (terminalProcess === proc) {
       terminalProcess = null; terminalWriter = null
       pushTerminalState("⏹️ টার্মিনাল বন্ধ")
       pushTerminal("\n[terminal exited]\n")
      }
     }
    }.apply { isDaemon = true; start() }
    // Show starting directory through the same completion marker the UI parses.
    terminalWriter?.apply {
     write("alias ll='ls -la'; alias cls='clear'; alias ports='ss -tuln 2>/dev/null || netstat -tuln'; alias myip='ip addr | grep inet'; alias batt='dumpsys battery | head -20'\n"); write("echo __CTH_DONE__:\$?:\$PWD\n"); flush()
    }
    if (root) "🔐 Root shell (su) চালু — Magisk অনুমতি লাগতে পারে। Full NetHunter থাকলে: bootkali"
    else "✅ Android shell (sh) চালু। Kali কমান্ডের জন্য Termux-এ nethunter ব্যবহার করো।"
   } catch (e: Exception) {
    terminalProcess = null; terminalWriter = null
    if (root) "❌ su shell চালু হয়নি: ${e.message}\nফোন রুট করা না থাকলে Non-Root (sh) মোড ব্যবহার করো।"
    else "❌ shell চালু হয়নি: ${e.message}"
   }
  }
 }
 private fun terminalBlocked(cmd: String): Boolean {
  val c = cmd.lowercase()
  return listOf("accounts.db", "keystore", "shared_prefs", "cookies", "login data").any { c.contains(it) } ||
   Regex("""cat\s+[^|;]*shadow""").containsMatchIn(c) ||
   Regex("""/data/data/\S*(password|token|cookie)""").containsMatchIn(c)
 }
 private fun terminalDanger(cmd: String): Boolean {
  val c = cmd.lowercase()
  return Regex("""(^|[;&|]\s*)(rm|dd|mkfs(\.\w+)?|reboot|shutdown|poweroff|halt|killall|chmod\s+-r|chown\s+-r|setenforce\s+0)\b""").containsMatchIn(c) ||
   Regex(""">\s*/dev/(sd|mmc|block)""").containsMatchIn(c) || c.contains(":(){")
 }
 private fun pinPrefs() = getSharedPreferences("cth_lock", Context.MODE_PRIVATE)
 private fun hashPin(saltB64: String, pin: String): String {
  val salt = Base64.decode(saltB64, Base64.NO_WRAP)
  val digest = MessageDigest.getInstance("SHA-256")
  digest.update(salt)
  val out = digest.digest(pin.toByteArray(Charsets.UTF_8))
  return Base64.encodeToString(out, Base64.NO_WRAP)
 }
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
 private fun pushNet(t: String) = runOnUiThread {
  web.evaluateJavascript("window.onNetResult && window.onNetResult(" + org.json.JSONObject.quote(t) + ")", null)
 }
 private fun pushFlipper(t: String) = runOnUiThread {
  if (::web.isInitialized) web.evaluateJavascript(
   "window.onFlipperResult && window.onFlipperResult(" + org.json.JSONObject.quote(t) + ")", null)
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

  @JavascriptInterface fun appVersion(): String = "2.1.0"
  @JavascriptInterface fun terminalStart(root: Boolean): String = startTerminalInternal(root)
  @JavascriptInterface fun terminalStop(): String {
   stopTerminalInternal(); pushTerminalState("⏹️ থামানো")
   return "⏹️ টার্মিনাল থামানো হয়েছে"
  }
  @JavascriptInterface fun terminalSend(command: String, root: Boolean, confirmed: Boolean): String {
   val cmd = command.trim()
   if (cmd.isEmpty()) return "❌ খালি কমান্ড"
   if (cmd.length > 2000) return "❌ কমান্ড বেশি বড়"
   if (terminalBlocked(cmd)) return "⛔ ব্লক: অন্যের পাসওয়ার্ড/কুকি/কীস্টোর/অ্যাকাউন্ট ডেটা পড়া যাবে না।"
   if (terminalDanger(cmd) && !confirmed) return "NEED_CONFIRM: ধ্বংসাত্মক কমান্ডে নিশ্চিতকরণ লাগবে"
   val started = startTerminalInternal(root)
   synchronized(terminalLock) {
    val writer = terminalWriter ?: return started
    return try {
     writer.write(cmd)
     writer.write("\n")
     writer.write("echo __CTH_DONE__:\$?:\$PWD\n")
     writer.flush()
     ""
    } catch (e: Exception) {
     "❌ কমান্ড পাঠানো যায়নি: ${e.message}"
    }
   }
  }
  @JavascriptInterface fun hasPin(): Boolean =
   pinPrefs().contains("pin_hash") && pinPrefs().contains("pin_salt")
  @JavascriptInterface fun setPin(pin: String): String {
   if (!pin.matches(Regex("\\d{4,8}"))) return "❌ PIN ৪–৮ সংখ্যা হতে হবে"
   val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
   val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
   pinPrefs().edit()
    .putString("pin_salt", saltB64)
    .putString("pin_hash", hashPin(saltB64, pin))
    .apply()
   return "✅ PIN সেট হয়েছে (salt-সহ SHA-256 হ্যাশ private storage-এ)"
  }
  @JavascriptInterface fun verifyPin(pin: String): Boolean {
   val prefs = pinPrefs()
   val salt = prefs.getString("pin_salt", null) ?: return false
   val expected = prefs.getString("pin_hash", null) ?: return false
   return try {
    MessageDigest.isEqual(
     Base64.decode(expected, Base64.NO_WRAP),
     Base64.decode(hashPin(salt, pin), Base64.NO_WRAP))
   } catch (_: Exception) { false }
  }
  @JavascriptInterface fun removePin(pin: String): String {
   if (!verifyPin(pin)) return "❌ বর্তমান PIN মিলেনি"
   pinPrefs().edit().remove("pin_hash").remove("pin_salt").apply()
   return "✅ PIN মুছে ফেলা হয়েছে"
  }
  @JavascriptInterface fun biometricStatus(): String {
   if (Build.VERSION.SDK_INT < 28) return "Android 9+ লাগবে"
   val manager = getSystemService(BiometricManager::class.java)
    ?: return "বায়োমেট্রিক সার্ভিস পাওয়া যায়নি"
   val result = if (Build.VERSION.SDK_INT >= 30) {
    manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
   } else {
    @Suppress("DEPRECATION") manager.canAuthenticate()
   }
   return when (result) {
    BiometricManager.BIOMETRIC_SUCCESS -> "পাওয়া যাচ্ছে ✅"
    BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "এই ফোনে বায়োমেট্রিক হার্ডওয়্যার নেই"
    BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "বায়োমেট্রিক এখন অনুপলব্ধ"
    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "ফোনে ফিঙ্গারপ্রিন্ট/ফেস সেটআপ করা নেই"
    else -> "বায়োমেট্রিক ব্যবহার করা যাচ্ছে না"
   }
  }
  @JavascriptInterface fun biometricUnlock(): String {
   if (Build.VERSION.SDK_INT < 28) return "⚠️ বায়োমেট্রিকের জন্য Android 9+ লাগবে। PIN দাও।"
   if (biometricStatus() != "পাওয়া যাচ্ছে ✅") return "⚠️ বায়োমেট্রিক: ${biometricStatus()}। PIN দাও।"
   runOnUiThread {
    val prompt = BiometricPrompt.Builder(this@MainActivity)
     .setTitle("CTH KALI আনলক")
     .setSubtitle("ফিঙ্গারপ্রিন্ট বা ফেস দিয়ে আনলক করো")
     .setNegativeButton("PIN ব্যবহার করবো", mainExecutor) { _, _ ->
      web.evaluateJavascript(
       "window.onBiometricResult && window.onBiometricResult(false," +
        org.json.JSONObject.quote("PIN দিয়ে আনলক করো") + ")", null)
     }
     .apply {
      if (Build.VERSION.SDK_INT >= 30) {
       setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
      }
     }
     .build()
    prompt.authenticate(
     CancellationSignal(),
     mainExecutor,
     object : BiometricPrompt.AuthenticationCallback() {
      override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
       web.evaluateJavascript(
        "window.onBiometricResult && window.onBiometricResult(true," +
         org.json.JSONObject.quote("✅ বায়োমেট্রিক আনলক হয়েছে") + ")", null)
      }
      override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
       web.evaluateJavascript(
        "window.onBiometricResult && window.onBiometricResult(false," +
         org.json.JSONObject.quote("⚠️ বায়োমেট্রিক ব্যর্থ: $errString") + ")", null)
      }
      override fun onAuthenticationFailed() {
       web.evaluateJavascript(
        "window.onBiometricResult && window.onBiometricResult(false," +
         org.json.JSONObject.quote("❌ বায়োমেট্রিক মিলেনি, আবার চেষ্টা করো বা PIN দাও") + ")", null)
      }
     })
   }
   return "👆 বায়োমেট্রিক যাচাই খুলছি…"
  }
  @JavascriptInterface fun networkStatus(): String {
   val wm = applicationContext.getSystemService(WifiManager::class.java)
   @Suppress("DEPRECATION") val info = try { wm.connectionInfo } catch (_: Exception) { null }
   val ipInt = info?.ipAddress ?: 0
   val ip = "${ipInt and 255}.${ipInt shr 8 and 255}.${ipInt shr 16 and 255}.${ipInt shr 24 and 255}"
   val bm = getSystemService(BluetoothManager::class.java)
   val adapter: BluetoothAdapter? = bm?.adapter
   val paired = try {
    if (adapter?.isEnabled == true &&
     (Build.VERSION.SDK_INT < 31 ||
      ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.BLUETOOTH_CONNECT) ==
       PackageManager.PERMISSION_GRANTED)) adapter.bondedDevices.size else 0
   } catch (_: Exception) { 0 }
   val batt = try { org.json.JSONObject(batteryInfo()) } catch (_: Exception) { org.json.JSONObject() }
   return org.json.JSONObject()
    .put("wifiEnabled", wm.isWifiEnabled)
    .put("ssid", (info?.ssid ?: "").trim('"'))
    .put("rssi", info?.rssi ?: -100)
    .put("ip", if (ipInt == 0) "—" else ip)
    .put("bluetoothAvailable", adapter != null)
    .put("bluetoothEnabled", adapter?.isEnabled == true)
    .put("pairedCount", paired)
    .put("rootLikely", suPaths().isNotEmpty() || Build.TAGS?.contains("test-keys") == true)
    .put("batteryPercent", batt.optInt("percent", -1))
    .put("charging", batt.optBoolean("charging", false))
    .toString()
  }
  @JavascriptInterface fun runInTermux(cmd: String): String {
   val c = cmd.trim()
   if (c.isEmpty() || c.length > 500 || c.contains("\n")) return "❌ কমান্ড খালি/বেশি বড়/একাধিক লাইন — নিরাপত্তার জন্য এক লাইনের কমান্ড দাও।"
   // Always copy first: guaranteed fallback if RUN_COMMAND permission is off.
   try { val cm = getSystemService(ClipboardManager::class.java); cm.setPrimaryClip(ClipData.newPlainText("cmd", c)) } catch (_: Exception) {}
   if (packageManager.getLaunchIntentForPackage("com.termux") == null)
    return "❌ Termux ইনস্টল নেই। F-Droid থেকে Termux ইনস্টল করো।\n📋 কমান্ড কপি করে রেখেছি: $c"
   return try {
    val i = Intent("com.termux.RUN_COMMAND").apply {
     setClassName("com.termux", "com.termux.app.RunCommandService")
     putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
     putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", c))
     putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home")
     putExtra("com.termux.RUN_COMMAND_BACKGROUND", false)
     putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0")
    }
    startService(i)
    "▶️ Termux-এ পাঠালাম: $c\n(📋 কপিও করা আছে। কিছু না হলে নিচের allow-external-apps সেটআপ করো, তারপর আবার চাপো — অথবা Termux খুলে পেস্ট করো।)"
   } catch (e: Exception) {
    "⚠️ Termux সরাসরি কমান্ড নেয়নি (${e.javaClass.simpleName})। সাধারণ কারণ: allow-external-apps বন্ধ।\n📋 কমান্ড কপি করা আছে — Termux খুলে পেস্ট করো, অথবা একবার এই সেটআপ করো:\nmkdir -p ~/.termux && echo 'allow-external-apps=true' >> ~/.termux/termux.properties\nতারপর Termux পুরোপুরি বন্ধ করে আবার খোলো।"
   }
  }
  @JavascriptInterface fun openKeX(): String {
   for (pkg in listOf("com.offsec.nethunter.kex", "com.offsec.nethunter")) {
    val i = packageManager.getLaunchIntentForPackage(pkg)
    if (i != null) { startActivity(i); return "🖥️ NetHunter KeX খুললাম। আগে Termux-এ চালাও: nethunter kex &\nতারপর KeX-এ localhost:5901 + তোমার KeX পাসওয়ার্ড দিয়ে কানেক্ট করো।" }
   }
   return "❌ NetHunter KeX অ্যাপ পাওয়া যায়নি। F-Droid / Kali Store থেকে 'NetHunter KeX' ইনস্টল করো।\nতারপর Termux-এ: nethunter kex passwd (পাসওয়ার্ড সেট) → nethunter kex & → KeX অ্যাপে localhost:5901"
  }
  @JavascriptInterface fun networkScan(): String {
   Thread {
    try {
     val wm = applicationContext.getSystemService(WifiManager::class.java)
     @Suppress("DEPRECATION") val ipInt = wm.connectionInfo.ipAddress
     if (ipInt == 0) { pushNet("❌ WiFi-তে যুক্ত নেই। নিজের WiFi-তে যুক্ত হয়ে আবার স্ক্যান করো।"); return@Thread }
     val base = "${ipInt and 255}.${ipInt shr 8 and 255}.${ipInt shr 16 and 255}"
     val myIp = "$base.${ipInt shr 24 and 255}"
     pushNet("📡 নিজের নেটওয়ার্ক স্ক্যান চলছে: $base.0/24 (আমার IP $myIp)…")
     val pool = Executors.newFixedThreadPool(32)
     val found = ConcurrentLinkedQueue<String>()
     val latch = CountDownLatch(254)
     for (h in 1..254) {
      val ip = "$base.$h"
      pool.execute {
       try {
        val addr = InetAddress.getByName(ip)
        if (addr.isReachable(450)) {
         val name = try { addr.canonicalHostName } catch (_: Exception) { ip }
         found.add(ip + if (name != ip) "  ($name)" else "" + if (ip == myIp) "  ← এই ফোন" else "")
        }
       } catch (_: Exception) {} finally { latch.countDown() }
      }
     }
     latch.await(25, TimeUnit.SECONDS); pool.shutdownNow()
     val arp = try { File("/proc/net/arp").readLines().drop(1).mapNotNull {
       val f = it.trim().split(Regex("\\s+")); if (f.size >= 4 && f[3] != "00:00:00:00:00:00") f[0] to f[3] else null }.toMap()
     } catch (_: Exception) { emptyMap() }
     val sorted = found.sortedBy { it.substringBefore(" ").substringAfterLast(".").toIntOrNull() ?: 0 }
     pushNet("📡 নিজের WiFi-তে পাওয়া ডিভাইস (${sorted.size}):\n" +
      if (sorted.isEmpty()) "কিছু পাওয়া যায়নি — রাউটার client isolation চালু থাকতে পারে।"
      else sorted.joinToString("\n") { ip -> "• $ip" + (arp[ip.substringBefore(" ")]?.let { "  MAC $it" } ?: "") } +
      "\n\n⚠️ শুধু নিজের নেটওয়ার্ক। অচেনা ডিভাইস দেখলে রাউটার পাসওয়ার্ড বদলাও (WPA2/WPA3, WPS বন্ধ)। MAC সব ফোনে পাওয়া যায় না (Android সীমাবদ্ধতা)।")
    } catch (e: Exception) { pushNet("❌ স্ক্যান ব্যর্থ: ${e.message}") }
   }.start()
   return "📡 স্ক্যান শুরু… ৫-১৫ সেকেন্ড লাগতে পারে"
  }
  @JavascriptInterface fun portCheck(host: String, portsCsv: String): String {
   val h = host.trim()
   if (!h.matches(Regex("[A-Za-z0-9.\\-]{1,253}"))) return "❌ ঠিকানা ঠিক নয়। শুধু নিজের ডিভাইস/সার্ভারের IP বা ডোমেইন দাও।"
   val ports = portsCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..65535 }.distinct().take(20)
   if (ports.isEmpty()) return "❌ পোর্ট দাও, যেমন 22,80,443"
   Thread {
    val sb = StringBuilder("🔌 Port check: $h (শুধু নিজের/অনুমতিপ্রাপ্ত হোস্ট)\n")
    for (port in ports) {
     val t0 = System.currentTimeMillis()
     val open = try { Socket().use { it.connect(InetSocketAddress(h, port), 900); true } } catch (_: Exception) { false }
     sb.append(if (open) "✅ $port খোলা (${System.currentTimeMillis()-t0}ms)\n" else "— $port বন্ধ/সাড়া নেই\n")
    }
    sb.append("বন্ধ মানে ফায়ারওয়াল/সার্ভিস বন্ধ থাকতে পারে। অন্যের সিস্টেমে অনুমতি ছাড়া স্ক্যান কোরো না।")
    pushNet(sb.toString())
   }.start()
   return "🔌 চেক চলছে: $h …"
  }
  @JavascriptInterface fun dnsLookup(host: String): String {
   val h = host.trim().removePrefix("https://").removePrefix("http://").substringBefore("/")
   if (!h.matches(Regex("[A-Za-z0-9.\\-]{1,253}"))) return "❌ ডোমেইন ঠিক নয়।"
   Thread {
    try {
     val all = InetAddress.getAllByName(h)
     pushNet("🌐 DNS: $h\n" + all.joinToString("\n") { "• ${it.hostAddress}  (${it.canonicalHostName})" } +
      "\nMX/TXT/NS রেকর্ডের জন্য Kali-তে: dig $h MX")
    } catch (e: Exception) { pushNet("❌ DNS পাওয়া যায়নি: $h (${e.message})") }
   }.start()
   return "🌐 DNS দেখছি: $h …"
  }
  @JavascriptInterface fun whoisLookup(domain: String): String {
   val d = domain.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore("/")
   if (!d.matches(Regex("[a-z0-9.\\-]{3,253}"))) return "❌ ডোমেইন ঠিক নয়।"
   Thread {
    fun query(server: String, q: String): String = Socket().use { s ->
     s.connect(InetSocketAddress(server, 43), 6000); s.soTimeout = 8000
     s.getOutputStream().write((q + "\r\n").toByteArray())
     s.getInputStream().bufferedReader().readText().take(7000)
    }
    try {
     var out = query("whois.iana.org", d)
     val refer = Regex("(?im)^refer:\\s*(\\S+)").find(out)?.groupValues?.get(1)
     if (refer != null) { try { out = query(refer, d) } catch (_: Exception) {} }
     val keep = out.lines().filter { l ->
      l.matches(Regex("(?i)^(domain|registrar|creation date|created|expiry|registry expiry date|updated date|name server|status|registrant organization|registrant country|refer|organisation|org-name|country):.*"))
     }.take(30)
     pushNet("🔎 WHOIS: $d\n" + if (keep.isNotEmpty()) keep.joinToString("\n") else out.take(2500))
    } catch (e: Exception) { pushNet("❌ WHOIS ব্যর্থ (${e.message})। Kali-তে চালাও: whois $d") }
   }.start()
   return "🔎 WHOIS দেখছি: $d …"
  }

  @JavascriptInterface fun wifiSignal(): String {
   val wm = applicationContext.getSystemService(WifiManager::class.java)
   if (!wm.isWifiEnabled) return org.json.JSONObject().put("rssi", -100).put("ssid", "").toString()
   @Suppress("DEPRECATION") val i = wm.connectionInfo
   return org.json.JSONObject().put("rssi", i.rssi).put("ssid", i.ssid ?: "")
    .put("linkSpeed", i.linkSpeed).put("frequency", i.frequency).toString()
  }
  @JavascriptInterface fun openCamera(): String {
   return try {
    val i = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
    startActivity(i); "📷 ক্যামেরা খুললাম। QR স্ক্যানের জন্য ফোনের ক্যামেরা/QR স্ক্যানার অ্যাপ ব্যবহার করো — লিংক খোলার আগে ঠিকানা যাচাই করো (ফিশিং সতর্কতা)।"
   } catch (e: Exception) { "❌ ক্যামেরা খোলা যায়নি: ${e.message}" }
  }

  private fun pushTools(t: String) = runOnUiThread {
   web.evaluateJavascript("window.onToolsResult && window.onToolsResult(" + org.json.JSONObject.quote(t) + ")", null)
  }
  @JavascriptInterface fun deviceFull(): String {
   val am = getSystemService(ActivityManager::class.java); val mi = ActivityManager.MemoryInfo(); am.getMemoryInfo(mi)
   val st = StatFs(Environment.getDataDirectory().path)
   val dm = resources.displayMetrics
   val sensors = try { getSystemService(SensorManager::class.java).getSensorList(android.hardware.Sensor.TYPE_ALL) } catch (_: Exception) { emptyList() }
   val cams = try { getSystemService(CameraManager::class.java).cameraIdList } catch (_: Exception) { emptyArray<String>() }
   val batt = try { org.json.JSONObject(batteryInfo()) } catch (_: Exception) { org.json.JSONObject() }
   return "📱 ${Build.MANUFACTURER} ${Build.BRAND} ${Build.MODEL} (${Build.DEVICE})\n" +
    "Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT} · Security patch ${Build.VERSION.SECURITY_PATCH}\n" +
    "CPU: ${Runtime.getRuntime().availableProcessors()} cores · ${Build.SUPPORTED_ABIS.joinToString()} · ${Build.HARDWARE}\n" +
    "RAM: ফাঁকা ${mi.availMem/1048576} MB / মোট ${mi.totalMem/1048576} MB\n" +
    "Storage: ফাঁকা ${st.availableBytes/1073741824} GB / মোট ${st.totalBytes/1073741824} GB\n" +
    "Display: ${dm.widthPixels}×${dm.heightPixels} · ${dm.densityDpi} dpi\n" +
    "Sensors (${sensors.size}): " + sensors.take(14).joinToString(", ") { it.name } + "\n" +
    "Camera: ${cams.size}টি (${cams.joinToString()})\n" +
    "Battery: ${batt.optInt("percent",-1)}% · ${batt.optDouble("temperature",0.0)}°C · ${batt.optDouble("voltage",0.0)}V · Health ${batt.optString("health")}\n" +
    "Kernel: ${System.getProperty("os.version")}\nFingerprint: ${Build.FINGERPRINT}"
  }
  @JavascriptInterface fun netDetails(): String {
   val wm = applicationContext.getSystemService(WifiManager::class.java)
   @Suppress("DEPRECATION") val dhcp = try { wm.dhcpInfo } catch (_: Exception) { null }
   fun ipStr(v: Int) = "${v and 255}.${v shr 8 and 255}.${v shr 16 and 255}.${v shr 24 and 255}"
   val cm = getSystemService(ConnectivityManager::class.java)
   val lp = try { cm.getLinkProperties(cm.activeNetwork) } catch (_: Exception) { null }
   val dns = lp?.dnsServers?.joinToString { it.hostAddress ?: "" } ?: ""
   val addrs = lp?.linkAddresses?.joinToString { it.toString() } ?: ""
   @Suppress("DEPRECATION") val info = try { wm.connectionInfo } catch (_: Exception) { null }
   return "📶 SSID: ${info?.ssid ?: "—"}\nLocal IP: ${if (dhcp!=null) ipStr(dhcp.ipAddress) else "—"}\n" +
    "Gateway: ${if (dhcp!=null) ipStr(dhcp.gateway) else "—"}\nNetmask: ${if (dhcp!=null) ipStr(dhcp.netmask) else "—"}\n" +
    "DNS: ${if (dns.isNotEmpty()) dns else if (dhcp!=null) ipStr(dhcp.dns1)+", "+ipStr(dhcp.dns2) else "—"}\n" +
    "Addresses: $addrs\nSignal: ${info?.rssi ?: -100} dBm · Link ${info?.linkSpeed ?: 0} Mbps · ${info?.frequency ?: 0} MHz\nBSSID: ${info?.bssid ?: "—"}"
  }
  @JavascriptInterface fun publicIp(): String {
   Thread {
    val out = try {
     val c = URL("https://api.ipify.org").openConnection() as HttpURLConnection
     c.connectTimeout = 6000; c.readTimeout = 6000
     "🌍 Public IP: " + c.inputStream.bufferedReader().readText().trim() + "\n(এটা তোমার ইন্টারনেট সংযোগের বাইরের ঠিকানা)"
    } catch (e: Exception) { "❌ Public IP পাওয়া যায়নি (ইন্টারনেট আছে তো?): ${e.message}" }
    pushTools(out)
   }.start()
   return "🌍 Public IP দেখছি…"
  }
  @JavascriptInterface fun speedTest(): String {
   Thread {
    val out = try {
     val bytes = 5000000
     val c = URL("https://speed.cloudflare.com/__down?bytes=$bytes").openConnection() as HttpURLConnection
     c.connectTimeout = 8000; c.readTimeout = 20000
     val t0 = System.currentTimeMillis(); var total = 0L
     c.inputStream.use { input -> val buf = ByteArray(65536); while (true) { val n = input.read(buf); if (n < 0) break; total += n } }
     val sec = (System.currentTimeMillis() - t0) / 1000.0
     val mbps = if (sec > 0) total * 8.0 / sec / 1000000.0 else 0.0
     "🚀 ডাউনলোড স্পিড: ${String.format("%.1f", mbps)} Mbps\n(${total/1048576} MB, ${String.format("%.1f", sec)} সেকেন্ড, Cloudflare টেস্ট ফাইল)\nআপলোড/পিংসহ পুরো টেস্ট: fast.com"
    } catch (e: Exception) { "❌ স্পিড টেস্ট ব্যর্থ: ${e.message}\nfast.com বাটনে পুরো টেস্ট করো।" }
    pushTools(out)
   }.start()
   return "🚀 স্পিড টেস্ট চলছে (৫ MB ডাউনলোড)…"
  }
  private fun dirSize(f: File, depth: Int = 0): Long {
   if (depth > 4) return 0
   return try {
    if (f.isFile) f.length() else f.listFiles()?.sumOf { dirSize(it, depth + 1) } ?: 0
   } catch (_: Exception) { 0 }
  }
  @JavascriptInterface fun clearCache(): String {
   var freed = 0L
   listOf(cacheDir, externalCacheDir).filterNotNull().forEach { d ->
    freed += dirSize(d)
    try { d.deleteRecursively(); d.mkdirs() } catch (_: Exception) {}
   }
   return "🧹 নিজের অ্যাপের ক্যাশ পরিষ্কার: ${freed/1048576} MB মুক্ত হলো।\nঅন্য অ্যাপের ক্যাশ Android অনুমতি ছাড়া মোছা যায় না — Settings → Apps → অ্যাপ → Storage → Clear cache।"
  }
  @JavascriptInterface fun storageScan(): String {
   Thread {
    val base = Environment.getExternalStorageDirectory()
    val names = listOf("Download","DCIM","Pictures","Movies","Music","Documents","Android/media","WhatsApp","Telegram")
    val rows = names.map { n -> n to dirSize(File(base, n)) }.filter { it.second > 0 }.sortedByDescending { it.second }
    val st = StatFs(Environment.getDataDirectory().path)
    pushTools("💾 স্টোরেজ: ফাঁকা ${st.availableBytes/1073741824} GB / মোট ${st.totalBytes/1073741824} GB\n" +
     if (rows.isEmpty()) "বড় ফোল্ডার পড়া যায়নি (অনুমতি/ফোনের সীমা)। Settings → Storage দেখো।"
     else rows.joinToString("\n") { "• ${it.first}: ${it.second/1048576} MB" } +
     "\n\nবড় ফাইল মুছতে ফাইল ম্যানেজারে ওই ফোল্ডার খোলো। জরুরি ফাইল আগে ব্যাকআপ নাও।")
   }.start()
   return "💾 স্টোরেজ বিশ্লেষণ চলছে…"
  }
  @JavascriptInterface fun ramClean(): String {
   val am = getSystemService(ActivityManager::class.java)
   fun avail(): Long { val mi = ActivityManager.MemoryInfo(); am.getMemoryInfo(mi); return mi.availMem / 1048576 }
   val before = avail()
   try { am.killBackgroundProcesses(packageName) } catch (_: Exception) {}
   System.gc()
   val after = avail()
   return "🧠 RAM: আগে ফাঁকা $before MB → এখন $after MB\nসৎ কথা: Android নিজেই RAM সামলায়; অন্য অ্যাপ জোর করে বন্ধ করলে ব্যাটারি বেশি খরচ হয়। আসল ফাস্ট মেথড নিচে লেখা আছে।"
  }
  @JavascriptInterface fun appScan(): String {
   Thread {
    try {
     val pm = packageManager
     val apps = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
     val dangerous = listOf("android.permission.READ_SMS","android.permission.RECEIVE_SMS","android.permission.READ_CONTACTS",
      "android.permission.RECORD_AUDIO","android.permission.CAMERA","android.permission.ACCESS_FINE_LOCATION",
      "android.permission.SYSTEM_ALERT_WINDOW","android.permission.BIND_ACCESSIBILITY_SERVICE","android.permission.REQUEST_INSTALL_PACKAGES")
     data class Row(val label: String, val pkg: String, val score: Int, val why: String)
     val rows = mutableListOf<Row>()
     for (p in apps) {
      if ((p.applicationInfo?.flags ?: 0) and android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0) continue
      val perms = (p.requestedPermissions ?: emptyArray()).toList()
      val hits = dangerous.filter { perms.contains(it) }
      val installer = try {
       if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(p.packageName).installingPackageName
       else @Suppress("DEPRECATION") pm.getInstallerPackageName(p.packageName)
      } catch (_: Exception) { null }
      val sideload = installer == null || installer == "com.android.packageinstaller" || installer.contains("chrome")
      var score = hits.size * 2 + if (sideload) 3 else 0
      if (perms.contains("android.permission.BIND_ACCESSIBILITY_SERVICE")) score += 4
      if (score >= 5) {
       val label = try { pm.getApplicationLabel(p.applicationInfo!!).toString() } catch (_: Exception) { p.packageName }
       rows.add(Row(label, p.packageName, score,
        (if (sideload) "Play Store-এর বাইরে থেকে ইনস্টল; " else "") + "সংবেদনশীল অনুমতি ${hits.size}টি"))
      }
     }
     rows.sortByDescending { it.score }
     pushTools("🛡️ অ্যাপ স্ক্যান: ${apps.size}টি অ্যাপ দেখলাম, সন্দেহজনক চিহ্ন ${rows.size}টিতে\n" +
      if (rows.isEmpty()) "✅ বড় সন্দেহজনক চিহ্ন পাইনি। তবু Play Protect স্ক্যান চালাও।"
      else rows.take(15).joinToString("\n") { "⚠️ ${it.label} (${it.pkg})\n   ${it.why}" } +
      "\n\n⚠️ এটা ভাইরাস নিশ্চিত করে না — শুধু সন্দেহের চিহ্ন। অচেনা অ্যাপ হলে আনইনস্টল করো, তারপর Play Store → Play Protect → Scan চালাও।")
    } catch (e: Exception) { pushTools("❌ স্ক্যান ব্যর্থ: ${e.message}") }
   }.start()
   return "🛡️ ইনস্টল করা অ্যাপ স্ক্যান চলছে…"
  }
  private fun openIntent(i: Intent, ok: String, fail: String): String =
   try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); ok } catch (e: Exception) { fail }
  @JavascriptInterface fun openDev(): String = openIntent(
   Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
   "👨‍💻 Developer Options খুললাম। না থাকলে About phone → Build number-এ ৭ বার ট্যাপ করো।",
   "❌ Developer Options সরাসরি খোলা গেল না। Settings → About phone → Build number ৭ বার ট্যাপ → Developer options।")
  @JavascriptInterface fun openAbout(): String = openIntent(
   Intent(Settings.ACTION_DEVICE_INFO_SETTINGS), "📱 About Phone খুললাম। Build number-এ ৭ বার ট্যাপে Developer Options চালু হয়।",
   "❌ About Phone খোলা গেল না। Settings থেকে যাও।")
  @JavascriptInterface fun openBatteryOpt(): String = openIntent(
   Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
   "🔋 Battery Optimization খুললাম। Termux/NetHunter-কে Don't optimize দিলে ব্যাকগ্রাউন্ডে বন্ধ হবে না।",
   "❌ খোলা গেল না। Settings → Battery → Battery optimization।")
  @JavascriptInterface fun openAutostart(): String {
   val comps = listOf(
    ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
    ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
    ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"))
   for (c in comps) {
    try { startActivity(Intent().setComponent(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return "🚀 Autostart সেটিংস খুললাম। Termux-এর Autostart চালু রাখো।" } catch (_: Exception) {}
   }
   return "ℹ️ এই ফোনে সরাসরি Autostart পেজ পাইনি। MIUI: Settings → Apps → Permissions → Autostart। অন্য ফোনে Settings-এ 'autostart' খুঁজো।"
  }
  @JavascriptInterface fun openSecurity(): String = openIntent(
   Intent(Settings.ACTION_SECURITY_SETTINGS), "🛡️ Security Settings খুললাম।", "❌ খোলা গেল না। Settings → Security।")
  @JavascriptInterface fun openAccessibility(): String = openIntent(
   Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
   "♿ Accessibility খুললাম। ⚠️ অচেনা অ্যাপকে Accessibility অনুমতি দিও না — এটা সবচেয়ে শক্তিশালী অনুমতিগুলোর একটি।",
   "❌ খোলা গেল না। Settings → Accessibility।")
  @JavascriptInterface fun dialCode(code: String): String {
   val c = code.trim()
   if (!c.matches(Regex("[*#0-9]{3,20}"))) return "❌ কোড ঠিক নয়"
   return openIntent(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(c))),
    "📞 ডায়ালারে কোড বসালাম: $c (কিছু কোড ডায়ালার থেকে সরাসরি টাইপ করতে হয়)",
    "📋 কোড কপি করা আছে, ডায়ালারে নিজে বসাও: $c")
  }

  private fun pushUpdate(t: String) = runOnUiThread {
   web.evaluateJavascript("window.onUpdateProgress && window.onUpdateProgress(" + org.json.JSONObject.quote(t) + ")", null)
  }
  @JavascriptInterface fun canInstallApk(): Boolean =
   Build.VERSION.SDK_INT < 26 || packageManager.canRequestPackageInstalls()
  @JavascriptInterface fun openInstallPermission(): String = openIntent(
   Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")),
   "⚙️ 'Install unknown apps' অনুমতি পেজ খুললাম। CTH KALI-এর জন্য Allow দাও, তারপর ফিরে এসে আবার ডাউনলোড চাপো।",
   "❌ অনুমতি পেজ খোলা গেল না। Settings → Apps → CTH KALI → Install unknown apps → Allow।")
  @JavascriptInterface fun downloadUpdate(url: String): String {
   val u = url.trim()
   // Only this project's GitHub release APK
   if (!u.startsWith("https://github.com/mehebubhasanshimul/cth-kali-nonroot/releases/download/") || !u.endsWith(".apk"))
    return "❌ নিরাপত্তা: শুধু অফিসিয়াল GitHub রিলিজের APK ডাউনলোড হবে।"
   Thread {
    try {
     pushUpdate("⬇️ ডাউনলোড শুরু…")
     val dir = File(cacheDir, "updates").apply { mkdirs() }
     val outFile = File(dir, "cth-kali-update.apk")
     var conn = URL(u).openConnection() as HttpURLConnection
     conn.instanceFollowRedirects = true; conn.connectTimeout = 10000; conn.readTimeout = 30000
     conn.setRequestProperty("User-Agent", "CTH-KALI-Updater")
     if (conn.responseCode in 300..399) {
      val loc = conn.getHeaderField("Location") ?: throw Exception("redirect ঠিকানা নেই")
      conn.disconnect()
      conn = URL(loc).openConnection() as HttpURLConnection
      conn.connectTimeout = 10000; conn.readTimeout = 30000
     }
     if (conn.responseCode != 200) throw Exception("HTTP ${conn.responseCode}")
     val total = conn.contentLengthLong
     var done = 0L; var lastPct = -1
     conn.inputStream.use { input ->
      FileOutputStream(outFile).use { out ->
       val buf = ByteArray(65536)
       while (true) {
        val n = input.read(buf); if (n < 0) break
        out.write(buf, 0, n); done += n
        if (total > 0) {
         val pct = (done * 100 / total).toInt()
         if (pct != lastPct && pct % 2 == 0) { lastPct = pct; pushUpdate("⬇️ ডাউনলোড হচ্ছে… $pct% (${done/1048576}/${total/1048576} MB)") }
        }
       }
      }
     }
     if (done < 100000) throw Exception("ফাইল অসম্পূর্ণ (${done} bytes)")
     pushUpdate("✅ ডাউনলোড শেষ (${done/1048576} MB)। ইনস্টল খুলছি…")
     runOnUiThread {
      try {
       if (!canInstallApk()) { pushUpdate(openInstallPermission()); return@runOnUiThread }
       val uri = androidx.core.content.FileProvider.getUriForFile(
        this@MainActivity, "com.cyberteamhelp.kalinonroot.fileprovider", outFile)
       val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
       }
       startActivity(intent)
       pushUpdate("📦 ইনস্টলার খুলেছে — Install/Update চাপো। পুরনো অ্যাপের উপরেই আপডেট হবে, ডেটা থাকবে।")
      } catch (e: Exception) { pushUpdate("❌ ইনস্টলার খোলা যায়নি: ${e.message}") }
     }
    } catch (e: Exception) { pushUpdate("❌ ডাউনলোড ব্যর্থ: ${e.message}\nইন্টারনেট দেখে আবার চেষ্টা করো।") }
   }.start()
   return "⬇️ আপডেট ডাউনলোড শুরু…"
  }

  // ---- v1.7 Phone control (own device, visible, user-tapped only) + connected apps hub ----
  @JavascriptInterface fun listApps(query: String): String {
   val q = query.trim().lowercase()
   val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
   val seen = HashSet<String>(); val rows = mutableListOf<Pair<String,String>>()
   try {
    for (ri in packageManager.queryIntentActivities(main, 0)) {
     val pkg = ri.activityInfo.packageName
     if (!seen.add(pkg)) continue
     val label = ri.loadLabel(packageManager).toString()
     if (q.isEmpty() || label.lowercase().contains(q) || pkg.lowercase().contains(q)) rows.add(label to pkg)
    }
   } catch (_: Exception) {}
   rows.sortBy { it.first.lowercase() }
   val arr = org.json.JSONArray()
   for ((label,pkg) in rows.take(150)) arr.put(org.json.JSONObject().put("label",label).put("pkg",pkg))
   return arr.toString()
  }
  @JavascriptInterface fun launchApp(pkg: String): String {
   if (!pkg.matches(Regex("[A-Za-z0-9_.]+"))) return "❌ প্যাকেজ নাম ঠিক নয়"
   val i = packageManager.getLaunchIntentForPackage(pkg)
    ?: return "❌ এই অ্যাপ খোলা যায় না (launcher নেই): $pkg"
   return try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); "🚀 খুললাম: $pkg" }
    catch (e: Exception) { "❌ খোলা যায়নি: ${e.message}" }
  }
  @JavascriptInterface fun openPanel(key: String): String {
   fun panel(action: String, fallback: String, ok: String): String {
    if (Build.VERSION.SDK_INT >= 29) {
     try { startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return ok } catch (_: Exception) {}
    }
    return openIntent(Intent(fallback), ok, "❌ প্যানেল খোলা গেল না। Settings থেকে যাও।")
   }
   return when (key) {
    "wifi" -> panel(Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS, "📶 WiFi প্যানেল খুললাম।")
    "bluetooth" -> openIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "🔵 Bluetooth সেটিংস খুললাম।", "❌ খোলা গেল না। Settings → Bluetooth।")
    "airplane" -> openIntent(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS), "✈️ Airplane Mode সেটিংস খুললাম।", "❌ খোলা গেল না। Settings → Airplane mode।")
    "dnd" -> openIntent(Intent("android.settings.ZEN_MODE_SETTINGS"), "🌙 Do Not Disturb সেটিংস খুললাম।", "❌ খোলা গেল না। Settings → Sound → Do Not Disturb।")
    "battery" -> openIntent(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS), "🔋 Battery সেটিংস খুললাম।", "❌ খোলা গেল না। Settings → Battery।")
    "storage" -> openIntent(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS), "💾 Storage সেটিংস খুললাম।", "❌ খোলা গেল না। Settings → Storage।")
    "apps" -> openIntent(Intent(Settings.ACTION_APPLICATION_SETTINGS), "📦 App Manager খুললাম।", "❌ খোলা গেল না। Settings → Apps।")
    "brightness" -> openIntent(Intent(Settings.ACTION_DISPLAY_SETTINGS), "☀️ Display/Brightness সেটিংস খুললাম।", "❌ খোলা গেল না। Settings → Display।")
    "sound" -> openIntent(Intent(Settings.ACTION_SOUND_SETTINGS), "🔊 Sound সেটিংস খুললাম।", "❌ খোলা গেল না। Settings → Sound।")
    "location" -> openIntent(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS), "📍 Location সেটিংস খুললাম।", "❌ খোলা গেল না। Settings → Location।")
    else -> "❌ অজানা প্যানেল"
   }
  }
  @JavascriptInterface fun volumeControl(action: String): String {
   return try {
    val am = getSystemService(AudioManager::class.java)
    when (action) {
     "up" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
     "down" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
     "mute" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)
     else -> return "❌ অজানা ভলিউম কাজ"
    }
    val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    val pct = if (max > 0) cur * 100 / max else 0
    "🔊 মিডিয়া ভলিউম: $pct% ($cur/$max)" + if (am.isStreamMute(AudioManager.STREAM_MUSIC)) " · 🔇 Mute" else ""
   } catch (e: Exception) { "❌ ভলিউম বদলানো যায়নি: ${e.message}" }
  }
  @JavascriptInterface fun flashlightToggle(): String {
   return try {
    val cm = getSystemService(CameraManager::class.java)
    var camId: String? = null
    for (id in cm.cameraIdList) {
     val ch = cm.getCameraCharacteristics(id)
     if (ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) { camId = id; break }
    }
    if (camId == null) return "❌ এই ফোনে ফ্ল্যাশলাইট পাওয়া যায়নি।"
    torchOn = !torchOn
    cm.setTorchMode(camId, torchOn)
    if (torchOn) "🔦 ফ্ল্যাশলাইট জ্বলছে। বন্ধ করতে আবার চাপো।" else "🔦 ফ্ল্যাশলাইট বন্ধ।"
   } catch (e: Exception) { torchOn = false; "❌ ফ্ল্যাশলাইট চালু হয়নি: ${e.message}\nক্যামেরা অন্য অ্যাপে খোলা থাকলে বন্ধ করে চেষ্টা করো।" }
  }
  @JavascriptInterface fun powerAction(key: String): String {
   val cmd = when (key) { "reboot" -> "reboot"; "poweroff" -> "reboot -p"; else -> return "❌ অজানা পাওয়ার কাজ" }
   if (suPaths().isEmpty()) return "🔒 রুট নেই — অ্যাপ থেকে Reboot/Power Off হবে না। ফোনের পাওয়ার বাটন চেপে ধরো।"
   Thread { pushTools(runSu(cmd, 10)) }.start()
   return "⏻ রুট কমান্ড পাঠাচ্ছি: $cmd — Magisk পপআপ এলে Grant দাও।"
  }
  private fun connectedPkgs(): Map<String,List<String>> = mapOf(
   "termux" to listOf("com.termux"),
   "kex" to listOf("com.offsec.nethunter.kex"),
   "nethunter" to listOf("com.offsec.nethunter"),
   "magisk" to listOf("com.topjohnwu.magisk"),
   "shizuku" to listOf("moe.shizuku.privileged.api"),
   "bugjaeger" to listOf("eu.sisik.hackendebug")
  )
  private fun connectedLinks(): Map<String,String> = mapOf(
   "termux" to "https://f-droid.org/packages/com.termux/",
   "kex" to "https://store.nethunter.com/",
   "nethunter" to "https://store.nethunter.com/",
   "magisk" to "https://github.com/topjohnwu/Magisk/releases",
   "shizuku" to "https://shizuku.rikka.app/",
   "bugjaeger" to "https://play.google.com/store/apps/details?id=eu.sisik.hackendebug"
  )
  @JavascriptInterface fun connectedStatus(): String {
   val o = org.json.JSONObject()
   for ((k,pkgs) in connectedPkgs()) {
    o.put(k, pkgs.any { packageManager.getLaunchIntentForPackage(it) != null })
   }
   return o.toString()
  }
  @JavascriptInterface fun openConnected(key: String): String {
   val pkgs = connectedPkgs()[key] ?: return "❌ অজানা অ্যাপ"
   for (pkg in pkgs) {
    val i = packageManager.getLaunchIntentForPackage(pkg)
    if (i != null) {
     return try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); "🚀 খুললাম: $pkg" }
      catch (e: Exception) { "❌ খোলা যায়নি: ${e.message}" }
    }
   }
   return "NOT_INSTALLED|" + (connectedLinks()[key] ?: "")
  }

  // ---- v1.9 Flipper hub: real phone hardware status (own devices only, honest limits) ----
  private fun nfcAdapter(): NfcAdapter? = try { NfcAdapter.getDefaultAdapter(this@MainActivity) } catch (_: Exception) { null }
  private fun nfcStateText(): String {
   val a = nfcAdapter() ?: return "NFC হার্ডওয়্যার এই ফোনে নেই"
   return if (a.isEnabled) "NFC আছে ও চালু" else "NFC আছে কিন্তু বন্ধ (Settings → NFC চালু করো)"
  }
  private fun irManager(): ConsumerIrManager? =
   try { getSystemService(ConsumerIrManager::class.java) } catch (_: Exception) { null }
  private fun irStateText(): String {
   val ir = irManager() ?: return "IR সার্ভিস পাওয়া যায়নি"
   return try {
    if (ir.hasIrEmitter()) {
     val freq = try { ir.carrierFrequencies?.joinToString { "${it.minFrequency/1000}-${it.maxFrequency/1000}kHz" } ?: "" } catch (_: Exception) { "" }
     "IR blaster আছে" + if (freq.isNotEmpty()) " ($freq)" else ""
    } else "IR blaster এই ফোনে নেই"
   } catch (_: Exception) { "IR অবস্থা পড়া যায়নি" }
  }
  private fun usbDeviceLines(): List<String> {
   return try {
    val um = getSystemService(UsbManager::class.java) ?: return emptyList()
    um.deviceList.values.map { d ->
     val name = try { d.productName ?: d.deviceName } catch (_: Exception) { d.deviceName }
     val maker = try { d.manufacturerName ?: "" } catch (_: Exception) { "" }
     "$name${if (maker.isNotEmpty()) " ($maker)" else ""} · VID ${"%04x".format(d.vendorId)} PID ${"%04x".format(d.productId)}" +
      if (um.hasPermission(d)) " · অনুমতি আছে" else " · অনুমতি নেই"
    }
   } catch (_: Exception) { emptyList() }
  }
  @JavascriptInterface fun nfcStatus(): String =
   "NFC: ${nfcStateText()}\n\nনিজের NFC কার্ড/ট্যাগের UID ও NDEF তথ্য পড়া যায়। 125kHz RFID (পুরনো অ্যাক্সেস কার্ড) ফোনের NFC দিয়ে পড়া যায় না — আলাদা হার্ডওয়্যার লাগে। অন্যের কার্ড ক্লোন করা যাবে না।"
  @JavascriptInterface fun nfcReadGuide(): String {
   val a = nfcAdapter() ?: return "NFC হার্ডওয়্যার এই ফোনে নেই — ট্যাগ পড়া যাবে না।"
   if (!a.isEnabled) return "NFC বন্ধ আছে। Settings → Connected devices → NFC চালু করে আবার চাপো।"
   runOnUiThread {
    try {
     nfcReading = true
     a.enableReaderMode(this@MainActivity, { tag: Tag ->
      val uid = tag.id.joinToString(":") { "%02X".format(it) }
      val techs = tag.techList.joinToString(", ") { it.substringAfterLast('.') }
      var ndefText = ""
      try {
       val ndef = Ndef.get(tag)
       if (ndef != null) {
        ndef.connect()
        val msg: NdefMessage? = ndef.ndefMessage
        if (msg != null) {
         ndefText = msg.records.mapNotNull { r ->
          try {
           val payload = r.payload
           if (payload.isNotEmpty() && r.type.contentEquals("T".toByteArray())) {
            val langLen = payload[0].toInt() and 0x3F
            String(payload, 1 + langLen, payload.size - 1 - langLen, Charsets.UTF_8)
           } else if (payload.isNotEmpty() && r.type.contentEquals("U".toByteArray())) {
            String(payload, 1, payload.size - 1, Charsets.UTF_8)
           } else null
          } catch (_: Exception) { null }
         }.joinToString("\n")
        }
        ndef.close()
       }
      } catch (_: Exception) {}
      pushFlipper("NFC ট্যাগ পড়া হয়েছে (নিজের ট্যাগ)\nUID: $uid\nTech: $techs" +
       if (ndefText.isNotEmpty()) "\nNDEF: $ndefText" else "\nNDEF লেখা পাওয়া যায়নি (খালি বা অন্য ফরম্যাট)।")
     }, NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
        NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V or
        NfcAdapter.FLAG_READER_NFC_BARCODE, null)
     pushFlipper("NFC রিডার চালু — নিজের ট্যাগ/কার্ড ফোনের পেছনে ধরো (৩০ সেকেন্ড অপেক্ষা করবে)…")
     Thread { Thread.sleep(30000); if (nfcReading) {
      runOnUiThread { try { a.disableReaderMode(this@MainActivity) } catch (_: Exception) {} }
      nfcReading = false
     } }.start()
    } catch (e: Exception) { nfcReading = false; pushFlipper("NFC রিডার চালু হয়নি: ${e.message}") }
   }
   return "NFC রিডার চালু করছি…"
  }
  @JavascriptInterface fun irStatus(): String =
   "Infrared: ${irStateText()}\n\nIR থাকলে নিজের TV/AC রিমোট হিসেবে ব্যবহার করা যায়। না থাকলে সফটওয়্যার দিয়ে IR বানানো যায় না — USB IR blaster আলাদা হার্ডওয়্যার।"
  @JavascriptInterface fun irGuide(): String {
   val ir = irManager()
   return if (ir != null && try { ir.hasIrEmitter() } catch (_: Exception) { false })
    "IR blaster আছে। নিজের TV/AC-এর জন্য ফোনের বিল্ট-ইন রিমোট অ্যাপ (Mi Remote ইত্যাদি) বা Play Store-এর বিশ্বস্ত IR রিমোট অ্যাপ ব্যবহার করো — ব্র্যান্ড বেছে কোড মেলাও। অন্যের ডিভাইসে অনুমতি ছাড়া সিগন্যাল পাঠিও না।"
   else "এই ফোনে IR blaster নেই, তাই রিমোট হিসেবে চলবে না। বিকল্প: WiFi-যুক্ত স্মার্ট TV/AC হলে তাদের অফিসিয়াল অ্যাপ, অথবা USB IR blaster হার্ডওয়্যার।"
  }
  @JavascriptInterface fun usbList(): String {
   val lines = usbDeviceLines()
   return if (lines.isEmpty())
    "USB/OTG: কোনো ডিভাইস যুক্ত নেই।\nOTG কেবলে পেনড্রাইভ/কীবোর্ড/WiFi অ্যাডাপ্টার লাগিয়ে আবার চাপো। BadUSB/HID আক্রমণ ফোন থেকে হবে না — শুধু নিজের ডিভাইস চেনা যাবে।"
   else "USB/OTG ডিভাইস (${lines.size}):\n" + lines.joinToString("\n") { "• $it" } +
    "\n\nঅচেনা USB ডিভাইস লাগিও না — ক্ষতিকর ডিভাইস ফোনের ক্ষতি করতে পারে।"
  }
  @JavascriptInterface fun gpioGuide(): String =
   "GPIO: ফোনে GPIO পিন নেই — সৎ কথা।\n\nGPIO, Sub-GHz, 125kHz RFID, iButton এগুলো Flipper Zero / ESP32 / Raspberry Pi-এর কাজ। ফোন দিয়ে নিয়ন্ত্রণ করতে চাইলে:\n১) ESP32/Pi USB-OTG বা Bluetooth দিয়ে যুক্ত করো\n২) সিরিয়াল টার্মিনাল অ্যাপে কমান্ড পাঠাও\n৩) নিজের ল্যাবেই পরীক্ষা করো, অন্যের ডিভাইসে নয়।"
  @JavascriptInterface fun bleScan(): String {
   if (Build.VERSION.SDK_INT >= 31 && need(arrayOf(Manifest.permission.BLUETOOTH_SCAN)))
    return "Bluetooth স্ক্যান অনুমতি দাও, তারপর আবার BLE স্ক্যান চাপো।"
   if (Build.VERSION.SDK_INT < 31 && need(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)))
    return "Location অনুমতি দাও (পুরনো Android-এ BLE স্ক্যানে লাগে), তারপর আবার চাপো।"
   val bm = getSystemService(BluetoothManager::class.java); val ad: BluetoothAdapter? = bm?.adapter
   if (ad == null) return "Bluetooth এই ফোনে নেই।"
   if (!ad.isEnabled) return "Bluetooth বন্ধ আছে। চালু করে আবার স্ক্যান চাপো।"
   val scanner = try { ad.bluetoothLeScanner } catch (_: Exception) { null }
    ?: return "BLE স্ক্যানার পাওয়া যায়নি (Bluetooth চালু আছে তো?)"
   if (bleScanning) return "BLE স্ক্যান ইতিমধ্যে চলছে…"
   bleScanning = true
   val found = ConcurrentHashMap<String, String>()
   val callback = object : ScanCallback() {
    override fun onScanResult(callbackType: Int, result: ScanResult) {
     try {
      val name = try { result.device.name } catch (_: Exception) { null }
       ?: result.scanRecord?.deviceName ?: "(নাম নেই)"
      found[result.device.address] = "$name · ${result.device.address} · ${result.rssi} dBm"
     } catch (_: Exception) {}
    }
    override fun onScanFailed(errorCode: Int) {
     bleScanning = false
     pushFlipper("BLE স্ক্যান ব্যর্থ (code $errorCode)। Bluetooth চালু ও অনুমতি আছে কিনা দেখো।")
    }
   }
   return try {
    @Suppress("MissingPermission") scanner.startScan(callback)
    Thread {
     Thread.sleep(8000)
     try { @Suppress("MissingPermission") scanner.stopScan(callback) } catch (_: Exception) {}
     bleScanning = false
     val rows = found.values.sorted()
     pushFlipper(if (rows.isEmpty()) "BLE স্ক্যান শেষ: কাছের কোনো BLE ডিভাইস পাওয়া যায়নি। নিজের হেডফোন/ব্যান্ড চালু করে আবার চেষ্টা করো।"
      else "কাছের BLE ডিভাইস (${rows.size}):\n" + rows.joinToString("\n") { "• $it" } +
       "\n\nশুধু নিজের ডিভাইস চেনার জন্য। অন্যের ডিভাইসে সংযোগ/আক্রমণ করা যাবে না।")
    }.start()
    "BLE স্ক্যান চলছে (৮ সেকেন্ড)… নিজের ডিভাইস চালু রাখো"
   } catch (e: Exception) { bleScanning = false; "BLE স্ক্যান শুরু হয়নি: ${e.message}" }
  }
  @JavascriptInterface fun connectedDevices(): String {
   val wm = applicationContext.getSystemService(WifiManager::class.java)
   @Suppress("DEPRECATION") val info = try { wm.connectionInfo } catch (_: Exception) { null }
   val wifi = if (!wm.isWifiEnabled) "WiFi বন্ধ"
    else if (info != null && info.networkId != -1) "${(info.ssid ?: "WiFi").trim('"')} · ${info.rssi} dBm · ${info.linkSpeed} Mbps"
    else "WiFi চালু, কোনো নেটওয়ার্কে যুক্ত নয়"
   val bm = getSystemService(BluetoothManager::class.java); val ad: BluetoothAdapter? = bm?.adapter
   val paired = mutableListOf<String>()
   var btText = "Bluetooth নেই"
   if (ad != null) {
    if (!ad.isEnabled) btText = "Bluetooth বন্ধ"
    else {
     val canRead = Build.VERSION.SDK_INT < 31 ||
      ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
     if (canRead) {
      try { @Suppress("MissingPermission") ad.bondedDevices.forEach { paired.add("${it.name ?: "(নাম নেই)"} · ${it.address}") } } catch (_: Exception) {}
      btText = "Bluetooth চালু · Paired ${paired.size}টি"
     } else btText = "Bluetooth চালু · Paired তালিকার অনুমতি নেই (Network পেজে Paired বাটনে অনুমতি দাও)"
    }
   }
   return org.json.JSONObject()
    .put("wifi", wifi)
    .put("bluetooth", btText)
    .put("paired", org.json.JSONArray(paired))
    .put("usb", org.json.JSONArray(usbDeviceLines()))
    .put("nfc", nfcStateText())
    .put("ir", irStateText())
    .toString()
  }
  @JavascriptInterface fun flipperStatus(): String {
   val bm = getSystemService(BluetoothManager::class.java); val ad: BluetoothAdapter? = bm?.adapter
   val usb = usbDeviceLines()
   return "CTH Flipper Hub — হার্ডওয়্যার অবস্থা\n" +
    "• NFC: ${nfcStateText()}\n" +
    "• IR Blaster: ${irStateText()}\n" +
    "• Bluetooth/BLE: " + when { ad == null -> "নেই"; ad.isEnabled -> "চালু (BLE স্ক্যান করা যাবে)"; else -> "বন্ধ" } + "\n" +
    "• USB/OTG: " + if (usb.isEmpty()) "কোনো ডিভাইস যুক্ত নেই" else "${usb.size}টি যুক্ত" + "\n" +
    "• GPIO: ফোনে নেই (বাইরের বোর্ড লাগবে)\n" +
    "• 125kHz RFID / Sub-GHz: ফোনে নেই (আলাদা হার্ডওয়্যার লাগবে)\n\n" +
    "যা আছে তা আসলেই চলবে, যা নেই তা সৎভাবে বলা হলো। শুধু নিজের ডিভাইস/কার্ড/নেটওয়ার্কে ব্যবহার করো।"
  }
  @JavascriptInterface fun securityScore(): String {
   var score = 0; val items = mutableListOf<String>()
   fun add(ok: Boolean, pts: Int, label: String) {
    if (ok) score += pts
    items.add((if (ok) "✅" else "⚠️") + " $label (+${if (ok) pts else 0}/$pts)")
   }
   add(hasPin(), 20, "অ্যাপ PIN লক")
   add(biometricStatus() == "পাওয়া যাচ্ছে ✅", 15, "বায়োমেট্রিক সেটআপ")
   val wm = applicationContext.getSystemService(WifiManager::class.java)
   @Suppress("DEPRECATION") val info = try { wm.connectionInfo } catch (_: Exception) { null }
   var wifiSecure = false; var wifiLabel = "WiFi এনক্রিপশন (WPA2/WPA3)"
   if (wm.isWifiEnabled && info != null && info.networkId != -1) {
    try {
     @Suppress("MissingPermission") val match = wm.scanResults.firstOrNull { it.BSSID == info.bssid }
     val caps = match?.capabilities ?: ""
     wifiSecure = caps.contains("WPA2") || caps.contains("WPA3") || caps.contains("SAE")
     wifiLabel = "WiFi এনক্রিপশন: " + when {
      caps.contains("WPA3") || caps.contains("SAE") -> "WPA3 (সেরা)"
      caps.contains("WPA2") -> "WPA2 (ভালো)"
      caps.isEmpty() -> "যাচাই হয়নি (Location অনুমতি/স্ক্যান লাগতে পারে)"
      else -> "দুর্বল/খোলা — রাউটারে WPA2/WPA3 চালু করো"
     }
    } catch (_: Exception) { wifiLabel = "WiFi এনক্রিপশন যাচাই হয়নি" }
   } else { wifiSecure = true; wifiLabel = "WiFi বন্ধ/যুক্ত নয় (ঝুঁকি কম)" }
   add(wifiSecure, 15, wifiLabel)
   val bm = getSystemService(BluetoothManager::class.java); val ad: BluetoothAdapter? = bm?.adapter
   add(ad == null || !ad.isEnabled, 10, "Bluetooth বন্ধ রাখা (ব্যবহার না হলে)")
   val devOn = try { Settings.Global.getInt(contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1 } catch (_: Exception) { false }
   add(!devOn, 10, "Developer Options বন্ধ")
   add(!canInstallApk(), 10, "অজানা অ্যাপ ইনস্টল অনুমতি বন্ধ (এই অ্যাপের জন্য)")
   val patch = Build.VERSION.SECURITY_PATCH ?: ""
   val patchOk = try {
    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    val d = fmt.parse(patch); d != null && (System.currentTimeMillis() - d.time) < 400L * 24 * 3600 * 1000
   } catch (_: Exception) { false }
   add(patchOk, 10, "সিকিউরিটি প্যাচ হালনাগাদ ($patch)")
   add(suPaths().isEmpty(), 10, "Root নেই (আক্রমণের ঝুঁকি কম)")
   return org.json.JSONObject().put("score", score).put("items", org.json.JSONArray(items)).toString()
  }

  private fun pushFlash(t:String)=runOnUiThread{ if(::web.isInitialized) web.evaluateJavascript("window.onFlashData && window.onFlashData("+org.json.JSONObject.quote(t)+")",null) }
  @JavascriptInterface fun flashUsbStatus():String=FlashEngine.usbStatus(this@MainActivity)
  @JavascriptInterface fun flashUsbRequest():String=FlashEngine.requestUsb(this@MainActivity)
  @JavascriptInterface fun flashShizukuStatus():String=FlashEngine.shizukuStatus()
  @JavascriptInterface fun flashShizukuRequest():String=FlashEngine.shizukuRequest()
  @JavascriptInterface fun flashBinaryStatus():String=FlashEngine.binaryStatus(this@MainActivity)
  @JavascriptInterface fun flashParseScript(text:String):String=FlashEngine.parseScript(text)
  @JavascriptInterface fun flashRun(command:String,confirmed:Boolean):String=FlashEngine.run(this@MainActivity,command,confirmed){pushFlash(it)}
  @JavascriptInterface fun copyText(t: String): String {
   val cm = getSystemService(ClipboardManager::class.java)
   cm.setPrimaryClip(ClipData.newPlainText("cmd", t)); return "কপি হয়েছে"
  }
  @JavascriptInterface fun toast(t: String): String { runOnUiThread { Toast.makeText(this@MainActivity, t, Toast.LENGTH_SHORT).show() }; return "ok" }
 }
}
