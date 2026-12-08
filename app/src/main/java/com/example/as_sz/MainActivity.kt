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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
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

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (profile.name.isBlank()) "Vytvorenie profilu" else "Úprava profilu",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )

        ProfileAvatar(avatarId, modifier = Modifier.size(96.dp), contentDescription = "Vybraný avatar")

        TextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Tvoje meno") },
            singleLine = true,
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
            enabled = !isSaving
        )

        Text("Vyber si avatara", style = MaterialTheme.typography.titleMedium)

        Row(
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            profileAvatars.indices.forEach { index ->
                OutlinedCard(
                    onClick = { avatarId = index },
                    enabled = !isSaving,
                    modifier = Modifier.weight(1f).semantics { selected = avatarId == index },
                    border = BorderStroke(
                        if (avatarId == index) 2.dp else 1.dp,
                        if (avatarId == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = if (avatarId == index) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileAvatar(index, modifier = Modifier.size(56.dp))
                        Text("Avatar ${index + 1}", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        // ak hodnota nie je null vykonaj tento blok
        error?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        }

        Button(
            onClick = { onSave(name, avatarId) },
            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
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
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Kvíz",
            style = MaterialTheme.typography.headlineMedium
        )

        ProfileAvatar(profile.avatarId, contentDescription = "Profilový avatar")
        Text(
            text = "Ahoj, ${profile.name}!",
            style = MaterialTheme.typography.bodyLarge
        )

        Button(onClick = onStartQuiz, modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth()) {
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
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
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
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text("Kategórie kvízu", style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center)
            }
            item {
                ChoiceRow(
                    title = "Náročnosť",
                    options = listOf("" to "Ľubovoľná", "easy" to "Ľahká",
                        "medium" to "Stredná", "hard" to "Ťažká"),
                    selectedValue = difficulty, //povie komponentu ktory moznost je aktualne vybrana
                    onSelect = { difficulty = it }
                )
            }
            item {
                ChoiceRow(
                    title = "Typ otázok",
                    options = listOf("multiple" to "Štyri možnosti", "boolean" to "Pravda / nepravda"),
                    selectedValue = questionType,
                    onSelect = { questionType = it }
                )
            }
            item {
                ChoiceRow(
                    title = "Herný režim",
                    options = listOf("classic" to "Klasický", "marathon" to "Maratón"),
                    selectedValue = gameMode,
                    onSelect = { gameMode = it }
                )
            }
            when {
                state.isLoading -> item { CircularProgressIndicator() }
                state.error != null -> item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(state.error!!, color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center)
                        Button(onClick = viewModel::loadCategories) { Text("Skúsiť znova") }
                    }
                }
                else -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { selectedCategoryId = null },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedCategoryId == null,
                                onClick = { selectedCategoryId = null })
                            Text("Ľubovoľná kategória", modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center)
                        }
                    }
                    items(state.categories, key = { it.id }) { category ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { selectedCategoryId = category.id },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedCategoryId == category.id,
                                onClick = { selectedCategoryId = category.id })
                            Text(category.name, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onNavigateBack, modifier = Modifier.weight(1f)
            ) { Text("Späť") }
            Button(
                onClick = {
                    viewModel.startQuiz(
                        QuizConfig(selectedCategoryId, difficulty, questionType, gameMode)
                    )
                },
                enabled = !state.isLoading,
                modifier = Modifier.weight(2f)
            ) { Text("Začať kvíz") }
        }
    }
}
