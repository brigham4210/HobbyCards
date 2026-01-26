package com.example.hobbycards

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.hobbycards.ui.theme.HobbyCardsTheme
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken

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
    onCardScanned: (Card) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showScanner by remember { mutableStateOf(false) }
    
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            showScanner = true
        } else {
            Toast.makeText(context, "Camera permission is required to scan", Toast.LENGTH_SHORT).show()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (showScanner) {
            QRScanner(onScan = { data ->
                try {
                    val gson = Gson()
                    val type = object : TypeToken<Map<String, Any>>() {}.type
                    val map: Map<String, Any> = gson.fromJson(data, type)
                    
                    val name = map["name"] as? String ?: "Unknown"
                    val title = map["title"] as? String ?: ""
                    
                    val contactsList = map["Contacts"] as? List<Map<String, String>>
                    val contactMap = contactsList?.firstOrNull() ?: emptyMap()
                    
                    val email = contactMap["email"] ?: ""
                    val phone = contactMap["phone"] ?: ""
                    
                    val customContacts = contactMap.filterKeys { it != "email" && it != "phone" }
                        .map { CustomContact(it.key, it.value) }

                    val scannedCard = Card(
                        name = name,
                        title = title,
                        email = email,
                        phone = phone,
                        customContacts = customContacts,
                        isFriend = true
                    )
                    
                    onCardScanned(scannedCard)
                    showScanner = false
                    Toast.makeText(context, "Added ${scannedCard.name}!", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    // Not a valid HobbyCard QR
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
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = "Scan QR Code",
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

private fun shareCard(context: Context, card: Card) {
    val contactInfo = mutableMapOf<String, String>()
    if (card.phone.isNotBlank()) {
        contactInfo["phone"] = card.phone
    }
    if (card.email.isNotBlank()) {
        contactInfo["email"] = card.email
    }
    card.customContacts.forEach {
        if (it.label.isNotBlank() && it.value.isNotBlank()) {
            contactInfo[it.label.trim()] = it.value
        }
    }

    val exportData = mapOf(
        "Contacts" to listOf(contactInfo),
        "id" to card.id,
        "name" to card.name,
        "title" to card.title
    )

    val gson = GsonBuilder().setPrettyPrinting().create()
    val shareText = gson.toJson(exportData)

    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, shareText)
        type = "text/plain"
    }
    val shareIntent = Intent.createChooser(sendIntent, "Share Card")
    context.startActivity(shareIntent)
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
