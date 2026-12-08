package com.watershed.hydration

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.watershed.hydration.domain.DebugClock
import com.watershed.hydration.notifications.ReminderScheduler
import com.watershed.hydration.ui.main.WatershedViewModel
import com.watershed.hydration.ui.theme.WatershedTheme

class MainActivity : ComponentActivity() {

    private val watershedViewModel: WatershedViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Permission result handled gracefully by ReminderReceiver */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DebugClock.isDebugBuild = BuildConfig.DEBUG

        requestNotificationPermissionIfNeeded()
        handleReminderIntent(intent)

        enableEdgeToEdge()
        setContent {
            WatershedTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    MainNavigation(viewModel = watershedViewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleReminderIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        watershedViewModel.refreshState(autoPromptIfDue = true)
    }

    private fun handleReminderIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(ReminderScheduler.EXTRA_OPEN_POPUP, false) == true) {
            val slotIndex = intent.getIntExtra(ReminderScheduler.EXTRA_SLOT_INDEX, -1)
            if (slotIndex >= 0) {
                watershedViewModel.refreshState(forcePopupSlotIndex = slotIndex)
            } else {
                watershedViewModel.openReminderPopup()
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
