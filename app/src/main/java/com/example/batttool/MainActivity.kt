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

    // 状态列标题
    private val colNames = arrayOf("允许后台运行", "优化", "无限制")

    // ===== 深浅色自适应统一配色 =====
    private val isDark: Boolean by lazy {
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
    }
    private val bgColor   = if (isDark) 0xFF121212.toInt() else 0xFFFAFAFA.toInt() // 背景
    private val cardColor = if (isDark) 0xFF1E1E1E.toInt() else Color.WHITE        // 搜索框/按钮底色
    private val mainText  = if (isDark) 0xFFEEEEEE.toInt() else 0xFF212121.toInt() // 主文字
    private val subText   = if (isDark) 0xFF9E9E9E.toInt() else 0xFF757575.toInt() // 次要文字
    private val lineColor = if (isDark) 0xFF2E2E2E.toInt() else 0xFFE0E0E0.toInt() // 分隔线
    private val btnColor  = if (isDark) 0xFF2C2C2C.toInt() else 0xFFE8E8E8.toInt() // 按钮底色
    private val btnText   = mainText                                               // 按钮文字
    private val green     = 0xFF4CAF50.toInt()
    private val red       = 0xFFE53935.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        pm = packageManager
        powerMgr = getSystemService(PowerManager::class.java)

        val root = ScrollView(this).apply { setBackgroundColor(bgColor) }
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
            setTextColor(mainText)
            setPadding(12, 0, 0, 20)
        })

        // ===== 常驻按钮：直接进系统 Doze 白名单 =====
        outer.addView(bigButton("⚙ 打开系统 Doze 白名单界面") { openSystemList("") })

        // ===== 常驻按钮：开本 App 的"后台弹出界面"权限 =====
        outer.addView(bigButton("🔧 授权本工具弹窗权限（弹框被拦时点这个）") { openSelfSettings() })

        // ===== 搜索框 =====
        searchBox = EditText(this).apply {
            hint = "搜索应用名或包名"
            textSize = 15f
            setTextColor(mainText)
            setHintTextColor(subText)
            setBackgroundColor(cardColor)
            setPadding(28, 24, 28, 24)
        }
        outer.addView(searchBox)

        // ===== 表头 =====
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

    /** 常驻大按钮 */
    private fun bigButton(text: String, onClick: () -> Unit): View {
        return Button(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(btnText)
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

    /** 表头行 */
    private fun buildHeader(): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(cell("应用", weight = 2.4f, bold = true))
        colNames.forEach { row.addView(cell(it, weight = 1f, bold = true, small = true)) }
        return row
    }

    /** 一条应用行 */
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

        // 三列状态
        row.addView(stateCol(colNames[0], allowed) { requestAllow(pkg, label) })
        row.addView(stateCol(colNames[1], !allowed) {
            if (!allowed) toast("「$label」已是优化状态")
            else openSystemList(label)
        })
        row.addView(stateCol(colNames[2], allowed) { requestAllow(pkg, label) })

        return row
    }

    /** 状态列：绿点 = 生效，红点 = 未生效 */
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

    /** 通用文字格 */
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

    // ---------- 动作（三层兜底） ----------

    /**
     * 入白名单：
     * 1. 已在白名单 → 提示
     * 2. 先试直接弹系统授权框
     * 3. 被拦（HyperOS 后台弹出限制）→ 自动跳系统 Doze 列表
     */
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
            toast("若没有弹出授权框，请点顶部按钮开弹窗权限，或用系统白名单界面")
        } catch (e: Exception) {
            toast("授权框被拦截，已转到系统白名单界面")
            openSystemList(label)
        }
    }

    /** 打开系统电池优化列表（Doze 白名单） */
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

    /** 打开本 App 的系统应用详情页，去开"后台弹出界面"权限 */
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
