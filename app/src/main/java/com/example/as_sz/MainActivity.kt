package com.example.as_sz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.as_sz.ui.theme.AS_SZTheme

class MainActivity : ComponentActivity() {

    private val profileViewModel: ProfileViewModel by viewModels {
        ProfileViewModel.factory(
            ProfileRepository(applicationContext)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            AS_SZTheme {
                val state by profileViewModel.uiState.collectAsStateWithLifecycle()
                val profile = state.profile

                when {
                    state.isLoading -> {
                        Scaffold { padding ->
                            CircularProgressIndicator(
                                modifier = Modifier.padding(padding).padding(24.dp)
                            )
                        }
                    }

                    profile == null -> {
                        Scaffold { padding ->
                            Text(
                                text = state.error ?: "Profil nie je dostupný.",
                                modifier = Modifier.padding(padding).padding(16.dp)
                            )
                        }
                    }

                    profile.name.isBlank() -> {
                        Scaffold { padding ->
                            ProfileScreen(
                                profile = profile,
                                isSaving = state.isSaving,
                                error = state.error,
                                onSave = profileViewModel::saveProfile,
                                modifier = Modifier.padding(padding)
                            )
                        }
                    }

                    else -> {
                        BottomNavigation(
                            state = state,
                            profile = profile,
                            onSaveProfile = profileViewModel::saveProfile
                        )
                    }
                }
            }
        }
    }
}

object Destns {
    const val PROFIL = "profil"
    const val HOME = "home"
    const val QUIZ = "quiz"
}

@Composable
fun BottomNavigation(
    state: ProfileUiState,
    profile: UserProfile,
    onSaveProfile: (String, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val currentRoute = entry?.destination?.route

    val tabs = listOf(
        Triple(Destns.HOME, "Domov", Icons.Default.Home),
        Triple(Destns.QUIZ, "Kvíz", Icons.Default.Create),
        Triple(Destns.PROFIL, "Profil", Icons.Default.AccountCircle)
    )

    Scaffold(
        modifier = modifier,
        bottomBar = {
            NavigationBar {
                tabs.forEach { (route, label, tabIcon) ->
                    NavigationBarItem(
                        selected = currentRoute == route,
                        onClick = {
                            navController.navigate(route) {
                                popUpTo(navController.graph.startDestinationId) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = tabIcon,
                                contentDescription = null
                            )
                        },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destns.HOME,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Destns.HOME) {
                HomeScreen(
                    profile = profile,
                    onStartQuiz = {
                        navController.navigate(Destns.QUIZ) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(Destns.PROFIL) {
                ProfileScreen(
                    profile = profile,
                    isSaving = state.isSaving,
                    error = state.error,
                    onSave = onSaveProfile
                )
            }

            composable(Destns.QUIZ) {
                QuizScreen(
                    onNavigateBack = {
                        navController.popBackStack()
                    }
                )
            }
        }
    }
}

@Composable
fun ProfileScreen(
    profile: UserProfile,
    isSaving: Boolean,
    error: String?,
    onSave: (String, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var name by rememberSaveable(profile.name) {
        mutableStateOf(profile.name)
    }
    var avatarId by rememberSaveable(profile.avatarId) {
        mutableIntStateOf(profile.avatarId)
    }

    val avatars = listOf("🙂", "😎", "🤓")

    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (profile.name.isBlank()) "Vytvorenie profilu" else "Úprava profilu",
            style = MaterialTheme.typography.headlineMedium
        )

        TextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Tvoje meno") },
            singleLine = true,
            enabled = !isSaving
        )

        Text("Vybraný avatar: ${avatars[avatarId.coerceIn(0, 2)]}")

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            avatars.forEachIndexed { index, avatar ->
                Button(
                    onClick = { avatarId = index },
                    enabled = !isSaving
                ) {
                    Text(
                        text = if (avatarId == index) "$avatar ✓" else avatar
                    )
                }
            }
        }

        error?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error
            )
        }

        Button(
            onClick = { onSave(name, avatarId) },
            enabled = name.isNotBlank() && !isSaving
        ) {
            Text(
                text = if (isSaving) "Ukladám…" else "Uložiť profil"
            )
        }
    }
}

@Composable
fun HomeScreen(
    profile: UserProfile,
    onStartQuiz: () -> Unit,
    modifier: Modifier = Modifier
) {
    val avatars = listOf("🙂", "😎", "🤓")

    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Kvíz",
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            text = "${avatars[profile.avatarId.coerceIn(0, 2)]} Ahoj, ${profile.name}!",
            style = MaterialTheme.typography.bodyLarge
        )

        Button(onClick = onStartQuiz) {
            Text("Spustiť kvíz")
        }
    }
}

@Composable
fun QuizScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Tu bude kvíz",
            style = MaterialTheme.typography.headlineMedium
        )

        Button(onClick = onNavigateBack) {
            Text("Späť")
        }
    }
}