package com.focusstudyhub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val Ink = Color(0xFF101827)
private val Mint = Color(0xFF2DD4BF)
private val Panel = Color(0xFF1B293B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FocusStudyApp() }
    }
}

@Composable
fun FocusStudyApp() {
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf(SupabaseApi.readSession()) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    val colors = darkColorScheme(primary = Mint, onPrimary = Ink, background = Ink, surface = Panel,
        onBackground = Color.White, onSurface = Color.White, secondary = Color(0xFF8BBAFF))

    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(Modifier.fillMaxSize(), color = Ink) {
                if (session == null) {
                    AuthScreen(email, { email = it }, password, { password = it }, busy, message,
                        onLogin = {
                            busy = true
                            scope.launch {
                                val result = SupabaseApi.signIn(email.trim(), password)
                                session = result.first; message = result.second; busy = false
                            }
                        },
                        onSignup = {
                            busy = true
                            scope.launch {
                                val result = SupabaseApi.signUp(email.trim(), password)
                                session = result.first; message = result.second; busy = false
                            }
                        })
                } else {
                    Column(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("FocusStudy Hub", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("خطتك للمذاكرة والامتحانات", color = Mint, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { scope.launch { SupabaseApi.signOut(session); session = null } }) {
                                Text("تسجيل خروج")
                            }
                        }
                        NavigationBar(containerColor = Panel) {
                            val labels = listOf("الرئيسية", "الخطة", "امتحان", "أدوات")
                            val icons = listOf(Icons.Default.Home, Icons.Default.CalendarMonth, Icons.Default.Quiz, Icons.Default.AutoAwesome)
                            labels.forEachIndexed { i, label ->
                                NavigationBarItem(selected = selectedTab == i, onClick = { selectedTab = i },
                                    icon = { Icon(icons[i], contentDescription = null) }, label = { Text(label) })
                            }
                        }
                        when (selectedTab) {
                            0 -> HomeTab(session!!, message) { target, current, date, hours ->
                                scope.launch {
                                    message = SupabaseApi.saveGoal(session!!, target, current, date, hours * 60)
                                }
                            }
                            1 -> PlanTab()
                            2 -> ExamTab()
                            else -> ToolsTab()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthScreen(email: String, onEmail: (String) -> Unit, password: String, onPassword: (String) -> Unit,
                       busy: Boolean, message: String, onLogin: () -> Unit, onSignup: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center) {
        Text("FOCUS STUDY", color = Mint, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text("ذاكر بذكاء. خطط لهدفك.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("سجّل دخولك لحفظ خطتك وتقدمك.", color = Color.LightGray)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(email, onEmail, Modifier.fillMaxWidth(), label = { Text("البريد الإلكتروني") }, singleLine = true)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(password, onPassword, Modifier.fillMaxWidth(), label = { Text("كلمة المرور") }, singleLine = true)
        Spacer(Modifier.height(18.dp))
        Button(onClick = onLogin, enabled = !busy && email.isNotBlank() && password.length >= 6,
            modifier = Modifier.fillMaxWidth()) { Text(if (busy) "جارٍ الاتصال..." else "تسجيل الدخول") }
        OutlinedButton(onClick = onSignup, enabled = !busy && email.isNotBlank() && password.length >= 6,
            modifier = Modifier.fillMaxWidth()) { Text("إنشاء حساب جديد") }
        if (message.isNotBlank()) Text(message, color = Mint, modifier = Modifier.padding(top = 12.dp))
        Text("كلمة المرور يجب ألا تقل عن 6 أحرف.", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun HomeTab(session: UserSession, message: String, onSave: (Double, Double?, String, Int) -> Unit) {
    var target by remember { mutableStateOf("95") }
    var current by remember { mutableStateOf("70") }
    var date by remember { mutableStateOf(LocalDate.now().plusDays(30).toString()) }
    var hours by remember { mutableStateOf("3") }
    val days = runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(date)).coerceAtLeast(0) }.getOrDefault(0)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Text("أهلاً بك", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(session.email, color = Color.LightGray)
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("الأيام المتبقية", days.toString(), Modifier.weight(1f))
            StatCard("هدفك", target + "%", Modifier.weight(1f))
        }
        Spacer(Modifier.height(18.dp))
        SectionCard("حدد هدفك الدراسي") {
            Field("النسبة اللي عايز تحققها %", target) { target = it }
            Field("مستواك الحالي التقريبي %", current) { current = it }
            Field("تاريخ أول امتحان (YYYY-MM-DD)", date) { date = it }
            Field("ساعات المذاكرة يوميًا", hours) { hours = it }
            Button(onClick = {
                val t = target.toDoubleOrNull()
                val c = current.toDoubleOrNull()
                val h = hours.toIntOrNull()
                if (t != null && t in 1.0..100.0 && (c == null || c in 0.0..100.0) && h != null && h in 1..12 &&
                    runCatching { LocalDate.parse(date) }.isSuccess) onSave(t, c, date, h)
            }, modifier = Modifier.fillMaxWidth()) { Text("حفظ الهدف وبناء الخطة") }
            if (message.isNotBlank()) Text(message, color = Mint)
        }
        Spacer(Modifier.height(12.dp))
        Text("الخطة هتتوزع حسب الوقت المتبقي ومستواك في كل مادة. هنفصل وقت الفهم عن الحل والمراجعة.", color = Color.LightGray)
    }
}

@Composable
private fun PlanTab() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Text("خطة الاستعداد", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        listOf("فهم درس جديد", "حل أسئلة على الدرس", "مراجعة متباعدة وفلاش كارد", "اختبار قصير وتحليل الأخطاء").forEachIndexed { i, task ->
            SectionCard("المهمة " + (i + 1)) {
                Text(task)
                Text("المدة المقترحة: 30 دقيقة", color = Mint)
            }
            Spacer(Modifier.height(8.dp))
        }
        Text("الجدول التفصيلي سيُبنى بعد تحميل وحدات ومواد المنهج الرسمية.", color = Color.LightGray)
    }
}

@Composable
private fun ExamTab() {
    var answer by remember { mutableIntStateOf(-1) }
    var submitted by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Text("تدريب على نمط الوزارة", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("أسئلة تدريبية أصلية وليست ورقة امتحان رسمية.", color = Color.LightGray)
        Spacer(Modifier.height(16.dp))
        SectionCard("مثال تدريبي — مهارات التخطيط") {
            Text("عند وضع هدف دراسي قابل للقياس، ما العنصر الذي يساعدك على متابعة التقدم؟")
            listOf("تحديد نسبة مستهدفة وموعد نهائي", "المذاكرة دون جدول", "تجاهل نتائج الاختبارات", "تغيير الهدف يوميًا").forEachIndexed { i, s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = answer == i, onClick = { answer = i; submitted = false })
                    Text(s)
                }
            }
            Button(onClick = { submitted = true }, enabled = answer >= 0, modifier = Modifier.fillMaxWidth()) { Text("تصحيح الإجابة") }
            if (submitted) Text(if (answer == 0) "إجابة صحيحة." else "الإجابة الصحيحة: تحديد نسبة مستهدفة وموعد نهائي.", color = Mint)
        }
        Text("سيتم إنشاء اختبارات كل مادة من بنك أسئلة المنهج بعد استيراد المحتوى والتحقق منه.", color = Color.LightGray)
    }
}

@Composable
private fun ToolsTab() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Text("أدوات المذاكرة", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        listOf(
            "شرح الدرس بالذكاء الاصطناعي — تبسيط وأمثلة وأسئلة متابعة",
            "Flashcards — بطاقات سؤال وإجابة ومراجعة متباعدة",
            "Mind maps — خرائط مفاهيم مترابطة",
            "فيديو شرح — تحويل الدرس لسيناريو مرئي"
        ).forEach { item ->
            SectionCard(item) { Text("جاهز للربط بمحتوى المنهج ومزود الذكاء الاصطناعي.") }
            Spacer(Modifier.height(10.dp))
        }
        Text("التوليد الفعلي بالـAI يحتاج مزودًا ومفتاح API. لم أضع مفتاحًا سريًا داخل التطبيق.", color = Color.LightGray)
    }
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = Color.LightGray)
            Text(value, style = MaterialTheme.typography.headlineMedium, color = Mint, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun Field(label: String, value: String, onValue: (String) -> Unit) {
    OutlinedTextField(value, onValue, Modifier.fillMaxWidth().padding(bottom = 8.dp),
        label = { Text(label) }, singleLine = true)
}
