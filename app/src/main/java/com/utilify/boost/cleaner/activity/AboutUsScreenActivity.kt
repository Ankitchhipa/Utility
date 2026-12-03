package com.utilify.boost.cleaner.activity

import android.os.Bundle
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.children
import com.itl.commonres.ui.UiMotion
import com.utilify.boost.cleaner.BuildConfig
import com.utilify.boost.cleaner.R
import com.utilify.boost.cleaner.databinding.ActivityAboutUsScreenBinding

class AboutUsScreenActivity : AppCompatActivity() {

    lateinit var binding: ActivityAboutUsScreenBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAboutUsScreenBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.header.headerTitle.text = getString(R.string.about_us)
        binding.header.btnBack.setOnClickListener { finish() }
        binding.version.text = getString(R.string.ui_version, BuildConfig.VERSION_NAME)

        UiMotion.popIn(binding.logoCard, 80L)
        UiMotion.staggerIn((binding.content as ViewGroup).children.drop(1).toList(), 200L, 24f)
    }
}
