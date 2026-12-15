package com.srf.freeformpoc

import android.app.ActivityOptions
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private data class AppItem(
        val label: String,
        val packageName: String
    ) {
        override fun toString(): String = "$label\n$packageName"
    }

    private lateinit var tvStatus: TextView
    private val apps = mutableListOf<AppItem>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 36, 36, 36)
            setBackgroundColor(Color.parseColor("#111318"))
        }

        val title = TextView(this).apply {
            text = "SRF FREE-FORM POC (TAHAP 1)"
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(title)

        tvStatus = TextView(this).apply {
            text = "Tap aplikasi di bawah untuk menguji peluncuran Free-form (Bounds + Mode 5)."
            setTextColor(Color.parseColor("#A7B0C0"))
            textSize = 13f
            setPadding(0, 12, 0, 20)
        }
        root.addView(tvStatus)

        val btnQuickTikTok = Button(this).apply {
            text = "Uji Cepat: TikTok Shop Seller (com.tiktokshop.seller)"
            setOnClickListener {
                launchFreeform("com.tiktokshop.seller", "TikTok Seller")
            }
        }
        root.addView(btnQuickTikTok)

        val listTitle = TextView(this).apply {
            text = "Daftar Aplikasi Terpasang:"
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 24, 0, 10)
        }
        root.addView(listTitle)

        loadLaunchableApps()

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            apps
        )

        val listView = ListView(this).apply {
            this.adapter = adapter
            setBackgroundColor(Color.parseColor("#1A1F29"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setOnItemClickListener { _, _, position, _ ->
                val item = apps[position]
                launchFreeform(item.packageName, item.label)
            }
        }
        root.addView(listView)

        setContentView(root)
    }

    private fun loadLaunchableApps() {
        apps.clear()
        val pm = packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val priorityPackages = listOf(
            "com.tiktokshop.seller",
            "com.shopee.id",
            "com.lazada.android",
            "com.android.chrome"
        )

        val mapped = resolveInfos
            .mapNotNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == packageName) return@mapNotNull null
                val label = ri.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
                AppItem(label = label, packageName = pkg)
            }
            .distinctBy { it.packageName }
            .sortedWith(
                compareBy<AppItem> { item ->
                    val idx = priorityPackages.indexOf(item.packageName)
                    if (idx == -1) Int.MAX_VALUE else idx
                }.thenBy { it.label.lowercase() }
            )

        apps.addAll(mapped)
    }

    private fun launchFreeform(targetPackage: String, targetLabel: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(targetPackage)
        if (launchIntent == null) {
            tvStatus.text = "Gagal: Paket $targetPackage tidak ditemukan / tidak punya launcher intent."
            return
        }

        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        )

        val dm = resources.displayMetrics
        val width = (dm.widthPixels * 0.78).toInt()
        val height = (dm.heightPixels * 0.62).toInt()
        val left = ((dm.widthPixels - width) / 2).coerceAtLeast(24)
        val top = ((dm.heightPixels - height) / 2).coerceAtLeast(80)
        val bounds = Rect(left, top, left + width, top + height)

        val options = ActivityOptions.makeBasic()

        var modeApplied = false
        try {
            // WINDOWING_MODE_FREEFORM = 5 pada WindowConfiguration Android
            val method = ActivityOptions::class.java.getMethod(
                "setLaunchWindowingMode",
                Int::class.javaPrimitiveType
            )
            method.invoke(options, 5)
            modeApplied = true
        } catch (_: Throwable) {
            modeApplied = false
        }

        try {
            options.setLaunchBounds(bounds)
        } catch (_: Throwable) {
            // Abaikan jika ditolak pada level API tertentu
        }

        try {
            startActivity(launchIntent, options.toBundle())
            tvStatus.text =
                "Dikirim: $targetLabel ($targetPackage)\n" +
                "Bounds: [${bounds.left}, ${bounds.top}, ${bounds.right}, ${bounds.bottom}] | " +
                "setLaunchWindowingMode(5): ${if (modeApplied) "OK" else "Fallback"}"
        } catch (e: Exception) {
            tvStatus.text = "Error saat startActivity $targetPackage: ${e.message}"
        }
    }
}
