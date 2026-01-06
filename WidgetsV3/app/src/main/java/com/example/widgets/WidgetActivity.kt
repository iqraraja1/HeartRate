package com.example.widgets

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.example.widgets.databinding.ActivityWidgetBinding
import com.example.widgets.viewModel.PulseRateViewModel

class WidgetActivity : AppCompatActivity() {

    private  lateinit var binding:ActivityWidgetBinding
    private lateinit var viewModel: PulseRateViewModel


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityWidgetBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        )[PulseRateViewModel::class.java]


        val container = findViewById<LinearLayout>(R.id.widgetPreviewContainer)
        val container1 = findViewById<LinearLayout>(R.id.Widget2Container)
        val container2 = findViewById<LinearLayout>(R.id.Widget3Container)

        val smallWidgetView = layoutInflater.inflate(R.layout.new_app_widget2, container, false)
        val mediumWidgetView = layoutInflater.inflate(R.layout.new_app_widget3, container1, false)
        val largeWidgetView = layoutInflater.inflate(R.layout.new_app_widget4, container2, false)

          val btnMeasureNow = smallWidgetView.findViewById<Button>(R.id.addRecordLayout)
          val lastRecord = smallWidgetView.findViewById<TextView>(R.id.tvLastRecord)
          val mediumLastRecord = mediumWidgetView.findViewById<TextView>(R.id.tvLastRecord)
          val btnMeasurePulse: Button?
          btnMeasurePulse = mediumWidgetView.findViewById<Button>(R.id.btnAddRecord)

          val  btnLargePulseMeaasure = largeWidgetView.findViewById<Button>(R.id.btnAddRecord)
          val largeLastRecord = largeWidgetView.findViewById<TextView>(R.id.tvLastRecord)

        val ivStress = largeWidgetView.findViewById<ImageView>(R.id.ivStressRing)
        val ivTension = largeWidgetView.findViewById<ImageView>(R.id.ivTensionRing)
        val ivEnergy = largeWidgetView.findViewById<ImageView>(R.id.ivEnergyRing)

        val tvStress = largeWidgetView.findViewById<TextView>(R.id.tvStressValue)
        val tvTension = largeWidgetView.findViewById<TextView>(R.id.tvTensionValue)
        val tvEnergy = largeWidgetView.findViewById<TextView>(R.id.tvEnergyValue)

        val prefs = getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)
        val stress = prefs.getInt("stress", 0)
        val tension = prefs.getInt("tension", 0)
        val energy = prefs.getInt("energy", 0)

        val stressBmp = WidgetDrawUtils.createProgressCircle(this, stress, Color.parseColor("#44C6C9"))
        val tensionBmp = WidgetDrawUtils.createProgressCircle(this, tension, Color.parseColor("#719536"))
        val energyBmp = WidgetDrawUtils.createProgressCircle(this, energy, Color.parseColor("#E91010"))

        ivStress.setImageBitmap(stressBmp)
        ivTension.setImageBitmap(tensionBmp)
        ivEnergy.setImageBitmap(energyBmp)

        tvStress.text = "$stress%"
        tvTension.text = "$tension%"
        tvEnergy.text = "$energy%"

           btnMeasureNow.setOnClickListener{
               Toast.makeText(this,"Button Measure",Toast.LENGTH_SHORT).show()
           }

            btnMeasurePulse.setOnClickListener{
                Toast.makeText(this,"Measure Pulse Now",Toast.LENGTH_SHORT).show()
            }

           btnLargePulseMeaasure.setOnClickListener{
               Toast.makeText(this,"Measure Pulse Now",Toast.LENGTH_SHORT).show()
           }

           viewModel.getLatestPulseRate().observe(this) { pulseRate ->
            if (pulseRate != null) {
                Log.d("Activity", " Update: ${pulseRate.pulseRate}")
                lastRecord.text = "Last Record:${pulseRate.pulseRate} BPM"
                mediumLastRecord.text = "Last Record:${pulseRate.pulseRate} BPM"
                largeLastRecord.text =  "Last Record:${pulseRate.pulseRate} BPM"

            }

               binding.btnApply1.setOnClickListener{
                   val bool =Permission.addWidgetOnHomeScreen(this, NewAppWidget2::class.java)

               }

               binding.btnApply2.setOnClickListener{
                   Permission.addWidgetOnHomeScreen(this, NewAppWidget3::class.java)
               }
               binding.btnApply3.setOnClickListener {
                   Permission.addWidgetOnHomeScreen(this, NewAppWidget4::class.java)
               }



//        // Optional: Add some preview card background
//        smallWidgetView.setBackgroundResource(R.drawable.preview_card_bg)
//        mediumWidgetView.setBackgroundResource(R.drawable.preview_card_bg)
//        largeWidgetView.setBackgroundResource(R.drawable.preview_card_bg)

        container.addView(smallWidgetView)
        container1.addView(mediumWidgetView)
        container2.addView(largeWidgetView)
    }

     }

}
