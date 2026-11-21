package io.github.brigham4210.hobbycards

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.nfc.NfcAdapter
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.time.LocalDate

private const val PRIVACY_POLICY_URL = "https://brigham4210.github.io/hobbycards/privacy-policy.html"
private const val CONTACT_EMAIL = "brigham4210@gmail.com"

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    myCardCount: Int,
    friendCardCount: Int,
    onExport: () -> String,
    onImport: (String, (Int?) -> Unit) -> Unit,
    onDeleteFriends: () -> Unit,
    onDeleteAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val version = remember { appVersion(context) }
    val nfcAdapter = remember(context) { NfcAdapter.getDefaultAdapter(context) }

    // NFC and camera can be changed outside the app, so re-check when we come back.
    var nfcEnabled by remember { mutableStateOf(nfcAdapter?.isEnabled == true) }
    var cameraGranted by remember { mutableStateOf(hasCameraPermission(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        nfcEnabled = nfcAdapter?.isEnabled == true
        cameraGranted = hasCameraPermission(context)
    }

    var confirmDelete by rememberSaveable { mutableStateOf<DeleteKind?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri, "wt")!!.use {
                it.write(onExport().toByteArray())
            }
        }.isSuccess
        toast(context, if (ok) "Backup saved" else "Couldn't save the backup")
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val json = runCatching {
            context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        }.getOrNull()
        if (json == null) {
            toast(context, "Couldn't open that file")
            return@rememberLauncherForActivityResult
        }
        onImport(json) { added ->
            toast(
                context,
                when (added) {
                    null -> "That file isn't a HobbyCards backup"
                    0 -> "No new cards. You already have everything in that backup."
                    1 -> "Restored 1 card"
                    else -> "Restored $added cards"
                }
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp)
        )

        SettingsSection("Appearance") {
            ListItem(
                colors = sectionItemColors(),
                leadingContent = { Icon(Icons.Default.DarkMode, contentDescription = null) },
                headlineContent = { Text("Theme") },
                supportingContent = {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = mode == themeMode,
                                onClick = { onThemeModeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                            ) { Text(mode.label) }
                        }
                    }
                }
            )
            SectionDivider()
            ListItem(
                colors = sectionItemColors(),
                modifier = Modifier.clickable { onDynamicColorChange(!dynamicColor) },
                leadingContent = { Icon(Icons.Default.Palette, contentDescription = null) },
                headlineContent = { Text("Wallpaper colors") },
                supportingContent = { Text("Match the app's colors to your wallpaper") },
                trailingContent = {
                    Switch(checked = dynamicColor, onCheckedChange = onDynamicColorChange)
                }
            )
        }

        SettingsSection("Sharing") {
            ListItem(
                colors = sectionItemColors(),
                modifier = if (nfcAdapter != null) {
                    Modifier.clickable { openSystemSettings(context, Intent(Settings.ACTION_NFC_SETTINGS)) }
                } else Modifier,
                leadingContent = { Icon(Icons.Default.Nfc, contentDescription = null) },
                headlineContent = { Text("NFC tap to share") },
                supportingContent = {
                    Text(
                        when {
                            nfcAdapter == null -> "This phone doesn't have NFC. Use QR codes instead."
                            nfcEnabled -> "On. Tap phones together to swap cards."
                            else -> "Off. Tap to turn on NFC."
                        }
                    )
                },
                trailingContent = if (nfcAdapter != null) {
                    { StatusText(on = nfcEnabled) }
                } else null
            )
            SectionDivider()
            ListItem(
                colors = sectionItemColors(),
                modifier = Modifier.clickable { openAppDetails(context) },
                leadingContent = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                headlineContent = { Text("Camera for QR scanning") },
                supportingContent = {
                    Text(if (cameraGranted) "Allowed" else "Not allowed. Tap to open app permissions.")
                },
                trailingContent = { StatusText(on = cameraGranted, onLabel = "Allowed", offLabel = "Denied") }
            )
        }

        SettingsSection("Your data") {
            ListItem(
                colors = sectionItemColors(),
                leadingContent = { Icon(Icons.Default.Badge, contentDescription = null) },
                headlineContent = { Text("Saved cards") },
                supportingContent = {
                    Text("${plural(myCardCount, "card")} of yours · ${plural(friendCardCount, "friend's card", "friends' cards")}")
                }
            )
            SectionDivider()
            ListItem(
                colors = sectionItemColors(),
                modifier = Modifier.clickable {
                    exportLauncher.launch("hobbycards-backup-${LocalDate.now()}.json")
                },
                leadingContent = { Icon(Icons.Default.Upload, contentDescription = null) },
                headlineContent = { Text("Back up cards") },
                supportingContent = { Text("Save all cards to a file you can keep or move to a new phone") }
            )
            SectionDivider()
            ListItem(
                colors = sectionItemColors(),
                modifier = Modifier.clickable {
                    importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                },
                leadingContent = { Icon(Icons.Default.Download, contentDescription = null) },
                headlineContent = { Text("Restore from backup") },
                supportingContent = { Text("Add cards from a backup file. Cards you already have are kept.") }
            )
            SectionDivider()
            ListItem(
                colors = sectionItemColors(),
                modifier = Modifier.clickable(enabled = friendCardCount > 0) {
                    confirmDelete = DeleteKind.FRIENDS
                },
                leadingContent = { Icon(Icons.Default.DeleteSweep, contentDescription = null) },
                headlineContent = { Text("Remove friends' cards") },
                supportingContent = { Text("Your own cards stay") }
            )
            SectionDivider()
            ListItem(
                colors = sectionItemColors(),
                modifier = Modifier.clickable(enabled = myCardCount + friendCardCount > 0) {
                    confirmDelete = DeleteKind.ALL
                },
                leadingContent = {
                    Icon(
                        Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                headlineContent = { Text("Delete all cards", color = MaterialTheme.colorScheme.error) },
                supportingContent = { Text("Removes every card from this phone") }
            )
        }

        SettingsSection("About") {
            ListItem(
                colors = sectionItemColors(),
                modifier = Modifier.clickable { openUrl(context, PRIVACY_POLICY_URL) },
                leadingContent = { Icon(Icons.Default.Policy, contentDescription = null) },
                headlineContent = { Text("Privacy policy") },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) }
            )
            SectionDivider()
            ListItem(
                colors = sectionItemColors(),
                modifier = Modifier.clickable { sendFeedback(context, version) },
                leadingContent = { Icon(Icons.Default.Email, contentDescription = null) },
                headlineContent = { Text("Send feedback") },
                supportingContent = { Text("Report a bug or suggest an idea") }
            )
            SectionDivider()
            ListItem(
                colors = sectionItemColors(),
                leadingContent = { Icon(Icons.Default.Info, contentDescription = null) },
                headlineContent = { Text("App version") },
                supportingContent = { Text(version) }
            )
        }
    }

    confirmDelete?.let { kind ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null) },
            title = { Text(kind.title) },
            text = { Text(kind.message) },
            confirmButton = {
                TextButton(onClick = {
                    when (kind) {
                        DeleteKind.FRIENDS -> onDeleteFriends()
                        DeleteKind.ALL -> onDeleteAll()
                    }
                    confirmDelete = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancel") }
            }
        )
    }
}

private enum class DeleteKind(val title: String, val message: String) {
    FRIENDS(
        "Remove friends' cards?",
        "Every card you've received from friends will be removed. Your own cards stay. This can't be undone unless you have a backup."
    ),
    ALL(
        "Delete all cards?",
        "Every card on this phone, yours and your friends', will be removed. This can't be undone unless you have a backup."
    ),
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp)
    )
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(content = content)
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 56.dp),
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

/** Lets the card's own color show through the list items. */
@Composable
private fun sectionItemColors() = ListItemDefaults.colors(containerColor = Color.Transparent)

@Composable
private fun StatusText(on: Boolean, onLabel: String = "On", offLabel: String = "Off") {
    Text(
        text = if (on) onLabel else offLabel,
        style = MaterialTheme.typography.labelLarge,
        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    )
}

private fun plural(count: Int, singular: String, pluralForm: String = singular + "s") =
    "$count ${if (count == 1) singular else pluralForm}"

private fun hasCameraPermission(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

private fun toast(context: Context, message: String) =
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

private fun openSystemSettings(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}

private fun openAppDetails(context: Context) = openSystemSettings(
    context,
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
)

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        toast(context, "No browser found")
    }
}

private fun sendFeedback(context: Context, version: String) {
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(CONTACT_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, "HobbyCards feedback ($version)")
    }
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        toast(context, "No email app found. Write to $CONTACT_EMAIL")
    }
}

/** e.g. "v1.5 (build 12)". Release builds get these from the GitHub release tag. */
private fun appVersion(context: Context): String = try {
    val info = context.packageManager.getPackageInfo(
        context.packageName, PackageManager.PackageInfoFlags.of(0)
    )
    val name = info.versionName ?: "unknown"
    "$name (build ${info.longVersionCode})"
} catch (e: PackageManager.NameNotFoundException) {
    "unknown"
}
