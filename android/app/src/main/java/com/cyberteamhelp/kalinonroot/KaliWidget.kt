package com.cyberteamhelp.kalinonroot
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.widget.RemoteViews

class KaliWidget : AppWidgetProvider() {
 override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
  val batt = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
  val level = batt?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
  val scale = batt?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
  val pct = if (level >= 0 && scale > 0) level * 100 / scale else -1
  val status = batt?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
  val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
  for (id in ids) {
   val views = RemoteViews(ctx.packageName, R.layout.widget_layout)
   views.setTextViewText(R.id.widgetBattery, "🔋 " + (if (pct >= 0) "$pct%" else "—") + if (charging) " ⚡ চার্জ হচ্ছে" else "")
   val intent = Intent(ctx, MainActivity::class.java)
   val pi = PendingIntent.getActivity(ctx, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   views.setOnClickPendingIntent(R.id.widgetRoot, pi)
   mgr.updateAppWidget(id, views)
  }
 }
}
