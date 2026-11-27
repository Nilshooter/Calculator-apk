package com.example

import android.app.ActivityManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.performSignOut
import com.example.data.AppConfigRecord
import com.example.data.AppCopyKeys
import com.example.data.LocalAppCopy
import com.example.data.OfficeRepository
import com.example.data.UiState
import com.example.security.BiometricHelper
import com.example.security.VaultCryptoManager
import com.example.security.VaultPreferences
import com.example.security.VaultSecurityConfig
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.BiometricLockOverlay
import com.example.ui.auth.StaffOnboardingScreen
import com.example.ui.calculator.CalculatorVaultScreen
import com.example.ui.office.OfficeDashboardScreen
import com.example.ui.theme.CalculatorVaultTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VaultEmeraldBright
import com.example.ui.theme.WarmAmberBright
import com.example.viewmodel.OfficeViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CalculatorVaultTheme {
                UnifiedCalculatorOfficeVaultApp(
                    activity = this,
                    onSetSecureWindow = { secure ->
                        if (secure) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun UnifiedCalculatorOfficeVaultApp(
    activity: FragmentActivity,
    onSetSecureWindow: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { VaultPreferences(context.applicationContext) }
    val securityConfig by preferences.configFlow.collectAsStateWithLifecycle(initialValue = VaultSecurityConfig())
    val calcHistory by preferences.calcHistoryFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var isVaultUnlocked by rememberSaveable { mutableStateOf(false) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Keep calculator screen screenshot-allowed until unlocked, then apply user security setting
    LaunchedEffect(isVaultUnlocked, securityConfig.blockScreenshots) {
        onSetSecureWindow(isVaultUnlocked && securityConfig.blockScreenshots)
    }

    // Lock vault back to Calculator if app goes to background when autoLockOnBackground is enabled
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, isVaultUnlocked, securityConfig.autoLockOnBackground, securityConfig.hasPinConfigured) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP &&
                isVaultUnlocked &&
                securityConfig.autoLockOnBackground &&
                securityConfig.hasPinConfigured
            ) {
                isVaultUnlocked = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Inactivity auto-lock timer based on configured autoLockMinutes
    LaunchedEffect(isVaultUnlocked, securityConfig.autoLockMinutes, lastInteractionMs) {
        if (!isVaultUnlocked || securityConfig.autoLockMinutes <= 0) return@LaunchedEffect
        val timeoutMs = securityConfig.autoLockMinutes * 60_000L
        val remaining = (lastInteractionMs + timeoutMs) - System.currentTimeMillis()
        if (remaining <= 0L) {
            isVaultUnlocked = false
        } else {
            delay(remaining)
            isVaultUnlocked = false
        }
    }

    if (!isVaultUnlocked) {
        LaunchedEffect(Unit) {
            updateTaskTitle(activity, "Calculator")
        }
        CalculatorVaultScreen(
            securityConfig = securityConfig,
            history = calcHistory,
            onAddHistory = { expr, res ->
                scope.launch { preferences.addCalcHistory(expr, res) }
            },
            onClearHistory = {
                scope.launch { preferences.clearCalcHistory() }
            },
            onPinSetAndUnlock = { newPin ->
                scope.launch {
                    val (hash, salt) = VaultCryptoManager.createPinHash(newPin)
                    preferences.savePin(hash, salt, newPin.length)
                    lastInteractionMs = System.currentTimeMillis()
                    isVaultUnlocked = true
                }
            },
            onUnlock = {
                lastInteractionMs = System.currentTimeMillis()
                isVaultUnlocked = true
            }
        )
        return
    }

    // Once unlocked via Calculator PIN, open App #2 (OfficeVault) seamlessly
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        lastInteractionMs = System.currentTimeMillis()
                    }
                }
            }
    ) {
        OfficeVaultRoot(
            activity = activity,
            preferences = preferences,
            onLockVault = {
                isVaultUnlocked = false
            }
        )
    }
}

@Composable
private fun OfficeVaultRoot(
    activity: FragmentActivity,
    preferences: VaultPreferences,
    onLockVault: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val biometricAvailable = remember(context) { BiometricHelper.isBiometricAvailable(context) }

    val cachedStrings by preferences.cachedUiCopyFlow.collectAsStateWithLifecycle(initialValue = emptyMap())
    val preAuthRepo = remember(context) { OfficeRepository(context.applicationContext) }
    val livePublicConfig by preAuthRepo.observeAppConfig().collectAsStateWithLifecycle(
        initialValue = AppConfigRecord(strings = cachedStrings)
    )
    LaunchedEffect(livePublicConfig.strings) {
        if (livePublicConfig.strings.isNotEmpty()) {
            preferences.cacheUiCopyStrings(livePublicConfig.strings)
        }
    }

    val currentUser by Firebase.auth
        .authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        val mergedStrings = remember(cachedStrings, livePublicConfig.strings) {
            if (livePublicConfig.strings.isNotEmpty()) livePublicConfig.strings else cachedStrings
        }
        val effectivePreAuthConfig = remember(livePublicConfig, mergedStrings) {
            livePublicConfig.copy(strings = mergedStrings)
        }
        val liveTitle = effectivePreAuthConfig.text(AppCopyKeys.APP_TITLE)
        LaunchedEffect(liveTitle) {
            updateTaskTitle(activity, liveTitle)
        }
        CompositionLocalProvider(LocalAppCopy provides effectivePreAuthConfig) {
            AuthScreen(onAuthSuccess = {})
        }
        return
    }

    key(user.uid) {
        val officeViewModel: OfficeViewModel = viewModel(
            key = user.uid,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    OfficeViewModel(
                        repository = OfficeRepository(app.applicationContext),
                        preferences = VaultPreferences(app.applicationContext),
                        currentUserId = user.uid,
                        currentUserEmail = user.email.orEmpty(),
                        currentUserName = user.displayName.orEmpty()
                    )
                }
            }
        )

        val uiState by officeViewModel.uiState.collectAsStateWithLifecycle()
        val appConfig by officeViewModel.appConfigState.collectAsStateWithLifecycle()
        val staffProfileState by officeViewModel.staffProfileState.collectAsStateWithLifecycle()

        val liveSignedInTitle = appConfig.text(AppCopyKeys.APP_TITLE)
        LaunchedEffect(liveSignedInTitle) {
            updateTaskTitle(activity, liveSignedInTitle)
        }

        val handleSignOut: () -> Unit = {
            performSignOut(
                credentialManager = credentialManager,
                scope = scope
            )
        }

        CompositionLocalProvider(LocalAppCopy provides appConfig) {
            if (uiState.isBiometricLocked && biometricAvailable) {
                LaunchedEffect(uiState.isBiometricLocked) {
                    BiometricHelper.authenticate(
                        activity = activity,
                        onSuccess = { officeViewModel.setBiometricLocked(false) },
                        onError = { err -> officeViewModel.showSnackbar(err) }
                    )
                }
                BiometricLockOverlay(
                    onUnlockClick = {
                        BiometricHelper.authenticate(
                            activity = activity,
                            onSuccess = { officeViewModel.setBiometricLocked(false) },
                            onError = { err -> officeViewModel.showSnackbar(err) }
                        )
                    }
                )
            } else if (appConfig.maintenanceMode && uiState.adminCheckDone && !uiState.isAdmin) {
                AdminRestrictionScreen(
                    isMaintenance = true,
                    title = "সিস্টেম রক্ষণাবেক্ষণ",
                    message = appConfig.maintenanceMessage.ifBlank {
                        "সিস্টেম রক্ষণাবেক্ষণ চলছে। কিছুক্ষণ পর আবার চেষ্টা করুন।"
                    },
                    signOutLabel = appConfig.text(AppCopyKeys.AUTH_SIGN_OUT_BTN),
                    onSignOut = handleSignOut
                )
            } else {
                when (val profileState = staffProfileState) {
                    UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize().background(ObsidianBg),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = VaultEmeraldBright)
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            modifier = Modifier.fillMaxSize().background(ObsidianBg).padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = profileState.message,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(onClick = handleSignOut) {
                                    Text(appConfig.text(AppCopyKeys.AUTH_SIGN_OUT_BTN))
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        val profile = profileState.data
                        if (profile == null) {
                            StaffOnboardingScreen(
                                initialName = user.displayName.orEmpty(),
                                email = user.email.orEmpty(),
                                isBusy = uiState.isBusy,
                                onSubmit = { name, phone, dept, consent, onErr ->
                                    officeViewModel.saveStaffProfile(
                                        displayName = name,
                                        phoneNumber = phone,
                                        department = dept,
                                        consentAccepted = consent,
                                        isExisting = false,
                                        onError = onErr
                                    )
                                },
                                onSignOut = handleSignOut
                            )
                        } else if (profile.suspended && uiState.adminCheckDone && !uiState.isAdmin) {
                            AdminRestrictionScreen(
                                isMaintenance = false,
                                title = "অ্যাকাউন্ট স্থগিত",
                                message = "আপনার অফিস অ্যাকাউন্টটি অ্যাডমিন কর্তৃক সাময়িকভাবে স্থগিত করা হয়েছে। অনুগ্রহ করে অফিস অ্যাডমিনের সাথে যোগাযোগ করুন।",
                                signOutLabel = appConfig.text(AppCopyKeys.AUTH_SIGN_OUT_BTN),
                                onSignOut = handleSignOut
                            )
                        } else {
                            OfficeDashboardScreen(
                                profile = profile,
                                viewModel = officeViewModel,
                                isBiometricAvailable = biometricAvailable,
                                onLockVault = onLockVault,
                                onSignOut = handleSignOut
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminRestrictionScreen(
    isMaintenance: Boolean,
    title: String,
    message: String,
    signOutLabel: String,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(ObsidianBg).padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = if (isMaintenance) Icons.Outlined.Build else Icons.Outlined.Block,
                contentDescription = null,
                tint = if (isMaintenance) WarmAmberBright else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(onClick = onSignOut) {
                Text(signOutLabel)
            }
        }
    }
}

@Suppress("DEPRECATION")
private fun updateTaskTitle(activity: FragmentActivity, title: String) {
    if (title.isBlank()) return
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.setTaskDescription(
                ActivityManager.TaskDescription.Builder()
                    .setLabel(title)
                    .build()
            )
        } else {
            activity.setTaskDescription(ActivityManager.TaskDescription(title))
        }
    }
}
