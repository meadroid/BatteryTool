package com.example.batttool

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 极简界面：一个标题 + 一个按钮
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 120, 60, 60)
        }
        setContentView(box)

        box.addView(TextView(this).apply {
            text = "电池优化白名单\n（Doze 白名单）"
            textSize = 24f
            setPadding(0, 0, 0, 40)
        })

        box.addView(Button(this).apply {
            text = "进入系统白名单界面"
            textSize = 18f
            setOnClickListener { openDozeList() }
        })

        box.addView(TextView(this).apply {
            text = "\n在列表里：\n· 选「不允许」= 受系统优化（默认）\n· 选「允许」= 无限制，后台不被杀"
            textSize = 15f
        })

        // 打开 App 直接自动跳进去，不用点按钮
        openDozeList()
    }

    private fun openDozeList() {
        try {
            // 系统原生"电池优化"白名单总列表（AOSP 界面，不经过小米）
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (e: Exception) {
            try {
                // 备用入口
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (e2: Exception) {
                Toast.makeText(this, "无法打开，请手动到 设置→应用管理 里找", Toast.LENGTH_LONG).show()
            }
        }
    }
}
