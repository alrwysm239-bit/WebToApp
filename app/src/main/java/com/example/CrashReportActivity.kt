package com.example

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.system.exitProcess

/**
 * Standalone crash viewer activity running in a separate `:crash` process using pure Android Views
 * (zero Compose, zero Room, zero Firebase dependencies) so crashes during startup are always inspectable.
 */
class CrashReportActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val report = intent?.getStringExtra(CrashReporter.EXTRA_CRASH_REPORT)
            ?.takeIf { it.isNotBlank() }
            ?: CrashReporter.readSavedReport(this)
            ?: "No crash stack trace recorded."

        CrashReporter.saveReportSync(this, report)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0D18"))
            val pad = dp(18)
            setPadding(pad, dp(42), pad, dp(20))
        }

        val titleView = TextView(this).apply {
            text = "تقرير خطأ التشغيل / Crash Report"
            setTextColor(Color.parseColor("#FF6B81"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setTypeface(Typeface.DEFAULT_BOLD)
        }
        root.addView(titleView)

        val subtitleView = TextView(this).apply {
            text = "توقف التطبيق بسبب استثناء غير معالج. يمكنك نسخ التفاصيل أو مشاركتها لإصلاح السبب، ثم إعادة التشغيل."
            setTextColor(Color.parseColor("#B8C0E0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dp(6), 0, dp(12))
        }
        root.addView(subtitleView)

        val cardBg = GradientDrawable().apply {
            setColor(Color.parseColor("#131629"))
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.parseColor("#44FF6B81"))
        }

        val traceText = TextView(this).apply {
            text = report
            setTextColor(Color.parseColor("#E9EEFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            val textPad = dp(14)
            setPadding(textPad, textPad, textPad, textPad)
        }

        val hScroll = HorizontalScrollView(this).apply {
            isFillViewport = true
            addView(
                traceText,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }

        val vScroll = ScrollView(this).apply {
            background = cardBg
            isFillViewport = true
            addView(
                hScroll,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }

        root.addView(
            vScroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            ),
        )

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, 0)
        }

        fun makeButton(label: String, bgHex: String): Button = Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = dp(12).toFloat()
            }
            minHeight = dp(48)
        }

        val copyBtn = makeButton("نسخ", "#2B3252").apply {
            setOnClickListener {
                runCatching {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("WebForge Crash Report", report))
                    Toast.makeText(this@CrashReportActivity, "تم نسخ تقرير الخطأ ✓", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val shareBtn = makeButton("مشاركة", "#1D5E7A").apply {
            setOnClickListener {
                runCatching {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "WebForge Crash Report")
                        putExtra(Intent.EXTRA_TEXT, report)
                    }
                    startActivity(Intent.createChooser(shareIntent, "مشاركة تقرير الخطأ"))
                }
            }
        }

        val restartBtn = makeButton("إعادة التشغيل", "#5B3DF5").apply {
            setOnClickListener {
                CrashReporter.clearSavedReport(this@CrashReportActivity)
                runCatching {
                    val restartIntent = Intent(this@CrashReportActivity, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    }
                    startActivity(restartIntent)
                }
                finish()
                exitProcess(0)
            }
        }

        val gap = dp(8)
        btnRow.addView(copyBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = gap })
        btnRow.addView(shareBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = gap })
        btnRow.addView(restartBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f))

        root.addView(
            btnRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        setContentView(root)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics,
        ).toInt()
}
