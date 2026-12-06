package com.trophytracker.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.trophytracker.app.data.ThemeMode
import com.trophytracker.app.data.model.Snapshot
import com.trophytracker.app.ui.components.Format

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    snapshot: Snapshot?,
    theme: ThemeMode,
    revealHidden: Boolean,
    backgroundSync: Boolean,
    pinnedGameName: String?,
    onBack: () -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onRevealHidden: (Boolean) -> Unit,
    onBackgroundSync: (Boolean) -> Unit,
    onUnpin: () -> Unit,
    onFullResync: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
) {
    var confirmSignOut by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Group("Account")
            if (snapshot != null) {
                Text(
                    if (snapshot.isDemo) "Showing demo data" else "Signed in as ${snapshot.profile.onlineId}",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    "Last updated ${Format.relative(snapshot.syncedAt)} · ${snapshot.titles.size} games",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (snapshot?.isDemo != false) {
                    OutlinedButton(onClick = onSignIn) { Text("Sign in with PlayStation") }
                }
                if (snapshot != null) {
                    OutlinedButton(onClick = { confirmSignOut = true }) { Text(if (snapshot.isDemo) "Leave demo" else "Sign out") }
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Group("Appearance")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { i, mode ->
                    SegmentedButton(
                        selected = theme == mode,
                        onClick = { onTheme(mode) },
                        shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                    ) { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Group("Trophies")
            ToggleRow(
                "Show hidden trophies",
                "Show names and descriptions of hidden trophies you haven't earned. They may contain story spoilers.",
                revealHidden,
                onRevealHidden,
            )
            if (pinnedGameName != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Pinned game", style = MaterialTheme.typography.bodyLarge)
                        Text(pinnedGameName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onUnpin) { Text("Unpin") }
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Group("Syncing")
            ToggleRow(
                "Background refresh",
                "Update your trophies and the home-screen widget every few hours.",
                backgroundSync,
                onBackgroundSync,
            )
            if (snapshot != null && !snapshot.isDemo) {
                OutlinedButton(onClick = onFullResync) { Text("Re-download all trophy history") }
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Group("About")
            Text(
                "Trophy Tracker is not affiliated with or endorsed by Sony Interactive Entertainment. It reads your " +
                    "account through the same unofficial API the PlayStation App uses, so Sony could change or block it " +
                    "at any time. Your sign-in tokens are encrypted with a key kept in this phone's keystore and are " +
                    "only sent to Sony. Trophy point values are the commonly used 15/30/90/300.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(if (snapshot?.isDemo == true) "Leave demo?" else "Sign out?") },
            text = { Text("This removes your cached trophy data from this phone.") },
            confirmButton = { TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text("Sign out") } },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Group(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun ToggleRow(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
