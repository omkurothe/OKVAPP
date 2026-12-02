package com.example

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutAdmin
import com.example.data.InstituteRepository
import com.example.data.LocalInstituteRepository
import com.example.ui.InstituteAppShell
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.OkVisionTheme
import com.example.viewmodel.InstituteViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "MainActivity.onCreate started")
        try {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(
                    Color.TRANSPARENT,
                    Color.TRANSPARENT
                ),
                navigationBarStyle = SystemBarStyle.light(
                    Color.TRANSPARENT,
                    Color.TRANSPARENT
                )
            )
        } catch (t: Throwable) {
            Log.w(TAG, "enableEdgeToEdge skipped: ${t.message}")
        }

        val initialFirebaseReady = checkOrInitFirebase()
        Log.i(TAG, "MainActivity startup Firebase ready=$initialFirebaseReady")

        setContent {
            OkVisionTheme {
                var firebaseReady by remember { mutableStateOf(initialFirebaseReady) }

                if (firebaseReady) {
                    AuthenticatedInstituteRoot(
                        onFallbackToLocal = { reason ->
                            Log.w(TAG, "Switching to local on-device storage: $reason")
                            firebaseReady = false
                        }
                    )
                } else {
                    LocalOfflineInstituteRoot()
                }
            }
        }
    }

    private fun checkOrInitFirebase(): Boolean {
        val okApp = application as? OkVisionApplication
        if (okApp != null) {
            return okApp.ensureFirebaseInitialized()
        }
        return try {
            FirebaseApp.getApps(applicationContext).isNotEmpty() ||
                FirebaseApp.initializeApp(applicationContext) != null
        } catch (t: Throwable) {
            Log.e(TAG, "Firebase initialization check failed", t)
            false
        }
    }

    companion object {
        private const val TAG = "OkVisionStartup"
    }
}

@Composable
private fun AuthenticatedInstituteRoot(
    onFallbackToLocal: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val firebaseAuth = remember {
        runCatching { Firebase.auth }
            .onFailure { Log.e("OkVisionStartup", "Failed to obtain FirebaseAuth", it) }
            .getOrNull()
    }

    if (firebaseAuth == null) {
        LaunchedEffect(Unit) {
            onFallbackToLocal("Firebase Authentication service unavailable.")
        }
        return
    }

    val user by firebaseAuth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = firebaseAuth.currentUser)

    val currentUser = user
    if (currentUser == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(currentUser.uid) {
            val vm: InstituteViewModel = viewModel(
                key = currentUser.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = this[APPLICATION_KEY]!!
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        InstituteViewModel(
                            repository = InstituteRepository(db),
                            currentUserId = currentUser.uid
                        )
                    }
                }
            )
            InstituteAppShell(
                viewModel = vm,
                adminName = currentUser.displayName.orEmpty().ifBlank { "Institute Admin" },
                adminEmail = currentUser.email.orEmpty(),
                onSignOut = {
                    signOutAdmin(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }
    }
}

@Composable
private fun LocalOfflineInstituteRoot() {
    val vm: InstituteViewModel = viewModel(
        key = "local_admin",
        factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY]!!
                InstituteViewModel(
                    repository = LocalInstituteRepository(app.applicationContext),
                    currentUserId = "local_admin"
                )
            }
        }
    )
    InstituteAppShell(
        viewModel = vm,
        adminName = "Institute Admin",
        adminEmail = "Local Device Storage",
        onSignOut = {
            vm.emitMessage("Running in Local Device Storage mode — all institute data is saved on this device.")
        }
    )
}
