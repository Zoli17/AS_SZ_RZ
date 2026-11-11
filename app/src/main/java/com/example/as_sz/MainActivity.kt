package com.example.as_sz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Button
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.as_sz.ui.theme.AS_SZTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AS_SZTheme {
                BottomNavigation(
                    modifier = Modifier
                )
            }
        }
    }
}

object Destns{
    const val PROFIL = "profil"
    const val HOME = "home/{userId}"
    const val QUIZ = "quiz"

    fun detailRoute(userId: String) = "home/$userId"
}

@Composable
fun BottomNavigation (modifier: Modifier = Modifier) {
    // 1. Vytvorenie a držanie stavu NavController -a
    val navController = rememberNavController ()
    val entry by navController.currentBackStackEntryAsState()
    val currentRoute = entry?.destination?.route
    var menoProfilu by rememberSaveable { mutableStateOf("") }
    var vek by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        Triple("profil", "Profil", Icons.Default.AccountCircle),
        Triple("home/{userId}", "Home", Icons.Default.Home),
        Triple("quiz", "Quiz", Icons.Default.Create)
    )

    Scaffold(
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
                            Icon(imageVector = tabIcon, contentDescription = null)
                        },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { innerPadding ->

        NavHost(
            navController = navController,
            startDestination = Destns.PROFIL,
            modifier = Modifier.padding(innerPadding)
        ) {
            // 3. Registrácia obrazoviek v navigačnom grafe
            composable(route = Destns.PROFIL) {
                ProfileScreen(
                    onProfileCreated = { zadaneMeno, zadanyVek ->
                        menoProfilu = zadaneMeno
                        vek = zadanyVek
                        if (!AgeControl(vek)) {
                            navController.navigate(Destns.detailRoute(zadaneMeno)) {
                                launchSingleTop = true
                                popUpTo(Destns.PROFIL) {
                                    saveState = true
                                }
                                restoreState = true
                            }
                        } else {
                            navController.navigate(Destns.QUIZ)
                        }

                    }
                )
            }
            composable(
                route = Destns.HOME,
                arguments = listOf(navArgument("userId") {
                    type = NavType.StringType
                    defaultValue = ""
                })
            ) { backStackEntry ->
                val args = backStackEntry.arguments
                HomeScreen(
                    name = args?.getString("userId") ?: "",
                    onStartQuiz = {
                        navController.navigate(Destns.QUIZ)
                    },
                    onNavigateBack = {
                        navController.popBackStack()
                    }
                )

            }
            composable(route = Destns.QUIZ) {
                QuizScreen(
                    onNavigateBack = {
                        navController.popBackStack()
                    }
                )
            }
        }
    }
}


fun AgeControl (age: Int): Boolean {
    if (age < 18) {
        return true
    }
    else {return false}
}

@Composable
fun ProfileScreen(onProfileCreated: (String, Int) -> Unit,
                 modifier: Modifier = Modifier) {
    var name by rememberSaveable { mutableStateOf("") }
    var age by rememberSaveable { mutableStateOf(0) }
    Column(modifier = modifier.padding(16.dp)) {
        Text(
            text = "Vytvorenie profilu",
            style = MaterialTheme.typography.headlineMedium
        )
        TextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Zadajte svoje meno") },
        )
        TextField(
            value = if (age == 0) "" else age.toString(),
            onValueChange = { text ->
                val cislo = text.toIntOrNull()
                if (text.isEmpty() || cislo != null) {
                    age = cislo?:0
                }
            },
            label = { Text("Zadajte svoj vek") }
        )
        Button( onClick = {onProfileCreated(name, age)}, enabled = name.isNotBlank() && age > 0){
            Text(text = "Vytvoriť profil")
        }
    }

}

@Composable
fun HomeScreen(
    name: String,
    onStartQuiz: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateBack: () -> Unit
) {
    Column(modifier = modifier.padding(16.dp)) {
        Text(
            text = "Kvíz",
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = "Ahoj, $name!",
            style = MaterialTheme.typography.bodyLarge
        )
        Button(onClick = onStartQuiz) {
            Text(text = "Spustit kviz")
        }
        Button(onClick = onNavigateBack) {
            Text(text = "Spat")
        }
    }
}

@Composable
fun QuizScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(16.dp)) {
        Text(
            text = "Tu bude kviz",
            style = MaterialTheme.typography.headlineMedium
        )
        Button(onClick = onNavigateBack) {
            Text(text = "Spat")
        }
    }
}

