package com.tasrif.duemitra

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import com.tasrif.duemitra.ui.DueApp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val notifPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    /** Set when the app is opened from a notification: ("bill" or "person", id) */
    private val openReq: MutableState<Pair<String, Long>?> = mutableStateOf(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        handle(intent)
        lifecycleScope.launch {
            Scheduler.rescheduleAll(applicationContext)
            Widget.refresh(applicationContext)
        }
        setContent { DueApp(openReq) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        val bill = i?.getLongExtra("openBill", 0L) ?: 0L
        val person = i?.getLongExtra("openPerson", 0L) ?: 0L
        if (bill > 0) openReq.value = "bill" to bill
        else if (person > 0) openReq.value = "person" to person
    }
}
