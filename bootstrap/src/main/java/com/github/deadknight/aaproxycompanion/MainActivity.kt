package com.github.deadknight.aaproxycompanion

import android.content.Context
import android.net.ConnectivityManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.github.deadknight.aaproxycompanion.ui.LockScreenOrientation
import com.github.deadknight.aaproxycompanion.ui.theme.AAProxyCompanionTheme
import com.github.deadknight.aaproxycompanion.ui.version.VersionScreen

val VEM_URL = listOf(
    "https://aap.opencharge.top/")
const val WEB_URL = "http://10.0.0.1"

val sharedPrefName = "VEM"

class MainActivity : ComponentActivity() {
    var connectivityManager: ConnectivityManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        enableEdgeToEdge()
        setContent {
            AAProxyCompanionTheme {
                RootScreen()
            }
        }
    }


    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RootScreen() {

    LockScreenOrientation()

    val navController = rememberNavController()

    // Control TopBar and BottomBar
    /*when (currentRoute) {

    }*/

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        stringResource(R.string.download_aa_proxy),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            VersionScreen(Modifier, navController, viewModel())
        }
    }
}

@Composable
@Preview
fun RootScreenPreview() {
    AAProxyCompanionTheme {
        RootScreen()
    }
}