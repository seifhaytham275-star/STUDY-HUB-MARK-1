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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val prefs = AppPreferences(this)

        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme()) {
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
}

@Composable
fun FocusStudyApp(
    prefs: AppPreferences,
    onOpenFileChooser: (Intent, ValueCallback<Array<Uri>>) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(2) }

    Scaffold(
        bottomBar = {
            NavigationBar {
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
                    label = { Text("التركيز والحجب") }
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
                Text("فتح في Chrome (مستحسن)")
            }
            OutlinedButton(onClick = { useEmbedded = !useEmbedded }) {
                Text(if (useEmbedded) "إخفاء المتصفح" else "فتح داخلي")
            }
        }

        if (useEmbedded) {
            WebHubView(url = "https://notebooklm.google.com/")
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "استخدم زر الفتح في Chrome حتى يعمل تسجيل دخول Google بسلاسة بدون قيود.",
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
                settings.allowFileAccess = true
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
        while (sessionEndMillis > System.currentTimeMillis()) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
        nowMillis = System.currentTimeMillis()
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "FocusStudy Hub",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (!hasUsage || !hasOverlay) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("فعّل الأذونات المطلوبة عشان الحجب يشتغل:", fontWeight = FontWeight.Bold)
                        if (!hasUsage) {
                            Button(onClick = {
                                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                            }) {
                                Text("1. السماح بمعرفة التطبيق المفتوح")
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
                                Text("2. السماح بالعرض فوق التطبيقات")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isActive) {
                        val m = remainingSec / 60
                        val s = remainingSec % 60
                        Text("جلسة المذاكرة شغالة", fontWeight = FontWeight.Bold)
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
                            Text("إيقاف الجلسة")
                        }
                    } else {
                        Text("حدد مدة المذاكرة (بالدقائق)", fontWeight = FontWeight.Bold)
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
                            label = { Text("عدد الدقائق") },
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
                            Text("ابدأ المذاكرة واحجب التطبيقات (${blocked.size})")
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
                Text(if (showAppPicker) "إخفاء قائمة التطبيقات" else "اختيار التطبيقات المحجوبة (${blocked.size})")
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
                "مواد الصف الأول الثانوي (الترم الأول)",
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
