package com.example.hobbycards

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.UiComposable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.hobbycards.ui.theme.HobbyCardsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = CardRepository(this)
        val viewModelFactory = CardViewModelFactory(repository)

        setContent {
            HobbyCardsTheme {
                HobbyCardsApp(viewModelFactory)
            }
        }
    }
}

@Composable
fun HobbyCardsApp(
    viewModelFactory: CardViewModelFactory = CardViewModelFactory(
        CardRepository(LocalContext.current)
    )
) {
    var currentDestination by rememberSaveable { mutableStateOf(AppDestinations.HOME) }
    
    val viewModel: CardViewModel = viewModel(factory = viewModelFactory)
    val cards by viewModel.cards.collectAsState()
    val context = LocalContext.current

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            AppDestinations.entries.forEach {
                item(
                    icon = {
                        Icon(
                            it.icon,
                            contentDescription = it.label
                        )
                    },
                    label = { Text(it.label) },
                    selected = it == currentDestination,
                    onClick = { currentDestination = it }
                )
            }
        }
    ) {
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
            when (currentDestination) {
                AppDestinations.HOME -> {
                    HomeScreen(
                        myCards = cards.filter { !it.isFriend },
                        onCardScanned = { newCard ->
                            viewModel.addCard(newCard.copy(isFriend = true))
                            currentDestination = AppDestinations.FRIENDS
                        },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
                AppDestinations.PROFILE -> {
                    ProfileScreen(
                        cards = cards.filter { !it.isFriend },
                        onAddCard = { viewModel.addCard(it) },
                        onUpdateCard = { viewModel.updateCard(it) },
                        onDeleteCard = { viewModel.deleteCard(it) },
                        onShareCard = { shareCard(context, it) },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
                AppDestinations.FRIENDS -> {
                    FriendsScreen(
                        cards = cards.filter { it.isFriend },
                        onUpdateCard = { viewModel.updateCard(it) },
                        onDeleteCard = { viewModel.deleteCard(it) },
                        onShareCard = { shareCard(context, it) },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
                AppDestinations.FAVORITES -> {
                    FavoriteScreen(
                        cards = cards.filter { it.isFavorite },
                        onUpdateCard = { viewModel.updateCard(it) },
                        onDeleteCard = { viewModel.deleteCard(it) },
                        onShareCard = { shareCard(context, it) },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    myCards: List<Card>,
    onCardScanned: (Card) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showScanner by remember { mutableStateOf(false) }
    var showBump by rememberSaveable { mutableStateOf(false) }
    
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            showScanner = true
        } else {
            Toast.makeText(context, "Camera permission is required to scan", Toast.LENGTH_SHORT).show()
        }
    }

    // While Home is on screen, listen for another phone tapping to share a card.
    val activity = remember(context) { context.findActivity() }
    val nfcAdapter = remember(context) { NfcAdapter.getDefaultAdapter(context) }
    val latestOnCardScanned by rememberUpdatedState(onCardScanned)
    DisposableEffect(activity, nfcAdapter) {
        if (activity != null && nfcAdapter != null) {
            nfcAdapter.enableReaderMode(
                activity,
                { tag ->
                    // Runs on a background thread.
                    val card = NfcCardReader.readCardJson(tag)?.let { CardShareFormat.fromJson(it) }
                    activity.runOnUiThread {
                        if (card != null) {
                            Toast.makeText(activity, "Got ${card.name}'s card", Toast.LENGTH_SHORT).show()
                            latestOnCardScanned(card)
                        } else {
                            Toast.makeText(activity, "Couldn't read card. Hold phones together a bit longer.", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
                    NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK,
                null
            )
        }
        onDispose {
            if (activity != null && nfcAdapter != null) nfcAdapter.disableReaderMode(activity)
        }
    }

    if (showBump) {
        BumpScreen(
            myCards = myCards,
            onCardReceived = { card ->
                showBump = false
                onCardScanned(card)
            },
            onClose = { showBump = false },
            modifier = modifier,
        )
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (showScanner) {
            QRScanner(onScan = { data ->
                CardShareFormat.fromJson(data)?.let { scannedCard ->
                    onCardScanned(scannedCard)
                    showScanner = false
                }
            })
            
            FloatingActionButton(
                onClick = { showScanner = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
            ) {
                Icon(Icons.Default.AccountCircle, contentDescription = "Cancel")
            }
        } else {
            FloatingActionButton(
                onClick = {
                    val permissionCheckResult = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                    if (permissionCheckResult == PackageManager.PERMISSION_GRANTED) {
                        showScanner = true
                    } else {
                        launcher.launch(Manifest.permission.CAMERA)
                    }
                },
                modifier = Modifier.align(Alignment.Center)
            ) {
                BoxWithConstraints {
                    val iconSize = minOf(maxWidth, maxHeight) * 0.75f
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = "Scan QR Code",
                        modifier = Modifier.size(iconSize)
                    )
                }
            }

            Text(
                text = when {
                    nfcAdapter == null -> "Scan a friend's QR code"
                    !nfcAdapter.isEnabled -> "Scan a QR code, or turn on NFC to tap phones"
                    else -> "Scan a QR code, or tap the back of your phone to a friend's"
                },
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 140.dp, start = 32.dp, end = 32.dp)
            )

            ExtendedFloatingActionButton(
                onClick = { showBump = true },
                icon = { Icon(Icons.Default.Vibration, contentDescription = null) },
                text = { Text("Bump to swap") },
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 260.dp)
            )
        }
    }
}

private fun shareCard(context: Context, card: Card) {
    val shareText = CardShareFormat.toJson(card)

    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, shareText)
        type = "text/plain"
    }
    val shareIntent = Intent.createChooser(sendIntent, "Share Card")
    context.startActivity(shareIntent)
}

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

enum class AppDestinations(
    val label: String,
    val icon: ImageVector,
) {
    HOME("Home", Icons.Default.Home),
    FAVORITES("Favorites", Icons.Default.Favorite),
    FRIENDS("Friends", Icons.Default.AccountCircle),
    PROFILE("Profile", Icons.Default.AccountBox),
}
