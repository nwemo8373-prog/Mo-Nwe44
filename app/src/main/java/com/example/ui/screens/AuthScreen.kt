package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.core.FirebaseRuntime
import com.example.data.remote.FirestoreRepository
import com.example.ui.components.GlassCard
import com.example.ui.components.NegmBrandLogo
import com.example.ui.components.StatusPill
import com.example.ui.theme.NegmAmber
import com.example.ui.theme.NegmElectricBlue
import com.example.ui.theme.NegmEmerald
import com.example.ui.theme.NegmObsidian
import com.example.ui.theme.NegmTextSecondary
import com.example.ui.theme.NegmViolet
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
) {
    val auth = FirebaseRuntime.getAuthOrNull(context)
    if (auth == null) {
        onUnauthenticated()
        return
    }
    if (auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run { onUnauthenticated(); return }
    val clientId = FirebaseRuntime.getWebClientId(context) ?: run { onUnauthenticated(); return }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
) {
    val auth = FirebaseRuntime.getAuthOrNull(context) ?: run {
        onAuthError("Firebase is not configured in this build (google-services.json missing). Use Local Studio Mode.")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context")
        return
    }
    val clientId = FirebaseRuntime.getWebClientId(context) ?: run {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed")
        }
    }
}

fun signOutFromStudio(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                FirebaseRuntime.getAuthOrNull(context)?.signOut()
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(
    isArabic: Boolean,
    onToggleLanguage: () -> Unit,
    onAuthSuccess: () -> Unit,
    onEnterLocalStudio: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isFirebaseReady = remember(context) { FirebaseRuntime.isFirebaseReady(context) }

    var isSignUpMode by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (isFirebaseReady) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NegmObsidian),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_studio_1797279930460),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.32f),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xBB05060D), Color(0xF505060D)),
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    onClick = onToggleLanguage,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .testTag("auth_lang_toggle"),
                ) {
                    Icon(Icons.Default.Language, contentDescription = null, tint = NegmElectricBlue)
                    Spacer(Modifier.size(6.dp))
                    Text(if (isArabic) "English" else "العربية", color = NegmElectricBlue)
                }
            }

            Spacer(Modifier.height(8.dp))
            NegmBrandLogo(size = 58.dp, showWordmark = false)
            Spacer(Modifier.height(10.dp))
            Text(
                text = "NEGM AI STUDIO",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (isArabic) "أبدع بلا حدود • حسابك السحابي ومزامنة Firebase"
                else "Create Beyond Imagination • Cloud Sync & Creator Account",
                style = MaterialTheme.typography.bodyMedium,
                color = NegmElectricBlue,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(18.dp))

            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
            ) {
                StatusPill(
                    text = if (isFirebaseReady) {
                        if (isArabic) "Firebase سحابي متصل • Auth + Firestore + AI" else "Firebase Connected • Auth + Firestore + AI"
                    } else {
                        if (isArabic) "وضع البناء المستقل (بدون google-services.json)" else "Standalone Build (No google-services.json)"
                    },
                    color = if (isFirebaseReady) NegmEmerald else NegmAmber,
                )

                Spacer(Modifier.height(12.dp))

                // Sign In / Create Account Mode Switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !isSignUpMode,
                        onClick = {
                            isSignUpMode = false
                            errorMsg = null
                        },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (isArabic) "تسجيل الدخول" else "Sign In") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auth_tab_signin"),
                    )
                    FilterChip(
                        selected = isSignUpMode,
                        onClick = {
                            isSignUpMode = true
                            errorMsg = null
                        },
                        leadingIcon = { Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (isArabic) "إنشاء حساب" else "Create Account") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auth_tab_signup"),
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (isSignUpMode) {
                    Text(
                        text = if (isArabic) {
                            "أنشئ حساب المنشئ الخاص بك وخصّص اسم قناتك ونبذتك ليتم حفظها في Firebase Firestore عند الربط بحساب Google."
                        } else {
                            "Set up your NEGM Creator Name and Bio before completing instant registration with Google Sign-In."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = NegmTextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text(if (isArabic) "اسم المنشئ / القناة" else "Creator Display Name") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_name_input"),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text(if (isArabic) "نبذة عن أعمالك (اختياري)" else "Creator Bio (Optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_bio_input"),
                    )
                    Spacer(Modifier.height(12.dp))
                } else {
                    Text(
                        text = if (isArabic) {
                            "سجّل الدخول بحسابك السحابي لمزامنة مشاريعك، الفيديوهات المنشورة، الإعجابات، التعليقات، وفلاتر الأنيمي المحفوظة."
                        } else {
                            "Sign in with Google to sync projects, public studio videos, likes, live comments, and custom Pencil Anime presets."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = NegmTextSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                }

                // Google Sign-In / Sign-Up Primary Button via CredentialManager (GetSignInWithGoogleOption)
                Button(
                    onClick = {
                        errorMsg = null
                        if (isSignUpMode && fullName.isNotBlank() && fullName.trim().length < 2) {
                            errorMsg = if (isArabic) "أدخل اسم منشئ لا يقل عن حرفين" else "Enter at least 2 characters for Creator Name"
                            return@Button
                        }
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                scope.launch {
                                    if (isSignUpMode) {
                                        val repo = FirestoreRepository(context)
                                        val cleanName = fullName.trim().ifBlank {
                                            FirebaseRuntime.getAuthOrNull(context)?.currentUser?.displayName ?: "NEGM Creator"
                                        }
                                        repo.ensureUserAndCreatorProfile(
                                            displayName = cleanName,
                                            preferredLanguage = if (isArabic) "ar" else "en",
                                        )
                                        if (fullName.isNotBlank() || bio.isNotBlank()) {
                                            repo.updateCreatorBio(cleanName, bio.trim())
                                        }
                                    }
                                    isLoading = false
                                    onAuthSuccess()
                                }
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMsg = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                                errorMsg = if (isArabic) {
                                    "تم إلغاء نافذة تسجيل الدخول عبر Google. حاول مرة أخرى."
                                } else {
                                    "Google Sign-In was cancelled. Tap again to continue."
                                }
                            },
                        )
                    },
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("google_sign_in_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = if (isSignUpMode) NegmElectricBlue else NegmViolet),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = if (isSignUpMode) Icons.Default.PersonAdd else Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = if (isSignUpMode) Color(0xFF04101A) else Color.White,
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = if (isSignUpMode) {
                                if (isArabic) "إنشاء حساب منشئ عبر Google" else "Create Account with Google"
                            } else {
                                if (isArabic) "تسجيل الدخول عبر Google" else "Sign in with Google"
                            },
                            color = if (isSignUpMode) Color(0xFF04101A) else Color.White,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f))
                    Text(
                        text = if (isArabic) "  أو الاستوديو السريع  " else "  OR QUICK ACCESS  ",
                        style = MaterialTheme.typography.labelSmall,
                        color = NegmTextSecondary,
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onEnterLocalStudio,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("local_studio_button"),
                ) {
                    Icon(
                        imageVector = if (isFirebaseReady) Icons.Default.AutoAwesome else Icons.Default.OfflineBolt,
                        contentDescription = null,
                        tint = NegmTextSecondary,
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = if (isArabic) "الدخول كزائر (الاستوديو المحلي)" else "Continue as Guest (Local Studio)",
                        color = NegmTextSecondary,
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Default.CloudDone, contentDescription = null, tint = NegmEmerald, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (isArabic) {
                            "تسجيل Google يحفظ مشاريعك وإعجاباتك وتعليقاتك وإعدادات القلم الرصاص في Firestore."
                        } else {
                            "Google Sign-In unlocks real-time Firestore cloud sync, likes, comments & sketch presets."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = NegmTextSecondary,
                    )
                }

                if (!errorMsg.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
