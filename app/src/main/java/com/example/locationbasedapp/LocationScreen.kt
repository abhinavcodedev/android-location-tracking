package com.example.locationbasedapp

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun LocationScreen(
    status: String, access: String, details: List<Pair<String, String>>,
    active: Boolean, message: String, start: () -> Unit, stop: () -> Unit,
    settings: () -> Unit
) {
    Scaffold { inset ->
        Column(
            Modifier.padding(inset).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Field visit", style = MaterialTheme.typography.headlineLarge)
            Text("Tracking continues when you leave this screen until you stop it or Android ends the session.")
            FilledTonalButton(onClick = settings) { Text("App settings · $access") }
            Text(status, style = MaterialTheme.typography.titleLarge)
            if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
            Button(start, Modifier.fillMaxWidth(), enabled = !active) { Text("Start Tracking") }
            OutlinedButton(stop, Modifier.fillMaxWidth(), enabled = active) { Text("Stop Tracking") }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Last reading", style = MaterialTheme.typography.titleMedium)
                    details.forEach { (label, value) ->
                        HorizontalDivider()
                        Text(label, style = MaterialTheme.typography.labelMedium)
                        Text(value, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}
