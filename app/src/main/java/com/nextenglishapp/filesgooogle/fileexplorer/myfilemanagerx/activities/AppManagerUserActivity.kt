package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppManagerUserActivity : AppCompatActivity() {

    enum class FilterType { ALL, USER, SYSTEM, UPDATES }

    private var currentFilter = FilterType.USER
    private val allLoadedApps = mutableListOf<AppInfo>()
    private val displayAppsList = mutableListOf<AppInfo>()

    private lateinit var rvApps: RecyclerView
    private lateinit var etSearch: EditText
    private lateinit var tvQueried: TextView
    private lateinit var tvInternal: TextView
    private lateinit var tvExternal: TextView
    private lateinit var pbQueried: ProgressBar
    private lateinit var pbInternal: ProgressBar
    private lateinit var pbExternal: ProgressBar

    private lateinit var btnAll: ImageButton
    private lateinit var btnSystem: ImageButton
    private lateinit var btnUser: ImageButton
    private lateinit var btnUpdates: ImageButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            window.statusBarColor = androidx.core.content.ContextCompat.getColor(this, R.color.primaryDarkColor)
        }
        setContentView(R.layout.activity_app_manager_user)

        // Get initial filter from intent
        val initialFilterStr = intent.getStringExtra("EXTRA_FILTER")
        currentFilter = when (initialFilterStr) {
            "SYSTEM" -> FilterType.SYSTEM
            "UPDATES" -> FilterType.UPDATES
            "ALL" -> FilterType.ALL
            else -> FilterType.USER
        }

        initViews()
        setupToolbar()
        setupSearch()
        setupFilterButtons()

        rvApps.layoutManager = LinearLayoutManager(this)
        rvApps.adapter = AppManagerUserAdapter(displayAppsList)

        // Load apps in background
        Thread {
            loadAppsFromSystem()
            runOnUiThread {
                applyFilterAndSearch()
                updateBottomStats()
            }
        }.start()
    }

    private fun initViews() {
        rvApps = findViewById(R.id.rv_apps)
        etSearch = findViewById(R.id.et_search)
        tvQueried = findViewById(R.id.tv_queried)
        tvInternal = findViewById(R.id.tv_internal)
        tvExternal = findViewById(R.id.tv_external)
        pbQueried = findViewById(R.id.pb_queried)
        pbInternal = findViewById(R.id.pb_internal)
        pbExternal = findViewById(R.id.pb_external)

        btnAll = findViewById(R.id.btn_filter_all)
        btnSystem = findViewById(R.id.btn_filter_system)
        btnUser = findViewById(R.id.btn_filter_user)
        btnUpdates = findViewById(R.id.btn_filter_updates)
    }

    private fun setupToolbar() {
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "App Manager # USER"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setTitleTextColor(Color.WHITE)
        toolbar.navigationIcon?.setTint(Color.WHITE)
        toolbar.setNavigationOnClickListener { finish() }
    }

    private fun setupFilterButtons() {
        btnAll.setOnClickListener { switchFilter(FilterType.ALL) }
        btnSystem.setOnClickListener { switchFilter(FilterType.SYSTEM) }
        btnUser.setOnClickListener { switchFilter(FilterType.USER) }
        btnUpdates.setOnClickListener { switchFilter(FilterType.UPDATES) }
        
        updateFilterButtonUI()
    }

    private fun switchFilter(type: FilterType) {
        currentFilter = type
        updateFilterButtonUI()
        applyFilterAndSearch()
        
        // Update Title
        supportActionBar?.title = when(type) {
            FilterType.ALL -> "App Manager # ALL"
            FilterType.USER -> "App Manager # USER"
            FilterType.SYSTEM -> "App Manager # SYSTEM"
            FilterType.UPDATES -> "App Manager # UPDATES"
        }
    }

    private fun updateFilterButtonUI() {
        // Reset all to gray
        val grayBg = R.drawable.circle_gray_btn
        val blueBg = R.drawable.circle_blue_btn
        val grayTint = Color.parseColor("#666666")
        val whiteTint = Color.WHITE

        btnAll.setBackgroundResource(if (currentFilter == FilterType.ALL) blueBg else grayBg)
        btnAll.setColorFilter(if (currentFilter == FilterType.ALL) whiteTint else grayTint)

        btnSystem.setBackgroundResource(if (currentFilter == FilterType.SYSTEM) blueBg else grayBg)
        btnSystem.setColorFilter(if (currentFilter == FilterType.SYSTEM) whiteTint else grayTint)

        btnUser.setBackgroundResource(if (currentFilter == FilterType.USER) blueBg else grayBg)
        btnUser.setColorFilter(if (currentFilter == FilterType.USER) whiteTint else grayTint)

        btnUpdates.setBackgroundResource(if (currentFilter == FilterType.UPDATES) blueBg else grayBg)
        btnUpdates.setColorFilter(if (currentFilter == FilterType.UPDATES) whiteTint else grayTint)
    }

    private fun loadAppsFromSystem() {
        val pm = packageManager
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        val packages = pm.getInstalledPackages(PackageManager.GET_META_DATA)
        allLoadedApps.clear()

        packages.forEach { pkg ->
            val appInfoData = pkg.applicationInfo ?: return@forEach
            val name = pm.getApplicationLabel(appInfoData).toString()
            val icon = pm.getApplicationIcon(appInfoData)
            val sourceDir = appInfoData.sourceDir ?: return@forEach
            val sizeBytes = File(sourceDir).length()
            
            val isSystem = (appInfoData.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdated = pkg.lastUpdateTime > pkg.firstInstallTime

            val sizeMB = sizeBytes / (1024.0 * 1024.0)
            val sizeStr = if (sizeMB >= 1000)
                String.format(Locale.US, "%.2f GB", sizeMB / 1024)
            else
                String.format(Locale.US, "%.2f MB", sizeMB)
            
            val installDate = sdf.format(Date(pkg.firstInstallTime))
            val updateDate = sdf.format(Date(pkg.lastUpdateTime))
            
            allLoadedApps.add(AppInfo(name, pkg.packageName, icon, sizeStr, installDate, updateDate, 
                isSystem = isSystem, isUpdated = isUpdated))
        }
        
        allLoadedApps.sortBy { it.name.lowercase() }
    }

    private fun applyFilterAndSearch() {
        val query = etSearch.text.toString().lowercase()
        
        displayAppsList.clear()
        
        val filtered = when (currentFilter) {
            FilterType.ALL -> allLoadedApps
            FilterType.USER -> allLoadedApps.filter { !it.isSystem }
            FilterType.SYSTEM -> allLoadedApps.filter { it.isSystem }
            FilterType.UPDATES -> allLoadedApps.filter { it.isUpdated }
        }

        displayAppsList.addAll(
            if (query.isEmpty()) filtered
            else filtered.filter { it.name.lowercase().contains(query) }
        )
        
        rvApps.adapter?.notifyDataSetChanged()
        updateBottomStats()
    }

    private fun setupSearch() {
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                applyFilterAndSearch()
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    private fun updateBottomStats() {
        tvQueried.text = "${displayAppsList.size}/${allLoadedApps.size}"
        pbQueried.progress = if (allLoadedApps.size > 0) (displayAppsList.size * 100 / allLoadedApps.size) else 0

        val path = Environment.getDataDirectory()
        val statFs = StatFs(path.absolutePath)
        val totalBytes = statFs.totalBytes
        val freeBytes = statFs.availableBytes
        val usedBytes = totalBytes - freeBytes

        tvInternal.text = "${formatStorage(usedBytes)} / ${formatStorage(totalBytes)}"
        pbInternal.progress = if (totalBytes > 0) ((usedBytes * 100) / totalBytes).toInt() else 0

        tvExternal.text = "0 B/0 B"
        pbExternal.progress = 0
    }

    private fun formatStorage(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return if (gb >= 1) String.format(Locale.US, "%.2f GB", gb)
        else String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}

data class AppInfo(
    val name: String,
    val packageName: String,
    val icon: Drawable,
    val size: String,
    val installDate: String,
    val updateDate: String,
    var isSelected: Boolean = false,
    val isSystem: Boolean = false,
    val isUpdated: Boolean = false
)

