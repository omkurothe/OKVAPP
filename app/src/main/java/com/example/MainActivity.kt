package com.example

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutAdmin
import com.example.data.InstituteRepository
import com.example.ui.InstituteAppShell
import com.example.ui.components.SaasCard
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.*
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
            enableEdgeToEdge()
        } catch (t: Throwable) {
            Log.w(TAG, "enableEdgeToEdge skipped: ${t.message}")
        }

        val initialFirebaseReady = checkOrInitFirebase()
        Log.i(TAG, "MainActivity startup Firebase ready=$initialFirebaseReady")

        setContent {
            OkVisionTheme {
                var firebaseReady by remember { mutableStateOf(initialFirebaseReady) }
                var startupIssue by remember {
                    mutableStateOf(
                        if (initialFirebaseReady) null
                        else (application as? OkVisionApplication)?.firebaseInitError
                            ?: "Firebase configuration (app/google-services.json) is missing in this APK build."
                    )
                }

                if (!firebaseReady) {
                    StartupConfigurationFallbackScreen(
                        errorDetail = startupIssue ?: "Firebase could not be initialized.",
                        onRetry = {
                            val ok = checkOrInitFirebase()
                            firebaseReady = ok
                            startupIssue = if (ok) null else (application as? OkVisionApplication)?.firebaseInitError
                                ?: "Firebase configuration (app/google-services.json) is still unavailable."
                        }
                    )
                } else {
                    AuthenticatedInstituteRoot(
                        onFatalStartupError = { msg ->
                            Log.e(TAG, "Fatal startup error in root: $msg")
                            startupIssue = msg
                            firebaseReady = false
                        }
                    )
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
    onFatalStartupError: (String) -> Unit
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
            onFatalStartupError("Firebase Authentication service failed to initialize.")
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
private fun StartupConfigurationFallbackScreen(
    errorDetail: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasOffWhite)
            .safeDrawingPadding()
            .padding(24.dp)
            .testTag("startup_config_fallback_screen"),
        contentAlignment = Alignment.Center
    ) {
        SaasCard(
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
            borderColor = IceBlueBorder,
            contentPadding = PaddingValues(28.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudOff,
                    contentDescription = "Configuration required",
                    tint = IceBluePrimary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "OK Vision Institute",
                    style = MaterialTheme.typography.headlineSmall,
                    color = CharcoalInk,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Cloud Backend Setup Required",
                    style = MaterialTheme.typography.titleMedium,
                    color = IceBlueDeep,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = RoseBg,
                    border = BorderStroke(1.dp, RoseText.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = RoseText,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Ensure app/google-services.json is included in the repository when building the APK so Firebase Authentication and Firestore can initialize.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("retry_startup_button")
                ) {
                    Text("Retry Initialization")
                }
            }
        }
    }
}
