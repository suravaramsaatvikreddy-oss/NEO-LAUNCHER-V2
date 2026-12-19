package com.neo.launcher

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.neo.launcher.utils.dpF
import com.neo.launcher.utils.toast
import com.neo.launcher.widgets.DotMatrixView

/** Setup screen: shown when NEO Launcher is opened from another launcher. */
class MainActivity : AppCompatActivity() {

    private lateinit var statusView: TextView

    private val roleRequest =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            updateStatus()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val title: DotMatrixView = findViewById(R.id.main_title)
        title.cellSizePx = dpF(10f)
        title.text = "NEO"
        statusView = findViewById(R.id.main_status)

        findViewById<Button>(R.id.btn_default).setOnClickListener { requestDefaultHome() }
        findViewById<Button>(R.id.btn_open).setOnClickListener {
            startActivity(Intent(this, HomeActivity::class.java))
        }
        findViewById<Button>(R.id.btn_settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun isDefaultHome(): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == packageName
    }

    private fun updateStatus() {
        val state = if (isDefaultHome()) "YES" else "NO"
        statusView.text = "ANDROID API ${Build.VERSION.SDK_INT}\nDEFAULT HOME APP: $state"
    }

    private fun requestDefaultHome() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                if (roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
                    toast("NEO Launcher is already the default home app")
                    return
                }
                try {
                    roleRequest.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
                    return
                } catch (e: Exception) {
                    // fall through to the settings screen
                }
            }
        }
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (e: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (e2: ActivityNotFoundException) {
                toast("Press the Home button and choose NEO Launcher > Always")
            }
        }
    }
}
