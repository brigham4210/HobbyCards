package com.example.hobbycards

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.hobbycards.ui.theme.HobbyCardsTheme
import com.google.gson.GsonBuilder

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
                AppDestinations.PROFILE -> {
                    ProfileScreen(
                        cards = cards,
                        onAddCard = { viewModel.addCard(it) },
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
                else -> {
                    Greeting(
                        name = currentDestination.label,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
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
        "isFavorite" to card.isFavorite,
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

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    HobbyCardsTheme {
        Greeting("Android")
    }
}
