package com.example.capstone

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemColors
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.capstone.ui.theme.CapstoneTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.firestore

class MainActivity : ComponentActivity() {
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        auth = FirebaseAuth.getInstance()

        // Subscribe to the alert topic only if the user has not turned notifications off
        if (NotificationPrefs.isEnabled(this)) {
            NotificationPrefs.subscribe()
        }
        enableEdgeToEdge()

        setContent {
            val navController = rememberNavController()

            // Android 13+ needs a runtime permission to show notifications
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted -> Log.d("FCM", "POST_NOTIFICATIONS granted: $granted") }
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        this@MainActivity, Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            // Keep the screen in sync with the login state; the listener is removed
            // when the composition leaves so it is not registered twice (e.g. on rotation)
            DisposableEffect(navController) {
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    val target = if (firebaseAuth.currentUser != null) "main" else "auth"
                    val current = navController.currentDestination?.route
                    if (current != null && current != target) {
                        navController.navigate(target) {
                            popUpTo(navController.graph.id) { inclusive = true }
                        }
                    }
                }
                auth.addAuthStateListener(listener)
                onDispose { auth.removeAuthStateListener(listener) }
            }

            CapstoneTheme(dynamicColor = false) {
                val startDestination = if (auth.currentUser != null) "main" else "auth"
                NavHost(navController = navController, startDestination = startDestination) {
                    composable("auth") {
                        AuthScreens(PaddingValues(), navController)
                    }
                    composable("main") {
                        TopAndBottomBars(navController)
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopAndBottomBars(outerNavController: NavHostController) {

    val navController = rememberNavController()

    val bottomNavItem: List<BottomNavItem> = listOf(
        BottomNavItem(
            title = "Rooms",
            selectedIcon = Icons.Filled.MeetingRoom,
            unselectedIcon = Icons.Outlined.MeetingRoom
        ),
        BottomNavItem(
            title = "Settings",
            selectedIcon = Icons.Filled.Settings,
            unselectedIcon = Icons.Outlined.Settings
        ),
        BottomNavItem(
            title = "Family",
            selectedIcon = Icons.Filled.Home,
            unselectedIcon = Icons.Outlined.Home
        )
    )

    // Each bottom tab and the route it opens
    val tabRoutes = listOf("room", "settings", "profile")
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val selectedIndex = when (currentRoute) {
        "settings", "profileEdit" -> 1
        "profile" -> 2
        "alertScreen" -> -1
        else -> 0
    }

    val userId = FirebaseAuth.getInstance().currentUser?.uid
    var username by remember { mutableStateOf<String?>(null) }

    // Listen to the user's document once (not on every recomposition) and stop when leaving
    DisposableEffect(userId) {
        val registration = userId?.let {
            Firebase.firestore.collection("UsersTest").document(it)
                .addSnapshotListener { document, _ ->
                    username = document?.getString("User Name")
                }
        }
        onDispose { registration?.remove() }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = {
                Text(
                    text = username?.let { "Welcome $it" } ?: "Welcome",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )


            },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                actions = {
                    IconButton(onClick = {
                        Log.d("Message", "Clicked")
                        navController.navigate("alertScreen") { launchSingleTop = true }
                    }) {
                        Icon(imageVector = Icons.Filled.AddAlert, contentDescription = "")
                    }
                }
            )


        },
        bottomBar = {
            NavigationBar {
                bottomNavItem.forEachIndexed { index, bottomNavItem ->
                    NavigationBarItem(
                        selected = selectedIndex == index,
                        onClick = {
                            navController.navigate(tabRoutes[index]) {
                                // Don't pile up screens when switching tabs
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            if (selectedIndex == index) {
                                Icon(
                                    imageVector = bottomNavItem.selectedIcon,
                                    contentDescription = "",
                                )
                            } else {
                                Icon(
                                    imageVector = bottomNavItem.unselectedIcon,
                                    contentDescription = ""
                                )
                            }
                        },
                        label = {
                            Text(text = bottomNavItem.title)
                        },
                        colors = NavigationBarItemColors(
                            selectedIndicatorColor = MaterialTheme.colorScheme.secondary,
                            unselectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            unselectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            disabledIconColor = MaterialTheme.colorScheme.surfaceVariant,
                            disabledTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer

                        )
                    )
                }
            }
        },
        content = { paddingValues ->
            NavHost(navController = navController, startDestination = "room") {
                composable("room") {
                    RoomScreen(
                        navController,
                        paddingValues
                    ) // NavController parametre olarak gönderiliyor
                }
                composable("device/{roomName}") { backStackEntry ->
                    val roomName = backStackEntry.arguments?.getString("roomName") ?: ""
                    DeviceScreen(
                        paddingValues = paddingValues,
                        roomName = roomName,
                        navController = navController
                    )
                }
//
                composable("alertScreen") {
                    AlertsScreen(paddingValues, navController)
                }
                composable("settings") {
                    SettingsScreen(
                        paddingValues,
                        navController,
                        outerNavController
                    )
//                    Kerem(paddingValues) // Settings sayfası
                }
                composable("profile") {
                    Gaser(paddingValues, outerNavController) // Profile sayfası
                }
                composable("profileEdit") {
                    ProfileEditScreen(paddingValues, navController)
                }
            }
        }

    )
}



@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    CapstoneTheme {
        val navController = rememberNavController()
        TopAndBottomBars(navController)
    }
}