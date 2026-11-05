package com.example.as_sz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.as_sz.ui.theme.AS_SZTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AS_SZTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    QuizApp(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun ProfilScreen(onProfileCreated: (String) -> Unit,
                 modifier: Modifier = Modifier) {
    var name by remember { mutableStateOf("") }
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
        Button( onClick = {onProfileCreated(name)}, enabled = name.isNotBlank()){
            Text(text = "Vytvoriť profil")
        }
    }

}

@Composable
fun HomeScreen(name: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(16.dp)) {
        Text(
            text = "Kvíz",
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = "Ahoj, $name!",
            style = MaterialTheme.typography.bodyLarge
        )
    }

}

@Composable
fun QuizApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    var menoProfilu by rememberSaveable { mutableStateOf("") }

    NavHost(
        navController = navController,
        startDestination = "profil",
        modifier = modifier
    ) {
        composable("profil") {
            ProfilScreen(
                onProfileCreated = { zadaneMeno ->
                    menoProfilu = zadaneMeno
                    navController.navigate("home")
                }
            )
        }

        composable("home") {
            HomeScreen(name = menoProfilu)
        }
    }
}

