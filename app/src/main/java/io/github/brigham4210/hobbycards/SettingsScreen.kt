package io.github.brigham4210.hobbycards

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val version = remember { appVersion(context) }

    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(16.dp)
        )
        HorizontalDivider()
        ListItem(
            headlineContent = { Text("App version") },
            supportingContent = { Text(version) }
        )
        HorizontalDivider()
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
