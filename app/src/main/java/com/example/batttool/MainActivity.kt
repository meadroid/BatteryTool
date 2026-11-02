package com.example.batttool

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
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

    private val colNames = arrayOf("允许后台运行", "优化", "无限制")

    // 配色变量：不再在类初始化时计算，全部挪进 setupUi（可被 try 捕获）
    private var bgColor = Color.WHITE
    private var cardColor = Color.WHITE
    private var mainText = Color.BLACK
    private var subText = 0xFF757575.toInt()
    private var lineColor = 0xFFE0E0E0.toInt()
    private var btnColor = 0xFFE8E8E8.toInt()
    private val green = 0xFF4CAF50.toInt()
    private val red = 0xFFE53935.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            initColors()   // 深浅色配色（现在在 try 内，出错可捕获）
            setupUi()
        } catch (e: Throwable) {
            try { showError(e) } catch (e2: Throwable) { /* 双保险 */ }
        }
    }

    /** 深浅色自适应配色 */
    private fun initColors() {
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        bgColor   = if (dark) 0xFF121212.toInt() else 0xFFFAFAFA.toInt()
        cardColor = if (dark) 0xFF1E1E1E.toInt() else Color.WHITE
        mainText  = if (dark) 0xFFEEEEEE.toInt() else 0xFF212121.toInt()
        subText   = if (dark) 0xFF9E9E9E.toInt() else 0xFF757575.toInt()
        lineColor = if (dark) 0xFF2E2E2E.toInt() else 0xFFE0E0E0.toInt()
        btnColor  = if (dark) 0xFF2C2C2C.toInt() else 0xFFE8E8E8.toInt()
    }

    // ---------- 主界面 ----------
    private fun setupUi() {
        pm = packageManager
        powerMgr = getSystemService(PowerManager::class.java)

        val root = ScrollView(this).apply { setBackgroundColor(bgColor) }
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 40, 24, 40)
        }
        root.addView(outer)
        setContentView(root)

        outer.addView(TextView(this).apply {
            text = "电池白名单工具"
            textSize = 22f
            setTextColor(mainText)
            setPadding(12, 0, 0, 20)
        })

        outer.addView(bigButton("⚙ 打开系统 Doze 白名单界面") { openSystemList("") })
        outer.addView(bigButton("🔧 授权本工具弹窗权限（弹框被拦时点这个）") { openSelfSettings() })

        searchBox = EditText(this).apply {
            hint = "搜索应用名或包名"
            textSize = 15f
            setTextColor(mainText)
            setHintTextColor(subText)
            setBackgroundColor(cardColor)
            setPadding(28, 24, 28, 24)
        }
        outer.addView(searchBox)

        outer.addView(buildHeader())
        outer.addView(divider())

        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        outer.addView(listBox)

        buildList()
    }

    /** 崩溃信息展示页 */
    private fun showError(e: Throwable) {
        val root = ScrollView(this).apply { setBackgroundColor(Color.BLACK) }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 60, 24, 60)
        }
        root.addView(box)
        setContentView(root)

        box.addView(TextView(this).apply {
            text = "⚠ 启动出错，请把本页截图发给开发者"
            textSize = 18f
            setTextColor(Color.RED)
            setPadding(0, 0, 0, 24)
        })
        box.addView(TextView(this).apply {
            text = "${e.javaClass.name}\n\n${e.message}\n\n" +
                    e.stackTrace.joinToString("\n") { it.toString() }
            textSize = 12f
            setTextColor(0xFFCCCCCC.toInt())
        })
    }

    override fun onResume() {
        super.onResume()
        try {
            if (::listBox.isInitialized) buildList()
        } catch (e: Throwable) {
            try { showError(e) } catch (e2: Throwable) { /* 双保险 */ }
        }
    }

    // ---------- 界面构建 ----------

    private fun bigButton(text: String, onClick: () -> Unit): View {
        return Button(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(mainText)
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(btnColor)
                cornerRadius = 24f
            }
            setAllCaps(false)
            setPadding(0, 28, 0, 28)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 12, 0, 12) }
            setOnClickListener { onClick() }
        }
    }

    private fun buildHeader(): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(cell("应用", weight = 2.4f, bold = true))
        colNames.forEach { row.addView(cell(it, weight = 1f, bold = true, small = true)) }
        return row
    }

    private fun appRow(app: ApplicationInfo): View {
        val label = app.loadLabel(pm).toString()
        val pkg = app.packageName
        val allowed = powerMgr.isIgnoringBatteryOptimizations(pkg)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(12, 28, 12, 28)
            gravity = Gravity.CENTER_VERTICAL
        }

        row.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2.4f)
            addView(TextView(this@MainActivity).apply {
                text = label
                textSize = 16f
                setTextColor(mainText)
                maxLines = 1
            })
            addView(TextView(this@MainActivity).apply {
                text = pkg
                textSize = 11f
                setTextColor(subText)
                maxLines = 1
            })
        })

        row.addView(stateCol(colNames[0], allowed) { requestAllow(pkg, label) })
        row.addView(stateCol(colNames[1], !allowed) {
            if (!allowed) toast("「$label」已是优化状态")
            else openSystemList(label)
        })
        row.addView(stateCol(colNames[2], allowed) { requestAllow(pkg, label) })

        return row
    }

    private fun stateCol(name: String, on: Boolean, onClick: () -> Unit): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onClick() }

            addView(TextView(this@MainActivity).apply {
                text = "●"
                textSize = 20f
                setTextColor(if (on) green else red)
                gravity = Gravity.CENTER
            })
            addView(TextView(this@MainActivity).apply {
                text = name
                textSize = 10f
                setTextColor(if (on) green else red)
                gravity = Gravity.CENTER
            })
        }
    }

    private fun cell(text: String, weight: Float, bold: Boolean = false, small: Boolean = false): View {
        return TextView(this).apply {
            this.text = text
            textSize = if (small) 11f else 14f
            setTextColor(if (bold) mainText else subText)
            gravity = Gravity.CENTER
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight)
        }
    }

    private fun divider() = View(this).apply {
        setBackgroundColor(lineColor)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 2
        ).apply { setMargins(0, 8, 0, 8) }
    }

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
                setTextColor(mainText)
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

    private fun requestAllow(pkg: String, label: String) {
        if (powerMgr.isIgnoringBatteryOptimizations(pkg)) {
            toast("「$label」已在白名单（无限制）")
            return
        }
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:$pkg"))
            )
            toast("若没有弹出授权框，请点顶部按钮开弹窗权限")
        } catch (e: Exception) {
            toast("授权框被拦截，已转到系统白名单界面")
            openSystemList(label)
        }
    }

    private fun openSystemList(label: String) {
        try {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            if (label.isNotEmpty()) {
                toast("在列表里点「$label」→ 选「允许」= 无限制；选「不允许」= 优化")
            }
        } catch (e: Exception) {
            toast("无法打开系统白名单界面")
        }
    }

    private fun openSelfSettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:$packageName"))
            )
            toast("在「其他权限」里找到「后台弹出界面」→ 设为允许")
        } catch (e: Exception) {
            toast("无法打开应用详情页")
        }
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
