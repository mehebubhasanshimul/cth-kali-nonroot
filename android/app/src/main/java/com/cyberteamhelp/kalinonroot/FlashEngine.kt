package com.cyberteamhelp.kalinonroot
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import android.os.Build
import rikka.shizuku.Shizuku
import java.io.File
/** Non-root flashing engine: USB Host enumeration/permission + Shizuku status +
 *  allowlisted adb/fastboot execution when a binary is available (app bin or Termux).
 *  No bootloader/ARB/EDL/auth bypass. Flash commands require explicit UI confirmation. */
object FlashEngine {
 fun usbStatus(ctx: Context): String {
  val um = ctx.getSystemService(UsbManager::class.java) ?: return "USB Host: এই ফোনে নেই"
  val list = um.deviceList.values
  if (list.isEmpty()) return "USB/OTG: কোনো ডিভাইস যুক্ত নেই। OTG কেবলে টার্গেট ফোন (ADB/Fastboot মোডে) লাগাও।"
  return "USB/OTG ডিভাইস (${list.size}):\n" + list.joinToString("\n") { d ->
   "• ${try{d.productName}catch(_:Exception){null} ?: d.deviceName} VID ${"%04x".format(d.vendorId)} PID ${"%04x".format(d.productId)} · ${if(um.hasPermission(d))"অনুমতি আছে ✅" else "অনুমতি নেই ⚠️"}"
  }
 }
 fun requestUsb(ctx: Context): String {
  val um = ctx.getSystemService(UsbManager::class.java) ?: return "USB Host নেই"
  val d = um.deviceList.values.firstOrNull() ?: return "আগে OTG দিয়ে ডিভাইস লাগাও"
  if (um.hasPermission(d)) return "USB অনুমতি ইতিমধ্যে আছে ✅"
  val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
  val pi = PendingIntent.getBroadcast(ctx, 0, Intent("com.cyberteamhelp.kalinonroot.USB_PERMISSION"), flags)
  um.requestPermission(d, pi); return "USB অনুমতির পপআপ পাঠানো হয়েছে — Allow চাপো"
 }
 fun shizukuStatus(): String = try {
  if (!Shizuku.pingBinder()) "Shizuku: চলছে না। Shizuku অ্যাপ খুলে wireless debugging/ADB দিয়ে Start করো।"
  else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) "Shizuku: চলছে + অনুমতি আছে ✅ (uid ${Shizuku.getUid()})"
  else "Shizuku: চলছে, অনুমতি লাগবে — 'Shizuku অনুমতি' চাপো"
 } catch (e: Exception) { "Shizuku: পাওয়া যায়নি (${e.message})। Shizuku অ্যাপ ইনস্টল/Start করো।" }
 fun shizukuRequest(): String = try {
  if (!Shizuku.pingBinder()) "Shizuku চলছে না — আগে Shizuku Start করো"
  else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) "Shizuku অনুমতি ইতিমধ্যে আছে ✅"
  else { Shizuku.requestPermission(1001); "Shizuku অনুমতির পপআপ পাঠানো হয়েছে" }
 } catch (e: Exception) { "Shizuku অনুমতি ব্যর্থ: ${e.message}" }
 fun binary(ctx: Context, name: String): File? = listOf(
  File(ctx.filesDir, "bin/$name"),
  File("/data/data/com.termux/files/usr/bin/$name"),
  File("/system/bin/$name")
 ).firstOrNull { it.exists() }
 fun binaryStatus(ctx: Context): String {
  fun line(n:String)= "$n: " + (binary(ctx,n)?.absolutePath ?: "পাওয়া যায়নি — Termux-এ: pkg install android-tools")
  return line("adb")+"\n"+line("fastboot")+"\nনোট: Termux বাইনারি অন্য অ্যাপ থেকে সরাসরি চালানো Android sandbox-এ বাধা পেতে পারে; তখন কমান্ড কপি করে Termux-এ চালাও, অথবা adb/fastboot বাইনারি অ্যাপের bin ফোল্ডারে রাখো।"
 }
 /** Parse .sh/.bat fastboot script -> validated command list. Rejects bypass/lock tricks. */
 fun parseScript(text: String): String {
  val out = mutableListOf<String>(); val blocked = mutableListOf<String>()
  text.lines().forEach { raw ->
   var l = raw.trim().removePrefix("@").trim()
   if (l.isEmpty() || l.startsWith("#") || l.startsWith("::") || l.startsWith("rem ", true) || l.startsWith("echo", true) || l.startsWith("pause", true) || l.startsWith("set ", true)) return@forEach
   l = l.replace("%~dp0","").replace("./","").replace("fastboot.exe","fastboot").replace("adb.exe","adb")
   val low = l.lowercase()
   when {
    low.contains("oem unlock") || low.contains("flashing unlock") || low.contains("edl") && low.contains("auth") || low.contains("arb") && low.contains("bypass") ->
      blocked.add("⛔ বাদ: $l (unlock/ARB/EDL bypass এই অ্যাপে নেই)")
    low.startsWith("fastboot ") || low.startsWith("adb ") -> out.add(l)
    else -> blocked.add("⚠️ অচেনা লাইন বাদ: $l")
   }
  }
  return "স্ক্রিপ্ট থেকে ${out.size}টি adb/fastboot কমান্ড পাওয়া গেছে:\n" +
   out.joinToString("\n"){"$ $it"} + if(blocked.isEmpty())"" else "\n\n"+blocked.joinToString("\n")
 }
 fun run(ctx: Context, command: String, confirmed: Boolean, log: (String)->Unit): String {
  val parts = command.trim().split(Regex("\\s+"))
  if (parts.isEmpty() || (parts[0]!="adb" && parts[0]!="fastboot")) return "শুধু adb/fastboot কমান্ড চলবে"
  val low = command.lowercase()
  if (low.contains("oem unlock")||low.contains("flashing unlock")) return "⛔ Bootloader unlock bypass/কমান্ড এই অ্যাপে নেই। অফিসিয়াল পদ্ধতিতে unlock করো।"
  val destructive = low.contains(" flash ")||low.contains(" erase")||low.contains(" format")||low.contains("sideload")||low.contains("-w")
  if (destructive && !confirmed) return "⚠️ ফ্ল্যাশ/মুছার কমান্ড — আগে নিজের ডিভাইস, unlocked bootloader, সঠিক ফাইল নিশ্চিত করে FLASH লিখে কনফার্ম করো।"
  val bin = binary(ctx, parts[0]) ?: return "❌ ${parts[0]} বাইনারি পাওয়া যায়নি। Termux-এ চালাও:\npkg install android-tools\n$command"
  Thread {
   try {
    log("$ $command")
    val p = ProcessBuilder(listOf(bin.absolutePath)+parts.drop(1)).redirectErrorStream(true).start()
    p.inputStream.bufferedReader().forEachLine { log(it) }
    log("শেষ: exit ${p.waitFor()}")
   } catch (e: Exception) { log("❌ চালানো যায়নি: ${e.message}\nTermux-এ কপি করে চালাও: $command") }
  }.start()
  return "কমান্ড চলছে… কনসোলে লাইভ লগ দেখো"
 }
}
