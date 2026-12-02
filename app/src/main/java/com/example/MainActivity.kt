package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.ui.InstituteAppShell
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.OkVisionTheme
import com.example.viewmodel.InstituteViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OkVisionTheme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val credentialManager = remember(context) { CredentialManager.create(context) }
                val user by Firebase.auth.authStateFlow()
                    .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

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
        }
    }
}
