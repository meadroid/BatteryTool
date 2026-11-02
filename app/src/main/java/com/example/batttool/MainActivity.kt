package com.example.batttool

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var listBox: LinearLayout
    private lateinit var pm: PackageManager
    private lateinit var powerMgr: PowerManager
    private lateinit var searchBox: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        pm = packageManager
        powerMgr = getSystemService(PowerManager::class.java)

        // ===== 动态搭建界面（无需布局XML）=====
        val root = ScrollView(this)
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }
        root.addView(outer)
        setContentView(root)

        outer.addView(title("电池白名单工具"))

        // 搜索框
        searchBox = EditText(this).apply { hint = "搜索应用名或包名" }
        outer.addView(searchBox)

        // 刷新按钮
        outer.addView(btn("刷新应用列表") { buildList() })

        // 列表容器
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        outer.addView(listBox)

        buildList()
    }

    /** 生成应用列表：只显示有桌面图标的应用，支持搜索过滤 */
    private fun buildList() {
        listBox.removeAllViews()
        val query = searchBox.text.toString().trim().lowercase()

        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .filter { query.isEmpty() ||
                    it.loadLabel(pm).toString().lowercase().contains(query) ||
                    it.packageName.lowercase().contains(query) }
            .sortedBy { it.loadLabel(pm).toString() }

        if (apps.isEmpty()) {
            listBox.addView(title("没有匹配的应用"))
            return
        }

        for (app in apps) {
            listBox.addView(appRow(app))
        }
    }

    /** 单行：应用名+状态，点击弹授权框或跳详情 */
    private fun appRow(app: ApplicationInfo): View {
        val isWhite = powerMgr.isIgnoringBatteryOptimizations(app.packageName)
        val label = app.loadLabel(pm).toString()

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 30, 0, 30)
            setOnClickListener {
                if (isWhite) {
                    openAppDetails(app.packageName, label)
                } else {
                    requestWhitelist(app.packageName, label)
                }
            }
        }

        row.addView(TextView(this).apply {
            text = "$label  ${if (isWhite) "✅已允许" else "⬜未允许"}"
            textSize = 17f
        })
        row.addView(TextView(this).apply {
            text = app.packageName + if (isWhite) "（点击→应用详情可移出）" else "（点击→弹授权框）"
            textSize = 12f
            setTextColor(0xFF888888.toInt())
        })
        return row
    }

    /** 给指定应用弹"允许忽略电池优化"系统对话框 */
    private fun requestWhitelist(pkg: String, label: String) {
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:$pkg"))
            )
        } catch (e: Exception) {
            toast("此系统不支持直达弹窗，跳转总列表")
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                toast("在列表中找到「$label」→ 设为允许")
            } catch (e2: Exception) {
                toast("总列表也无法打开，改跳应用详情页")
                openAppDetails(pkg, label)
            }
        }
    }

    /** 跳应用详情页 */
    private fun openAppDetails(pkg: String, label: String) {
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:$pkg"))
            )
            toast("详情页 → 电池 → 可调整限制")
        } catch (e: Exception) {
            toast("无法打开「$label」的详情页")
        }
    }

    private fun title(text: String) = TextView(this).apply {
        this.text = text
        textSize = 20f
        setPadding(0, 30, 0, 30)
    }

    private fun btn(text: String, onClick: () -> Unit) =
        Button(this).apply { this.text = text; setOnClickListener { onClick() } }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
