package com.example.melayang

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.graphics.Typeface
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Layar pengaturan: izin overlay, nyalakan/matikan bubble, kelola pintasan. */
class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val pad = dp(16)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        fun label(s: String, size: Float = 14f, bold: Boolean = false) = TextView(this).apply {
            text = s
            textSize = size
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, pad / 2, 0, pad / 4)
        }

        col.addView(label("Melayang", 26f, true))
        col.addView(label("Bubble mengambang dengan browser, terjemah, dan pintasan."))

        val canDraw = Settings.canDrawOverlays(this)
        col.addView(label("Izin tampil di atas aplikasi lain: " + if (canDraw) "✔ aktif" else "✘ belum"))

        if (!canDraw) {
            col.addView(Button(this).apply {
                text = "Beri izin"
                setOnClickListener {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                }
            })
        } else {
            col.addView(Button(this).apply {
                text = if (FloatingService.running) "Matikan bubble" else "Nyalakan bubble"
                setOnClickListener {
                    val svc = Intent(this@MainActivity, FloatingService::class.java)
                    if (FloatingService.running) stopService(svc) else startForegroundService(svc)
                    handler.postDelayed({ render() }, 400)
                }
            })
        }

        // ---- daftar pintasan
        col.addView(label("Pintasan", 18f, true))
        val items = ShortcutStore.load(this)
        if (items.isEmpty()) col.addView(label("Belum ada pintasan."))
        items.forEachIndexed { index, item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
            }
            row.addView(TextView(this).apply {
                text = "${item.name}\n${item.target}"
                textSize = 14f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(Button(this).apply {
                text = "Hapus"
                setOnClickListener {
                    ShortcutStore.remove(this@MainActivity, index)
                    render()
                }
            })
            col.addView(row)
        }

        // ---- form tambah pintasan
        col.addView(label("Tambah pintasan", 16f, true))
        val nameField = EditText(this).apply {
            hint = "Nama (mis. WhatsApp)"
            setSingleLine()
        }
        val targetField = EditText(this).apply {
            hint = "Package (com.whatsapp) atau URL (https://...)"
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
        col.addView(nameField)
        col.addView(targetField)
        col.addView(Button(this).apply {
            text = "Tambah"
            setOnClickListener {
                val n = nameField.text.toString().trim()
                val t = targetField.text.toString().trim()
                if (n.isEmpty() || t.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Nama dan target wajib diisi", Toast.LENGTH_SHORT).show()
                } else {
                    ShortcutStore.add(this@MainActivity, n, t)
                    render()
                }
            }
        })

        setContentView(ScrollView(this).apply { addView(col) })
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
