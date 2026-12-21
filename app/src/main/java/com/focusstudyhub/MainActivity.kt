package com.focusstudyhub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalUriHandler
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


private data class LessonItem(val name: String, val unit: String)
private data class SubjectItem(val name: String, val book: String, val lessons: List<LessonItem> = emptyList())

private val curriculumIndex = listOf(
    SubjectItem("الرياضيات", "المعاصر", listOf(
        LessonItem("المعادلات التربيعية", "الجبر"),
        LessonItem("العلاقات بين جذري المعادلة", "الجبر"),
        LessonItem("الدوال المثلثية والمدى والقيم القصوى", "حساب المثلثات"),
        LessonItem("المماس والقاطع", "الهندسة")
    )),
    SubjectItem("العلوم المتكاملة", "المعاصر"),
    SubjectItem("اللغة الإنجليزية", "الامتحان", listOf(LessonItem("Egypt’s Heritage", "الوحدة الدراسية"))),
    SubjectItem("اللغة العربية", "الامتحان"),
    SubjectItem("التاريخ", "الامتحان"),
    SubjectItem("الفلسفة والمنطق", "الامتحان"),
    SubjectItem("البرمجة والذكاء الاصطناعي", "الامتحان"),
    SubjectItem("اللغة الألمانية", "الامتحان"),
    SubjectItem("اللغة الفرنسية", "الامتحان"),
    SubjectItem("اللغة الإيطالية", "الامتحان"),
    SubjectItem("اللغة الإسبانية", "الامتحان"),
    SubjectItem("التربية الدينية", "الامتحان")
)

@Composable
private fun ExamTab() = StudyFlow(initialTool = "امتحان")

@Composable
private fun ToolsTab() = StudyFlow(initialTool = null)

@Composable
private fun StudyFlow(initialTool: String?) {
    var tool by remember(initialTool) { mutableStateOf(initialTool) }
    var subject by remember { mutableStateOf<SubjectItem?>(null) }
    var lesson by remember { mutableStateOf<LessonItem?>(null) }
    val uriHandler = LocalUriHandler.current

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        when {
            lesson != null -> {
                TextButton(onClick = { lesson = null }) {
                    Icon(Icons.Default.ArrowForward, contentDescription = null)
                    Text("رجوع للدروس")
                }
                Text(subject?.name.orEmpty(), color = Mint)
                Text(lesson!!.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("الوحدة: ${lesson!!.unit}", color = Color.LightGray)
                Spacer(Modifier.height(14.dp))
                Text("اختار الأداة لهذا الدرس:")
                listOf("Mind Map", "امتحان تدريبي", "Flashcards", "شرح الدرس", "فيديو شرح").forEach { item ->
                    StudyActionCard(item, "استخدام الأداة مع المادة والدرس المحددين") { tool = item }
                    Spacer(Modifier.height(8.dp))
                }
                SectionCard("تحديد الأداة") {
                    Text("الأداة: ${tool ?: "لم يتم الاختيار"}", color = Mint)
                    Text("المادة: ${subject?.name}")
                    Text("الدرس: ${lesson!!.name}")
                    Text("المادة والدرس أصبحا محددين داخل مسار الأداة. التوليد الفعلي بالذكاء الاصطناعي يحتاج ربط مزود AI؛ لن نعرض محتوى وهميًا على أنه مولّد.", color = Color.LightGray)
                }
            }
            subject != null -> {
                TextButton(onClick = { subject = null }) {
                    Icon(Icons.Default.ArrowForward, contentDescription = null)
                    Text("رجوع للمواد")
                }
                Text(subject!!.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("المرجع الدراسي: ${subject!!.book}", color = Mint)
                Spacer(Modifier.height(12.dp))
                if (subject!!.lessons.isEmpty()) {
                    SectionCard("الدروس لم تُستورد بعد") {
                        Text("المادة موجودة في الفهرس، لكن قائمة الدروس لم تُراجع وتُضاف بعد. لن نعرض أسماء دروس غير مؤكدة.", color = Color.LightGray)
                    }
                } else {
                    Text("اختار الدرس:")
                    subject!!.lessons.forEach { item ->
                        StudyActionCard(item.name, item.unit) { lesson = item }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
            tool == null -> {
                Text("أدوات المذاكرة", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("اختار الأداة، وبعدها المادة والدرس.", color = Color.LightGray)
                Spacer(Modifier.height(12.dp))
                listOf("Mind Map", "Flashcards", "شرح الدرس", "فيديو شرح").forEach { item ->
                    StudyActionCard(item, "اختيار المادة والدرس قبل الاستخدام") { tool = item }
                    Spacer(Modifier.height(8.dp))
                }
            }
            else -> {
                TextButton(onClick = { tool = null }) {
                    Icon(Icons.Default.ArrowForward, contentDescription = null)
                    Text("رجوع للأدوات")
                }
                Text("اختار المادة", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("الأداة المختارة: $tool", color = Mint)
                Spacer(Modifier.height(12.dp))
                curriculumIndex.forEach { item ->
                    val lessonCount = if (item.lessons.isEmpty()) "الدروس قيد الإضافة" else "${item.lessons.size} دروس متاحة"
                    StudyActionCard(item.name, "المرجع: ${item.book} • $lessonCount") { subject = item }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        SectionCard("مصدر المنهج الرسمي") {
            Text("مكتبة وزارة التربية والتعليم للكتب الدراسية.")
            TextButton(onClick = { uriHandler.openUri("https://studentbooks.moe.gov.eg/Books") }) {
                Text("فتح مكتبة كتب الوزارة")
            }
        }
    }
}

@Composable
private fun StudyActionCard(title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = Mint)
        }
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
