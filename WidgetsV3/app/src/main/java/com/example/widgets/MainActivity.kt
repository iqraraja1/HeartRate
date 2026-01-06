package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import com.example.widgets.data.PulseRate
import com.example.widgets.databinding.ActivityMainBinding
import com.example.widgets.viewModel.PulseRateViewModel
import java.sql.Date
import java.text.SimpleDateFormat
import java.time.format.DateTimeFormatter
import java.util.Locale
import android.content.Context
import android.os.Build
import android.view.View
import android.widget.Toast
import androidx.annotation.RequiresApi


class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var viewModel: PulseRateViewModel

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        )[PulseRateViewModel::class.java]

        observeLatestBP()

        binding.btnAdd.setOnClickListener {
            addBP()
        }

        binding.btnAddToHomeScreen.setOnClickListener{
            Permission.addWidgetOnHomeScreen(this, NewAppWidget2::class.java)
        }

        binding.btnList.setOnClickListener {
//            val pickWidgetIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK)
//            pickWidgetIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
//
//            try {
//                startActivity(pickWidgetIntent)
//            } catch (e: Exception) {
//                Toast.makeText(this, "Unable to open widget list", Toast.LENGTH_SHORT).show()
//            }


            val intent = Intent(this,WidgetActivity::class.java)
            startActivity(intent)
        }




        binding.btnMoodTracker.setOnClickListener {
            val intent =Intent(this , RootActivity::class.java)
            startActivity(intent)
        }


    }

    private fun observeLatestBP() {
        viewModel.getLatestPulseRate().observe(this) { pulseRate ->
            if (pulseRate != null) {
                Log.d("Activity", " Update: ${pulseRate.pulseRate}")
                binding.tvBpRate?.text = "${pulseRate.pulseRate} BPM"

                notifyWidget()
                Permission.saveAndNotify(this,60,75,20)

            }
        }
    }
    private fun notifyWidget() {
        val intent = Intent(this, NewAppWidget2::class.java).apply {
            action = "com.example.widgets.UPDATE_WIDGET"
        }

        val intent1 = Intent(this, NewAppWidget3::class.java).apply {
            action = "com.example.widgets.UPDATE_WIDGET"
        }
        sendBroadcast(intent)
        sendBroadcast(intent1)
    }

    private fun addBP() {
        val input = binding.etBpRate.text.toString().trim()

        if (input.isEmpty()) {
            binding.etBpRate.error = "Enter BP"
            return
        }
        try {
            val bp = input.toInt()
            if (bp < 0 || bp > 200) {
                binding.etBpRate.error = "0-200 ke beech"
                return
            }
            viewModel.insertData(bp)
            binding.etBpRate.text?.clear()


        } catch (e: Exception) {
            binding.etBpRate.error = "Invalid"
        }
    }

}