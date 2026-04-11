package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities

import android.app.usage.StorageStatsManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.misc.PreferenceUtils
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class AppDetailsActivity : AppCompatActivity() {

    private var packageNameStr: String? = null
    private var appName: String = "App"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_app_details)

        packageNameStr = intent.getStringExtra("package_name")
        if (packageNameStr == null) {
            finish()
            return
        }

        setupToolbar()
        loadAppDetails(packageNameStr!!)
        setupClickListeners()
    }

    private fun setupToolbar() {
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = androidx.core.content.ContextCompat.getColor(this, R.color.primaryDarkColor)
        }
    }

    private fun loadAppDetails(pkg: String) {
        val pm = packageManager
        try {
            val pi = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
            val ai = pi.applicationInfo!!
            appName = ai.loadLabel(pm).toString()

            // Basic Info
            findViewById<ImageView>(R.id.iv_app_icon).setImageDrawable(ai.loadIcon(pm))
            findViewById<TextView>(R.id.tv_app_name).text = appName
            findViewById<TextView>(R.id.tv_package_name).text = pkg

            // Rows
            setupRow(R.id.row_version, "Version", pi.versionName ?: "N/A")
            setupRow(R.id.row_version_code, "Version Code", if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode.toString() else pi.versionCode.toString())
            
            val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            setupRow(R.id.row_install_type, "Installation Type", if (isSystem) "System" else "User")
            
            val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
            setupRow(R.id.row_install_date, "Installation Date", sdf.format(Date(pi.firstInstallTime)))
            setupRow(R.id.row_update_date, "Update Date", sdf.format(Date(pi.lastUpdateTime)))

            val apkFile = File(ai.sourceDir)
            setupRow(R.id.row_app_size, "App Size", Formatter.formatFileSize(this, apkFile.length()))
            setupRow(R.id.row_install_path, "Installation Path", ai!!.sourceDir)
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                setupRow(R.id.row_min_sdk, "Min SDK", ai!!.minSdkVersion.toString())
            } else {
                setupRow(R.id.row_min_sdk, "Min SDK", "N/A")
            }
            setupRow(R.id.row_target_sdk, "Target SDK", ai!!.targetSdkVersion.toString())
            setupRow(R.id.row_uid, "UID", ai!!.uid.toString())

            // Storage Stats (API 26+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    val storageStatsManager = getSystemService(StorageStatsManager::class.java)
                    val storageManager = getSystemService(StorageManager::class.java)
                    val uuid = storageManager.getUuidForPath(apkFile)
                    val stats = storageStatsManager.queryStatsForPackage(uuid, pkg, Process.myUserHandle())
                    
                    setupRow(R.id.row_data_size, "Data Size", Formatter.formatFileSize(this, stats.dataBytes))
                    setupRow(R.id.row_cache_size, "Cache Size", Formatter.formatFileSize(this, stats.cacheBytes))
                } catch (e: Exception) {
                    setupRow(R.id.row_data_size, "Data Size", "Unavailable")
                    setupRow(R.id.row_cache_size, "Cache Size", "Unavailable")
                }
            } else {
                setupRow(R.id.row_data_size, "Data Size", "N/A (< API 26)")
                setupRow(R.id.row_cache_size, "Cache Size", "N/A (< API 26)")
            }

            // Permissions
            loadPermissions(pi)

        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback for some values if error occurred during full load
        }
    }

    private fun setupRow(rowId: Int, label: String, value: String) {
        val row = findViewById<View>(rowId) ?: return
        row.findViewById<TextView>(R.id.tv_label).text = label
        row.findViewById<TextView>(R.id.tv_value).text = value
    }

    private fun loadPermissions(pi: android.content.pm.PackageInfo) {
        val pm = packageManager
        val permissions = pi.requestedPermissions
        val llPermissions = findViewById<LinearLayout>(R.id.ll_permissions)
        val tvHeader = findViewById<TextView>(R.id.tv_permissions_header)
        
        if (permissions != null) {
            tvHeader.text = "Permissions (${permissions.size})"
            for (perm in permissions) {
                val itemView = LayoutInflater.from(this).inflate(R.layout.item_permission, llPermissions, false)
                itemView.findViewById<TextView>(R.id.tv_perm_name).text = perm
                
                try {
                    val pInfo = pm.getPermissionInfo(perm, 0)
                    if (pInfo.protectionLevel and PermissionInfo.PROTECTION_DANGEROUS != 0) {
                        itemView.findViewById<View>(R.id.tv_perm_dangerous).visibility = View.VISIBLE
                    }
                } catch (e: Exception) {}
                
                llPermissions.addView(itemView)
            }
        } else {
            tvHeader.text = "Permissions (0)"
        }
    }

    private fun setupClickListeners() {
        findViewById<View>(R.id.btn_run).setOnClickListener {
            val intent = packageManager.getLaunchIntentForPackage(packageNameStr!!)
            if (intent != null) {
                startActivity(intent)
            } else {
                Toast.makeText(this, "Cannot launch this app", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<View>(R.id.btn_force_stop).setOnClickListener {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            intent.data = Uri.parse("package:$packageNameStr")
            startActivity(intent)
            Toast.makeText(this, "Force stop manually from settings", Toast.LENGTH_SHORT).show()
        }

        findViewById<View>(R.id.btn_uninstall).setOnClickListener {
            val intent = Intent(Intent.ACTION_DELETE)
            intent.data = Uri.parse("package:$packageNameStr")
            startActivity(intent)
        }

        findViewById<View>(R.id.btn_play_store).setOnClickListener {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageNameStr")))
            } catch (e: Exception) {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageNameStr")))
            }
        }

        findViewById<View>(R.id.btn_backup).setOnClickListener {
            backupApp()
        }

        findViewById<View>(R.id.btn_favorites).setOnClickListener {
            val favorites = PreferenceUtils.getStrinSetPrefs("favorites").toMutableSet()
            if (favorites.contains(packageNameStr)) {
                favorites.remove(packageNameStr)
                Toast.makeText(this, "Removed from Favorites", Toast.LENGTH_SHORT).show()
            } else {
                favorites.add(packageNameStr!!)
                Toast.makeText(this, "Added to Favorites", Toast.LENGTH_SHORT).show()
            }
            PreferenceUtils.set("favorites", favorites)
        }

        findViewById<View>(R.id.btn_system_info).setOnClickListener {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            intent.data = Uri.parse("package:$packageNameStr")
            startActivity(intent)
        }
    }

    private fun backupApp() {
        try {
            val pm = packageManager
            val ai = pm.getApplicationInfo(packageNameStr!!, 0)
            val src = File(ai.sourceDir)
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val dst = File(downloadsDir, "$appName.apk")
            
            src.copyTo(dst, overwrite = true)
            Toast.makeText(this, "APK backed up to Downloads", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Backup failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}

