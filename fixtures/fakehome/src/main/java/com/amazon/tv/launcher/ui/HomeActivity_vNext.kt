package com.amazon.tv.launcher.ui

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

/** TEST FIXTURE: stand-in for Fire OS's home screen on emulators. */
@Suppress("ClassName")
class HomeActivity_vNext : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply { text = "FAKE FIRE TV HOME (test fixture)"; textSize = 40f })
    }
}
