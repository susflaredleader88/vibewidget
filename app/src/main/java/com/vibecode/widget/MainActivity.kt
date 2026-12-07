package com.vibecode.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.RemoteViews
import androidx.appcompat.app.AppCompatActivity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Python.isStarted()) Python.start(AndroidPlatform(this))
        val prefs = getSharedPreferences("vibe_prefs", Context.MODE_PRIVATE)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 60, 40, 40)
            setBackgroundColor(Color.parseColor("#0D1722"))
        }
        val info = TextView(this).apply {
            text = "Сетка экрана: 6x4 | Редактор Python-виджета"
            setTextColor(Color.parseColor("#1FB8FA"))
            textSize = 16f
        }
        val editor = EditText(this).apply {
            setText(prefs.getString("user_code", DEFAULT_CODE))
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#162436"))
            textSize = 13f
            minLines = 12
        }
        val btnApply = Button(this).apply {
            text = "СОХРАНИТЬ И ОБНОВИТЬ ВИДЖЕТ"
            setOnClickListener {
                prefs.edit().putString("user_code", editor.text.toString()).apply()
                VibeWidgetProvider.updateAllWidgets(this@MainActivity)
                Toast.makeText(this@MainActivity, "Код применен к виджету!", Toast.LENGTH_SHORT).show()
            }
        }
        layout.addView(info)
        layout.addView(editor)
        layout.addView(btnApply)
        setContentView(layout)
    }
    companion object {
        val DEFAULT_CODE = """import time, math

def render():
    now = time.strftime("%H:%M:%S")
    val = round(50 + 45 * math.sin(time.time()), 1)
    return {
        "cols": 4,
        "rows": 2,
        "title": f"VIBE MONITOR • {now}",
        "body": f"Уровень: {val}% | Нажми для обновления",
        "bg_color": "#CC0D1722",
        "border_color": "#268CD9",
        "text_color": "#1FB8FA"
    }""".trimIndent()
    }
}

class VibeWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) updateWidget(context, manager, id)
    }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) {
        updateWidget(context, manager, id)
    }
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == "ACTION_REFRESH_VIBE") updateAllWidgets(context)
    }
    companion object {
        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, VibeWidgetProvider::class.java))
            for (id in ids) updateWidget(context, manager, id)
        }
        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            if (!Python.isStarted()) Python.start(AndroidPlatform(context))
            val prefs = context.getSharedPreferences("vibe_prefs", Context.MODE_PRIVATE)
            val code = prefs.getString("user_code", MainActivity.DEFAULT_CODE) ?: MainActivity.DEFAULT_CODE
            val py = Python.getInstance()
            val mod = py.getModule("runner")
            val jsonStr = mod.callAttr("exec_user_code", code).toString()
            val data = JSONObject(jsonStr)

            val options = manager.getAppWidgetOptions(widgetId)
            val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 150)
            val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 80)
            val estCols = maxOf(1, minOf(4, (minW + 30) / 80))
            val estRows = maxOf(1, minOf(6, (minH + 30) / 80))

            val views = RemoteViews(context.packageName, R.layout.widget_layout)
            views.setTextViewText(R.id.widget_title, "${data.optString("title")} [${estCols}x${estRows}]")
            views.setTextViewText(R.id.widget_body, data.optString("body"))
            views.setInt(R.id.widget_root, "setBackgroundColor", Color.parseColor(data.optString("bg_color", "#CC0D1722")))
            views.setTextColor(R.id.widget_title, Color.parseColor(data.optString("text_color", "#1FB8FA")))

            val intent = Intent(context, VibeWidgetProvider::class.java).apply { action = "ACTION_REFRESH_VIBE" }
            val pi = PendingIntent.getBroadcast(context, widgetId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_root, pi)
            manager.updateAppWidget(widgetId, views)
        }
    }
}