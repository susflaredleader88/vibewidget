package com.vibecode.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RemoteViews
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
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
            text = "Размер виджета (сетка 6x4) и Python-код:"
            setTextColor(Color.parseColor("#1FB8FA"))
            textSize = 16f
        }
        val sizes = arrayOf("4x1 (Полоса)", "4x2 (Средний)", "4x4 (Квадрат)", "4x6 (Весь экран)", "2x2 (Малый)")
        val sizeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, sizes)
            setSelection(prefs.getInt("size_idx", 1))
            setBackgroundColor(Color.parseColor("#1F334D"))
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
                prefs.edit()
                    .putString("user_code", editor.text.toString())
                    .putInt("size_idx", sizeSpinner.selectedItemPosition)
                    .apply()
                VibeWidgetProvider.updateAllWidgets(this@MainActivity)
                Toast.makeText(this@MainActivity, "Сохранено! Попробуй закрепить виджет", Toast.LENGTH_SHORT).show()
            }
        }
        val btnPin = Button(this).apply {
            text = "ДОБАВИТЬ ВИДЖЕТ НА ЭКРАН (ПРИНУДИТЕЛЬНО)"
            setOnClickListener {
                val manager = AppWidgetManager.getInstance(this@MainActivity)
                val provider = ComponentName(this@MainActivity, VibeWidgetProvider::class.java)
                if (manager.isRequestPinAppWidgetSupported) {
                    manager.requestPinAppWidget(provider, null, null)
                } else {
                    Toast.makeText(this@MainActivity, "Лаунчер не поддерживает авто-вставку", Toast.LENGTH_SHORT).show()
                }
            }
        }
        layout.addView(info)
        layout.addView(sizeSpinner)
        layout.addView(editor)
        layout.addView(btnApply)
        layout.addView(btnPin)
        setContentView(layout)
    }
    companion object {
        val DEFAULT_CODE = """
import time, math

def render():
    now = time.strftime("%H:%M:%S")
    val = round(50 + 45 * math.sin(time.time()), 1)
    return {
        "title": f"VIBE MONITOR • {now}",
        "body": f"Уровень: {val}% | Нажми для обновления",
        "bg_color": "#CC0D1722",
        "text_color": "#1FB8FA"
    }
        """.trimIndent()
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
            val views = RemoteViews(context.packageName, R.layout.widget_layout)
            views.setTextViewText(R.id.widget_title, data.optString("title"))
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
