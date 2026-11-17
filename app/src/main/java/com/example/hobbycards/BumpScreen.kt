package com.example.hobbycards

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import kotlinx.coroutines.delay

private val NEARBY_PERMISSIONS = arrayOf(
    Manifest.permission.BLUETOOTH_SCAN,
    Manifest.permission.BLUETOOTH_ADVERTISE,
    Manifest.permission.BLUETOOTH_CONNECT,
    Manifest.permission.NEARBY_WIFI_DEVICES,
)

/**
 * Full-screen "bump to swap": both people open this, bump devices together, and
 * the cards are exchanged. Devices nearby are also listed with a Swap button in
 * case the bump isn't picked up.
 */
@Composable
fun BumpScreen(
    myCards: List<Card>,
    onCardReceived: (Card) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    val hasPlayServices = remember {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    }
    fun allGranted() = NEARBY_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
    var permissionsGranted by remember { mutableStateOf(allGranted()) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissionsGranted = allGranted() }

    LaunchedEffect(Unit) {
        if (hasPlayServices && !permissionsGranted && myCards.isNotEmpty()) {
            permissionLauncher.launch(NEARBY_PERMISSIONS)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Close")
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(Icons.Default.Vibration, contentDescription = null, modifier = Modifier.size(96.dp))
            Text("Bump to swap", style = MaterialTheme.typography.headlineSmall)

            when {
                myCards.isEmpty() -> CenteredMessage("Create your card in the Profile tab first, then come back to swap.")
                !hasPlayServices -> CenteredMessage(
                    "This device doesn't have Google Play services, which bump-to-swap needs. Use the QR code instead."
                )
                !permissionsGranted -> {
                    CenteredMessage("HobbyCards needs the \"Nearby devices\" permission to find the device you bump.")
                    Button(onClick = { permissionLauncher.launch(NEARBY_PERMISSIONS) }) { Text("Allow") }
                }
                else -> BumpExchangeContent(myCards, onCardReceived)
            }
        }
    }
}

@Composable
private fun BumpExchangeContent(
    myCards: List<Card>,
    onCardReceived: (Card) -> Unit,
) {
    val context = LocalContext.current
    var selectedId by remember { mutableStateOf(myCards.first().id) }
    val myCard = myCards.firstOrNull { it.id == selectedId } ?: myCards.first()

    // Show "Got X's card!" briefly before leaving, so our own card finishes sending too.
    var received by remember { mutableStateOf<Card?>(null) }
    val latestOnCardReceived by rememberUpdatedState(onCardReceived)
    LaunchedEffect(received) {
        received?.let {
            delay(1500)
            latestOnCardReceived(it)
        }
    }

    val exchange = remember { BumpExchange(context) { card -> if (received == null) received = card } }
    exchange.myCard = myCard

    val detector = remember { BumpDetector(context) { exchange.onLocalBump() } }
    DisposableEffect(Unit) {
        exchange.start()
        detector.start()
        onDispose {
            detector.stop()
            exchange.stop()
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { exchange.start() }

    val bluetoothOn = remember {
        context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true
    }

    if (myCards.size > 1) {
        Text("Card to share", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            myCards.forEach { card ->
                FilterChip(
                    selected = card.id == myCard.id,
                    onClick = { selectedId = card.id },
                    label = { Text(card.name.ifBlank { "Untitled" }) },
                )
            }
        }
    }

    CenteredMessage(
        "Both people open this screen, then gently knock the backs or edges of your devices together."
    )
    if (!bluetoothOn) {
        CenteredMessage("Turn on Bluetooth so devices can find each other.", MaterialTheme.colorScheme.error)
    }
    Text(
        text = exchange.status,
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
    )
    if (exchange.needsLocation) {
        Button(onClick = {
            locationLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }) { Text("Allow location") }
    } else if (exchange.failed) {
        Button(onClick = { exchange.start() }) { Text("Try again") }
    }
    if (!detector.isAvailable) {
        CenteredMessage("This device has no motion sensor, so use Swap below.")
    }

    if (exchange.peers.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()
        Text("Bump not working? Swap with a nearby device:", style = MaterialTheme.typography.labelLarge)
        exchange.peers.values.sortedBy { it.name }.forEach { peer ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(peer.name, modifier = Modifier.weight(1f))
                TextButton(onClick = { exchange.requestSwap(peer.endpointId) }) { Text("Swap") }
            }
        }
    }

    exchange.incomingSwap?.let { request ->
        AlertDialog(
            onDismissRequest = { exchange.respondToSwap(false) },
            title = { Text("Swap cards?") },
            text = { Text("${request.name} wants to swap cards with you.") },
            confirmButton = { TextButton(onClick = { exchange.respondToSwap(true) }) { Text("Swap") } },
            dismissButton = { TextButton(onClick = { exchange.respondToSwap(false) }) { Text("Decline") } },
        )
    }
}

@Composable
private fun CenteredMessage(
    text: String,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        textAlign = TextAlign.Center,
    )
}
