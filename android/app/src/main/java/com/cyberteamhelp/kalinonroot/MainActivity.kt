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
 @Volatile private var terminalProcess: Process? = null
 @Volatile private var terminalWriter: BufferedWriter? = null
 @Volatile private var terminalRoot = false
 private val terminalLock = Any()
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
    try {
     if (Build.VERSION.SDK_INT >= 26) {
       val descendants = proc.toHandle().descendants().iterator()
       while (descendants.hasNext()) descendants.next().destroyForcibly()
      }
    } catch (_: Exception) {}
    try { proc.destroy() } catch (_: Exception) {}
    try { if (!proc.waitFor(700, TimeUnit.MILLISECONDS)) proc.destroyForcibly() } catch (_: Exception) {}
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
     write("echo __CTH_DONE__:\$?:\$PWD\n"); flush()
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

  @JavascriptInterface fun appVersion(): String = "1.5.0"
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
  @JavascriptInterface fun copyText(t: String): String {
   val cm = getSystemService(ClipboardManager::class.java)
   cm.setPrimaryClip(ClipData.newPlainText("cmd", t)); return "কপি হয়েছে"
  }
  @JavascriptInterface fun toast(t: String): String { runOnUiThread { Toast.makeText(this@MainActivity, t, Toast.LENGTH_SHORT).show() }; return "ok" }
 }
}
