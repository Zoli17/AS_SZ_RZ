package com.example.as_sz

import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.io.IOException
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.List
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.material3.RadioButton
import androidx.compose.ui.Alignment
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip


class MainActivity : ComponentActivity() {

    private var notificationQuizId by mutableStateOf<String?>(null)
    private val appNotifications by lazy { AppNotifications(applicationContext) }

    private val historyRepository by lazy {
        QuizHistoryRepository(QuizHistoryDatabase.getInstance(applicationContext).quizHistoryDao())
    }

    private val profileViewModel: ProfileViewModel by viewModels {
        ProfileViewModel.factory(
            ProfileRepository(applicationContext)
        )
    }
    private val quizViewModel: QuizViewModel by viewModels {
        QuizViewModel.factory(
            QuizRepository(TriviaNetwork.api),
            historyRepository,
            appNotifications
        )
    }
    private val historyViewModel: HistoryViewModel by viewModels {
        HistoryViewModel.factory(historyRepository)
    }
    private val challengeViewModel: ChallengeViewModel by viewModels {
        ChallengeViewModel.factory(historyRepository)
    }
    private val marathonRecordViewModel: MarathonRecordViewModel by viewModels {
        MarathonRecordViewModel.factory(historyRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DailyReminderNotifications(applicationContext)
        InactivityReminderNotifications(applicationContext)
        DailyReminderScheduler.schedule(applicationContext)
        notificationQuizId = intent.getStringExtra(AppNotifications.EXTRA_QUIZ_ID)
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
                            onSaveProfile = profileViewModel::saveProfile,
                            quizViewModel = quizViewModel,
                            historyViewModel = historyViewModel,
                            challengeViewModel = challengeViewModel,
                            marathonRecordViewModel = marathonRecordViewModel,
                            notificationQuizId = notificationQuizId,
                            onNotificationHandled = {
                                notificationQuizId = null
                                intent.removeExtra(AppNotifications.EXTRA_QUIZ_ID)
                            }
                        )
                    }
                }
            }
        }
    }
    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            try {
                DailyReminderRepository(applicationContext).markAppUsed(System.currentTimeMillis())
            } catch (exception: IOException) {
                Log.w("MainActivity", "Čas otvorenia aplikácie sa nepodarilo uložiť.", exception)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        notificationQuizId = intent.getStringExtra(AppNotifications.EXTRA_QUIZ_ID)
    }
}

object Destns {
    const val PROFIL = "profil"
    const val HOME = "home"
    const val QUIZ = "quiz"
    const val HISTORY = "history"
}

@Composable
fun BottomNavigation(
    state: ProfileUiState,
    profile: UserProfile,
    onSaveProfile: (String, Int) -> Unit,
    quizViewModel: QuizViewModel,
    historyViewModel: HistoryViewModel,
    challengeViewModel: ChallengeViewModel,
    marathonRecordViewModel: MarathonRecordViewModel,
    notificationQuizId: String? = null,
    onNotificationHandled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    //riadi prechadzanie medzi obrazovkami
    val navController = rememberNavController()
    //aktualna polozka navigacneho zasobnika
    val entry by navController.currentBackStackEntryAsState()
    //nazov prave otvorenej strany
    val currentRoute = entry?.destination?.route

    LaunchedEffect(notificationQuizId, currentRoute) {
        if (currentRoute == null) return@LaunchedEffect
        val id = notificationQuizId ?: return@LaunchedEffect
        navController.navigate(Destns.HISTORY) {
            popUpTo(navController.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        historyViewModel.openQuiz(id)
        onNotificationHandled()
    }

    val tabs = listOf(
        Triple(Destns.HOME, "Domov", Icons.Default.Home),
        Triple(Destns.QUIZ, "Kvíz", Icons.Default.Create),
        Triple(Destns.HISTORY, "História", Icons.AutoMirrored.Filled.List),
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
                                //odstranenie poloziek nad zaciatocnou destinaciou, tu ponecha domov
                                popUpTo(navController.graph.startDestinationId) {
                                    saveState = true //zachova stav odstranenych destinacii
                                }
                                launchSingleTop = true //zabrani pirdaniu dalsej kopie destinacie, ak uz je na vrchu zasobnika
                                restoreState = route != Destns.HOME //Domov ostava v zasobniku; neobnovujeme nad nim stary kviz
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
                    challengeViewModel = challengeViewModel,
                    marathonRecordViewModel = marathonRecordViewModel,
                    onStartQuiz = {
                        navController.navigate(Destns.QUIZ) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(Destns.HISTORY) {
                HistoryScreen(viewModel = historyViewModel)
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
                    viewModel = quizViewModel,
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
        // ak hodnota nie je null vykonaj tento blok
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
    challengeViewModel: ChallengeViewModel,
    marathonRecordViewModel: MarathonRecordViewModel,
    modifier: Modifier = Modifier
) {
    val avatars = listOf("🙂", "😎", "🤓")

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Kvíz",
            style = MaterialTheme.typography.headlineMedium
        )

        Text(
            text = "${avatars[profile.avatarId.coerceIn(0, 2)]} Ahoj, ${profile.name}!", //coerceIn(0, 2) ho obmedzí na platný rozsah indexov zoznamu
            style = MaterialTheme.typography.bodyLarge
        )

        Button(onClick = onStartQuiz) {
            Text("Spustiť kvíz")
        }
        ChallengeSection(challengeViewModel)
        MarathonRecordSection(marathonRecordViewModel)
        NotificationSettingsCard()
    }
}

@Composable
fun ChoiceRow(
    title: String,
    options: List<Pair<String, String>>,
    selectedValue: String,
    onSelect: (String) -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (value, label) ->
                FilterChip(
                    selected = selectedValue == value,
                    onClick = { onSelect(value) },
                    label = { Text(label) }
                )
            }
        }
    }
}

@Composable
fun QuizScreen(
    viewModel: QuizViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedCategoryId by rememberSaveable {
        mutableStateOf<Int?>(null)
    }
    var difficulty by rememberSaveable { mutableStateOf("") }
    var questionType by rememberSaveable { mutableStateOf("multiple") }
    var gameMode by rememberSaveable { mutableStateOf("classic") }

    if (state.config != null) {
        BackHandler(onBack = viewModel::returnToLobby)
        QuizQuestionScreen(
            state = state,
            onQuestionDisplayed = viewModel::onQuestionDisplayed,
            onSelectAnswer = viewModel::selectAnswer,
            onNextQuestion = viewModel::nextQuestion,
            onRetry = viewModel::retryQuestions,
            onRetryMoreQuestions = viewModel::retryMoreQuestions,
            onRetrySaveResult = viewModel::retrySaveResult,
            onReturnToLobby = viewModel::returnToLobby,
            modifier = modifier
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Kategórie kvízu",
            style = MaterialTheme.typography.headlineMedium
        )

        ChoiceRow(
            title = "Náročnosť",
            options = listOf(
                "" to "Ľubovoľná",
                "easy" to "Ľahká",
                "medium" to "Stredná",
                "hard" to "Ťažká"
            ),
            selectedValue = difficulty,   //povie komponentu ktory moznost je aktualne vybrana
            onSelect = { difficulty = it }
        )

        ChoiceRow(
            title = "Typ otázok",
            options = listOf(
                "multiple" to "Štyri možnosti",
                "boolean" to "Pravda / nepravda"
            ),
            selectedValue = questionType,
            onSelect = { questionType = it }
        )

        ChoiceRow(
            title = "Herný režim",
            options = listOf(
                "classic" to "Klasický",
                "marathon" to "Maratón"
            ),
            selectedValue = gameMode,
            onSelect = { gameMode = it }
        )

        val error = state.error

        when {
            state.isLoading -> {
                CircularProgressIndicator()
            }

            error != null -> {
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error
                )

                Button(onClick = viewModel::loadCategories) {
                    Text("Skúsiť znova")
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.clickable {
                                selectedCategoryId = null
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedCategoryId == null,
                                onClick = { selectedCategoryId = null }
                            )
                            Text("Ľubovoľná kategória")
                        }
                    }

                    items(
                        items = state.categories,
                        key = { category -> category.id }
                    ) { category ->
                        Row(
                            modifier = Modifier.clickable {
                                selectedCategoryId = category.id
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedCategoryId == category.id,
                                onClick = {
                                    selectedCategoryId = category.id
                                }
                            )
                            Text(text = category.name)
                        }
                    }
                }
            }
        }

        Button(
            onClick = {
                viewModel.startQuiz(
                    QuizConfig(
                        categoryId = selectedCategoryId,
                        difficulty = difficulty,
                        questionType = questionType,
                        gameMode = gameMode
                    )
                )
            },
            enabled = !state.isLoading
        ) {
            Text("Začať kvíz")
        }

        Button(onClick = onNavigateBack) {
            Text("Späť")
        }
    }
}
