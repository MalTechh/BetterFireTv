package com.google.android.apps.tv.launcherx.home

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

/** TEST FIXTURE: stand-in for Google TV's launcher on emulators. */
class HomeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply { text = "FAKE GOOGLE TV HOME (test fixture)"; textSize = 40f })
    }
}
