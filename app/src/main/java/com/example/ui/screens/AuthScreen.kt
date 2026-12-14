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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.core.FirebaseRuntime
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
                .padding(24.dp),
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

            Spacer(Modifier.height(16.dp))
            NegmBrandLogo(size = 64.dp, showWordmark = false)
            Spacer(Modifier.height(16.dp))
            Text(
                text = "NEGM AI STUDIO",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (isArabic) "أبدع بلا حدود • منصة صناعة الفيديو بالذكاء الاصطناعي"
                else "Create Beyond Imagination • AI Video & Pencil Anime Studio",
                style = MaterialTheme.typography.bodyLarge,
                color = NegmElectricBlue,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(28.dp))

            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
            ) {
                StatusPill(
                    text = if (isFirebaseReady) {
                        if (isArabic) "Firebase متصل • Google Sign-In جاهز" else "Firebase Ready • Google Sign-In"
                    } else {
                        if (isArabic) "وضع البناء المستقل (بدون google-services.json)" else "Standalone Build (No google-services.json)"
                    },
                    color = if (isFirebaseReady) NegmEmerald else NegmAmber,
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = if (isArabic) "تسجيل الدخول والمزامنة السحابية" else "Creator Sign-In & Cloud Sync",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isArabic) {
                        "سجّل الدخول بحساب Google لحفظ مشاريعك ومشاركة الفيديوهات العامة، أو استخدم استوديو الجهاز المحلي عند البناء بدون Firebase."
                    } else {
                        "Sign in with Google to sync projects, publish public videos, and run Gemini AI Logic, or launch Local Studio when running offline."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = NegmTextSecondary,
                )

                Spacer(Modifier.height(20.dp))

                if (isFirebaseReady) {
                    Button(
                        onClick = {
                            errorMsg = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMsg = msg
                                },
                                scope = scope,
                                onAuthCancelled = { isLoading = false },
                            )
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = NegmViolet),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Default.AccountCircle, contentDescription = null)
                            Spacer(Modifier.size(8.dp))
                            Text(if (isArabic) "تسجيل الدخول عبر Google" else "Sign in with Google")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (!isFirebaseReady) {
                    OutlinedButton(
                        onClick = onEnterLocalStudio,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("local_studio_button"),
                    ) {
                        Icon(Icons.Default.OfflineBolt, contentDescription = null, tint = NegmElectricBlue)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = if (isArabic) "تشغيل الاستوديو المحلي (بدون Firebase)" else "Launch Local Studio Mode",
                            color = NegmElectricBlue,
                        )
                    }
                } else {
                    TextButton(
                        onClick = onEnterLocalStudio,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preview_local_studio_button"),
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NegmTextSecondary)
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = if (isArabic) "تجربة الاستوديو محلياً دون مزامنة" else "Use Local On-Device Mode",
                            color = NegmTextSecondary,
                        )
                    }
                }

                if (!errorMsg.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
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
