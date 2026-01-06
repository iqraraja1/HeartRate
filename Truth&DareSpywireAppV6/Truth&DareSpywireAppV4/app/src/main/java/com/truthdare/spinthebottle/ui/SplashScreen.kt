package com.truthdare.spinthebottle.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.airbnb.lottie.LottieCompositionFactory
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.ui.animations.AnimUtils
import com.truthdare.spinthebottle.ui.root.RootActivity
import com.truthdare.spinthebottle.databinding.ActivitySplashScreenBinding
import com.truthdare.spinthebottle.ui.helper.firebase.AnalyticsHelper

@SuppressLint("CustomSplashScreen")
class SplashScreen : AppCompatActivity() {

    private lateinit var binding: ActivitySplashScreenBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivitySplashScreenBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(
                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                    1001 // request code
                )
            }
        }

        // 🔹 Step 1: Defer Lottie composition load until after layout is drawn
        binding.ivshadowCircle.post {
            val preload = LottieCompositionFactory.fromRawRes(this, R.raw.splash_wheel_anim)
            preload.addListener { composition ->
                binding.ivshadowCircle.apply {
                    setComposition(composition)
                    progress = 0f
                    visibility = View.VISIBLE
                    playAnimation()
                }

                // Hide placeholder & bottle when animation is ready
                binding.ivplaceHolder.visibility = View.GONE
                binding.ivBottle.visibility = View.GONE
            }
            preload.addFailureListener {
                // Optionally: handle gracefully (e.g., fallback image)
            }
        }

        // 🔹 Step 2: Start button listener
        binding.btnLetsStart.setOnClickListener {
            AnimUtils.bounceView(it)
            it.postDelayed({
                startActivity(Intent(this, RootActivity::class.java))
                finish()
            }, 300)
        }

        AnalyticsHelper.getAnalyticsHelper(this).logTapEvent("act_splash")
    }
}






