package com.example.batttool

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var listBox: LinearLayout
    private lateinit var pm: PackageManager
    private lateinit var powerMgr: PowerManager
    private lateinit var searchBox: EditText

    // 状态列标题
    private val colNames = arrayOf("允许后台运行", "优化", "无限制")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        pm = packageManager
        powerMgr = getSystemService(PowerManager::class.java)

        val root = ScrollView(this).apply { setBackgroundColor(Color.WHITE) }
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 40, 24, 40)
        }
        root.addView(outer)
        setContentView(root)

        // ===== 标题 =====
        outer.addView(TextView(this).apply {
            text = "电池白名单工具"
            textSize = 22f
            setTextColor(Color.BLACK)
            setPadding(12, 0, 0, 24)
        })

        // ===== 搜索框 =====
        searchBox = EditText(this).apply {
            hint = "搜索应用名或包名"
            textSize = 15f
        }
        outer.addView(searchBox)

        // ===== 表头：应用名 + 三个状态列 =====
        outer.addView(buildHeader())
        outer.addView(divider())

        // ===== 应用列表 =====
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        outer.addView(listBox)

        buildList()
    }

    override fun onResume() {
        super.onResume()
        if (::listBox.isInitialized) buildList()   // 从授权框回来后刷新状态点
    }

    // ---------- 界面构建 ----------

    /** 表头行 */
    private fun buildHeader(): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(cell("应用", weight = 2.4f, bold = true))
        colNames.forEach { row.addView(cell(it, weight = 1f, bold = true, small = true)) }
        return row
    }

    /** 一条应用行：左边应用名，右边三个状态点 */
    private fun appRow(app: ApplicationInfo): View {
        val label = app.loadLabel(pm).toString()
        val pkg = app.packageName
        val allowed = powerMgr.isIgnoringBatteryOptimizations(pkg)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(12, 28, 12, 28)
            gravity = Gravity.CENTER_VERTICAL
        }

        // 应用名（两行：名称 + 包名）
        row.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2.4f)
            addView(TextView(this@MainActivity).apply {
                text = label
                textSize = 16f
                setTextColor(Color.BLACK)
                maxLines = 1
            })
            addView(TextView(this@MainActivity).apply {
                text = pkg
                textSize = 11f
                setTextColor(0xFF999999.toInt())
                maxLines = 1
            })
        })

        // 状态列1：允许后台运行（与无限制同一开关；点击→弹授权框）
        row.addView(stateCol(colNames[0], allowed) { requestAllow(pkg, label) })

        // 状态列2：优化（当前默认态；点击→跳系统列表设为不允许）
        row.addView(stateCol(colNames[1], !allowed) {
            if (!allowed) toast("「$label」已是优化状态")
            else openSystemList(label)
        })

        // 状态列3：无限制（点击→弹授权框）
        row.addView(stateCol(colNames[2], allowed) { requestAllow(pkg, label) })

        return row
    }

    /** 单个状态列：圆点 + 文字，亮绿点 = 生效 */
    private fun stateCol(name: String, on: Boolean, onClick: () -> Unit): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onClick() }

            addView(TextView(this@MainActivity).apply {
                text = "●"
                textSize = 20f
                setTextColor(if (on) 0xFF4CAF50.toInt() else 0xFFCCCCCC.toInt())
                gravity = Gravity.CENTER
            })
            addView(TextView(this@MainActivity).apply {
                text = name
                textSize = 10f
                setTextColor(if (on) 0xFF4CAF50.toInt() else 0xFFAAAAAA.toInt())
                gravity = Gravity.CENTER
            })
        }
    }

    /** 通用文字格 */
    private fun cell(text: String, weight: Float, bold: Boolean = false, small: Boolean = false): View {
        return TextView(this).apply {
            this.text = text
            textSize = if (small) 11f else 14f
            setTextColor(if (bold) Color.BLACK else 0xFF666666.toInt())
            gravity = Gravity.CENTER
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight)
        }
    }

    private fun divider() = View(this).apply {
        setBackgroundColor(0xFFEEEEEE.toInt())
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 2
        ).apply { setMargins(0, 8, 0, 8) }
    })

    // ---------- 列表数据 ----------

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
            listBox.addView(TextView(this).apply {
                text = "没有匹配的应用"
                textSize = 15f
                setPadding(12, 40, 0, 0)
            })
            return
        }

        apps.forEach { app ->
            listBox.addView(appRow(app))
            listBox.addView(divider())
        }
    }

    // ---------- 动作 ----------

    /** 弹系统授权框：允许 = 进白名单（允许后台运行 + 无限制 同时点亮） */
    private fun requestAllow(pkg: String, label: String) {
        if (powerMgr.isIgnoringBatteryOptimizations(pkg)) {
            toast("「$label」已是白名单状态")
            return
        }
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:$pkg"))
            )
        } catch (e: Exception) {
            toast("授权框被系统拦截，改跳系统列表")
            openSystemList(label)
        }
    }

    /** 打开系统电池优化列表（用于把应用移出白名单=优化） */
    private fun openSystemList(label: String) {
        try {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            toast("在系统列表里把「$label」设为「不允许」即可恢复优化")
        } catch (e: Exception) {
            toast("无法打开系统列表")
        }
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
