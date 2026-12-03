package com.utilify.boost.cleaner.activity

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.text.format.Formatter
import android.util.Log
import android.view.View
import android.view.animation.Animation
import android.view.animation.AnimationUtils
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.widget.NestedScrollView
import com.advanced.phone.junk.cache.cleaner.booster.antimalware.AdvancedPhoneCleaner
import com.advanced.phone.junk.cache.cleaner.booster.antimalware.HomeActivity
import com.advanced.phone.junk.cache.cleaner.booster.antimalware.tracking.CountryCode
import com.advanced.phone.junk.cache.cleaner.booster.antimalware.utility.SharedPrefUtil
import com.cam.scanner.scantopdf.android.activities.WebViewActivity
import com.cam.scanner.scantopdf.android.util.PrefManager
import com.itl.commonres.appinterface.OnAdDismissInterface
import com.itl.commonres.setSafeClickListener
import com.itl.commonres.ui.UiMotion
import com.itl.commonres.utils.AdsPlacementsEnum
import com.itl.commonres.utils.CommonMethods
import com.itl.commonres.utils.CommonMethods.multipleClicked
import com.itl.commonres.utils.Constants
import com.itl.commonres.utils.InterstitialAdCappingEnum
import com.itl.commonres.utils.OnClickEnum
import com.itl.commonres.utils.PermissionInterface
import com.utilify.boost.cleaner.BannerEnum
import com.utilify.boost.cleaner.BuildConfig
import com.utilify.boost.cleaner.R
import com.utilify.boost.cleaner.adapter.RecommendeAppAdapter
import com.utilify.boost.cleaner.databinding.ActivityUniScanDashboardBinding


class UniScanDashboardActivity : AppCompatActivity(), PermissionInterface, OnAdDismissInterface {

    private lateinit var binding: ActivityUniScanDashboardBinding

    private var screenName = "UniScanDashboardActivity"
    private var sharedPrefUtil: SharedPrefUtil? = null
    private var prefManager: PrefManager? = null
    private var isPauseForPermissions = false
    private var onClickItem = -1
    private var list: ArrayList<Int> =
        arrayListOf(BannerEnum.AnytimeAstro.value,BannerEnum.TarotLife.value)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUniScanDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        playEntranceAnimation()

        initObjects()
        setScrollingListener()
        initAPC()
        clickListener()
        setRecommendedAppsAdapter()

        requestNotificationPermission()

        updatePremiumUi()
        checkFirstLaunchPremium()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                showExitDialog()
            }
        })
    }

    private fun checkFirstLaunchPremium() {
        val isFirstPremiumScreenShown = sharedPrefUtil?.getBoolean("first_premium_shown") ?: false
        if (!isFirstPremiumScreenShown && !isUserPremium()) {
            sharedPrefUtil?.saveBoolean("first_premium_shown", true)
            startActivity(Intent(this, com.cam.scanner.scantopdf.android.activities.PremiumActivity::class.java))
        }
    }

    override fun onStart() {
        super.onStart()
    }

    private fun setRecommendedAppsAdapter() {
        binding.dashboard.rvRecommendedApp.adapter = RecommendeAppAdapter(list,this)
    }

    private fun initObjects() {
        sharedPrefUtil = SharedPrefUtil(this)
        prefManager = PrefManager(this)

        if (prefManager?.secureAndroidId == null) {
            val selfAndroidId = android.provider.Settings.Secure.getString(
                contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
            )
            prefManager?.secureAndroidId = selfAndroidId
        }

        if(!Constants.isAdShow){
            binding.dashboard.tvRecommendedApps.visibility = View.GONE
            binding.dashboard.rvRecommendedApp.visibility = View.GONE
        }
    }

    private fun isUserPremium(): Boolean {
        return prefManager?.isPremium ?: false
    }

    private fun updatePremiumUi() {
        val freeUser = !isUserPremium()
        binding.dashboard.dashboardCrownIc.visibility = if (freeUser) View.VISIBLE else View.GONE
        binding.dashboard.proBanner.visibility = if (freeUser) View.VISIBLE else View.GONE
    }

    /** Header, storage card and tool cards float in one after another. */
    private fun playEntranceAnimation() {
        binding.dashboard.apply {
            UiMotion.staggerIn(
                listOf(clContainer, storageCard, toolsHeader, docScan, boost, proBanner, tvEverythingYouNeed)
            )
            if (dashboardCrownIc.visibility == View.VISIBLE) UiMotion.popIn(dashboardCrownIc, 350L)
        }
        showStorage()
    }

    /** Fills the storage card with the phone's internal storage, counting up. */
    private fun showStorage() {
        try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            if (total <= 0L) return
            val used = total - free
            val fraction = used.toFloat() / total
            binding.dashboard.apply {
                UiMotion.countUp(storagePercent, fraction * 100f, 1100L) { "${it.toInt()}%" }
                storageBar.setProgressCompat(0, false)
                storageBar.postDelayed({
                    storageBar.setProgressCompat((fraction * storageBar.max).toInt(), true)
                }, 250L)
                storageDetail.text = getString(
                    R.string.ui_storage_detail,
                    Formatter.formatShortFileSize(this@UniScanDashboardActivity, used),
                    Formatter.formatShortFileSize(this@UniScanDashboardActivity, total),
                    Formatter.formatShortFileSize(this@UniScanDashboardActivity, free)
                )
            }
        } catch (e: Exception) {
            binding.dashboard.storageCard.visibility = View.GONE
        }
    }

    private fun setScrollingListener() {
        // The header stays put; give it a soft shadow once the content scrolls under it.
        val raised = resources.displayMetrics.density * 4f
        binding.dashboard.nestedScroll.setOnScrollChangeListener(NestedScrollView.OnScrollChangeListener { _, _, scrollY, _, _ ->
            binding.dashboard.clContainer.apply {
                if (scrollY > 0) {
                    setBackgroundColor(ContextCompat.getColor(context, com.itl.commonres.R.color.ui_bg))
                    elevation = raised
                } else {
                    elevation = 0f
                }
            }
        })
    }

    private fun initAPC() {
        if (sharedPrefUtil!!.getString(SharedPrefUtil.COUNTRYNAME) == null) {
            // Android 8+ refuses startService() while the app is in the background
            // (e.g. the user left during launch); skip it and retry on the next open.
            try {
                startService(Intent(this, CountryCode::class.java))
            } catch (e: IllegalStateException) {
                e.printStackTrace()
            }
        }
    }

    private fun clickListener() {
        binding.dashboard.apply {
            menu.setSafeClickListener {
                startActivity(Intent(this@UniScanDashboardActivity, SettingsMainActivity::class.java))
            }

            proBanner.setSafeClickListener {
                startActivity(Intent(this@UniScanDashboardActivity, com.cam.scanner.scantopdf.android.activities.PremiumActivity::class.java))
            }

            boost.setSafeClickListener {
                onClickItem = OnClickEnum.BoostX.value
                if (isStoragePermissionGranted()) {

                    //log event
                    CommonMethods.logCustomFireBaseEvents(
                        screenName,
                        Constants.OPEN_BOOSTX
                    )

                    if (CommonMethods.isNetworkConnected(this@UniScanDashboardActivity) && Constants.isAdShow && CommonMethods.isAdActive(
                            AdsPlacementsEnum.DASHBOARD_BOOSTX.value
                        ) && CommonMethods.isShowInterstitialAdDashboard(
                            OnClickEnum.BoostX.value,
                            InterstitialAdCappingEnum.DASHBOARD_BOOSTX.value
                        )
                    ) {
                        Constants.AdInterstitialCappingArrayList[InterstitialAdCappingEnum.DASHBOARD_BOOSTX.value] =
                            Constants.AdInterstitialCappingArrayList[InterstitialAdCappingEnum.DASHBOARD_BOOSTX.value] + 1
                        showAd()
                    } else {
                        Log.e("Mobibuz : ", "Ad Not Showing")
                        proceedForModuleClick()
                    }
                }
            }

            docScan.setSafeClickListener {
                onClickItem = OnClickEnum.ScanHub.value
                if (isStoragePermissionGranted()) {
                    //log event
                    CommonMethods.logCustomFireBaseEvents(
                        screenName,
                        Constants.OPEN_SCAN_HUB
                    )
                    if (CommonMethods.isNetworkConnected(this@UniScanDashboardActivity) && Constants.isAdShow && CommonMethods.isAdActive(
                            AdsPlacementsEnum.DASHBOARD_SCANHUB.value
                        ) && CommonMethods.isShowInterstitialAdDashboard(
                            OnClickEnum.ScanHub.value,
                            InterstitialAdCappingEnum.DASHBOARD_SCANHUB.value
                        )
                    ) {
                        Constants.AdInterstitialCappingArrayList[InterstitialAdCappingEnum.DASHBOARD_SCANHUB.value] =
                            Constants.AdInterstitialCappingArrayList[InterstitialAdCappingEnum.DASHBOARD_SCANHUB.value]+1
                        showAd()
                    } else {
                        Log.e("Mobibuz : ", "Ad Not Showing")
                        proceedForModuleClick()
                    }
                }
            }
            
            dashboardCrownIc.setSafeClickListener {
                startActivity(Intent(this@UniScanDashboardActivity, com.cam.scanner.scantopdf.android.activities.PremiumActivity::class.java))
            }
        }
        binding.dashboard.toolbar.apply {
            ivMenu.setSafeClickListener {
                startActivity(Intent(this@UniScanDashboardActivity, SettingsMainActivity::class.java))
            }
        }
    }

    fun bytesToGB(bytes: Long): Double {
        return bytes.toDouble() / (1024 * 1024 * 1024)
    }

    private fun showExitDialog() {
        CommonMethods(this).showExitDialog {
            finishAffinity()
        }
    }

    override fun onResume() {
        super.onResume()
        updatePremiumUi()
    }

    private fun isStoragePermissionGranted(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Environment.isExternalStorageManager()) {
                isPauseForPermissions = false
                return true
            } else {
                CommonMethods(this).showPermissionDialog(
                    "All_Files_Access",
                    this,
                    onClickItem != OnClickEnum.ScanHub.value
                )
                return false
            }
        } else {
            isPauseForPermissions = false
            return true
        }
    }

    override fun onPermissionClickOkay(isAllFilesAccess: Boolean, context: Context) {
        isPauseForPermissions = true
        CommonMethods(this).processPermission(isAllFilesAccess, context)
    }

    override fun onPermissionClickNotNow(context: Context) {
        proceedForModuleClick()
    }

    private fun showAd() {
        CommonMethods.onAdDismissInterface = this
        if (Constants.interstitialAd != null) {
            Constants.interstitialAd.show(this)
        } else {
            CommonMethods.loadInterstitialAd(
                this,
                true,
                BuildConfig.AD_UNIT_ID_MODULE_INTERSTITIAL_AD
            )
        }
    }

    override fun onAdDismiss() {
        Log.e("onAdDismiss", "onAdDismiss: call $onClickItem")
        proceedForModuleClick()
    }

    private fun proceedForModuleClick() {
        when (onClickItem) {
            OnClickEnum.ScanHub.value -> {
                startActivity(
                    Intent(
                        this,
                        com.cam.scanner.scantopdf.android.activities.HomeActivity::class.java
                    )
                )
            }

            OnClickEnum.BoostX.value -> {
                startActivity(Intent(this@UniScanDashboardActivity, HomeActivity::class.java))
            }
        }
    }

    private val requestNotificationPermissions = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        AdvancedPhoneCleaner.IS_NOTIFICATION_ALLOWED = isGranted
    }

    private fun hasNotificationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestNotificationPermission() {
        if (hasNotificationPermission()) {
            AdvancedPhoneCleaner.IS_NOTIFICATION_ALLOWED = true
        } else if (ActivityCompat.shouldShowRequestPermissionRationale(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            )
        ) {
            requestNotificationPermissions.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        } else {
            requestNotificationPermissions.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }

}
