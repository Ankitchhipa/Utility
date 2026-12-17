package com.utilify.boost.cleaner.activity

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.children
import androidx.core.view.isVisible
import com.cam.scanner.scantopdf.android.activities.WebViewActivity
import com.itl.commonres.ui.UiMotion
import com.itl.commonres.utils.AdsConsent
import com.itl.commonres.utils.CommonMethods
import com.itl.commonres.utils.Constants
import com.utilify.boost.cleaner.R
import com.utilify.boost.cleaner.databinding.ActivitySettingsMainBinding

/** Settings hub: permissions, sharing, rating, tips, privacy and about. */
class SettingsMainActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySettingsMainBinding
    private var commonMethods: CommonMethods? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        commonMethods = CommonMethods(this)
        binding.header.headerTitle.text = getString(R.string.ui_settings_title)
        binding.header.btnBack.setOnClickListener { finish() }

        // Privacy needs a real page; hide the row if none is configured.
        if (Constants.privacyPolicyUrl.isNullOrBlank()) binding.rowPrivacy.visibility = View.GONE

        // Google only requires this where the consent message applies (Europe, some US states).
        val hasPrivacyChoices = AdsConsent.isPrivacyOptionsRequired(this)
        binding.rowPrivacyChoices.isVisible = hasPrivacyChoices
        binding.dividerPrivacyChoices.isVisible = hasPrivacyChoices

        clickListener()
        UiMotion.staggerIn((binding.content as ViewGroup).children.toList(), 60L, 24f)
    }

    override fun onStart() {
        super.onStart()
        CommonMethods.mLastClickTime = 0L
    }

    private fun clickListener() {
        binding.switchStorage.setOnCheckedChangeListener { view, _ ->
            if (view.isPressed) commonMethods?.askUserToRequestAllFilesAccess(this)
        }
        binding.rowStorage.setOnClickListener {
            if (!isStoragePermissionGranted()) commonMethods?.askUserToRequestAllFilesAccess(this)
        }
        binding.rowShare.setOnClickListener {
            CommonMethods.logCustomFireBaseEvents("SettingsMainActivity", Constants.CLICK_SHARE)
            val text = getString(R.string.share_content, Constants.playStoreUrl)
            startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                    getString(R.string.ui_row_share)
                )
            )
        }
        binding.rowRate.setOnClickListener {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")))
            } catch (e: ActivityNotFoundException) {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Constants.playStoreUrl)))
            }
        }
        binding.rowTips.setOnClickListener {
            startActivity(
                Intent(this, TutorialActivity::class.java).putExtra(Constants.FROM_USEFUL_SCREEN, true)
            )
        }
        binding.rowPrivacy.setOnClickListener {
            CommonMethods.logCustomFireBaseEvents("SettingsMainActivity", Constants.CLICK_PRIVACY_POLICY)
            openPage(R.string.ui_row_privacy, Constants.privacyPolicyUrl)
        }
        binding.rowPrivacyChoices.setOnClickListener {
            AdsConsent.showPrivacyOptions(this) {
                Toast.makeText(this, R.string.ui_privacy_choices_error, Toast.LENGTH_LONG).show()
            }
        }
        binding.rowTerms.setOnClickListener {
            CommonMethods.logCustomFireBaseEvents("SettingsMainActivity", Constants.CLICK_TERMS_OF_USE)
            openPage(R.string.ui_row_terms, Constants.termsOfUseUrl)
        }
        binding.rowHelp.setOnClickListener {
            CommonMethods.logCustomFireBaseEvents("SettingsMainActivity", Constants.CLICK_HELP_CENTER)
            openPage(R.string.ui_row_help, Constants.helpUrl)
        }
        binding.rowAbout.setOnClickListener {
            startActivity(Intent(this, AboutUsScreenActivity::class.java))
        }
    }

    private fun openPage(title: Int, url: String) {
        startActivity(
            Intent(this, WebViewActivity::class.java)
                .putExtra("title", getString(title))
                .putExtra("url", url)
        )
    }

    override fun onResume() {
        super.onResume()
        binding.switchStorage.isChecked = isStoragePermissionGranted()
    }

    private fun isStoragePermissionGranted(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager() else true
}
