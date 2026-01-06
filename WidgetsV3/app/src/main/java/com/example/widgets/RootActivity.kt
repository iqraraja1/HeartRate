package com.example.widgets

import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.widgets.fragments.MoodTrackerFragment1

class RootActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_root)


        supportFragmentManager.beginTransaction()
            .replace(R.id.mainFragment, MoodTrackerFragment1())
            .commit()


    }
}