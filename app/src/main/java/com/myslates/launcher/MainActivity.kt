package com.myslates.launcher

import android.app.ActivityManager
import android.app.role.RoleManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.*
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.shape.CornerFamily
import com.google.android.material.shape.ShapeAppearanceModel
import java.text.SimpleDateFormat
import java.util.*
import android.net.Uri
import com.myslates.launcher.data.IconCache
import com.myslates.launcher.data.IconRepository
import com.myslates.launcher.security.PasswordStore

private object PasswordPolicy {
    fun strongEnough(pw: String): Boolean = pw.length >= 6
}

// -----------------------------------------------------------------------------

class MainActivity : AppCompatActivity() {

    private lateinit var appDrawer: View
    private lateinit var rootLayout: FrameLayout
    private lateinit var homeContainer: FrameLayout
    private lateinit var blurOverlay: View
    private lateinit var timeText: TextView
    private lateinit var dateText: TextView
    private lateinit var weatherText: TextView
    private lateinit var appGridView: GridView
    private lateinit var homeGridRecyclerView: RecyclerView
    private lateinit var searchInput: EditText
    private lateinit var searchIcon: ImageView
    private lateinit var adapter: AppAdapter
    private lateinit var homeGridAdapter: HomeGridAdapter
    private lateinit var allFilteredApps: List<AppObject>
    private lateinit var leftPanel: View
    private lateinit var rightPanel: View
    private lateinit var gestureDetector: GestureDetector
    private lateinit var bottomBar: LinearLayout
    private lateinit var removeAppZone: View
    private lateinit var pageIndicator: LinearLayout
    private lateinit var iconCache: IconCache
    private lateinit var iconRepository: IconRepository
    private var activeDialog: AlertDialog? = null

    private val handler = Handler(Looper.getMainLooper())
    private var isDrawerOpen = false
    private var isDragging = false
    private var isPanelOpen = false
    private var currentPage = 0
    private val maxAppsPerPage = 6
    private val homeScreenApps = mutableListOf<AppObject?>()
    private var calMonth: Calendar = Calendar.getInstance()

    private val homePackages = mutableSetOf<String>()

    private val PREFS by lazy { getSharedPreferences("launcher_prefs", MODE_PRIVATE) }

    private var kioskEnabled: Boolean
        get() = PREFS.getBoolean("kiosk_enabled", false)
        set(value) { PREFS.edit().putBoolean("kiosk_enabled", value).apply() }

    private val isTablet get() = resources.configuration.smallestScreenWidthDp >= 600
    private val DOCK_MAX = 2
    private val HOME_ICON_DP   get() = if (isTablet) 140 else 110
    private val DRAWER_ICON_DP get() = if (isTablet) 140 else 110
    private val DOCK_ICON_DP   get() = if (isTablet) 140 else 110
    private val LABEL_SP       get() = if (isTablet) 20f else 16f
    private val TIME_SP        get() = if (isTablet) 96f else 72f
    private val DATE_SP        get() = if (isTablet) 28f else 20f

    private val CAL_STORE = "calendar_events_store"
    private val CAL_EVENTS_KEY = "events_json"
    private val eventsByDay: MutableMap<String, MutableList<String>> = mutableMapOf()

    private data class FeaturedAppConfig(
        val packageName: String,
        val fallbackLabel: String,
        val storeUrl: String
    )

    private val featuredApps = listOf(
        FeaturedAppConfig("com.ATS.MySlates", "MySlates", "market://details?id=com.ATS.MySlates"),
        FeaturedAppConfig("com.adobe.reader", "Adobe Reader", "market://details?id=com.adobe.reader"),
        FeaturedAppConfig("com.asataura.myslates_kids", "MySlates Kids", "market://details?id=com.asataura.myslates_kids"),
        FeaturedAppConfig("com.ATS.MySlates.Parent", "MySlates Parent", "market://details?id=com.ATS.MySlates.Parent"),
        FeaturedAppConfig("com.ATS.MySlates.Teacher", "MySlates Teacher", "market://details?id=com.ATS.MySlates.Teacher"),
        FeaturedAppConfig("com.sencatech.typingpractice", "Typing Practice", ""),
        FeaturedAppConfig("com.sencatech.learninganimals", "Learning Animals", ""),
        FeaturedAppConfig("com.sencatech.learningclothes", "Learning Clothes", ""),
        FeaturedAppConfig("com.sencatech.learningfruits", "Learning Fruits", ""),
        FeaturedAppConfig("com.sencatech.learningsportsgoods", "Learning Sports Goods", ""),
        FeaturedAppConfig("com.sencatech.learningnotes", "Learning Note", ""),
        FeaturedAppConfig("com.sencatech.learningtransportation", "Learning Transport", ""),
        FeaturedAppConfig("com.sencatech.learningvegetables", "Learning Vegetables", ""),
        FeaturedAppConfig("com.sencatech.howmanysquirrels", "How Many Squirrels", ""),
        FeaturedAppConfig("com.sencatech.gatherfruit", "Gather Fruit", ""),
        FeaturedAppConfig("com.sencatech.countingfish", "Counting Fish", ""),
        FeaturedAppConfig("com.sencatech.iwawa.iwawadraw", "Draw", ""),
    )
    private val allowedApps = featuredApps.map { it.packageName } + "com.android.vending"

    private fun isPackageInstalled(packageName: String): Boolean {
        return try {
            packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun openStoreOrFallback(packageName: String, storeUrl: String) {
        if (DeviceLockManager.isLocked(this)) return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(storeUrl)))
        } catch (_: Exception) {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
                )
            )
        }
    }

    private val FIRST_RUN_PREFS by lazy { getSharedPreferences("first_run_prefs", MODE_PRIVATE) }
    private var askedDefaultLauncherOnce: Boolean
        get() = FIRST_RUN_PREFS.getBoolean("asked_default_launcher_once", false)
        set(v) { FIRST_RUN_PREFS.edit().putBoolean("asked_default_launcher_once", v).apply() }

    private val DOCK_PACKAGES_KEY = "dock_packages"
    private val DEFAULT_DOCK_APPS = listOf(
        "com.ATS.MySlates",
        "com.adobe.reader"
    )
    private var cachedInstalledAllowedPackages: Set<String> = emptySet()
    private val iconCacheExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()

    private val packageChangeReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_PACKAGE_REMOVED &&
                intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
            ) {
                return
            }
            val pkg = intent.data?.schemeSpecificPart ?: return
            if (allowedApps.contains(pkg)) {
                refreshAppsList()
            }
        }
    }

    private val sysDialogsReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_CLOSE_SYSTEM_DIALOGS) {
                enterImmersive()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setTheme(R.style.Theme_MySlates_Dark)
        setContentView(R.layout.activity_main)
        enterImmersive()

        initializeViews()
        setupDragAndDrop()
        setupHomeGrid()

        // ✅ FIX: Initialize class-level lateinit properties BEFORE loadApps()
        // Previously these were local `val` variables which left the class properties uninitialized,
        // causing UninitializedPropertyAccessException when loadApps() tried to use iconRepository.
        iconCache = IconCache(applicationContext)
        iconRepository = IconRepository(applicationContext, iconCache)

        loadApps()
        startTimeUpdater()
        setupSwipeGestures()

        timeText.setOnLongClickListener { showAdminPanel(); true }

        repeat(maxAppsPerPage) { homeScreenApps.add(null) }
        homePackages.clear()
        homePackages.addAll(homeScreenApps.mapNotNull { it?.packageName })
        homeGridAdapter.notifyDataSetChanged()

        applyTabletScaling()

        // Home screen grid is intentionally empty — all apps live in the drawer.
        // Only the bottom dock (loadBottomBarApps) shows apps on the home screen.
        homeGridRecyclerView.visibility = View.GONE

        if (!isDefaultLauncher() && !askedDefaultLauncherOnce && !DeviceLockManager.isLocked(this)) {
            showDefaultLauncherPrompt()
        }

        applyLockState()
    }

    private fun isLockTaskModeRunning(): Boolean {
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            activityManager.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
        } else {
            @Suppress("DEPRECATION")
            activityManager.isInLockTaskMode
        }
    }

    private fun disableKioskModeIfActive() {
        try { stopLockTask() } catch (_: Exception) { }
    }

    private fun verifyAdminSecret(input: String): Boolean {
        if (PasswordStore.isLocked(this)) {
            val seconds = PasswordStore.remainingLockMs(this) / 1000
            Toast.makeText(this, "Locked. Try again in ${seconds}s.", Toast.LENGTH_SHORT).show()
            return false
        }
        if (!PasswordStore.hasPassword(this)) {
            return false
        }
        return PasswordStore.verify(this, input.toCharArray())
    }

    private fun applyLockState() {
        if (DeviceLockManager.isLocked(this)) {
            activeDialog?.dismiss()
            activeDialog = null
            isDrawerOpen = false
            isPanelOpen = false
            searchInput.clearFocus()
            LockOverlay.show(rootLayout)

            if (DeviceLockManager.isDeviceOwner(this)) {
                if (!isLockTaskModeRunning()) {
                    try {
                        startLockTask()
                    } catch (t: Throwable) {
                        Log.e("MainActivity", "Failed to start lock task mode", t)
                    }
                }
            } else {
                Log.w("MainActivity", "Device is locked but app is not device owner; showing overlay only")
            }
        } else {
            if (LockOverlay.isShowing(rootLayout)) {
                LockOverlay.hide(rootLayout) {
                    findViewById<View>(R.id.wallpaper_image).visibility = View.VISIBLE
                    homeContainer.visibility = View.VISIBLE
                    bottomBar.visibility = View.VISIBLE
                    appDrawer.visibility = View.VISIBLE
                    appDrawer.post { appDrawer.translationY = appDrawer.height.toFloat() }
                    blurOverlay.visibility = View.GONE
                    removeAppZone.visibility = View.GONE
                    leftPanel.visibility = View.GONE
                    rightPanel.visibility = View.GONE
                    homeGridRecyclerView.visibility = View.GONE
                    isDrawerOpen = false
                    isPanelOpen = false
                }
            }
            if (isLockTaskModeRunning()) {
                disableKioskModeIfActive()
            }
        }
    }

    private fun showAdminPanel() {
        if (DeviceLockManager.isLocked(this)) return
        showPinDialog {
            val options = arrayOf("Accessibility settings", "Change Admin Password")
            activeDialog = AlertDialog.Builder(this)
                .setTitle("Admin Panel")
                .setItems(options) { _, which ->
                    when (which) {
                        0 -> openAccessibilitySettings()
                        1 -> showChangePasswordDialog()
                    }
                }
                .setNegativeButton("Close", null)
                .show()
        }
    }

    private fun openAccessibilitySettings() {
        if (DeviceLockManager.isLocked(this)) return
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {
            try { startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Exception) { }
        }
    }

    private fun showChangePasswordDialog(onSuccess: (() -> Unit)? = null) {
        val hasExisting = PasswordStore.hasPassword(this)
        val scroll = ScrollView(this)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpToPx(16), dpToPx(8), dpToPx(16), dpToPx(8))
        }
        scroll.addView(container)

        val currentInput = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            hint = "Current password"
            maxLines = 1
            visibility = if (hasExisting) View.VISIBLE else View.GONE
        }
        val newInput = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            hint = "New password (min 6 chars)"
            maxLines = 1
        }
        val confirmInput = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            hint = "Confirm new password"
            maxLines = 1
        }
        val error = TextView(this).apply {
            setTextColor(ContextCompat.getColor(this@MainActivity, android.R.color.holo_red_light))
            textSize = 12f
            visibility = View.GONE
        }

        container.addView(currentInput)
        container.addView(spaceView(8))
        container.addView(newInput)
        container.addView(spaceView(8))
        container.addView(confirmInput)
        container.addView(spaceView(6))
        container.addView(error)

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (hasExisting) "Change Admin Password" else "Set admin password")
            .setView(scroll)
            .setPositiveButton("Save", null)
            .setNegativeButton("Cancel", null)
            .create()

        dialog.setOnShowListener {
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            val saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            saveBtn.setOnClickListener {
                if (PasswordStore.isLocked(this)) {
                    error.visibility = View.VISIBLE
                    error.text = "Too many attempts. Try later."
                    return@setOnClickListener
                }
                val cur = currentInput.text.toString()
                val newPw = newInput.text.toString()
                val conf = confirmInput.text.toString()

                if (hasExisting && !PasswordStore.verify(this, cur.toCharArray())) {
                    error.visibility = View.VISIBLE
                    error.text = "Current password is incorrect."
                    return@setOnClickListener
                }
                if (newPw != conf) {
                    error.visibility = View.VISIBLE
                    error.text = "Passwords don't match."
                    return@setOnClickListener
                }
                if (!PasswordPolicy.strongEnough(newPw)) {
                    error.visibility = View.VISIBLE
                    error.text = "Password too weak (min 6 chars)."
                    return@setOnClickListener
                }

                PasswordStore.setPassword(this, newPw.toCharArray())
                Toast.makeText(
                    this,
                    if (hasExisting) "Admin password changed" else "Admin password set",
                    Toast.LENGTH_SHORT
                ).show()
                dialog.dismiss()
                onSuccess?.invoke()
            }
        }

        activeDialog = dialog
        dialog.show()
    }

    private fun spaceView(dp: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dpToPx(dp)
        )
    }

    // ---------- LAYOUT SCALING ----------

    private fun applyTabletScaling() {
        timeText.textSize = TIME_SP
        dateText.textSize = DATE_SP
        weatherText.textSize = DATE_SP

        val topInfoBar = findViewById<LinearLayout>(R.id.top_info_bar)
        val params = topInfoBar.layoutParams as FrameLayout.LayoutParams
        params.topMargin = dpToPx(if (isTablet) 80 else 64)
        params.marginStart = dpToPx(if (isTablet) 48 else 32)
        topInfoBar.layoutParams = params

    }

    private fun initializeViews() {
        appDrawer = findViewById(R.id.app_drawer)
        rootLayout = findViewById(R.id.root_layout)
        homeContainer = findViewById(R.id.home_container)
        blurOverlay = findViewById(R.id.blur_overlay)
        timeText = findViewById(R.id.text_time)
        dateText = findViewById(R.id.text_date)
        weatherText = findViewById(R.id.text_weather)
        appGridView = findViewById(R.id.app_grid)
        homeGridRecyclerView = findViewById(R.id.home_grid_recycler)
        searchInput = findViewById(R.id.search_input)
        searchIcon = findViewById(R.id.search_icon)
        leftPanel = findViewById(R.id.left_panel)
        rightPanel = findViewById(R.id.right_panel)
        bottomBar = findViewById(R.id.bottom_bar)
        removeAppZone = findViewById(R.id.remove_app_zone)
        pageIndicator = findViewById(R.id.page_indicator)

        homeContainer.isClickable = true
        homeContainer.isFocusable = true

        appDrawer.post { appDrawer.translationY = appDrawer.height.toFloat() }
        blurOverlay.alpha = 0f
        blurOverlay.visibility = View.GONE
        removeAppZone.visibility = View.GONE

        updateWeather()
    }

    // ---------- GESTURES ----------

    private fun setupSwipeGestures() {
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 == null || isDragging) return false
                val deltaX = e2.x - e1.x
                val deltaY = e2.y - e1.y
                return when {
                    Math.abs(deltaY) > Math.abs(deltaX) && Math.abs(velocityY) > 800 -> {
                        if (deltaY > 0 && isDrawerOpen && !isPanelOpen) { slideDownDrawer(); true }
                        else if (deltaY < 0 && !isDrawerOpen && !isPanelOpen) { slideUpDrawer(); true }
                        else false
                    }
                    Math.abs(deltaX) > Math.abs(deltaY) && Math.abs(velocityX) > 800 -> {
                        if (isPanelOpen) {
                            if (leftPanel.visibility == View.VISIBLE && deltaX < 0) {
                                hideLeftPanel(); true
                            } else if (rightPanel.visibility == View.VISIBLE && deltaX > 0) {
                                hideRightPanel(); true
                            } else false
                        } else {
                            if (deltaX < 0 && !isDrawerOpen) { showRightPanel(); true }
                            else if (deltaX > 0 && !isDrawerOpen) { showLeftPanel(); true }
                            else false
                        }
                    }
                    else -> false
                }
            }

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
                if (e1 == null || isDragging) return false
                val deltaX = e2.x - e1.x
                val deltaY = e2.y - e1.y
                val minDistance = 80f
                return when {
                    Math.abs(deltaY) > Math.abs(deltaX) && Math.abs(deltaY) > minDistance -> {
                        if (deltaY > 0 && isDrawerOpen && !isPanelOpen) { slideDownDrawer(); true }
                        else if (deltaY < 0 && !isDrawerOpen && !isPanelOpen) { slideUpDrawer(); true }
                        else false
                    }
                    Math.abs(deltaX) > Math.abs(deltaY) && Math.abs(deltaX) > minDistance -> {
                        if (isPanelOpen) {
                            if (leftPanel.visibility == View.VISIBLE && deltaX < 0) {
                                hideLeftPanel(); true
                            } else if (rightPanel.visibility == View.VISIBLE && deltaX > 0) {
                                hideRightPanel(); true
                            } else false
                        } else {
                            if (deltaX < 0 && !isDrawerOpen) { showRightPanel(); true }
                            else if (deltaX > 0 && !isDrawerOpen) { showLeftPanel(); true }
                            else false
                        }
                    }
                    else -> false
                }
            }
        })

        val gestureListener = View.OnTouchListener { _, event ->
            if (DeviceLockManager.isLocked(this)) return@OnTouchListener true
            gestureDetector.onTouchEvent(event)
            isPanelOpen
        }

        rootLayout.setOnTouchListener(gestureListener)
        homeContainer.setOnTouchListener(gestureListener)
        timeText.setOnTouchListener(gestureListener)
        dateText.setOnTouchListener(gestureListener)
        weatherText.setOnTouchListener(gestureListener)

        leftPanel.isClickable = true
        leftPanel.isFocusable = true
        leftPanel.setOnTouchListener(gestureListener)

        rightPanel.isClickable = true
        rightPanel.isFocusable = true
        rightPanel.setOnTouchListener(gestureListener)
    }

    private fun hideRightPanel() {
        rightPanel.animate()
            .translationX(rightPanel.width.toFloat())
            .setDuration(300)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction {
                rightPanel.visibility = View.GONE
                isPanelOpen = false
            }
            .start()
    }

    private fun hideLeftPanel() {
        leftPanel.animate()
            .translationX(-leftPanel.width.toFloat())
            .setDuration(300)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction {
                leftPanel.visibility = View.GONE
                isPanelOpen = false
            }
            .start()
    }

    private fun slideUpDrawer() {
        if (DeviceLockManager.isLocked(this)) return
        if (!isFinishing && !isDestroyed) {
            appDrawer.animate()
                .translationY(0f)
                .setDuration(300)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .start()
            blurOverlay.visibility = View.VISIBLE
            blurOverlay.animate().alpha(0.7f).setDuration(300).start()
            isDrawerOpen = true
        }
    }

    private fun slideDownDrawer() {
        if (!isFinishing && !isDestroyed) {
            appDrawer.animate()
                .translationY(appDrawer.height.toFloat())
                .setDuration(300)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .start()
            blurOverlay.animate()
                .alpha(0f)
                .setDuration(300)
                .withEndAction { blurOverlay.visibility = View.GONE }
                .start()
            searchInput.clearFocus()
            searchInput.setText("")
            isDrawerOpen = false
        }
    }

    private fun showLeftPanel() {
        if (DeviceLockManager.isLocked(this) || isPanelOpen) return
        isPanelOpen = true
        setupCalendarPanel()
        rightPanel.visibility = View.GONE
        leftPanel.visibility = View.VISIBLE
        leftPanel.post {
            leftPanel.translationX = -leftPanel.width.toFloat()
            leftPanel.animate()
                .translationX(0f)
                .setDuration(300)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .start()
        }
        leftPanel.setOnClickListener { hidePanels() }
    }

    private fun showRightPanel() {
        if (DeviceLockManager.isLocked(this) || isPanelOpen) return
        isPanelOpen = true
        setupInterestingPanel()
        leftPanel.visibility = View.GONE
        rightPanel.visibility = View.VISIBLE
        rightPanel.post {
            rightPanel.translationX = rightPanel.width.toFloat()
            rightPanel.animate()
                .translationX(0f)
                .setDuration(300)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .start()
        }
        rightPanel.setOnClickListener { hidePanels() }
    }

    private fun hidePanels() {
        isPanelOpen = false
        if (leftPanel.visibility == View.VISIBLE) {
            leftPanel.animate()
                .translationX(-leftPanel.width.toFloat())
                .setDuration(250)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .withEndAction { leftPanel.visibility = View.GONE; leftPanel.setOnClickListener(null) }
                .start()
        }
        if (rightPanel.visibility == View.VISIBLE) {
            rightPanel.animate()
                .translationX(rightPanel.width.toFloat())
                .setDuration(250)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .withEndAction { rightPanel.visibility = View.GONE; rightPanel.setOnClickListener(null) }
                .start()
        }
    }

    private fun startTimeUpdater() {
        val timeRunnable = object : Runnable {
            override fun run() {
                val now = java.util.Calendar.getInstance().time
                val timeFormat = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                val dateFormat = java.text.SimpleDateFormat("EEE, MMM d", java.util.Locale.getDefault())
                timeText.text = timeFormat.format(now)
                dateText.text = dateFormat.format(now)
                handler.postDelayed(this, 1000)
            }
        }
        handler.post(timeRunnable)
    }

    // ---------- CALENDAR ----------

    private fun calKey(year: Int, month0: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month0 + 1, day)

    private fun calKey(cal: Calendar): String =
        calKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))

    private fun loadEventsFromPrefs() {
        eventsByDay.clear()
        val raw = getSharedPreferences(CAL_STORE, MODE_PRIVATE).getString(CAL_EVENTS_KEY, null) ?: return
        try {
            val json = org.json.JSONObject(raw)
            for (key in json.keys()) {
                val arr = json.getJSONArray(key)
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) list.add(arr.getString(i))
                eventsByDay[key] = list
            }
        } catch (_: Exception) { }
    }

    private fun saveEventsToPrefs() {
        val root = org.json.JSONObject()
        eventsByDay.forEach { (k, v) ->
            root.put(k, org.json.JSONArray(v))
        }
        getSharedPreferences(CAL_STORE, MODE_PRIVATE).edit()
            .putString(CAL_EVENTS_KEY, root.toString())
            .apply()
    }

    // ---------- EVENT DIALOG ----------

    private fun showDayEventsDialog(year: Int, month0: Int, day: Int) {
        val key = calKey(year, month0, day)
        val items = eventsByDay.getOrPut(key) { mutableListOf() }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpToPx(16), dpToPx(8), dpToPx(16), dpToPx(8))
        }

        val titleView = TextView(this).apply {
            text = SimpleDateFormat("EEE, MMM d yyyy", Locale.getDefault())
                .format(GregorianCalendar(year, month0, day).time)
            textSize = 18f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dpToPx(8))
        }
        root.addView(titleView)

        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val input = EditText(this).apply {
            hint = "Add event"
            setSingleLine()
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val addBtn = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_input_add)
            background = null
            setColorFilter(Color.WHITE)
            setOnClickListener {
                val text = input.text.toString().trim()
                if (text.isEmpty()) return@setOnClickListener
                items.add(text)
                eventsAdapter?.notifyItemInserted(items.lastIndex)
                input.setText("")
                saveEventsAndRefresh()
            }
        }
        inputRow.addView(input)
        inputRow.addView(addBtn)
        root.addView(inputRow)

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dpToPx(6), 0, dpToPx(6))
        }
        val deleteSelectedBtn = MaterialButtonSmall("Delete selected").apply {
            isEnabled = false
            setOnClickListener {
                val adapter = eventsAdapter ?: return@setOnClickListener
                val toDelete = adapter.selectedPositions().sortedDescending()
                toDelete.forEach { pos -> items.removeAt(pos) }
                adapter.clearSelection()
                adapter.notifyDataSetChanged()
                isEnabled = false
                saveEventsAndRefresh()
            }
        }
        val clearDayBtn = MaterialButtonSmall("Clear day").apply {
            setOnClickListener {
                if (items.isEmpty()) return@setOnClickListener
                AlertDialog.Builder(this@MainActivity)
                    .setMessage("Delete all events for this day?")
                    .setPositiveButton("Delete") { _, _ ->
                        items.clear()
                        eventsAdapter?.notifyDataSetChanged()
                        saveEventsAndRefresh()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }
        toolbar.addView(deleteSelectedBtn)
        toolbar.addView(spaceView(8))
        toolbar.addView(clearDayBtn)
        root.addView(toolbar)

        val rv = RecyclerView(this).apply {
            layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this@MainActivity)
            adapter = EventsAdapter(items,
                onSelectionChanged = { anySel -> deleteSelectedBtn.isEnabled = anySel },
                onEdit = { position, oldText ->
                    showEditEventDialog(oldText) { newText ->
                        items[position] = newText
                        eventsAdapter?.notifyItemChanged(position)
                        saveEventsAndRefresh()
                    }
                }
            ).also { eventsAdapter = it }
            addItemDecoration(androidx.recyclerview.widget.DividerItemDecoration(
                context, androidx.recyclerview.widget.DividerItemDecoration.VERTICAL))
        }
        root.addView(rv, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(260)
        ))

        val ith = object : androidx.recyclerview.widget.ItemTouchHelper.SimpleCallback(0,
            androidx.recyclerview.widget.ItemTouchHelper.LEFT or androidx.recyclerview.widget.ItemTouchHelper.RIGHT) {

            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, tgt: RecyclerView.ViewHolder) = false

            override fun onSwiped(vh: RecyclerView.ViewHolder, dir: Int) {
                val pos = vh.bindingAdapterPosition
                if (pos in items.indices) {
                    val removed = items.removeAt(pos)
                    eventsAdapter?.notifyItemRemoved(pos)
                    com.google.android.material.snackbar.Snackbar
                        .make(root, "Deleted", com.google.android.material.snackbar.Snackbar.LENGTH_LONG)
                        .setAction("UNDO") {
                            val p = pos.coerceIn(0, items.size)
                            items.add(p, removed)
                            eventsAdapter?.notifyItemInserted(p)
                            saveEventsAndRefresh(skipRefresh = true)
                        }
                        .addCallback(object : com.google.android.material.snackbar.BaseTransientBottomBar.BaseCallback<com.google.android.material.snackbar.Snackbar>() {
                            override fun onDismissed(transientBottomBar: com.google.android.material.snackbar.Snackbar?, event: Int) {
                                if (event != com.google.android.material.snackbar.BaseTransientBottomBar.BaseCallback.DISMISS_EVENT_ACTION) {
                                    saveEventsAndRefresh()
                                }
                            }
                        })
                        .show()
                }
            }
        }
        androidx.recyclerview.widget.ItemTouchHelper(ith).attachToRecyclerView(rv)

        AlertDialog.Builder(this)
            .setTitle("Events")
            .setView(root)
            .setNegativeButton("Close", null)
            .show()
    }

    private var eventsAdapter: EventsAdapter? = null

    private fun saveEventsAndRefresh(skipRefresh: Boolean = false) {
        saveEventsToPrefs()
        if (!skipRefresh) setupCalendarPanel()
    }

    private fun MaterialButtonSmall(textLabel: String): MaterialButton {
        return MaterialButton(this).apply {
            text = textLabel
            minimumHeight = dpToPx(40)
            setPadding(dpToPx(12), dpToPx(8), dpToPx(12), dpToPx(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, dpToPx(8), 0) }

            shapeAppearanceModel = ShapeAppearanceModel.Builder()
                .setAllCorners(CornerFamily.ROUNDED, dpToPx(12).toFloat())
                .build()

            setTextColor(Color.WHITE)
            rippleColor = ColorStateList.valueOf(Color.parseColor("#33FFFFFF"))
            backgroundTintList = ColorStateList.valueOf(Color.parseColor("#22444444"))
        }
    }

    private inner class EventsAdapter(
        private val data: MutableList<String>,
        private val onSelectionChanged: (hasSelection: Boolean) -> Unit,
        private val onEdit: (position: Int, oldText: String) -> Unit
    ) : RecyclerView.Adapter<EventsAdapter.VH>() {

        private val selected = mutableSetOf<Int>()

        inner class VH(val row: LinearLayout) : RecyclerView.ViewHolder(row) {
            val check: CheckBox = row.findViewById(1)
            val text: TextView = row.findViewById(2)
            val editBtn: ImageButton = row.findViewById(3)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val row = LinearLayout(parent.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(4))
            }
            val check = CheckBox(parent.context).apply { id = 1 }
            val text = TextView(parent.context).apply {
                id = 2
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setTextColor(Color.WHITE)
                textSize = 16f
                setPadding(dpToPx(8), 0, dpToPx(8), 0)
            }
            val edit = ImageButton(parent.context).apply {
                id = 3
                setImageResource(android.R.drawable.ic_menu_edit)
                background = null
                setColorFilter(Color.WHITE)
            }
            row.addView(check)
            row.addView(text)
            row.addView(edit)
            return VH(row)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val t = data[position]
            holder.text.text = t
            holder.check.setOnCheckedChangeListener(null)
            holder.check.isChecked = selected.contains(position)
            holder.check.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) selected.add(position) else selected.remove(position)
                onSelectionChanged(selected.isNotEmpty())
            }
            holder.editBtn.setOnClickListener { onEdit(position, t) }
            holder.row.setOnClickListener {
                if (selected.contains(position)) selected.remove(position) else selected.add(position)
                notifyItemChanged(position)
                onSelectionChanged(selected.isNotEmpty())
            }
        }

        override fun getItemCount(): Int = data.size

        fun selectedPositions(): List<Int> = selected.toList()

        fun clearSelection() {
            selected.clear()
            onSelectionChanged(false)
        }
    }

    private fun showEditEventDialog(old: String, onSave: (String) -> Unit) {
        val input = EditText(this).apply {
            setText(old)
            setSelection(old.length)
            setSingleLine()
        }
        AlertDialog.Builder(this)
            .setTitle("Edit event")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val t = input.text.toString().trim()
                if (t.isNotEmpty()) onSave(t)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ---------- HOME GRID ----------

    private fun setupHomeGrid() {
        homeGridAdapter = HomeGridAdapter(
            context = this,
            apps = homeScreenApps,
            onAppClick = { app -> launchApp(app.packageName) },
            onAppLongClick = { app, position -> startHomeAppDrag(app, position) },
            onEmptySlotDrop = { position, app -> handleAppDropWithDuplicateCheck(position, app) },
            onAppDrag = { app, position -> startHomeAppDrag(app, position) }
        )
        homeGridRecyclerView.layoutManager = GridLayoutManager(this, 2)
        homeGridRecyclerView.adapter = homeGridAdapter
        homeGridRecyclerView.itemAnimator = null
    }

    // ---------- DRAG & DROP ----------

    private fun setupDragAndDrop() {
        rootLayout.setOnDragListener { _, event ->
            if (DeviceLockManager.isLocked(this)) return@setOnDragListener false
            val dragData = event.localState as? DragData
            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED -> {
                    isDragging = true
                    showDragFeedback()
                    if (isDrawerOpen && dragData?.isFromHomeScreen != true) slideDownDrawerForDrop()
                    true
                }
                DragEvent.ACTION_DROP -> {
                    if (dragData != null && !dragData.isFromHomeScreen) {
                        if (!isAppAlreadyOnHomeScreen(dragData.app)) {
                            val emptySlot = findNextEmptySlot(0)
                            if (emptySlot != -1) {
                                putAppAt(emptySlot, dragData.app)
                                Toast.makeText(this, "${dragData.app.label} added to home screen", Toast.LENGTH_SHORT).show()
                                return@setOnDragListener true
                            } else {
                                Toast.makeText(this, "Home screen is full", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(this, "${dragData.app.label} is already on home screen", Toast.LENGTH_SHORT).show()
                        }
                    }
                    false
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    isDragging = false
                    hideDragFeedback()
                    if (event.result && dragData?.source == DragData.Source.DOCK) {
                        dragData.sourceView?.let {
                            bottomBar.removeView(it)
                            saveCurrentDock()
                        }
                    }
                    if (!event.result && dragData?.isFromHomeScreen == true && dragData.originalPosition >= 0) {
                        putAppAt(dragData.originalPosition, dragData.app)
                    }
                    true
                }
                else -> false
            }
        }

        bottomBar.setOnDragListener { _, event ->
            if (DeviceLockManager.isLocked(this)) return@setOnDragListener false
            val dragData = event.localState as? DragData
            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED -> true
                DragEvent.ACTION_DRAG_ENTERED -> { bottomBar.animate().alpha(0.7f).setDuration(150).start(); true }
                DragEvent.ACTION_DRAG_EXITED -> { bottomBar.animate().alpha(1f).setDuration(150).start(); true }
                DragEvent.ACTION_DROP -> {
                    bottomBar.animate().alpha(1f).setDuration(150).start()
                    if (dragData == null) return@setOnDragListener false

                    if (bottomBar.childCount >= DOCK_MAX) {
                        Toast.makeText(this, "Dock is full", Toast.LENGTH_SHORT).show()
                        return@setOnDragListener false
                    }

                    if ((0 until bottomBar.childCount).any {
                            (bottomBar.getChildAt(it).tag as? String) == dragData.app.packageName
                        }) {
                        Toast.makeText(this, "Already in dock", Toast.LENGTH_SHORT).show()
                        return@setOnDragListener false
                    }

                    val newAppView = createBottomBarAppView(
                        dragData.app.label,
                        dragData.app.icon,
                        dragData.app.packageName
                    )
                    newAppView.tag = dragData.app.packageName
                    bottomBar.addView(newAppView)
                    saveCurrentDock()

                    if (dragData.isFromHomeScreen && dragData.originalPosition >= 0) {
                        clearSlot(dragData.originalPosition)
                    }

                    Toast.makeText(this, "${dragData.app.label} added to dock", Toast.LENGTH_SHORT).show()
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> { bottomBar.animate().alpha(1f).setDuration(150).start(); true }
                else -> false
            }
        }

        removeAppZone.setOnDragListener { _, event ->
            val dragData = event.localState as? DragData
            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED -> dragData?.isFromHomeScreen == true
                DragEvent.ACTION_DRAG_ENTERED -> {
                    if (dragData?.isFromHomeScreen == true) {
                        removeAppZone.setBackgroundColor(Color.parseColor("#FF5722"))
                        removeAppZone.alpha = 1f
                        removeAppZone.animate().scaleX(1.1f).scaleY(1.1f).setDuration(150).start()
                    }
                    true
                }
                DragEvent.ACTION_DRAG_EXITED -> {
                    removeAppZone.setBackgroundColor(Color.TRANSPARENT)
                    removeAppZone.alpha = 0.7f
                    removeAppZone.animate().scaleX(1f).scaleY(1f).setDuration(150).start()
                    true
                }
                DragEvent.ACTION_DROP -> {
                    if (dragData?.isFromHomeScreen == true) {
                        val pos = dragData.originalPosition
                        if (pos in homeScreenApps.indices) clearSlot(pos)
                        Toast.makeText(this, "${dragData.app.label} removed", Toast.LENGTH_SHORT).show()
                        true
                    } else false
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    removeAppZone.setBackgroundColor(Color.TRANSPARENT)
                    removeAppZone.alpha = 0.7f
                    removeAppZone.animate().scaleX(1f).scaleY(1f).setDuration(150).start()
                    true
                }
                else -> false
            }
        }
    }

    private fun showDragFeedback() {
        blurOverlay.visibility = View.VISIBLE
        blurOverlay.animate().alpha(0.5f).setDuration(200).start()
        removeAppZone.visibility = View.VISIBLE
        removeAppZone.alpha = 0f
        removeAppZone.animate().alpha(1f).setDuration(200).start()
        homeContainer.animate().alpha(0.8f).setDuration(200).start()
    }

    private fun hideDragFeedback() {
        blurOverlay.animate().alpha(0f).setDuration(200).withEndAction {
            blurOverlay.visibility = View.GONE
        }.start()
        removeAppZone.animate().alpha(0f).setDuration(200).withEndAction {
            removeAppZone.visibility = View.GONE
        }.start()
        homeContainer.animate().alpha(1f).setDuration(200).start()
    }

    private fun slideDownDrawerForDrop() {
        appDrawer.animate()
            .translationY(appDrawer.height.toFloat())
            .setDuration(200)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .start()
        isDrawerOpen = false
    }

    private fun startHomeAppDrag(app: AppObject, position: Int) {
        if (DeviceLockManager.isLocked(this)) return
        val clipData = ClipData.newPlainText("home_app", "${app.packageName}|$position")
        val dragData = DragData(
            app = app,
            originalPosition = position,
            isFromHomeScreen = true,
            source = DragData.Source.HOME
        )
        val shadow = View.DragShadowBuilder(createDragShadow(app))
        homeGridRecyclerView.startDragAndDrop(clipData, shadow, dragData, View.DRAG_FLAG_GLOBAL)
        clearSlot(position)
    }

    // ---------- HOME GRID HELPERS ----------

    private fun isAppAlreadyOnHomeScreen(app: AppObject): Boolean =
        homePackages.contains(app.packageName)

    private fun putAppAt(position: Int, app: AppObject) {
        homeScreenApps[position]?.let { existing -> homePackages.remove(existing.packageName) }
        homeScreenApps[position] = app
        homePackages.add(app.packageName)
        homeGridAdapter.notifyItemChanged(position)
    }

    private fun clearSlot(position: Int) {
        homeScreenApps[position]?.let { homePackages.remove(it.packageName) }
        homeScreenApps[position] = null
        homeGridAdapter.notifyItemChanged(position)
    }

    private fun handleAppDropWithDuplicateCheck(position: Int, app: AppObject): Boolean {
        if (position !in homeScreenApps.indices) return false
        if (isAppAlreadyOnHomeScreen(app)) {
            Toast.makeText(this, "${app.label} is already on home screen", Toast.LENGTH_SHORT).show()
            return false
        }
        if (homeScreenApps[position] == null) { putAppAt(position, app); return true }
        val next = findNextEmptySlot(position)
        if (next != -1) { putAppAt(next, app); return true }
        Toast.makeText(this, "No empty slot available", Toast.LENGTH_SHORT).show()
        return false
    }

    private fun findNextEmptySlot(startPosition: Int): Int {
        for (i in startPosition until homeScreenApps.size) if (homeScreenApps[i] == null) return i
        for (i in startPosition - 1 downTo 0) if (homeScreenApps[i] == null) return i
        return -1
    }

    private fun createDragShadow(app: AppObject): View {
        val dragView = LayoutInflater.from(this).inflate(R.layout.drag_shadow_item, null)
        val iconView = dragView.findViewById<ImageView>(R.id.drag_icon)
        val labelView = dragView.findViewById<TextView>(R.id.drag_label)
        iconView.setImageDrawable(app.icon)
        labelView.text = app.label
        dragView.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        dragView.layout(0, 0, dragView.measuredWidth, dragView.measuredHeight)
        return dragView
    }

    // ---------- APPS / DRAWER / DOCK ----------

    private fun loadApps() {
        refreshAppsList()
        setupSearchInput()
        loadBottomBarApps()
    }

    private fun getInstalledAllowedPackages(): Set<String> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        return packageManager.queryIntentActivities(launcherIntent, 0)
            .map { it.activityInfo.applicationInfo.packageName }
            .filter { allowedApps.contains(it) }
            .toSet()
    }

    private fun refreshAppsList() {
        val pm = packageManager

        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val installedLauncherApps = pm.queryIntentActivities(launcherIntent, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { allowedApps.contains(it.packageName) }
            .map { appInfo ->
                val label = pm.getApplicationLabel(appInfo).toString()
                val icon = pm.getApplicationIcon(appInfo)
                AppObject(label, icon, appInfo.packageName)
            }
            .toMutableList()

        cachedInstalledAllowedPackages = installedLauncherApps.map { it.packageName }.toSet()

        val iconsToCache = installedLauncherApps.map { app ->
            app.packageName to (app.icon.constantState?.newDrawable()?.mutate() ?: app.icon)
        }
        iconCacheExecutor.execute {
            iconsToCache.forEach { (pkg, icon) ->
                try {
                    iconRepository.cacheInstalledIcon(pkg, icon)
                } catch (e: Exception) {
                    Log.w("MainActivity", "Failed to cache icon for $pkg", e)
                }
            }
        }

        featuredApps.forEach { featured ->
            val alreadyPresent = installedLauncherApps.any { it.packageName == featured.packageName }
            if (!alreadyPresent) {
                val fallbackIcon = ContextCompat.getDrawable(this, R.mipmap.ic_launcher) ?: return@forEach
                installedLauncherApps.add(
                    AppObject(
                        featured.fallbackLabel,
                        fallbackIcon,
                        featured.packageName
                    )
                )
            }
        }

        allFilteredApps = installedLauncherApps.sortedBy { it.label.lowercase(Locale.getDefault()) }

        val query = searchInput.text?.toString().orEmpty()
        val filtered = if (query.isEmpty()) {
            allFilteredApps
        } else {
            allFilteredApps.filter { it.label.contains(query, ignoreCase = true) }
        }

        if (::adapter.isInitialized) {
            adapter.updateData(filtered)
        } else {
            adapter = AppAdapter(
                context = this,
                apps = filtered,
                onAppClick = { app -> launchApp(app.packageName) },
                onAppDrag = { app -> handleDrawerAppDrag(app) }
            )
            appGridView.numColumns = 2
            appGridView.adapter = adapter
        }
    }

    private fun setupSearchInput() {
        searchInput.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) {}
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!::adapter.isInitialized) return
                val filtered = allFilteredApps.filter {
                    it.label.contains(s.toString(), ignoreCase = true)
                }
                adapter.updateData(filtered)
            }
        })
    }

    private fun handleDrawerAppDrag(app: AppObject) {
        if (DeviceLockManager.isLocked(this)) return
        val clipData = ClipData.newPlainText("drawer_app", app.packageName)
        val dragData = DragData(app, -1, false, DragData.Source.DRAWER)
        val shadow = View.DragShadowBuilder(createDragShadow(app))
        appGridView.startDragAndDrop(clipData, shadow, dragData, View.DRAG_FLAG_GLOBAL)
    }

    private fun loadDockPackages(): List<String> {
        if (!PREFS.contains(DOCK_PACKAGES_KEY)) {
            saveDockPackages(DEFAULT_DOCK_APPS)
            return DEFAULT_DOCK_APPS
        }
        val raw = PREFS.getString(DOCK_PACKAGES_KEY, null) ?: return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            List(arr.length()) { i -> arr.getString(i) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveDockPackages(packages: List<String>) {
        PREFS.edit()
            .putString(DOCK_PACKAGES_KEY, org.json.JSONArray(packages).toString())
            .apply()
    }

    private fun saveCurrentDock() {
        val packages = (0 until bottomBar.childCount).mapNotNull {
            bottomBar.getChildAt(it).tag as? String
        }
        saveDockPackages(packages)
    }

    private fun loadBottomBarApps() {
        bottomBar.removeAllViews()
        val bottomApps = loadDockPackages()
        bottomApps.take(DOCK_MAX).forEach { packageName ->
            try {
                val pm = packageManager
                val appInfo = pm.getApplicationInfo(packageName, 0)
                val appLabel = pm.getApplicationLabel(appInfo).toString()
                val appIcon = pm.getApplicationIcon(packageName)
                val appView = createBottomBarAppView(appLabel, appIcon, packageName)
                appView.tag = packageName
                bottomBar.addView(appView)
            } catch (e: Exception) {
                Log.e("MainActivity", "Bottom bar app not found: $packageName")
            }
        }
    }

    private fun createBottomBarAppView(
        label: String,
        icon: android.graphics.drawable.Drawable,
        packageName: String
    ): View {
        val appView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16))
            }
        }

        val iconView = ImageView(this).apply {
            setImageDrawable(icon)
            layoutParams = LinearLayout.LayoutParams(dpToPx(DOCK_ICON_DP), dpToPx(DOCK_ICON_DP))
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.modern_icon_bg)
            clipToOutline = true
            elevation = dpToPx(4).toFloat()
        }

        val labelView = TextView(this).apply {
            text = label
            textSize = LABEL_SP
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            alpha = 0.9f
            setPadding(0, dpToPx(8), 0, 0)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }

        appView.addView(iconView)
        appView.addView(labelView)

        appView.setOnClickListener {
            if (DeviceLockManager.isLocked(this)) return@setOnClickListener
            if (packageName == "com.android.settings") {
                showPinDialog { launchApp(packageName) }
            } else {
                launchApp(packageName)
            }
        }

        appView.setOnLongClickListener {
            if (DeviceLockManager.isLocked(this)) return@setOnLongClickListener true
            val app = AppObject(label, icon, packageName)
            val clipData = ClipData.newPlainText("bottom_app", packageName)
            val dragData = DragData(app, -1, false, DragData.Source.DOCK, sourceView = appView)
            val shadow = View.DragShadowBuilder(createDragShadow(app))
            appView.startDragAndDrop(clipData, shadow, dragData, View.DRAG_FLAG_GLOBAL)
            true
        }

        addModernTouchFeedback(appView)
        return appView
    }

    // ---------- PIN / LAUNCH / UTIL ----------

    private fun addModernTouchFeedback(view: View) {
        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(0.9f).scaleY(0.9f).alpha(0.7f).setDuration(100)
                        .setInterpolator(AccelerateDecelerateInterpolator()).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(100).start()
                }
            }
            false
        }
    }

    private fun launchApp(packageName: String) {
        if (DeviceLockManager.isLocked(this)) return
        try {
            if (packageName == "com.android.settings") {
                showPinDialog {
                    packageManager.getLaunchIntentForPackage(packageName)?.let { startActivity(it) }
                }
                return
            }

            val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                startActivity(launchIntent)
                return
            }

            val featured = featuredApps.firstOrNull { it.packageName == packageName }
            if (featured != null) {
                if (featured.storeUrl.isNotEmpty()) {
                    openStoreOrFallback(featured.packageName, featured.storeUrl)
                } else {
                    Toast.makeText(this, "${featured.fallbackLabel} is not installed", Toast.LENGTH_SHORT).show()
                }
                return
            }

            Toast.makeText(this, "App not found: $packageName", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Cannot launch app: ${e.message}", Toast.LENGTH_SHORT).show()
            Log.e("MainActivity", "Failed to launch $packageName", e)
        }
    }

    private fun showPinDialog(onSuccess: () -> Unit) {
        if (DeviceLockManager.isLocked(this)) return
        if (!PasswordStore.hasPassword(this)) {
            showChangePasswordDialog(onSuccess)
            return
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpToPx(16), dpToPx(8), dpToPx(16), dpToPx(4))
        }

        val input = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            hint = "Enter admin password"
            maxLines = 1
        }
        val helper = TextView(this).apply {
            setTextColor(Color.parseColor("#AAAAAA"))
            textSize = 12f
        }
        val error = TextView(this).apply {
            setTextColor(ContextCompat.getColor(this@MainActivity, android.R.color.holo_red_light))
            textSize = 12f
            visibility = View.GONE
        }

        container.addView(input)
        container.addView(spaceView(6))
        container.addView(helper)
        container.addView(spaceView(2))
        container.addView(error)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Admin Access")
            .setMessage("Enter password to proceed")
            .setView(container)
            .setPositiveButton("OK", null)
            .setNegativeButton("Cancel", null)
            .setCancelable(false)
            .create()

        fun refreshState() {
            if (PasswordStore.isLocked(this)) {
                input.isEnabled = false
                error.visibility = View.VISIBLE
                error.text = "Locked. Please wait…"
            } else {
                input.isEnabled = true
                val fails = PasswordStore.failedAttempts(this)
                val left = (PasswordStore.MAX_BEFORE_BACKOFF - fails).coerceAtLeast(0)
                helper.text = if (left > 0) "Attempts left before lockout: $left" else ""
                if (error.text?.startsWith("Locked") != true) error.visibility = View.GONE
            }
        }

        var ticker: Runnable? = null
        dialog.setOnShowListener {
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

            val ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            ok.setOnClickListener {
                if (PasswordStore.isLocked(this)) return@setOnClickListener
                val entered = input.text.toString()
                val okAuth = PasswordStore.verify(this, entered.toCharArray())
                if (okAuth) {
                    dialog.dismiss()
                    onSuccess()
                } else {
                    error.visibility = View.VISIBLE
                    error.text = "Wrong password. Try again."
                    refreshState()
                }
            }

            refreshState()

            ticker = object : Runnable {
                override fun run() {
                    if (PasswordStore.isLocked(this@MainActivity)) {
                        val sec = PasswordStore.remainingLockMs(this@MainActivity) / 1000
                        error.visibility = View.VISIBLE
                        error.text = "Locked. Try again in ${sec}s."
                        input.isEnabled = false
                        handler.postDelayed(this, 500)
                    } else {
                        if (error.text?.startsWith("Locked.") == true) error.visibility = View.GONE
                        input.isEnabled = true
                        refreshState()
                        handler.removeCallbacks(this)
                    }
                }
            }
            handler.post(ticker!!)
        }
        dialog.setOnDismissListener {
            ticker?.let { handler.removeCallbacks(it) }
            if (activeDialog === dialog) activeDialog = null
        }

        activeDialog = dialog
        dialog.show()
    }

    // ---------- Default Launcher ----------

    private fun openDefaultAppsSettings() {
        if (DeviceLockManager.isLocked(this)) return
        val tries = mutableListOf<Intent>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            tries += Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
        }
        tries += Intent(Settings.ACTION_HOME_SETTINGS)
        tries += Intent(Settings.ACTION_APPLICATION_SETTINGS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                tries += rm.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }

        for (intent in tries) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                return
            } catch (_: Exception) { }
        }
        Toast.makeText(this, "Unable to open Default apps settings on this device.", Toast.LENGTH_LONG).show()
    }

    private fun showDefaultLauncherPrompt() {
        askedDefaultLauncherOnce = true
        AlertDialog.Builder(this)
            .setTitle("Set as default launcher?")
            .setMessage("To use MySlates whenever you go Home, set it as your default Home app.")
            .setPositiveButton("Yes") { _, _ -> openDefaultAppsSettings() }
            .setNegativeButton("Not now", null)
            .show()
    }

    // ---------- Calendar Panel ----------

    private fun setupCalendarPanel() {
        if (eventsByDay.isEmpty()) loadEventsFromPrefs()

        val scrollView = leftPanel as ScrollView
        val container = scrollView.getChildAt(0) as? LinearLayout ?: LinearLayout(this).also {
            it.orientation = LinearLayout.VERTICAL
            it.setPadding(dpToPx(16), dpToPx(24), dpToPx(16), dpToPx(24))
            scrollView.addView(it)
        }
        container.removeAllViews()

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleView = TextView(this).apply {
            textSize = 24f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            text = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(calMonth.time)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val prevBtn = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_media_previous)
            background = null
            setColorFilter(Color.WHITE)
            setOnClickListener { calMonth.add(Calendar.MONTH, -1); setupCalendarPanel() }
        }
        val nextBtn = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_media_next)
            background = null
            setColorFilter(Color.WHITE)
            setOnClickListener { calMonth.add(Calendar.MONTH, 1); setupCalendarPanel() }
        }
        headerRow.addView(titleView)
        headerRow.addView(prevBtn)
        headerRow.addView(nextBtn)
        container.addView(headerRow)
        container.addView(spaceView(12))

        val grid = GridLayout(this).apply { columnCount = 7 }
        container.addView(grid)

        grid.post {
            val totalW = grid.width.takeIf { it > 0 }
                ?: (resources.displayMetrics.widthPixels - dpToPx(32))
            val cell = (totalW / 7f).toInt()

            fun dayCell(text: String, bold: Boolean = false, tint: Int? = null): LinearLayout {
                val wrap = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = GridLayout.LayoutParams().apply {
                        width = cell
                        height = cell
                    }
                }
                val tv = TextView(this).apply {
                    this.text = text
                    textSize = 14f
                    gravity = Gravity.CENTER
                    setTextColor(tint ?: Color.parseColor("#CCCCCC"))
                    if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
                }
                wrap.addView(tv)
                return wrap
            }

            listOf("S","M","T","W","T","F","S").forEach {
                grid.addView(dayCell(it, bold = true, tint = Color.parseColor("#AAAAAA")))
            }

            val cal = (calMonth.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
            val leading = cal.get(Calendar.DAY_OF_WEEK) - 1
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            repeat(leading) { grid.addView(dayCell("")) }

            val todayCal = Calendar.getInstance()
            val isThisMonth = todayCal.get(Calendar.YEAR) == calMonth.get(Calendar.YEAR) &&
                    todayCal.get(Calendar.MONTH) == calMonth.get(Calendar.MONTH)

            for (day in 1..daysInMonth) {
                val y = calMonth.get(Calendar.YEAR)
                val m0 = calMonth.get(Calendar.MONTH)
                val key = calKey(y, m0, day)
                val hasEvents = eventsByDay[key]?.isNotEmpty() == true
                val isToday = isThisMonth && (todayCal.get(Calendar.DAY_OF_MONTH) == day)

                val cellView = dayCell(day.toString(), bold = isToday, tint = if (isToday) Color.WHITE else null)

                if (hasEvents) {
                    val dot = View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(dpToPx(6), dpToPx(6)).apply {
                            topMargin = dpToPx(4)
                        }
                        background = ContextCompat.getDrawable(this@MainActivity, R.drawable.modern_icon_bg)
                        background.setTint(Color.parseColor("#4CAF50"))
                    }
                    (cellView as ViewGroup).addView(dot)
                }

                cellView.setOnClickListener { showDayEventsDialog(y, m0, day) }

                if (isToday) {
                    cellView.background = ContextCompat.getDrawable(this@MainActivity, R.drawable.modern_icon_bg)
                    cellView.background.setTint(Color.parseColor("#2196F3"))
                }

                grid.addView(cellView)
            }
        }

        container.addView(spaceView(16))

        val upcoming = nextEvents(5)
        val upTitle = TextView(this).apply {
            text = "Upcoming Events"
            textSize = 18f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dpToPx(8))
        }
        container.addView(upTitle)

        if (upcoming.isEmpty()) {
            container.addView(TextView(this).apply {
                text = "No upcoming events"
                setTextColor(Color.parseColor("#AAAAAA"))
            })
        } else {
            upcoming.forEach { (date, title) ->
                container.addView(TextView(this).apply {
                    text = "• $date  –  $title"
                    setTextColor(Color.parseColor("#CCCCCC"))
                    setPadding(0, dpToPx(4), 0, dpToPx(4))
                })
            }
        }
    }

    private fun nextEvents(limit: Int): List<Pair<String, String>> {
        val sdfIn = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sdfOut = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        val items = mutableListOf<Pair<String, String>>()
        eventsByDay.forEach { (k, list) ->
            val date = try { sdfIn.parse(k) } catch (_: Exception) { null } ?: return@forEach
            list.forEach { items += sdfOut.format(date) to it }
        }
        return items.take(limit)
    }

    // ---------- Right Panel ----------

    private fun setupInterestingPanel() {
        val scrollView = rightPanel as ScrollView
        val container = scrollView.getChildAt(0) as? LinearLayout ?: LinearLayout(this).also {
            it.orientation = LinearLayout.VERTICAL
            it.setPadding(dpToPx(16), dpToPx(24), dpToPx(16), dpToPx(24))
            scrollView.addView(it)
        }
        container.removeAllViews()

        container.addView(TextView(this).apply {
            text = "Quick Info"
            textSize = 28f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dpToPx(24))
        })

        container.addView(createInfoCard(
            "System Status", listOf(
                "Battery: ${getBatteryLevel()}%",
                "Storage: ${getStorageInfo()}",
                "Memory: ${getMemoryInfo()}"
            )
        ))

        val funFacts = listOf(
            "Did you know? Octopuses have three hearts!",
            "A group of flamingos is called a 'flamboyance'.",
            "Honey never spoils — it's been found in ancient tombs!",
            "Bananas are berries, but strawberries aren't!",
            "A day on Venus is longer than its year!"
        )
        container.addView(createInfoCard("Fun Fact", listOf(funFacts.random())))

        container.addView(createInfoCard(
            "Quick Actions", listOf(
                "📱 Device Settings",
                "🔋 Battery Optimization",
                "📶 Network Settings",
                "🔊 Sound Settings"
            )
        ))
    }

    private fun createInfoCard(title: String, items: List<String>): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.modern_icon_bg)
            background.setTint(Color.parseColor("#33FFFFFF"))
            setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dpToPx(16)) }
        }
        card.addView(TextView(this).apply {
            text = title
            textSize = 18f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dpToPx(12))
        })
        items.forEach { item ->
            card.addView(TextView(this).apply {
                text = item
                textSize = 14f
                setTextColor(Color.parseColor("#CCCCCC"))
                setPadding(0, dpToPx(4), 0, dpToPx(4))
            })
        }
        return card
    }

    // ---------- Default Launcher helpers ----------

    private fun isDefaultLauncher(): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val res = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) ?: return false
        return res.activityInfo?.packageName == packageName
    }

    private fun promptSetAsDefaultLauncher() {
        if (DeviceLockManager.isLocked(this)) return
        val intents = mutableListOf(
            Intent(Settings.ACTION_HOME_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (i in intents) {
            try {
                startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: Exception) { }
        }
    }

    private fun showDefaultLauncherSnackbarIfNeeded() {
        if (DeviceLockManager.isLocked(this) || isDefaultLauncher()) return
        val anchor = findViewById<View>(android.R.id.content)
        try {
            com.google.android.material.snackbar.Snackbar
                .make(anchor, "Set MySlates as your Home app for a streamlined experience.", com.google.android.material.snackbar.Snackbar.LENGTH_LONG)
                .setAction("Set as default") { promptSetAsDefaultLauncher() }
                .show()
        } catch (_: Throwable) {
            AlertDialog.Builder(this)
                .setMessage("Set MySlates as your Home app for a streamlined experience.")
                .setPositiveButton("Set as default") { _, _ -> promptSetAsDefaultLauncher() }
                .setNegativeButton("Not now", null)
                .show()
        }
    }

    // ---------- System info helpers ----------

    private fun getBatteryLevel(): Int {
        val bm = getSystemService(BATTERY_SERVICE) as android.os.BatteryManager
        return bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    private fun getStorageInfo(): String {
        val stat = android.os.StatFs(filesDir.path)
        val availableBytes = stat.availableBytes
        val totalBytes = stat.totalBytes
        val usedPercent = ((totalBytes - availableBytes) * 100 / totalBytes).toInt()
        return "$usedPercent% used"
    }

    private fun getMemoryInfo(): String {
        val am = getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager
        val mi = android.app.ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val usedPercent = ((mi.totalMem - mi.availMem) * 100 / mi.totalMem).toInt()
        return "$usedPercent% used"
    }

    private fun updateWeather() {
        val weatherConditions = listOf("☀", "⛅", "🌤", "🌦", "❄", "🌈")
        val temperature = (15..30).random()
        val condition = weatherConditions.random()
        handler.post { weatherText.text = "$condition ${temperature}°" }
        handler.postDelayed({ updateWeather() }, 30 * 60 * 1000)
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    // ---------- Lifecycle ----------

    override fun onBackPressed() {
        if (DeviceLockManager.isLocked(this)) return
        when {
            isDrawerOpen -> slideDownDrawer()
            isPanelOpen -> hidePanels()
            else -> {
                val am = getSystemService(android.app.ActivityManager::class.java)
                val inLockTask = am.lockTaskModeState != android.app.ActivityManager.LOCK_TASK_MODE_NONE
                if (!inLockTask) super.onBackPressed()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        enterImmersive()
        applyLockState()
    }

    override fun onResume() {
        super.onResume()
        enterImmersive()
        applyLockState()
        if (!DeviceLockManager.isLocked(this) && getInstalledAllowedPackages() != cachedInstalledAllowedPackages) {
            refreshAppsList()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersive()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        iconCacheExecutor.shutdownNow()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        enterImmersive()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)
        val pkgFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(sysDialogsReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            registerReceiver(packageChangeReceiver, pkgFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(sysDialogsReceiver, filter)
            @Suppress("DEPRECATION")
            registerReceiver(packageChangeReceiver, pkgFilter)
        }
        showDefaultLauncherSnackbarIfNeeded()
    }

    override fun onStop() {
        val am = getSystemService(android.app.ActivityManager::class.java)
        val inLockTask = am.lockTaskModeState != android.app.ActivityManager.LOCK_TASK_MODE_NONE
        if (inLockTask) {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(homeIntent)
        }
        try { unregisterReceiver(sysDialogsReceiver) } catch (_: Exception) {}
        try { unregisterReceiver(packageChangeReceiver) } catch (_: Exception) {}
        super.onStop()
    }

    private fun enterImmersive() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let { c ->
                c.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                c.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                        View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                        View.SYSTEM_UI_FLAG_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }
    }
}
