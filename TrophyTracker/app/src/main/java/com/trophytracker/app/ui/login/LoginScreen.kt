package com.trophytracker.app.ui.login

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.trophytracker.app.R
import com.trophytracker.app.data.psn.PsnAuth
import com.trophytracker.app.ui.LoginState

@Composable
fun LoginScreen(
    state: LoginState,
    onSignInWithBrowser: () -> Unit,
    onNpsso: (String) -> Unit,
    onDemo: () -> Unit,
    onCancel: (() -> Unit)?,
) {
    val context = LocalContext.current
    var showToken by rememberSaveable { mutableStateOf(false) }
    var token by rememberSaveable { mutableStateOf("") }
    val working = state == LoginState.Working

    if (onCancel != null) BackHandler(onBack = onCancel)

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (onCancel != null) {
            Row(Modifier.fillMaxWidth()) {
                IconButton(onClick = onCancel) { Icon(Icons.Outlined.Close, contentDescription = "Close") }
            }
        } else {
            Spacer(Modifier.height(40.dp))
        }
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(132.dp))
        Text("Trophy Tracker", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "Your PlayStation trophies, current game and stats at a glance.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))

        Button(onClick = onSignInWithBrowser, enabled = !working, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Sign in with PlayStation")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { showToken = !showToken }, enabled = !working, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Use an NPSSO token instead")
        }

        if (showToken) {
            Spacer(Modifier.height(16.dp))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("If in-app sign-in doesn't work for you:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Step(1, "Sign in at playstation.com in your phone's browser.")
                Step(2, "In the same browser, open ca.account.sony.com/api/v1/ssocookie.")
                Step(3, "Copy the 64-character npsso value and paste it below.")
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PsnAuth.SSO_COOKIE_URL))) }
                }) {
                    Text("Open the ssocookie page")
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("NPSSO token") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { onNpsso(token) }, enabled = !working && token.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                    Text("Continue")
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        if (working) {
            CircularProgressIndicator(Modifier.size(28.dp))
            Text("Signing in…", style = MaterialTheme.typography.bodySmall)
        }
        if (state is LoginState.Error) {
            Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }

        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onDemo, enabled = !working) { Text("Explore with demo data") }

        Spacer(Modifier.height(24.dp))
        Text(
            "Not affiliated with Sony Interactive Entertainment. Trophy Tracker reads your data with the same " +
                "unofficial API the PlayStation App uses. Your sign-in is stored encrypted on this phone and is " +
                "only ever sent to Sony.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row {
        Text("$n.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Sony's own sign-in page in a WebView. When sign-in completes Sony redirects to the PlayStation App's
 * redirect URI with an authorization code; we catch that redirect instead of letting it load.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebSignInScreen(onCode: (String) -> Unit, onError: (String) -> Unit, onCancel: () -> Unit) {
    var loading by remember { mutableStateOf(true) }
    var handled by remember { mutableStateOf(false) }
    BackHandler(onBack = onCancel)

    fun handle(url: String): Boolean {
        if (!PsnAuth.isRedirect(url)) return false
        if (!handled) {
            handled = true
            val code = PsnAuth.extractCode(url)
            if (code != null) onCode(code) else onError("PlayStation didn't return a sign-in code. Please try again.")
        }
        return true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sign in to PlayStation") },
                navigationIcon = { IconButton(onClick = onCancel) { Icon(Icons.Outlined.Close, contentDescription = "Cancel") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        // Some sign-in pages refuse embedded browsers that announce themselves as such.
                        settings.userAgentString = settings.userAgentString.replace("; wv", "")
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                                handle(request.url.toString())

                            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                loading = true
                                if (handle(url)) view.stopLoading()
                            }

                            override fun onPageFinished(view: WebView, url: String) {
                                loading = false
                            }

                            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                handle(request.url.toString())
                            }
                        }
                        loadUrl(PsnAuth.authorizeUrl())
                    }
                },
                onRelease = { it.destroy() },
            )
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
        }
    }
}
