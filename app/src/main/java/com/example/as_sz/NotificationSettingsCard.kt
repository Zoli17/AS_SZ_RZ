package com.example.as_sz

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

@Composable
fun NotificationSettingsCard() {
    val context = LocalContext.current
    val notifications = remember(context) { AppNotifications(context) }
    var permissionGranted by remember { mutableStateOf(notifications.hasPermission()) }
    var enabled by remember { mutableStateOf(notifications.areRecordNotificationsEnabled()) }

    fun refreshState() {
        permissionGranted = notifications.hasPermission()
        enabled = notifications.areRecordNotificationsEnabled()
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshState()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refreshState() }

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Upozornenia", style = MaterialTheme.typography.titleLarge)
            Text("Ak dnes nedokončíš kvíz, večer ti ho pripomenieme. Jednotlivé druhy upozornení môžeš upraviť v nastaveniach.", textAlign = TextAlign.Center)
            Text("Po 3 dňoch bez otvorenia aplikácie pripomenieme ďalšie otázky. Túto pripomienku posielame najskôr po ďalších 3 dňoch.", textAlign = TextAlign.Center)
            Text(if (enabled) "Upozornenia na rekordy sú zapnuté."
                else "Upozornenia na rekordy sú vypnuté. Rekordy sa naďalej ukladajú.")
            if (!permissionGranted) {
                Button(onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                    Text("Zapnúť upozornenia")
                }
            }
            TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                })
            }) { Text("Otvoriť nastavenia upozornení") }
        }
    }
}
