package com.example.batttool

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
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

    // ===== 排序状态 =====
    private enum class SortKey { NAME, ALLOWED, OPTIMIZED }
    private var sortKey: SortKey? = null
    private var sortDir = 0   // 0=默认 1=绿优先(或A-Z) 2=红优先(或Z-A)

    // ===== 绿色系配色（浅色轻盈 / 深色和谐）=====
    private var bgColor = Color.WHITE
    private var cardColor = Color.WHITE
    private var mainText = Color.BLACK
    private var subText = Color.GRAY
    private var lineColor = Color.LTGRAY
    private var accent = 0xFF43A047.toInt()   // 主绿：胶囊选中/标题栏
    private var dotGreen = 0xFF4CAF50.toInt()
    private var dotRed = 0xFFE53935.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            initColors()
            setupBars()
            setupUi()
        } catch (e: Throwable) {
            try { showError(e) } catch (e2: Throwable) { }
        }
    }

    private fun initColors() {
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        if (dark) {
            bgColor   = 0xFF101810.toInt()
            cardColor = 0xFF1B261B.toInt()
            mainText  = 0xFFC8E6C9.toInt()
            subText   = 0xFF81C784.toInt()
            lineColor = 0xFF243224.toInt()
            accent    = 0xFF2E7D32.toInt()
            dotGreen  = 0xFF66BB6A.toInt()
            dotRed    = 0xFFEF5350.toInt()
        } else {
            bgColor   = 0xFFF3FAF1.toInt()
            cardColor = Color.WHITE
            mainText  = 0xFF1B5E20.toInt()
            subText   = 0xFF66BB6A.toInt()
            lineColor = 0xFFDCEDC8.toInt()
            accent    = 0xFF43A047.toInt()
            dotGreen  = 0xFF4CAF50.toInt()
            dotRed    = 0xFFE53935.toInt()
        }
    }

    /** 标题栏 + 状态栏：绿色，左上角"幕·白"，右上角 ⋮ 菜单 */
    private fun setupBars() {
        window.statusBarColor = accent
        actionBar?.let {
            it.setBackgroundDrawable(ColorDrawable(accent))
            val t = SpannableString("幕·白")
            t.setSpan(ForegroundColorSpan(Color.WHITE), 0, t.length, 0)
            it.title = t
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_system_list -> openSystemList("")
            R.id.action_self_auth   -> openSelfSettings()
            R.id.action_refresh     -> { buildList(); toast("已刷新") }
        }
        return super.onOptionsItemSelected(item)
    }

    // ---------- 主界面 ----------
    private fun setupUi() {
        pm = packageManager
        powerMgr = getSystemService(PowerManager::class.java)

        val root = ScrollView(this).apply { setBackgroundColor(bgColor) }
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 32, 24, 40)
        }
        root.addView(outer)
        setContentView(root)

        // ===== 搜索框 =====
        searchBox = EditText(this).apply {
            hint = "搜索应用名或包名"
            textSize = 15f
            setTextColor(mainText)
            setHintTextColor(subText)
            background = round(cardColor, 48f)
            setPadding(36, 30, 36, 30)
        }
        outer.addView(searchBox, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 0, 0, 24) })

        // ===== 四个胶囊排序按钮 =====
        val caps = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        caps.addView(capsule("应用名称", SortKey.NAME, 2.2f))
        caps.addView(capsule("允许后台", SortKey.ALLOWED, 1f))
        caps.addView(capsule("优化", SortKey.OPTIMIZED, 1f))
        caps.addView(capsule("无限制", SortKey.ALLOWED, 1f))
        outer.addView(caps, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 0, 0, 16) })

        // ===== 应用列表 =====
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        outer.addView(listBox)
        buildList()
    }

    /** 胶囊按钮：点击循环 默认→绿→红→默认（名称列只有 默认→A-Z→默认） */
    private fun capsule(text: String, key: SortKey, weight: Float): View {
        val tv = TextView(this).apply {
            this.text = text
            textSize = 13f
            gravity = Gravity.CENTER
            maxLines = 1
            setPadding(20, 22, 20, 22)
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, weight).apply {
                setMargins(if (weight < 2) 12 else 0, 0, 12, 0)
            }
        }
        tv.setOnClickListener {
            if (sortKey != key) { sortKey = key; sortDir = 1 }
            else {
                sortDir++
                val maxDir = if (key == SortKey.NAME) 1 else 2
                if (sortDir > maxDir) { sortKey = null; sortDir = 0 }
            }
            refreshCapsules(); buildList()
        }
        tv.tag = key
        return tv
    }

    /** 按当前排序状态刷新胶囊颜色 */
    private fun refreshCapsules() {
        // 遍历找胶囊（保存在 listBox 之前，需从 content 里找）
        val root = findViewById<View>(android.R.id.content)
        forEachDeep(root) { v ->
            if (v is TextView && v.tag is SortKey) {
                val key = v.tag as SortKey
                val active = sortKey == key && sortDir > 0
                val dirGreen = sortDir == 1
                v.background = round(
                    when {
                        !active -> cardColor
                        dirGreen -> accent
                        else -> 0xFFB71C1C.toInt()
                    }, 48f)
                v.setTextColor(if (active) Color.WHITE else mainText)
                v.setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
            }
        }
    }

    private fun forEachDeep(v: View, action: (View) -> Unit) {
        action(v)
        if (v is ViewGroup2) for (i in 0 until v.childCount) forEachDeep(v.getChildAt(i), action)
    }
    private typealias ViewGroup2 = android.view.ViewGroup

    // ---------- 界面构建 ----------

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
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2.2f)
            addView(TextView(this@MainActivity).apply {
                text = label; textSize = 16f; setTextColor(mainText); maxLines = 1
            })
            addView(TextView(this@MainActivity).apply {
                text = pkg; textSize = 11f; setTextColor(subText); maxLines = 1
            })
        })

        row.addView(stateCol("允许后台", allowed) { requestAllow(pkg, label) })
        row.addView(stateCol("优化", !allowed) {
            if (!allowed) toast("「$label」已是优化状态") else openSystemList(label)
        })
        row.addView(stateCol("无限制", allowed) { requestAllow(pkg, label) })

        return row
    }

    private fun stateCol(name: String, on: Boolean, onClick: () -> Unit): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onClick() }
            addView(TextView(this@MainActivity).apply {
                text = "●"; textSize = 20f
                setTextColor(if (on) dotGreen else dotRed); gravity = Gravity.CENTER
            })
            addView(TextView(this@MainActivity).apply {
                text = name; textSize = 10f
                setTextColor(if (on) dotGreen else dotRed); gravity = Gravity.CENTER
            })
        }
    }

    private fun divider() = View(this).apply {
        setBackgroundColor(lineColor)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 2
        ).apply { setMargins(0, 8, 0, 8) }
    }

    // ---------- 列表数据 + 排序 ----------

    private fun buildList() {
        if (!::listBox.isInitialized) return
        listBox.removeAllViews()

        val query = searchBox.text.toString().trim().lowercase()
        var apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .filter { query.isEmpty() ||
                    it.loadLabel(pm).toString().lowercase().contains(query) ||
                    it.packageName.lowercase().contains(query) }
            .map { it to powerMgr.isIgnoringBatteryOptimizations(it.packageName) }

        apps = when (sortKey) {
            SortKey.NAME ->
                if (sortDir == 1) apps.sortedBy { it.first.loadLabel(pm).toString() } else apps
            SortKey.ALLOWED -> when (sortDir) {
                1 -> apps.sortedByDescending { it.second }   // 白名单在前（绿）
                2 -> apps.sortedBy { it.second }             // 白名单在后（红）
                else -> apps
            }
            SortKey.OPTIMIZED -> when (sortDir) {
                1 -> apps.sortedBy { it.second }             // 优化在前（绿）
                2 -> apps.sortedByDescending { it.second }   // 优化在后（红）
                else -> apps
            }
        }

        if (apps.isEmpty()) {
            listBox.addView(TextView(this).apply {
                text = "没有匹配的应用"
                textSize = 15f; setTextColor(mainText); setPadding(12, 40, 0, 0)
            })
            return
        }

        apps.forEach { (app, allowed) ->
            listBox.addView(appRowWithState(app, allowed))
            listBox.addView(divider())
        }
        refreshCapsules()
    }

    private fun appRowWithState(app: ApplicationInfo, allowed: Boolean): View {
        val label = app.loadLabel(pm).toString()
        val pkg = app.packageName
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(12, 28, 12, 28)
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2.2f)
            addView(TextView(this@MainActivity).apply {
                text = label; textSize = 16f; setTextColor(mainText); maxLines = 1
            })
            addView(TextView(this@MainActivity).apply {
                text = pkg; textSize = 11f; setTextColor(subText); maxLines = 1
            })
        })
        row.addView(stateCol("允许后台", allowed) { requestAllow(pkg, label) })
        row.addView(stateCol("优化", !allowed) {
            if (!allowed) toast("「$label」已是优化状态") else openSystemList(label)
        })
        row.addView(stateCol("无限制", allowed) { requestAllow(pkg, label) })
        return row
    }

    // ---------- 崩溃信息页 ----------

    private fun showError(e: Throwable) {
        val root = ScrollView(this).apply { setBackgroundColor(Color.BLACK) }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(24, 60, 24, 60)
        }
        root.addView(box)
        setContentView(root)
        box.addView(TextView(this).apply {
            text = "⚠ 启动出错，请截图发给开发者"
            textSize = 18f; setTextColor(Color.RED); setPadding(0, 0, 0, 24)
        })
        box.addView(TextView(this).apply {
            text = "${e.javaClass.name}\n\n${e.message}\n\n" +
                    e.stackTrace.joinToString("\n") { it.toString() }
            textSize = 12f; setTextColor(0xFFCCCCCC.toInt())
        })
    }

    override fun onResume() {
        super.onResume()
        try { buildList() } catch (e: Throwable) { try { showError(e) } catch (e2: Throwable) { } }
    }

    // ---------- 动作 ----------

    private fun requestAllow(pkg: String, label: String) {
        if (powerMgr.isIgnoringBatteryOptimizations(pkg)) {
            toast("「$label」已在白名单（无限制）"); return
        }
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:$pkg")))
            toast("若没有弹出授权框，请点右上角 ⋮ → 授权弹窗权限")
        } catch (e: Exception) {
            toast("授权框被拦截，已转到系统白名单界面")
            openSystemList(label)
        }
    }

    private fun openSystemList(label: String) {
        try {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            if (label.isNotEmpty())
                toast("点「$label」→ 选「允许」= 无限制；选「不允许」= 优化")
        } catch (e: Exception) { toast("无法打开系统白名单界面") }
    }

    private fun openSelfSettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:$packageName")))
            toast("在「其他权限」里找到「后台弹出界面」→ 设为允许")
        } catch (e: Exception) { toast("无法打开应用详情页") }
    }

    private fun round(color: Int, radius: Float) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
