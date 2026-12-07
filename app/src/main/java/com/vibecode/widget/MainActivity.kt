package com.vibecode.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RemoteViews
import android.widget.ScrollView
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
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0D1722"))
            isFillViewport = true
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 60, 40, 60)
        }
        val info = TextView(this).apply {
            text = "Редактор Python-виджета (Расписание 4x2):"
            setTextColor(Color.parseColor("#1FB8FA"))
            textSize = 16f
        }
        val btnApply = Button(this).apply {
            text = "СОХРАНИТЬ И ОБНОВИТЬ ВИДЖЕТ"
            setOnClickListener {
                val ed = layout.findViewWithTag<EditText>("code_editor")
                prefs.edit().putString("user_code", ed.text.toString()).apply()
                VibeWidgetProvider.updateAllWidgets(this@MainActivity)
                Toast.makeText(this@MainActivity, "Расписание обновлено!", Toast.LENGTH_SHORT).show()
            }
        }
        val btnReset = Button(this).apply {
            text = "СБРОСИТЬ НА ШАБЛОН РАСПИСАНИЯ"
            setOnClickListener {
                val ed = layout.findViewWithTag<EditText>("code_editor")
                ed.setText(DEFAULT_CODE)
                prefs.edit().putString("user_code", DEFAULT_CODE).apply()
                VibeWidgetProvider.updateAllWidgets(this@MainActivity)
                Toast.makeText(this@MainActivity, "Шаблон загружен!", Toast.LENGTH_SHORT).show()
            }
        }
        val btnPin = Button(this).apply {
            text = "ДОБАВИТЬ ВИДЖЕТ НА ЭКРАН (4x2)"
            setOnClickListener {
                val manager = AppWidgetManager.getInstance(this@MainActivity)
                val provider = ComponentName(this@MainActivity, VibeWidgetProvider::class.java)
                if (manager.isRequestPinAppWidgetSupported) {
                    manager.requestPinAppWidget(provider, null, null)
                }
            }
        }
        val editor = EditText(this).apply {
            tag = "code_editor"
            setText(prefs.getString("user_code", DEFAULT_CODE))
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#162436"))
            textSize = 12f
        }
        layout.addView(info)
        layout.addView(btnApply)
        layout.addView(btnReset)
        layout.addView(btnPin)
        layout.addView(editor)
        scroll.addView(layout)
        setContentView(scroll)
    }
    companion object {
        val DEFAULT_CODE = """
import datetime

BELLS = [
    ("08:00", "08:40"),
    ("08:50", "09:30"),
    ("09:40", "10:20"),
    ("10:40", "11:20"),
    ("11:40", "12:20"),
    ("12:30", "13:10"),
    ("13:20", "14:00"),
    ("14:10", "14:50"),
]

SCHEDULE = {
    0: ["Урок 1", "Урок 2", "Урок 3", "Урок 4", "Урок 5", "Урок 6"],
    1: [
        "История (к409)",
        "Биология (к302)",
        "Английский (к305)",
        "Информатика (к211)",
        "Химия (к214)",
        "Физ-ра",
        "Физика (к212)",
        "Родная лит-ра (к408)"
    ],
    2: ["Урок 1", "Урок 2", "Урок 3", "Урок 4", "Урок 5", "Урок 6"],
    3: ["Урок 1", "Урок 2", "Урок 3", "Урок 4", "Урок 5", "Урок 6"],
    4: ["Урок 1", "Урок 2", "Урок 3", "Урок 4", "Урок 5", "Урок 6"],
    5: ["Урок 1", "Урок 2"],
}

DAYS_RU = ["Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье"]

def to_mins(t_str):
    h, m = map(int, t_str.split(":"))
    return h * 60 + m

def render():
    now = datetime.datetime.now()
    wd = now.weekday()
    cur_m = now.hour * 60 + now.minute

    show_wd = wd
    is_tomorrow = False
    if wd == 6:
        show_wd = 0
        is_tomorrow = True
    elif wd in SCHEDULE:
        last_idx = min(len(SCHEDULE[wd]), len(BELLS)) - 1
        if last_idx >= 0 and cur_m > to_mins(BELLS[last_idx][1]):
            show_wd = 0 if wd >= 5 else wd + 1
            is_tomorrow = True

    lessons = SCHEDULE.get(show_wd, [])
    day_name = DAYS_RU[show_wd]
    title = f"{'Завтра' if is_tomorrow else 'Сегодня'} • {day_name}"

    lines = []
    for i, subj in enumerate(lessons):
        if i >= len(BELLS):
            break
        b_start, b_end = BELLS[i]
        s_m, e_m = to_mins(b_start), to_mins(b_end)
        prefix = f"{i+1}. "
        if not is_tomorrow:
            if s_m <= cur_m <= e_m:
                left = e_m - cur_m
                prefix = f"▶ {i+1}. "
                subj = f"{subj} (-{left}м)"
            elif cur_m < s_m and (i == 0 or cur_m > to_mins(BELLS[i-1][1])):
                wait = s_m - cur_m
                prefix = f"⏳ {i+1}. "
                subj = f"{subj} (+{wait}м)"
        lines.append(f"{prefix}{b_start} {subj}")

    return {
        "title": title,
        "body": "\n".join(lines) if lines else "Выходной день!",
        "bg_color": "#D90D1722",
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
        if (intent.action == Intent.ACTION_TIME_TICK || intent.action == Intent.ACTION_TIME_CHANGED) {
            updateAllWidgets(context)
        }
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
            views.setInt(R.id.widget_root, "setBackgroundColor", Color.parseColor(data.optString("bg_color", "#D90D1722")))
            views.setTextColor(R.id.widget_title, Color.parseColor(data.optString("text_color", "#1FB8FA")))
            manager.updateAppWidget(widgetId, views)
        }
    }
}
