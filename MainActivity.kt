package com.focusstudy.hub

import android.Manifest
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        val uris = if (result.resultCode == RESULT_OK && data?.data != null) {
            arrayOf(data.data!!)
        } else null
        filePathCallback?.onReceiveValue(uris)
        filePathCallback = null
    }

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val prefs = AppPreferences(this)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF62E6C5), secondary = Color(0xFF7EA7FF), background = Color(0xFF0A1020), surface = Color(0xFF141E32), onSurface = Color(0xFFF3F6FC), surfaceVariant = Color(0xFF1B2942), onSurfaceVariant = Color(0xFF9AAAC2))) {
                    FocusStudyApp(
                        prefs = prefs,
                        onOpenFileChooser = { intent, callback ->
                            filePathCallback?.onReceiveValue(null)
                            filePathCallback = callback
                            fileChooserLauncher.launch(intent)
                        }
                    )
                }
        }
    }
}

@Composable
fun FocusStudyApp(
    prefs: AppPreferences,
    onOpenFileChooser: (Intent, ValueCallback<Array<Uri>>) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(2) }

    Scaffold(
        containerColor = Color(0xFF0A1020),
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF141E32)) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.AutoStories, contentDescription = null) },
                    label = { Text("NotebookLM") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Psychology, contentDescription = null) },
                    label = { Text("Astra AI") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Timer, contentDescription = null) },
                    label = { Text("Focus") }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTab) {
                0 -> NotebookLMScreen()
                1 -> WebHubView(
                    url = "https://astra-ai.co/ar-EG/",
                    onOpenFileChooser = onOpenFileChooser
                )
                2 -> FocusBlockerScreen(prefs = prefs)
            }
        }
    }
}

@Composable
fun NotebookLMScreen() {
    val context = LocalContext.current
    var useEmbedded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    val url = Uri.parse("https://notebooklm.google.com/")
                    CustomTabsIntent.Builder().build().launchUrl(context, url)
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Open in Chrome (Recommended)")
            }
            OutlinedButton(onClick = { useEmbedded = !useEmbedded }) {
                Text(if (useEmbedded) "Hide browser" else "Open inside app")
            }
        }

        if (useEmbedded) {
            WebHubView(url = "https://notebooklm.google.com/")
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Open NotebookLM in Chrome for the best Google sign-in experience.",
                    modifier = Modifier.padding(24.dp)
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebHubView(
    url: String,
    onOpenFileChooser: ((Intent, ValueCallback<Array<Uri>>) -> Unit)? = null
) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                webViewClient = WebViewClient()
                webChromeClient = object : WebChromeClient() {
                    override fun onShowFileChooser(
                        webView: WebView?,
                        filePathCallback: ValueCallback<Array<Uri>>?,
                        fileChooserParams: FileChooserParams?
                    ): Boolean {
                        if (onOpenFileChooser != null && filePathCallback != null) {
                            val intent = fileChooserParams?.createIntent()
                                ?: Intent(Intent.ACTION_GET_CONTENT).apply { type = "*/*" }
                            onOpenFileChooser(intent, filePathCallback)
                            return true
                        }
                        return false
                    }
                }
                loadUrl(url)
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
fun FocusBlockerScreen(prefs: AppPreferences) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val blocked by prefs.blockedPackages.collectAsState(initial = emptySet())
    val completedSubjects by prefs.completedSubjects.collectAsState(initial = emptySet())
    val sessionEndMillis by prefs.sessionEndMillis.collectAsState(initial = 0L)

    var customMinutes by remember { mutableStateOf("45") }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showAppPicker by remember { mutableStateOf(false) }

    LaunchedEffect(sessionEndMillis) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val remainingSec = ((sessionEndMillis - nowMillis) / 1000L).coerceAtLeast(0L)
    val isActive = remainingSec > 0L

    val hasUsage = remember(showAppPicker, nowMillis) { hasUsageStatsPermission(context) }
    val hasOverlay = remember(showAppPicker, nowMillis) { Settings.canDrawOverlays(context) }

    val installedApps = remember {
        val pm = context.packageManager
        pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != context.packageName }
            .map { it.packageName to pm.getApplicationLabel(it).toString() }
            .sortedBy { it.second }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A1020))
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 22.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("YOUR PRODUCTIVITY SPACE", color = Color(0xFF62E6C5), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text("FocusStudy Hub", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Build better study habits, one session at a time.", color = Color(0xFF9AAAC2), style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (!hasUsage || !hasOverlay) {
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF392435))) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Enable the required permissions to activate app blocking:", fontWeight = FontWeight.Bold)
                        if (!hasUsage) {
                            Button(onClick = {
                                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                            }) {
                                Text("1. Allow usage access")
                            }
                        }
                        if (!hasOverlay) {
                            Button(onClick = {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            }) {
                                Text("2. Allow display over other apps")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF141E32))) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isActive) {
                        val m = remainingSec / 60
                        val s = remainingSec % 60
                        Text("Focus session active", fontWeight = FontWeight.Bold)
                        Text(
                            String.format("%02d:%02d", m, s),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = {
                                context.startService(
                                    Intent(context, StudyFocusService::class.java).apply {
                                        action = StudyFocusService.ACTION_STOP
                                    }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("End session")
                        }
                    } else {
                        Text("Choose focus duration (minutes)", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(25, 45, 60, 90, 120).forEach { mins ->
                                OutlinedButton(
                                    onClick = { customMinutes = mins.toString() },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("$mins")
                                }
                            }
                        }
                        OutlinedTextField(
                            value = customMinutes,
                            onValueChange = { customMinutes = it.filter { c -> c.isDigit() } },
                            label = { Text("Minutes") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val mins = customMinutes.toIntOrNull() ?: 25
                                val intent = Intent(context, StudyFocusService::class.java).apply {
                                    action = StudyFocusService.ACTION_START
                                    putExtra(StudyFocusService.EXTRA_MINUTES, mins)
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    context.startForegroundService(intent)
                                } else {
                                    context.startService(intent)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Start focus session and block apps (${blocked.size})")
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { showAppPicker = !showAppPicker },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (showAppPicker) "Hide app list" else "Choose blocked apps (${blocked.size})")
            }
        }

        if (showAppPicker) {
            items(installedApps) { (pkg, label) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = pkg in blocked,
                        onCheckedChange = { scope.launch { prefs.toggleBlockedPackage(pkg) } }
                    )
                    Text(label, modifier = Modifier.weight(1f))
                }
            }
        }

        item {
            Text(
                "First Secondary · Term 1",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        items(AppPreferences.DEFAULT_SUBJECTS) { subject ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = subject in completedSubjects,
                    onCheckedChange = { scope.launch { prefs.toggleSubject(subject) } }
                )
                Text(subject, modifier = Modifier.weight(1f))
            }
        }
    }
}

private fun hasUsageStatsPermission(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
    }
    return mode == AppOpsManager.MODE_ALLOWED
}
