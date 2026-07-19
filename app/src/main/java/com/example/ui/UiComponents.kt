package com.example.ui

import android.content.Intent
import android.net.Uri
import android.util.Log
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.launch
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.*
import com.example.ui.theme.*
import com.example.ui.theme.CardBackground
import com.example.ui.theme.CardBorder
import com.example.ui.theme.TextColorDark
import com.example.ui.theme.TextMutedDark
import com.example.ui.theme.DisabledColor
import com.example.ui.theme.ErrorColor
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

fun parseMathTheoryQuestion(questionText: String): List<Pair<String, Int>> {
    var text = questionText
        .replace(" (Theory):", ":")
        .replace(" (Theory) :", ":")
        .replace(" (Theory)", "")
        .replace("(Theory)", "")
        .trim()

    val result = mutableListOf<Pair<String, Int>>()
    
    val questionPrefixRegex = Regex("^(Question \\d+)(:)?\\s*")
    val match = questionPrefixRegex.find(text)
    if (match != null) {
        val qNum = match.groupValues[1]
        result.add(Pair(qNum, 0))
        text = text.substring(match.range.last + 1).trim()
    }

    val markerRegex = Regex("(\\([a-e]\\)|\\((?:i{1,3}|iv|v)\\))")
    val matches = markerRegex.findAll(text).toList()

    if (matches.isEmpty()) {
        if (text.isNotEmpty()) {
            result.add(Pair(text, 1))
        }
        return result
    }

    val firstMatchStart = matches[0].range.start
    if (firstMatchStart > 0) {
        val preamble = text.substring(0, firstMatchStart).trim()
        if (preamble.isNotEmpty()) {
            result.add(Pair(preamble, 1))
        }
    }

    for (index in matches.indices) {
        val currentMatch = matches[index]
        val marker = currentMatch.value
        val start = currentMatch.range.start
        val end = if (index < matches.size - 1) {
            matches[index + 1].range.start
        } else {
            text.length
        }
        
        val content = text.substring(start, end).trim()
        val indent = if (marker.startsWith("(i") || marker == "(iv)" || marker == "(v)") {
            2
        } else {
            1
        }
        
        if (content.isNotEmpty()) {
            result.add(Pair(content, indent))
        }
    }
    
    return result
}

fun parseGeneralTheoryQuestion(questionText: String, sequentialIndex: Int = -1, isMathematics: Boolean = false): List<Pair<String, Int>> {
    var text = questionText
        .replace(" (Theory):", ":")
        .replace(" (Theory) :", ":")
        .replace(" (Theory)", "")
        .replace("(Theory)", "")
        .trim()

    val result = mutableListOf<Pair<String, Int>>()
    
    val questionPrefixRegex = Regex("^(Question \\d+(?:\\s*\\[.*?\\])?)(:)?\\s*")
    val match = questionPrefixRegex.find(text)
    if (match != null) {
        var qNum = match.groupValues[1]
        if (sequentialIndex >= 0) {
            if (isMathematics) {
                qNum = "Question ${sequentialIndex + 1}"
            } else {
                val isCompulsory = qNum.contains("COMPULSORY", ignoreCase = true) || sequentialIndex == 0
                qNum = if (isCompulsory) {
                    if (qNum.contains("PRACTICAL", ignoreCase = true)) {
                        "Question ${sequentialIndex + 1} [COMPULSORY PRACTICAL]"
                    } else {
                        "Question ${sequentialIndex + 1} [COMPULSORY]"
                    }
                } else {
                    "Question ${sequentialIndex + 1}"
                }
            }
        }
        result.add(Pair(qNum, 0))
        text = text.substring(match.range.last + 1).trim()
    } else {
        if (sequentialIndex >= 0) {
            val qNum = if (sequentialIndex == 0) {
                if (isMathematics) "Question 1" else "Question 1 [COMPULSORY]"
            } else {
                "Question ${sequentialIndex + 1}"
            }
            result.add(Pair(qNum, 0))
        }
    }

    val markerRegex = Regex("(\\([a-g]\\)|\\((?:i{1,3}|iv|v)\\))")
    val matches = markerRegex.findAll(text).toList()

    if (matches.isEmpty()) {
        if (text.isNotEmpty()) {
            result.add(Pair(text, 1))
        }
        return result
    }

    val firstMatchStart = matches[0].range.start
    if (firstMatchStart > 0) {
        val preamble = text.substring(0, firstMatchStart).trim()
        if (preamble.isNotEmpty()) {
            result.add(Pair(preamble, 1))
        }
    }

    for (index in matches.indices) {
        val currentMatch = matches[index]
        val marker = currentMatch.value
        val start = currentMatch.range.start
        val end = if (index < matches.size - 1) {
            matches[index + 1].range.start
        } else {
            text.length
        }
        
        val content = text.substring(start, end).trim()
        val indent = if (marker.startsWith("(i") || marker == "(iv)" || marker == "(v)") {
            2
        } else {
            1
        }
        
        if (content.isNotEmpty()) {
            result.add(Pair(content, indent))
        }
    }
    
    return result
}

// ==========================================
// ONBOARDING SCREEN
// ==========================================
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val slides = listOf(
        OnboardingSlide(
            title = "Learn Wisely",
            description = "Master core West African BECE subjects with detailed curriculum-aware study summaries and interactive smart flashcards.",
            icon = Icons.Default.MenuBook,
            accent = PrimaryColor
        ),
        OnboardingSlide(
            title = "Practice with Realism",
            description = "Simulate real exam pressures under timed BECE mock sessions with randomized objective and theory question banks.",
            icon = Icons.Default.Timer,
            accent = SecondaryColor
        ),
        OnboardingSlide(
            title = "Succeed with Intelligence",
            description = "Get detailed theory essays graded instantly by JHS Examiner AI, showing your strengths, weaknesses, corrections, and model answers.",
            icon = Icons.Default.AutoAwesome,
            accent = TertiaryColor
        )
    )

    var currentSlide by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header Info
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Eself Pro",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Pass with Confidence. Learn with Intelligence.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center
                )
            }

            // Central Animated Slide View
            AnimatedContent(
                targetState = slides[currentSlide],
                transitionSpec = {
                    fadeIn(animationSpec = tween(400)) togetherWith fadeOut(animationSpec = tween(400))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                label = "SlideAnimation"
            ) { slide ->
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .background(slide.accent.copy(alpha = 0.15f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = slide.icon,
                            contentDescription = null,
                            tint = slide.accent,
                            modifier = Modifier.size(64.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(32.dp))

                    Text(
                        text = slide.title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = slide.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        lineHeight = 22.sp
                    )
                }
            }

            // Bottom Indicators and Navigation
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Dot indicators
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    slides.forEachIndexed { index, _ ->
                        Box(
                            modifier = Modifier
                                .padding(4.dp)
                                .size(if (index == currentSlide) 12.dp else 8.dp)
                                .background(
                                    color = if (index == currentSlide) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                    shape = CircleShape
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                Button(
                    onClick = {
                        if (currentSlide < slides.lastIndex) {
                            currentSlide++
                        } else {
                            onFinish()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("onboarding_next_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = slides[currentSlide].accent
                    )
                ) {
                    Text(
                        text = if (currentSlide == slides.lastIndex) "Get Started" else "Next",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }
    }
}

data class OnboardingSlide(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val accent: Color
)


// ==========================================
// REGISTRATION / LOGIN SCREEN
// ==========================================
@Composable
fun AuthScreen(onAuthSuccess: (String, String, Int, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var school by remember { mutableStateOf("") }
    var jhsLevel by remember { mutableStateOf(3) }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    var isError by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Logo & Title
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(72.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Join Eself Pro",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Configure your profile to start exam prep",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )

                Spacer(modifier = Modifier.height(32.dp))

                // Input Fields
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; isError = false },
                    label = { Text("Full Name") },
                    leadingIcon = { Icon(Icons.Default.Person, null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_name_input"),
                    singleLine = true,
                    isError = isError && name.isBlank()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = school,
                    onValueChange = { school = it; isError = false },
                    label = { Text("School Name") },
                    leadingIcon = { Icon(Icons.Default.LocationCity, null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_school_input"),
                    singleLine = true,
                    isError = isError && school.isBlank()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // JHS Level Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("JHS level:", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                    Row {
                        listOf(1, 2, 3).forEach { level ->
                            FilterChip(
                                selected = jhsLevel == level,
                                onClick = { jhsLevel = level },
                                label = { Text("JHS $level") },
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .testTag("jhs_level_chip_$level")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it; isError = false },
                    label = { Text("MoMo Phone Number") },
                    leadingIcon = { Icon(Icons.Default.Phone, null) },
                    placeholder = { Text("e.g. 0241234567") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_phone_input"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    isError = isError && phone.isBlank()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    leadingIcon = { Icon(Icons.Default.Email, null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_email_input"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        if (name.isBlank() || school.isBlank() || phone.isBlank()) {
                            isError = true
                        } else {
                            onAuthSuccess(name, school, jhsLevel, phone, email)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("register_button")
                ) {
                    Text("Create Profile & Continue", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}


@Composable
fun PremiumGlassyBadge(scaleFactor: Float) {
    Box(
        modifier = Modifier
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        PrimaryColor.copy(alpha = 0.2f),
                        PrimaryColor.copy(alpha = 0.1f)
                    )
                ),
                shape = RoundedCornerShape(8.dp)
            )
            .border(
                width = 1.dp,
                color = PrimaryColor.copy(alpha = 0.4f),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "\u2605",
                color = PrimaryColor,
                fontSize = (10 * scaleFactor).sp
            )
            Text(
                text = "PRO",
                color = PrimaryColor,
                fontWeight = FontWeight.Bold,
                fontSize = (10 * scaleFactor).sp,
                letterSpacing = 1.sp
            )
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    student: Student,
    fontSizeMultiplier: Float,
    isAIChatTab: Boolean = false,
    chatHistoryNotEmpty: Boolean = false,
    onDownloadChat: (() -> Unit)? = null,
    onClearChat: (() -> Unit)? = null
) {
    val scaleFactor = fontSizeMultiplier
    TopAppBar(
        title = {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isAIChatTab) "AI Chat" else "Welcome, ${student.name}",
                        fontWeight = FontWeight.Bold,
                        fontSize = (18 * scaleFactor).sp,
                        color = TextColorDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (student.isPremium && !isAIChatTab) {
                        PremiumGlassyBadge(scaleFactor)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isAIChatTab) "Ask anything about your subjects" else student.school,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMutedDark,
                        fontSize = (11 * scaleFactor).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!isAIChatTab) {
                        Text("\u2022", color = TextMutedDark)
                        Text(
                            text = "JHS ${student.jhsLevel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = PrimaryColor,
                            fontSize = (11 * scaleFactor).sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        actions = {
            if (isAIChatTab) {
                if (chatHistoryNotEmpty && onDownloadChat != null) {
                    IconButton(
                        onClick = onDownloadChat,
                        modifier = Modifier.testTag("download_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Download Answers Word Document",
                            tint = PrimaryColor
                        )
                    }
                }
                if (onClearChat != null) {
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier.testTag("clear_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear Chat",
                            tint = ErrorColor
                        )
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            titleContentColor = TextColorDark,
            actionIconContentColor = TextColorDark
        ),
        modifier = Modifier.testTag("app_top_bar")
    )
}

// ==========================================
// SMART HOME DASHBOARD
// ==========================================
@Composable
fun getActiveSubjectTheme(activeCode: String): Pair<Brush, Color> {
    val gradientColors = when (activeCode) {
        "MTH" -> listOf(Color(0xFF242428), Color(0xFF2A2A2F))
        "SCI" -> listOf(Color(0xFF222226), Color(0xFF28282C))
        "ENG" -> listOf(Color(0xFF252529), Color(0xFF2B2B30))
        "SOC" -> listOf(Color(0xFF232327), Color(0xFF29292D))
        "ICT", "CMP" -> listOf(Color(0xFF242428), Color(0xFF2A2A2F))
        "FRN" -> listOf(Color(0xFF232327), Color(0xFF29292D))
        "CAD" -> listOf(Color(0xFF222226), Color(0xFF28282C))
        "RME" -> listOf(Color(0xFF252529), Color(0xFF2B2B30))
        else -> listOf(DarkSurface, CardBackground)
    }
    val accentColor = PrimaryColor
    return Pair(Brush.verticalGradient(gradientColors), accentColor)
}

@Composable
fun DashboardScreen(
    viewModel: AppViewModel,
    student: Student,
    subjects: List<Subject>,
    purchasedSubjects: List<Int>,
    onStartExam: (Int) -> Unit,
    onNavigateToNotes: () -> Unit,
    onNavigateToBot: () -> Unit,
    onNavigateToStore: () -> Unit
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var selectedSubject by remember { mutableStateOf<Subject?>(null) }
    
    if (selectedSubject == null && subjects.isNotEmpty()) {
        selectedSubject = subjects.firstOrNull()
    }

    LaunchedEffect(selectedSubject) {
        selectedSubject?.let {
            viewModel.setActivelyStudiedSubject(it.id)
        }
    }

    val scaleFactor = viewModel.fontSizeMultiplier.value
    
    // Dynamic theme engine based on user's most active subject of the day
    val activeSubId = viewModel.mostStudiedSubjectId.value
    val activeSub = subjects.find { it.id == activeSubId } ?: subjects.firstOrNull()
    val activeCode = activeSub?.code ?: "MTH"
    val (themeGradient, themeAccent) = getActiveSubjectTheme(activeCode)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 32.dp, top = 16.dp)
    ) {
        // Premium Expiry Warning (if active student is premium and expiring within 2 days)
        val showExpiryWarning = student.isPremium && student.premiumExpiryTimestamp > 0L &&
                (student.premiumExpiryTimestamp - System.currentTimeMillis()) <= 2L * 24 * 60 * 60 * 1000 &&
                System.currentTimeMillis() < student.premiumExpiryTimestamp

        if (showExpiryWarning) {
            item {
                PremiumExpiryWarningCard(
                    expiryTimestamp = student.premiumExpiryTimestamp,
                    scaleFactor = scaleFactor,
                    onNavigateToStore = onNavigateToStore
                )
            }
        }
        // Premium Hero Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardBackground),
                border = BorderStroke(1.dp, PrimaryColor.copy(alpha = 0.3f))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Subtle gradient overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        PrimaryColor.copy(alpha = 0.08f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(24.dp)
                    ) {
                        Text(
                            text = "BECE Exam Mode",
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextColorDark,
                            fontWeight = FontWeight.Bold,
                            fontSize = (22 * scaleFactor).sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "WAEC standard timed objective & theory papers",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMutedDark,
                            fontSize = (13 * scaleFactor).sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        // Gold accent line
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(3.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(PrimaryColor, PrimaryColor)
                                    ),
                                    RoundedCornerShape(2.dp)
                                )
                        )
                    }
                }
            }
        }

        // Subject Selector Title
        item {
            Text(
                text = "Select Subject",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TextColorDark,
                fontSize = (18 * scaleFactor).sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // Dropdown Selector UI
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subject_dropdown_selector")
            ) {
                Surface(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = DarkSurfaceVariant,
                    border = BorderStroke(1.dp, PrimaryColor.copy(alpha = 0.2f)),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val selectedSub = selectedSubject
                            val (bgColor, borderColor, emoji) = if (selectedSub != null) {
                                when (selectedSub.code) {
                                    "SCI" -> Triple(CardBackground, CardBorder, "🧪")
                                    "MTH" -> Triple(CardBackground, CardBorder, "📐")
                                    "ENG" -> Triple(CardBackground, CardBorder, "📖")
                                    "SOC" -> Triple(CardBackground, CardBorder, "🌍")
                                    "ICT", "CMP" -> Triple(CardBackground, CardBorder, "💻")
                                    "RME" -> Triple(CardBackground, CardBorder, "🌟")
                                    "FRN" -> Triple(CardBackground, CardBorder, "🇫🇷")
                                    "CAD" -> Triple(CardBackground, CardBorder, "🎨")
                                    else -> Triple(CardBackground, CardBorder, "📚")
                                }
                            } else {
                                Triple(CardBackground, CardBorder, "📚")
                            }

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(bgColor, RoundedCornerShape(10.dp))
                                    .border(1.dp, borderColor, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(emoji, fontSize = 18.sp)
                            }

                            Text(
                                text = selectedSub?.name ?: "Choose Subject",
                                fontWeight = FontWeight.SemiBold,
                                color = TextColorDark,
                                fontSize = (15 * scaleFactor).sp
                            )
                        }

                        Icon(
                            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = "Toggle subjects list",
                            tint = PrimaryColor
                        )
                    }
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .background(DarkSurfaceVariant)
                        .border(1.dp, DarkSurfaceVariant, RoundedCornerShape(12.dp))
                ) {
                    subjects.forEach { subject ->
                        val (bgColor, borderColor, emoji) = when (subject.code) {
                            "SCI" -> Triple(CardBackground, CardBorder, "🧪")
                            "MTH" -> Triple(CardBackground, CardBorder, "📐")
                            "ENG" -> Triple(CardBackground, CardBorder, "📖")
                            "SOC" -> Triple(CardBackground, CardBorder, "🌍")
                            "ICT", "CMP" -> Triple(CardBackground, CardBorder, "💻")
                            "RME" -> Triple(CardBackground, CardBorder, "🌟")
                            "FRN" -> Triple(CardBackground, CardBorder, "🇫🇷")
                            "CAD" -> Triple(CardBackground, CardBorder, "🎨")
                            else -> Triple(CardBackground, CardBorder, "📚")
                        }

                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .background(bgColor, RoundedCornerShape(8.dp))
                                            .border(1.dp, borderColor, RoundedCornerShape(8.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(emoji, fontSize = 16.sp)
                                    }
                                    Text(
                                        text = subject.name,
                                        fontWeight = FontWeight.Medium,
                                        color = TextColorDark,
                                        fontSize = (14 * scaleFactor).sp
                                    )
                                }
                            },
                            onClick = {
                                selectedSubject = subject
                                expanded = false
                            },
                            modifier = Modifier.testTag("dropdown_item_${subject.code}")
                        )
                    }
                }
            }
        }

        // Selected Subject Detail Card
        selectedSubject?.let { subject ->
            val isUnlocked = student.isPremium || purchasedSubjects.contains(subject.id)
            val (bgColor, borderColor, emoji) = when (subject.code) {
                "SCI" -> Triple(CardBackground, CardBorder, "🧪")
                "MTH" -> Triple(CardBackground, CardBorder, "📐")
                "ENG" -> Triple(CardBackground, CardBorder, "📖")
                "SOC" -> Triple(CardBackground, CardBorder, "🌍")
                "ICT", "CMP" -> Triple(CardBackground, CardBorder, "💻")
                "RME" -> Triple(CardBackground, CardBorder, "🌟")
                "FRN" -> Triple(CardBackground, CardBorder, "🇫🇷")
                "CAD" -> Triple(CardBackground, CardBorder, "🎨")
                else -> Triple(CardBackground, CardBorder, "📚")
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("selected_subject_details_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    border = BorderStroke(1.dp, PrimaryColor.copy(alpha = 0.15f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .background(bgColor, RoundedCornerShape(16.dp))
                                        .border(1.dp, borderColor, RoundedCornerShape(16.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(emoji, fontSize = 28.sp)
                                }
                                Column {
                                    Text(
                                        text = subject.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextColorDark,
                                        fontSize = (18 * scaleFactor).sp
                                    )
                                    Text(
                                        text = "BECE ${subject.code} Curriculum",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMutedDark,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = (12 * scaleFactor).sp
                                    )
                                }
                            }

                            if (isUnlocked) {
                                Box(
                                    modifier = Modifier
                                        .background(PrimaryColor.copy(alpha = 0.15f), RoundedCornerShape(100.dp))
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Unlocked",
                                            tint = PrimaryColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Ready",
                                            color = PrimaryColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = (12 * scaleFactor).sp
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Gold divider line
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(PrimaryColor.copy(alpha = 0.3f), Color.Transparent)
                                    )
                                )
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "What's included",
                            fontWeight = FontWeight.SemiBold,
                            color = PrimaryColor,
                            fontSize = (13 * scaleFactor).sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        val examDetailsList = listOf(
                            "📚 ${subject.totalObjectives} Objective Questions",
                            "📝 ${subject.totalTheory} Theory Workings",
                            "⏱️ Official WAEC BECE Time Limits",
                            "✨ Step-by-Step Solutions"
                        )

                        examDetailsList.forEach { detail ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = detail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMutedDark,
                                    fontSize = (13 * scaleFactor).sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        if (isUnlocked) {
                            Button(
                                onClick = { onStartExam(subject.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("selected_subject_start_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryColor),
                                shape = RoundedCornerShape(14.dp),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Start exam session",
                                        tint = DarkBackground
                                    )
                                    Text(
                                        text = "Start Exam Session",
                                        fontWeight = FontWeight.Bold,
                                        color = DarkBackground,
                                        fontSize = (15 * scaleFactor).sp
                                    )
                                }
                            }
                        } else {
                            if (student.allowedExamsCount > 0) {
                                Button(
                                    onClick = {
                                        viewModel.unlockSubjectWithCredit(
                                            studentId = student.id,
                                            subjectId = subject.id,
                                            onSuccess = {
                                                android.widget.Toast.makeText(context, "Successfully unlocked ${subject.name}!", android.widget.Toast.LENGTH_SHORT).show()
                                            },
                                            onFailure = { err ->
                                                android.widget.Toast.makeText(context, err, android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("selected_subject_unlock_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryColor),
                                    shape = RoundedCornerShape(14.dp),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Unlock subject",
                                            tint = DarkBackground
                                        )
                                        Text(
                                            text = "Unlock Subject (${student.allowedExamsCount} Ticket)",
                                            fontWeight = FontWeight.Bold,
                                            color = DarkBackground,
                                            fontSize = (14 * scaleFactor).sp
                                        )
                                    }
                                }
                            } else {
                                Button(
                                    onClick = { onNavigateToStore() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("selected_subject_lock_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Locked subject",
                                            tint = TextMutedDark
                                        )
                                        Text(
                                            text = "Get Exam Tickets",
                                            fontWeight = FontWeight.Bold,
                                            color = TextMutedDark,
                                            fontSize = (14 * scaleFactor).sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun AcademicPerformanceChart(
    viewModel: AppViewModel,
    sessions: List<ExamSession>,
    subjects: List<Subject>,
    scaleFactor: Float
) {
    var isLineChartSelected by remember { mutableStateOf(true) }

    val completedSessions = sessions.filter { it.status == "completed" }.sortedBy { it.startedAt }
    
    // Line chart data representing the user's progress of mock score percentages
    val chartData = if (completedSessions.isEmpty()) {
        listOf(
            Pair("Diagnostic", 45.0),
            Pair("Mock 1", 58.0),
            Pair("Mock 2", 72.0),
            Pair("Final Mock", 88.0)
        )
    } else {
        completedSessions.mapIndexed { index, session ->
            val subj = subjects.find { it.id == session.subjectId }
            val name = subj?.code ?: "S${index + 1}"
            Pair(name, session.percentage)
        }
    }

    // Bar chart data showing average score per subject
    val subjectAverages = subjects.map { subject ->
        val subjSessions = completedSessions.filter { it.subjectId == subject.id }
        val avg = if (subjSessions.isEmpty()) {
            when (subject.code) {
                "SCI" -> 78.0
                "MTH" -> 65.0
                "ENG" -> 82.0
                "SOC" -> 74.0
                else -> 70.0
            }
        } else {
            subjSessions.map { it.percentage }.average()
        }
        subject to avg
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("academic_performance_chart_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Title and Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "📊",
                        fontSize = 20.sp
                    )
                    Column {
                        Text(
                            text = "Academic Progress Insights",
                            fontWeight = FontWeight.Bold,
                            fontSize = (15 * scaleFactor).sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (completedSessions.isEmpty()) "Sample prep diagnostic insights" else "Your exam performance history",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = (11 * scaleFactor).sp
                        )
                    }
                }

                // Interactive Selector Button
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                if (isLineChartSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { isLineChartSelected = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Trend",
                            fontWeight = FontWeight.Bold,
                            fontSize = (11 * scaleFactor).sp,
                            color = if (isLineChartSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .background(
                                if (!isLineChartSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { isLineChartSelected = false }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Averages",
                            fontWeight = FontWeight.Bold,
                            fontSize = (11 * scaleFactor).sp,
                            color = if (!isLineChartSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Canvas Chart View
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                    .padding(8.dp)
            ) {
                if (isLineChartSelected) {
                    // Line Chart rendering
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val width = size.width
                        val height = size.height
                        
                        val paddingLeft = 100f
                        val paddingBottom = 60f
                        val paddingTop = 45f
                        val paddingRight = 45f
                        
                        val chartWidth = width - paddingLeft - paddingRight
                        val chartHeight = height - paddingTop - paddingBottom
                        
                        // Y Axis Grid
                        val gridCount = 4
                        for (i in 0..gridCount) {
                            val ratio = i.toFloat() / gridCount
                            val y = paddingTop + chartHeight * (1f - ratio)
                            
                            drawLine(
                                color = Color.Gray.copy(alpha = 0.15f),
                                start = Offset(paddingLeft, y),
                                end = Offset(width - paddingRight, y),
                                strokeWidth = 2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                            )
                            
                            drawContext.canvas.nativeCanvas.drawText(
                                "${(ratio * 100).toInt()}%",
                                paddingLeft - 20f,
                                y + 10f,
                                android.graphics.Paint().apply {
                                    color = android.graphics.Color.GRAY
                                    textSize = 24f
                                    textAlign = android.graphics.Paint.Align.RIGHT
                                    isAntiAlias = true
                                }
                            )
                        }

                        // Plotting points
                        val pointsCount = chartData.size
                        if (pointsCount > 0) {
                            val coords = chartData.mapIndexed { idx, pair ->
                                val xRatio = if (pointsCount > 1) idx.toFloat() / (pointsCount - 1) else 0.5f
                                val x = paddingLeft + chartWidth * xRatio
                                val yRatio = (pair.second / 100.0).toFloat().coerceIn(0f, 1f)
                                val y = paddingTop + chartHeight * (1f - yRatio)
                                Offset(x, y)
                            }

                            if (pointsCount > 1) {
                                val path = Path()
                                val fillPath = Path()
                                
                                path.moveTo(coords[0].x, coords[0].y)
                                fillPath.moveTo(coords[0].x, coords[0].y)
                                
                                for (i in 1 until coords.size) {
                                    val prev = coords[i - 1]
                                    val curr = coords[i]
                                    val cp1X = prev.x + (curr.x - prev.x) / 2f
                                    val cp1Y = prev.y
                                    val cp2X = prev.x + (curr.x - prev.x) / 2f
                                    val cp2Y = curr.y
                                    path.cubicTo(cp1X, cp1Y, cp2X, cp2Y, curr.x, curr.y)
                                    fillPath.cubicTo(cp1X, cp1Y, cp2X, cp2Y, curr.x, curr.y)
                                }
                                
                                fillPath.lineTo(coords.last().x, paddingTop + chartHeight)
                                fillPath.lineTo(coords.first().x, paddingTop + chartHeight)
                                fillPath.close()

                                // Area gradient fill
                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(PrimaryColor.copy(alpha = 0.3f), Color.Transparent),
                                        startY = paddingTop,
                                        endY = paddingTop + chartHeight
                                    )
                                )

                                // Main Line path
                                drawPath(
                                    path = path,
                                    color = PrimaryColor,
                                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                                )
                            }

                            // Draw Dots and Labels
                            coords.forEachIndexed { idx, offset ->
                                drawCircle(
                                    color = PrimaryColor.copy(alpha = 0.2f),
                                    radius = 14f,
                                    center = offset
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 8f,
                                    center = offset
                                )
                                drawCircle(
                                    color = PrimaryColor,
                                    radius = 5f,
                                    center = offset
                                )

                                // Score label above dot
                                drawContext.canvas.nativeCanvas.drawText(
                                    "${chartData[idx].second.toInt()}%",
                                    offset.x,
                                    offset.y - 14f,
                                    android.graphics.Paint().apply {
                                        color = android.graphics.Color.BLACK
                                        textSize = 22f
                                        textAlign = android.graphics.Paint.Align.CENTER
                                        isAntiAlias = true
                                        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                                    }
                                )

                                // X-axis label
                                drawContext.canvas.nativeCanvas.drawText(
                                    chartData[idx].first,
                                    offset.x,
                                    paddingTop + chartHeight + 35f,
                                    android.graphics.Paint().apply {
                                        color = android.graphics.Color.DKGRAY
                                        textSize = 22f
                                        textAlign = android.graphics.Paint.Align.CENTER
                                        isAntiAlias = true
                                    }
                                )
                            }
                        }
                    }
                } else {
                    // Bar Chart rendering
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val width = size.width
                        val height = size.height
                        
                        val paddingLeft = 100f
                        val paddingBottom = 60f
                        val paddingTop = 45f
                        val paddingRight = 45f
                        
                        val chartWidth = width - paddingLeft - paddingRight
                        val chartHeight = height - paddingTop - paddingBottom
                        
                        // Y Axis Grid
                        val gridCount = 4
                        for (i in 0..gridCount) {
                            val ratio = i.toFloat() / gridCount
                            val y = paddingTop + chartHeight * (1f - ratio)
                            
                            drawLine(
                                color = Color.Gray.copy(alpha = 0.15f),
                                start = Offset(paddingLeft, y),
                                end = Offset(width - paddingRight, y),
                                strokeWidth = 2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                            )
                            
                            drawContext.canvas.nativeCanvas.drawText(
                                "${(ratio * 100).toInt()}%",
                                paddingLeft - 20f,
                                y + 10f,
                                android.graphics.Paint().apply {
                                    color = android.graphics.Color.GRAY
                                    textSize = 24f
                                    textAlign = android.graphics.Paint.Align.RIGHT
                                    isAntiAlias = true
                                }
                            )
                        }

                        // Drawing bars
                        val barCount = subjectAverages.size
                        if (barCount > 0) {
                            val totalSpacingRatio = 0.4f // spacing between bars
                            val availableWidthForBars = chartWidth * (1f - totalSpacingRatio)
                            val barWidth = availableWidthForBars / barCount
                            val barSpacing = (chartWidth * totalSpacingRatio) / (barCount + 1)
                            
                            subjectAverages.forEachIndexed { idx, pair ->
                                val subject = pair.first
                                val percentage = pair.second
                                
                                val barThemeColor = when (subject.code) {
                                    "SCI" -> Color(0xFF6BAF8D)
                                    "MTH" -> Color(0xFF9B8AFF)
                                    "ENG" -> Color(0xFFD4807A)
                                    "SOC" -> Color(0xFFD4A060)
                                    "ICT", "CMP" -> Color(0xFF7EB8DA)
                                    else -> Color(0xFF8A8A95)
                                }
                                
                                val x = paddingLeft + barSpacing + idx * (barWidth + barSpacing)
                                val barHeightRatio = (percentage / 100.0).toFloat().coerceIn(0f, 1f)
                                val barHeight = chartHeight * barHeightRatio
                                val y = paddingTop + chartHeight - barHeight
                                
                                // Draw bar with rounded top corners
                                val path = Path().apply {
                                    addRoundRect(
                                        androidx.compose.ui.geometry.RoundRect(
                                            left = x,
                                            top = y,
                                            right = x + barWidth,
                                            bottom = paddingTop + chartHeight,
                                            topLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
                                            topRightCornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f)
                                        )
                                    )
                                }
                                drawPath(
                                    path = path,
                                    color = barThemeColor
                                )

                                // Percentage Label inside or above bar
                                drawContext.canvas.nativeCanvas.drawText(
                                    "${percentage.toInt()}%",
                                    x + barWidth / 2f,
                                    y - 12f,
                                    android.graphics.Paint().apply {
                                        color = android.graphics.Color.BLACK
                                        textSize = 22f
                                        textAlign = android.graphics.Paint.Align.CENTER
                                        isAntiAlias = true
                                        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                                    }
                                )

                                // Subject Code (SCI, MTH, ENG) on X-axis
                                drawContext.canvas.nativeCanvas.drawText(
                                    subject.code,
                                    x + barWidth / 2f,
                                    paddingTop + chartHeight + 35f,
                                    android.graphics.Paint().apply {
                                        color = android.graphics.Color.DKGRAY
                                        textSize = 22f
                                        textAlign = android.graphics.Paint.Align.CENTER
                                        isAntiAlias = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


// ==========================================
// SUBJECT STORE (MOMO CHECKOUT)
// ==========================================
@Composable
fun StoreScreen(
    viewModel: AppViewModel,
    student: Student,
    subjects: List<Subject>,
    purchasedSubjects: List<Int>,
    onFinishedPurchasing: () -> Unit = {}
) {
    val context = LocalContext.current
    val scaleFactor = viewModel.fontSizeMultiplier.value
    
    // Payment Step State
    var paymentStep by remember { mutableStateOf(1) } // 1 = Setup/Billing, 2 = Verification Bridge, 3 = Success
    var paystackEmail by remember { mutableStateOf(student.email.ifEmpty { "student@eself.com" }) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var selectedTierIndex by remember { mutableStateOf(1) }

    val tiers = listOf(
        Triple(5.00, 1, "Try Just Any One Subject Exam"),
        Triple(10.00, 3, "Try Just 3 Subject Exams"),
        Triple(20.00, 6, "6 Subject Exams (AI Chat Free)")
    )
    val selectedTier = tiers[selectedTierIndex]
    val amount = selectedTier.first
    val credits = selectedTier.second

    val paystackTeal = PrimaryColor
    val paystackNavy = DarkBackground

    // Check if everything is unlocked
    val isEverythingUnlocked = student.isPremium || subjects.all { purchasedSubjects.contains(it.id) }

    // If student became premium outside, sync our step to Success state if not already set
    if (isEverythingUnlocked && paymentStep != 3) {
        paymentStep = 3
    }

    // Payment Verification Bridge - ON_RESUME listener
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                if (paymentStep == 2) {
                    viewModel.paystackReference.value?.let { ref ->
                        viewModel.verifyPaystackPayment(ref) { success, msg ->
                            toastMessage = msg
                            if (success) {
                                paymentStep = 3
                            }
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 32.dp, top = 16.dp)
        ) {


            // Floating Error / Success glassy notifications inside the page
            viewModel.paystackError.value?.let { errorMsg ->
                item {
                    GlassyToastNotification(
                        message = errorMsg,
                        isSuccess = false,
                        onDismiss = { viewModel.paystackError.value = null }
                    )
                }
            }

            toastMessage?.let { msg ->
                item {
                    val isSuccess = msg.contains("success", ignoreCase = true)
                    GlassyToastNotification(
                        message = msg,
                        isSuccess = isSuccess,
                        onDismiss = { toastMessage = null }
                    )
                }
            }

            // Content based on state
            if (paymentStep == 3 || isEverythingUnlocked) {
                // Success / Active Screen
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        border = BorderStroke(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    paystackTeal.copy(alpha = 0.4f),
                                    Color.White.copy(alpha = 0.1f)
                                )
                            )
                        ),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .background(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            paystackTeal.copy(alpha = 0.15f),
                                            Color.White.copy(alpha = 0.02f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(24.dp)
                                )
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .background(paystackTeal.copy(alpha = 0.2f), shape = RoundedCornerShape(36.dp))
                                    .border(1.dp, paystackTeal.copy(alpha = 0.5f), shape = RoundedCornerShape(36.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = "👑", fontSize = 36.sp)
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Payment Successful!",
                                    fontWeight = FontWeight.Black,
                                    fontSize = (22 * scaleFactor).sp,
                                    color = paystackTeal
                                )
                                Text(
                                    text = "Exam Credits Activated + AI Chat Unlocked",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (13 * scaleFactor).sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                            }

                            Text(
                                text = "Awesome! Your exam credits have been activated. You can now unlock subjects using your credits. AI Chat is free for everyone! This includes timed mock papers, instant AI grading, study guides, and flashcards. We've also credited your profile with bonus XP!",
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = (13 * scaleFactor).sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Button(
                                onClick = {
                                    paymentStep = 1
                                    toastMessage = null
                                    onFinishedPurchasing()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = paystackTeal),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Continue Learning", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            } else if (paymentStep == 1) {
                // Step 1: Ready to pay / Billing Form
                item {
                    Text(
                        text = "Current Practice Tickets: ${student.allowedExamsCount} 🎟️",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = paystackNavy,
                        modifier = Modifier.padding(vertical = 4.dp).testTag("store_balance_label")
                    )
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Select Exam Package",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = (18 * scaleFactor).sp,
                                        color = paystackNavy
                                    )
                                }
                                Text(
                                    text = "Paystack",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (13 * scaleFactor).sp,
                                    color = paystackTeal,
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            // Interactive Tiers list selector
                            tiers.forEachIndexed { index, tier ->
                                val isSelected = selectedTierIndex == index
                                val tierPrice = tier.first
                                val tierCount = tier.second
                                val tierDesc = tier.third

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedTierIndex = index }
                                        .testTag("pricing_tier_card_$index"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) paystackTeal.copy(alpha = 0.08f) else Color.Transparent
                                    ),
                                    border = BorderStroke(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) paystackTeal else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "$tierCount Subject Exam${if (tierCount > 1) "s" else ""}",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = (15 * scaleFactor).sp,
                                                color = if (isSelected) paystackTeal else MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = tierDesc,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = (12 * scaleFactor).sp
                                            )
                                        }
                                        Text(
                                            text = "GH¢ ${String.format("%.2f", tierPrice)}",
                                            fontWeight = FontWeight.Black,
                                            fontSize = (16 * scaleFactor).sp,
                                            color = if (isSelected) paystackTeal else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            // Billing field
                            OutlinedTextField(
                                value = paystackEmail,
                                onValueChange = { paystackEmail = it },
                                label = { Text("Billing Email Address") },
                                placeholder = { Text("e.g. student@eself.com") },
                                leadingIcon = { Icon(Icons.Default.Email, null, tint = paystackNavy) },
                                modifier = Modifier.fillMaxWidth().testTag("checkout_email_input"),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = paystackTeal,
                                    focusedLabelColor = paystackTeal
                                )
                            )

                            // Launch button
                            Button(
                                onClick = {
                                    if (paystackEmail.isNotBlank()) {
                                        viewModel.pendingAmount.value = amount
                                        viewModel.pendingCredits.value = credits

                                        viewModel.initiatePaystackPayment(paystackEmail, amount) { success, authUrl ->
                                            if (success && !authUrl.isNullOrBlank()) {
                                                paymentStep = 2
                                                // Launch browser / Custom tab
                                                try {
                                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)).apply {
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                    context.startActivity(intent)
                                                } catch (e: Exception) {
                                                    Log.e("StoreScreen", "Could not launch payment URL", e)
                                                    toastMessage = "Could not open browser automatically. Please click re-open below."
                                                }
                                            }
                                        }
                                    } else {
                                        toastMessage = "Please enter a valid billing email address"
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("paystack_pay_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = paystackTeal, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                enabled = !viewModel.isPaystackInitializing.value && paystackEmail.isNotBlank()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text("Pay GH¢ ${String.format("%.2f", amount)} Securely", fontWeight = FontWeight.Bold, fontSize = (14 * scaleFactor).sp)
                                }
                            }
                        }
                    }
                }
            } else if (paymentStep == 2) {
                // Step 2: Verification Bridge
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, paystackTeal.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Active radar/pulse animation placeholder (pulsing circle)
                            Box(
                                modifier = Modifier.size(80.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = paystackTeal,
                                    strokeWidth = 4.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Secured",
                                    tint = paystackTeal,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Text(
                                text = "Awaiting Verification...",
                                fontWeight = FontWeight.Bold,
                                fontSize = (18 * scaleFactor).sp,
                                color = paystackNavy
                            )

                            Text(
                                text = "We have opened Paystack's official secure gateway in your web browser. " +
                                "Please authorize your payment there. \n\n" +
                                "Once done, return to the app. Our payment bridge will automatically verify your " +
                                "status and unlock all subjects!",
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = (12 * scaleFactor).sp,
                                lineHeight = 18.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            // Manual verify option
                            Button(
                                onClick = {
                                    viewModel.paystackReference.value?.let { ref ->
                                        viewModel.verifyPaystackPayment(ref) { success, msg ->
                                            toastMessage = msg
                                            if (success) {
                                                paymentStep = 3
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("paystack_authorize_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = paystackTeal, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                enabled = !viewModel.isPaystackVerifying.value && viewModel.paystackReference.value != null
                            ) {
                                if (viewModel.isPaystackVerifying.value) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("Verify My Payment", fontWeight = FontWeight.Bold, fontSize = (14 * scaleFactor).sp)
                                }
                            }

                            // Reopen browser button
                            TextButton(
                                onClick = {
                                    viewModel.paystackAuthUrl.value?.let { authUrl ->
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            Log.e("StoreScreen", "Could not relaunch payment URL", e)
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !viewModel.isPaystackVerifying.value
                            ) {
                                Text("Re-open Checkout Page", color = paystackNavy, fontWeight = FontWeight.Bold, fontSize = (12 * scaleFactor).sp)
                            }

                            TextButton(
                                onClick = {
                                    paymentStep = 1
                                    toastMessage = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !viewModel.isPaystackVerifying.value
                            ) {
                                Text("Change Billing Details", color = Color.Gray, fontSize = (12 * scaleFactor).sp)
                            }
                        }
                    }
                }
            }
        }

        // 1. Modern, glassy loading state UI in the Store
        if (viewModel.isPaystackInitializing.value) {
            GlassyLoadingOverlay(scaleFactor)
        }
    }
}

@Composable
fun BenefitRow(icon: String, title: String, desc: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(text = icon, fontSize = 18.sp, modifier = Modifier.padding(top = 2.dp))
        Column {
            Text(text = title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(text = desc, color = Color.Gray, fontSize = 11.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
fun GlassyToastNotification(
    message: String,
    isSuccess: Boolean = false,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.verticalGradient(
                    colors = if (isSuccess) {
                        listOf(
                            PrimaryColor.copy(alpha = 0.25f),
                            PrimaryColor.copy(alpha = 0.08f)
                        )
                    } else {
                        listOf(
                            ErrorColor.copy(alpha = 0.25f),
                            ErrorColor.copy(alpha = 0.08f)
                        )
                    }
                ),
                shape = RoundedCornerShape(16.dp)
            )
            .border(
                width = 1.dp,
                color = if (isSuccess) PrimaryColor.copy(alpha = 0.4f) else ErrorColor.copy(alpha = 0.4f),
                shape = RoundedCornerShape(16.dp)
            )
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(
                        color = if (isSuccess) PrimaryColor.copy(alpha = 0.2f) else ErrorColor.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (isSuccess) PrimaryColor else ErrorColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isSuccess) "Payment Success" else "Checkout Notification",
                    fontWeight = FontWeight.Bold,
                    color = if (isSuccess) PrimaryColor else ErrorColor,
                    fontSize = 13.sp
                )
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close",
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun GlassyLoadingOverlay(scaleFactor: Float) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(enabled = false) {}, // Block clicks
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(300.dp)
                .padding(24.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.15f),
                            Color.White.copy(alpha = 0.05f)
                        )
                    ),
                    shape = RoundedCornerShape(24.dp)
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.4f),
                            Color.White.copy(alpha = 0.1f)
                        )
                    ),
                    shape = RoundedCornerShape(24.dp)
                )
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator(
                    color = PrimaryColor,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "paystack",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = (20 * scaleFactor).sp,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Preparing Checkout...",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = (15 * scaleFactor).sp
                    )
                    Text(
                        text = "We are preparing your checkout window. Please do not close this screen.",
                        textAlign = TextAlign.Center,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = (11 * scaleFactor).sp,
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }
}


fun replaceMathSymbols(input: String): String {
    var result = input
    
    // First, heal any common corrupted LaTeX or serialization artifacts
    result = result.replace("Nfrac", "\\frac")
    result = result.replace("texl", "text")
    result = result.replace("texI", "text")
    result = result.replace("VJJ", "V}}")
    result = result.replace("H{", "}{")
    result = result.replace("\\\\frac", "\\frac")
    result = result.replace("\\\\text", "\\text")
    result = result.replace("\\\\mathrm", "\\mathrm")
    result = result.replace("\\\\mathbf", "\\mathbf")
    result = result.replace("\\\\mathit", "\\mathit")
    result = result.replace("\\\\left", "\\left")
    result = result.replace("\\\\right", "\\right")
    result = result.replace("\\\\", "\\")

    // 1. Remove LaTeX display and inline math delimiters ($$, $)
    result = result.replace("$$", "")
    result = result.replace("$", "")

    // 2. Remove LaTeX brackets and alignment helpers
    result = result.replace("\\left(", "(")
    result = result.replace("\\right)", ")")
    result = result.replace("\\left[", "[")
    result = result.replace("\\right]", "]")
    result = result.replace("\\left\\{", "{")
    result = result.replace("\\right\\}", "}")

    // 3. Remove LaTeX style wrappers like \text{...}, \mathrm{...}, \mathbf{...}, \mathit{...}
    // We run it multiple times to support nested styling
    for (i in 1..3) {
        result = result.replace(Regex("\\\\?text\\{([^}]+)\\}")) { it.groupValues[1] }
        result = result.replace(Regex("\\\\?mathrm\\{([^}]+)\\}")) { it.groupValues[1] }
        result = result.replace(Regex("\\\\?mathbf\\{([^}]+)\\}")) { it.groupValues[1] }
        result = result.replace(Regex("\\\\?mathit\\{([^}]+)\\}")) { it.groupValues[1] }
    }

    // Exponents
    result = result.replace("^2", "²")
    result = result.replace("^3", "³")
    result = result.replace("^4", "⁴")
    result = result.replace("^5", "⁵")
    result = result.replace("^6", "⁶")
    result = result.replace("^7", "⁷")
    result = result.replace("^8", "⁸")
    result = result.replace("^9", "⁹")
    result = result.replace("^0", "⁰")
    result = result.replace("^n", "ⁿ")
    result = result.replace("^x", "ˣ")
    result = result.replace("^y", "ʸ")
    result = result.replace("^-1", "⁻¹")

    // Subscripts
    result = result.replace("_2", "₂")
    result = result.replace("_3", "₃")
    result = result.replace("_4", "₄")
    result = result.replace("_1", "₁")
    result = result.replace("_0", "₀")
    result = result.replace("_n", "ₙ")
    result = result.replace("_x", "ₓ")
    result = result.replace("_y", "_y")

    // Greek letters and math symbols
    result = result.replace("\\pi", "π")
    result = result.replace("\\theta", "θ")
    result = result.replace("\\alpha", "α")
    result = result.replace("\\beta", "β")
    result = result.replace("\\sqrt", "√")
    result = result.replace("\\pm", "±")
    result = result.replace("\\le", "≤")
    result = result.replace("\\ge", "≥")
    result = result.replace("\\ne", "≠")
    result = result.replace("\\times", "×")
    result = result.replace("\\div", "÷")
    result = result.replace("\\degree", "°")
    result = result.replace("\\angle", "∠")
    result = result.replace("\\cap", "∩")
    result = result.replace("\\cup", "∪")
    result = result.replace("\\subseteq", "⊆")
    result = result.replace("\\in", "∈")
    
    // LaTeX fractions: \frac{a}{b} -> (a)/(b) or similar
    // Now that \text{...} has been stripped, there won't be inner braces to confuse the regex!
    val fracRegex = Regex("\\\\?frac\\s*\\{([^}]+)\\}\\s*\\{([^}]+)\\}")
    result = fracRegex.replace(result) { matchResult ->
        val num = matchResult.groupValues[1]
        val den = matchResult.groupValues[2]
        "($num)/($den)"
    }
    
    // Clean up curly braces that might be left by root or others
    val sqrtBraceRegex = Regex("√\\{([^}]+)\\}")
    result = sqrtBraceRegex.replace(result) { matchResult ->
        val content = matchResult.groupValues[1]
        "√($content)"
    }

    // Multiply sign: replace * with × when it's between numbers or variables
    val multRegex = Regex("(\\d|\\w)\\s*\\*\\s*(\\d|\\w)")
    result = multRegex.replace(result) { matchResult ->
        "${matchResult.groupValues[1]} × ${matchResult.groupValues[2]}"
    }

    return result
}

fun renderMarkdownAndMath(rawText: String, isUser: Boolean = false): androidx.compose.ui.text.AnnotatedString {
    val cleanText = replaceMathSymbols(rawText)
    
    return androidx.compose.ui.text.buildAnnotatedString {
        val lines = cleanText.split("\n")
        lines.forEachIndexed { lineIndex, line ->
            if (line.startsWith("### ")) {
                val headerContent = line.substring(4)
                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = if (isUser) androidx.compose.ui.graphics.Color.White else PrimaryColor, fontSize = 16.sp))
                append(headerContent)
                pop()
            } else if (line.startsWith("## ")) {
                val headerContent = line.substring(3)
                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = if (isUser) androidx.compose.ui.graphics.Color.White else PrimaryColor, fontSize = 17.sp))
                append(headerContent)
                pop()
            } else if (line.startsWith("# ")) {
                val headerContent = line.substring(2)
                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = if (isUser) androidx.compose.ui.graphics.Color.White else PrimaryColor, fontSize = 19.sp))
                append(headerContent)
                pop()
            } else {
                var currentIndex = 0
                val length = line.length
                
                while (currentIndex < length) {
                    val remaining = line.substring(currentIndex)
                    
                    if (remaining.startsWith("***")) {
                        val endIdx = remaining.indexOf("***", 3)
                        if (endIdx != -1) {
                            pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic))
                            append(remaining.substring(3, endIdx))
                            pop()
                            currentIndex += endIdx + 3
                            continue
                        }
                    }
                    
                    if (remaining.startsWith("**")) {
                        val endIdx = remaining.indexOf("**", 2)
                        if (endIdx != -1) {
                            pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                            append(remaining.substring(2, endIdx))
                            pop()
                            currentIndex += endIdx + 2
                            continue
                        }
                    }
                    
                    if (remaining.startsWith("*")) {
                        val endIdx = remaining.indexOf("*", 1)
                        if (endIdx != -1) {
                            pushStyle(androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic))
                            append(remaining.substring(1, endIdx))
                            pop()
                            currentIndex += endIdx + 1
                            continue
                        }
                    }
                    if (remaining.startsWith("_")) {
                        val endIdx = remaining.indexOf("_", 1)
                        if (endIdx != -1) {
                            pushStyle(androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic))
                            append(remaining.substring(1, endIdx))
                            pop()
                            currentIndex += endIdx + 1
                            continue
                        }
                    }
                    
                    if (remaining.startsWith("`")) {
                        val endIdx = remaining.indexOf("`", 1)
                        if (endIdx != -1) {
                            pushStyle(androidx.compose.ui.text.SpanStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, color = if (isUser) androidx.compose.ui.graphics.Color.White else SecondaryColor))
                            append(remaining.substring(1, endIdx))
                            pop()
                            currentIndex += endIdx + 1
                            continue
                        }
                    }
                    
                    append(line[currentIndex])
                    currentIndex++
                }
            }
            
            if (lineIndex < lines.lastIndex) {
                append("\n")
            }
        }
    }
}


@Composable
fun ChatDiagram(diagramName: String) {
    val name = diagramName.lowercase().trim()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "📊 Visual Diagram: $diagramName",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = PrimaryColor,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            when {
                name.contains("mosquito") || (name.contains("life cycle") && name.contains("mosquito")) -> {
                    MosquitoLifeCycleDiagram()
                }
                name.contains("water cycle") -> {
                    WaterCycleDiagram()
                }
                name.contains("photosynthesis") -> {
                    PhotosynthesisDiagram()
                }
                name.contains("food chain") || name.contains("food web") -> {
                    FoodChainDiagram()
                }
                else -> {
                    GeneralProcessDiagram(diagramName)
                }
            }
        }
    }
}

@Composable
fun MosquitoLifeCycleDiagram() {
    val stages = listOf(
        Triple("🥚 1. Egg", "Laid on stagnant water", "Floating rafts"),
        Triple("🐛 2. Larva", "Wriggler in water", "Breaths air through siphon"),
        Triple("🌀 3. Pupa", "Tumbler stage", "Non-feeding transformation"),
        Triple("🦟 4. Adult", "Imago flies off", "Active blood-feeding vector")
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        stages.forEachIndexed { idx, stage ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(stage.first, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 13.sp)
                        Text(stage.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        Text("• Details: ${stage.third}", style = MaterialTheme.typography.bodySmall, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = MaterialTheme.colorScheme.primary, fontSize = 10.sp)
                    }
                }
                if (idx < stages.size - 1) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = "next stage",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 4.dp).size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun WaterCycleDiagram() {
    val steps = listOf(
        Triple("☀️ 1. Evaporation", "Sun heats ocean/lake water", "Water turns to water vapor"),
        Triple("☁️ 2. Condensation", "Vapor rises and cools", "Forms droplets & clouds"),
        Triple("🌧️ 3. Precipitation", "Clouds get heavy", "Releases rain/hail/snow"),
        Triple("🌊 4. Collection", "Water flows back", "Returns to rivers, seas & ground")
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        steps.forEachIndexed { idx, step ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(step.first, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer, fontSize = 13.sp)
                        Text(step.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        Text("• Details: ${step.third}", style = MaterialTheme.typography.bodySmall, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = MaterialTheme.colorScheme.tertiary, fontSize = 10.sp)
                    }
                }
                if (idx < steps.size - 1) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = "next stage",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(horizontal = 4.dp).size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PhotosynthesisDiagram() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("🌿 Inputs (Raw Materials):", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("💨 CO₂", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Carbon Dioxide", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("From the air via stomata", fontSize = 9.sp, style = MaterialTheme.typography.bodySmall)
                }
            }
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("💧 H₂O", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Water", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("From soil via root hairs", fontSize = 9.sp, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Row(
                modifier = Modifier.padding(8.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("☀️ Sunlight Energy", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Icon(Icons.Default.ArrowForward, contentDescription = "catalyzed by", tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Text("🟢 Chlorophyll", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }

        Text("🍏 Outputs (Products):", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🍇 Glucose", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("C₆H₁₂O₆ (Food)", fontSize = 10.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("Stored as starch in leaves", fontSize = 9.sp, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                }
            }
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("💨 Oxygen", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("O₂ (By-product)", fontSize = 10.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("Released through stomata", fontSize = 9.sp, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                }
            }
        }
    }
}

@Composable
fun FoodChainDiagram() {
    val chain = listOf(
        Pair("🌱 Grasses", "Producer (Makes food via Sunlight)"),
        Pair("🦗 Grasshopper", "Primary Consumer (Herbivore)"),
        Pair("🐸 Frog", "Secondary Consumer (Carnivore)"),
        Pair("🐍 Snake", "Tertiary Consumer (Carnivore)"),
        Pair("🦅 Hawk", "Apex Predator (Top Carnivore)")
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        chain.forEachIndexed { idx, organism ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(organism.first, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text(organism.second, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (idx < chain.size - 1) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = "flows energy to",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 4.dp).size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun GeneralProcessDiagram(diagramName: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.Info, contentDescription = "Diagram information", tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Dynamic Diagram for: $diagramName",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Use the interactive lesson button or voice assistant with your AI Assistant to explore full illustrative components and subparts for this topic!",
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


// Helper: Compile and download AI Chat answers as a Word document (.doc) with rich headings, sizes, colors and alignments
fun downloadAIChat(context: android.content.Context, chatHistory: List<Pair<String, Boolean>>, student: com.example.data.Student?) {
    if (chatHistory.isEmpty()) return

    val sdf = java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale.getDefault())
    val currentDate = sdf.format(java.util.Date())

    val candidateName = student?.name?.trim()?.uppercase() ?: "STUDENT"

    // Helper: Convert markdown-like syntax to clean HTML
    fun formatMarkdownToHtml(text: String): String {
        var formatted = text.trim()

        // Blockquotes
        val blockquoteRegex = Regex("^>\\s*(.*)", RegexOption.MULTILINE)
        formatted = formatted.replace(blockquoteRegex) { matchResult ->
            "<div style=\"background-color: #f8fafc; border-left: 4px solid #3b82f6; padding: 10px 14px; margin: 12px 0; font-style: italic; color: #334155; border-radius: 4px;\">${matchResult.groupValues[1]}</div>"
        }

        // Tables
        val tableLines = formatted.split("\n")
        val processedLines = mutableListOf<String>()
        var inTable = false
        var isFirstRow = true

        for (line in tableLines) {
            val trimmed = line.trim()
            val isTableRow = (trimmed.startsWith("|") || trimmed.endsWith("|")) && trimmed.count { it == '|' } >= 2

            if (isTableRow) {
                val isSeparator = trimmed.replace("|", "").replace("-", "").replace(":", "").replace(" ", "").isEmpty()
                if (isSeparator) continue

                if (!inTable) {
                    inTable = true
                    isFirstRow = true
                    processedLines.add("<table style=\"width: 100%; border-collapse: collapse; margin: 12px 0; border: 1px solid #e2e8f0; font-size: 10pt; font-family: Calibri, sans-serif;\">")
                }

                val startsWithPipe = trimmed.startsWith("|")
                val endsWithPipe = trimmed.endsWith("|")
                val cells = trimmed.split("|").map { it.trim() }
                val filteredCells = if (startsWithPipe && endsWithPipe) {
                    if (cells.size >= 3) cells.subList(1, cells.size - 1) else emptyList()
                } else if (startsWithPipe) {
                    if (cells.size >= 2) cells.subList(1, cells.size) else emptyList()
                } else if (endsWithPipe) {
                    if (cells.size >= 2) cells.subList(0, cells.size - 1) else emptyList()
                } else cells

                val rowBg = if (isFirstRow) "background-color: #1e293b; color: #ffffff; font-weight: bold;" else if (isFirstRow.not() && processedLines.size % 4 == 0) "background-color: #f8fafc;" else ""
                processedLines.add("  <tr style=\"$rowBg\">")
                for (cell in filteredCells) {
                    val cellStyle = "padding: 8px 12px; border: 1px solid #e2e8f0; text-align: left; vertical-align: top;"
                    if (isFirstRow) {
                        processedLines.add("    <th style=\"$cellStyle; color: #ffffff; font-weight: bold;\">$cell</th>")
                    } else {
                        processedLines.add("    <td style=\"$cellStyle; color: #334155;\">$cell</td>")
                    }
                }
                processedLines.add("  </tr>")
                isFirstRow = false
            } else {
                if (inTable) {
                    processedLines.add("</table>")
                    inTable = false
                }
                processedLines.add(line)
            }
        }
        if (inTable) processedLines.add("</table>")
        formatted = processedLines.joinToString("\n")

        // Bold
        formatted = formatted.replace(Regex("\\*\\*(.*?)\\*\\*")) { "<b>${it.groupValues[1]}</b>" }
        // Italic
        formatted = formatted.replace(Regex("\\*(.*?)\\*")) { "<i>${it.groupValues[1]}</i>" }

        // Headings
        formatted = formatted.replace(Regex("^###\\s*(.*)", RegexOption.MULTILINE)) {
            "<h3 style=\"color: #334155; font-size: 12pt; font-weight: bold; margin-top: 14px; margin-bottom: 6px; border-bottom: 1px solid #e2e8f0; padding-bottom: 3px;\">${it.groupValues[1]}</h3>"
        }
        formatted = formatted.replace(Regex("^##\\s*(.*)", RegexOption.MULTILINE)) {
            "<h2 style=\"color: #1e293b; font-size: 14pt; font-weight: bold; margin-top: 18px; margin-bottom: 8px; border-left: 4px solid #3b82f6; padding-left: 10px;\">${it.groupValues[1]}</h2>"
        }

        // Lists
        val listLines = formatted.split("\n")
        val finalLines = mutableListOf<String>()
        var insideUl = false
        var insideOl = false

        for (line in listLines) {
            val trimmed = line.trim()
            val isBullet = trimmed.startsWith("* ") || trimmed.startsWith("- ") || trimmed.startsWith("• ")
            val isNumbered = trimmed.matches(Regex("^\\d+\\.\\s+.*"))

            if (isBullet) {
                if (insideOl) { finalLines.add("</ol>"); insideOl = false }
                if (!insideUl) { finalLines.add("<ul style=\"margin: 6px 0; padding-left: 20px;\">"); insideUl = true }
                val content = trimmed.substring(2).trim()
                finalLines.add("<li style=\"margin-bottom: 4px; color: #334155; font-size: 10.5pt;\">$content</li>")
            } else if (isNumbered) {
                if (insideUl) { finalLines.add("</ul>"); insideUl = false }
                if (!insideOl) { finalLines.add("<ol style=\"margin: 6px 0; padding-left: 20px;\">"); insideOl = true }
                val content = trimmed.substring(trimmed.indexOf('.') + 1).trim()
                finalLines.add("<li style=\"margin-bottom: 4px; color: #334155; font-size: 10.5pt;\">$content</li>")
            } else {
                if (insideUl) { finalLines.add("</ul>"); insideUl = false }
                if (insideOl) { finalLines.add("</ol>"); insideOl = false }
                finalLines.add(line)
            }
        }
        if (insideUl) finalLines.add("</ul>")
        if (insideOl) finalLines.add("</ol>")

        return finalLines.joinToString("\n")
    }

    val htmlBuilder = java.lang.StringBuilder()
    htmlBuilder.append("""
        <!DOCTYPE html>
        <html>
        <head>
        <meta charset="utf-8">
        <style>
            @page { size: A4; margin: 1.0in 0.8in; }
            body {
                font-family: 'Calibri', 'Segoe UI', Arial, sans-serif;
                color: #1e293b;
                line-height: 1.6;
                background-color: #ffffff;
                margin: 20px;
            }
            .header {
                text-align: center;
                padding: 24px 0;
                margin-bottom: 30px;
                border-bottom: 2px solid #e2e8f0;
            }
            .header h1 {
                color: #1e293b;
                font-size: 22pt;
                margin: 0 0 6px 0;
                letter-spacing: 0.5px;
            }
            .header p {
                color: #64748b;
                font-size: 10pt;
                margin: 0;
            }
            .chat-container { max-width: 100%; }
            .message {
                margin-bottom: 18px;
                border-radius: 8px;
                overflow: hidden;
                border: 1px solid #e2e8f0;
            }
            .message-header {
                padding: 8px 16px;
                font-size: 9pt;
                font-weight: bold;
                text-transform: uppercase;
                letter-spacing: 0.5px;
            }
            .user-msg .message-header {
                background-color: #f0f9ff;
                color: #1e40af;
                border-bottom: 1px solid #bfdbfe;
            }
            .ai-msg .message-header {
                background-color: #f0fdf4;
                color: #166534;
                border-bottom: 1px solid #bbf7d0;
            }
            .message-body {
                padding: 14px 16px;
                font-size: 10.5pt;
                color: #334155;
                line-height: 1.7;
            }
            .user-msg .message-body {
                background-color: #f8fafc;
                border-left: 4px solid #3b82f6;
            }
            .ai-msg .message-body {
                background-color: #ffffff;
                border-left: 4px solid #22c55e;
            }
            .footer {
                margin-top: 40px;
                padding-top: 16px;
                border-top: 1px solid #e2e8f0;
                text-align: center;
                color: #94a3b8;
                font-size: 9pt;
            }
        </style>
        </head>
        <body>
            <div class="header">
                <h1>AI Study Chat</h1>
                <p>${candidateName} &bull; ${currentDate}</p>
            </div>
            <div class="chat-container">
    """.trimIndent())

    chatHistory.forEach { (text, isUser) ->
        val msgClass = if (isUser) "user-msg" else "ai-msg"
        val senderLabel = if (isUser) "You" else "AI Assistant"

        val diagramTagRegex = Regex("\\[Diagram:\\s*([^\\]]+)\\]")
        val hasDiagram = !isUser && diagramTagRegex.containsMatchIn(text)
        var cleanText = if (hasDiagram) text.replace(diagramTagRegex, "").trim() else text
        cleanText = cleanText.replace(Regex("!\\[[^\\]]*\\]\\([^\\)]*\\)"), "").trim()

        val formattedText = formatMarkdownToHtml(cleanText)

        htmlBuilder.append("""
            <div class="message $msgClass">
                <div class="message-header">$senderLabel</div>
                <div class="message-body">$formattedText</div>
            </div>
        """.trimIndent())
    }

    htmlBuilder.append("""
            </div>
            <div class="footer">
                Eself Pro &bull; BECE Smart Prep Engine &copy; ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)}
            </div>
        </body>
        </html>
    """.trimIndent())

    val content = htmlBuilder.toString()

    try {
        val fileName = "AIChat_${System.currentTimeMillis()}.docx"
        val cacheFile = java.io.File(context.cacheDir, fileName)
        cacheFile.writeText(content)

        val externalFile = java.io.File(context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS), fileName)
        externalFile.writeText(content)

        var savedInPublicDownloads = false
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val contentValues = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { outputStream ->
                        outputStream.write(content.toByteArray(java.nio.charset.StandardCharsets.UTF_8))
                    }
                    savedInPublicDownloads = true
                }
            } else {
                val publicDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                if (!publicDir.exists()) publicDir.mkdirs()
                val publicFile = java.io.File(publicDir, fileName)
                publicFile.writeText(content)
                savedInPublicDownloads = true
            }
        } catch (e: Exception) {
            android.util.Log.e("AIChatScreen", "Failed to save to public Downloads", e)
        }

        if (savedInPublicDownloads) {
            android.widget.Toast.makeText(context, "Chat downloaded to your Downloads folder!", android.widget.Toast.LENGTH_LONG).show()
        } else {
            android.widget.Toast.makeText(context, "Saved locally: ${externalFile.name}", android.widget.Toast.LENGTH_LONG).show()
        }
    } catch (e: Exception) {
        android.util.Log.e("AIChatScreen", "Error exporting chat", e)
        android.widget.Toast.makeText(context, "Failed to export: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
    }
}


// ==========================================
// ACADEMIC AI CHAT SCREEN
// ==========================================
@Composable
fun AIChatScreen(viewModel: AppViewModel) {
    val scaleFactor = viewModel.fontSizeMultiplier.value
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val student by viewModel.activeStudent.collectAsState(null)
    val purchasedIds by student?.let { s -> viewModel.getPurchasesForStudent(s.id).collectAsState(initial = emptyList()) } ?: remember { mutableStateOf(emptyList()) }
    val purchasedSubjectIds = purchasedIds.map { it.subjectId }
    val aiChatLimit = viewModel.getAiChatLimitForStudent(student, purchasedSubjectIds)
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    var userText by remember { mutableStateOf("") }
    val listState = rememberScrollState()

    // Screen tab: 0 = Active Discussion, 1 = Saved Discussions
    var activeChatTab by remember { mutableStateOf(0) }
    
    // Saved conversations filtering state
    var selectedSubjectFilter by remember { mutableStateOf("ALL") }

    // Save Dialog state
    var isSaveDialogOpen by remember { mutableStateOf(false) }
    var saveTitle by remember { mutableStateOf("") }
    var selectedSubjectCodeForSave by remember { mutableStateOf("SCI") }
    var previewConversation by remember { mutableStateOf<com.example.data.AIChatConversation?>(null) }

    // Speech-to-text initialization & events
    var isListening by remember { mutableStateOf(false) }
    val activityContext = context as? android.app.Activity
    val speechRecognizer = remember(activityContext) {
        try {
            activityContext?.let { android.speech.SpeechRecognizer.createSpeechRecognizer(it) }
        } catch (e: Exception) {
            android.util.Log.e("AIChat", "Failed to create SpeechRecognizer: ${e.message}", e)
            null
        }
    }

    val speechRecognizerIntent = remember {
        android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, java.util.Locale.getDefault().language)
            putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
    }

    val recognitionListener = remember {
        object : android.speech.RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) {
                isListening = true
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }
            override fun onError(error: Int) {
                isListening = false
                val errorMsg = when (error) {
                    android.speech.SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Try again."
                    android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Speech timed out. Try again."
                    android.speech.SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                    android.speech.SpeechRecognizer.ERROR_CLIENT -> "Client error. Try again."
                    android.speech.SpeechRecognizer.ERROR_NETWORK -> "Network error. Check your connection."
                    android.speech.SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout."
                    android.speech.SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognition service busy. Try again."
                    android.speech.SpeechRecognizer.ERROR_SERVER -> "Server error. Try again."
                    else -> "Voice input error. Try again."
                }
                android.widget.Toast.makeText(context, errorMsg, android.widget.Toast.LENGTH_SHORT).show()
            }
            override fun onResults(results: android.os.Bundle?) {
                val matches = results?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    val recognized = matches[0].trim()
                    if (recognized.isNotEmpty()) {
                        userText = if (userText.isBlank()) recognized else "$userText $recognized"
                    }
                }
                isListening = false
            }
            override fun onPartialResults(partialResults: android.os.Bundle?) {}
            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
        }
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(recognitionListener)
        onDispose {
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.destroy()
            } catch (e: Exception) {}
        }
    }

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            try {
                if (speechRecognizer == null) {
                    android.widget.Toast.makeText(context, "Voice input not available on this device.", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    isListening = true
                    speechRecognizer.startListening(speechRecognizerIntent)
                }
            } catch (e: Exception) {
                isListening = false
                android.widget.Toast.makeText(context, "Could not start voice input: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
            }
        } else {
            android.widget.Toast.makeText(context, "Microphone permission is required for voice input.", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val toggleSpeechInput = {
        val hasPermission = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (speechRecognizer == null) {
            android.widget.Toast.makeText(context, "Voice input is not available on this device.", android.widget.Toast.LENGTH_SHORT).show()
        } else if (hasPermission) {
            if (isListening) {
                try {
                    speechRecognizer.stopListening()
                } catch (e: Exception) {}
                isListening = false
            } else {
                try {
                    isListening = true
                    speechRecognizer.startListening(speechRecognizerIntent)
                } catch (e: Exception) {
                    isListening = false
                    android.widget.Toast.makeText(context, "Could not start voice input: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(viewModel.chatHistory.size) {
        if (viewModel.chatHistory.isEmpty()) {
            viewModel.clearChat()
        }
    }

    LaunchedEffect(listState.maxValue) {
        if (listState.maxValue > 0) {
            listState.animateScrollTo(listState.maxValue)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // 0. Top Navigation TabRow to separate Active Chat and Saved Chats
        TabRow(
            selectedTabIndex = activeChatTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = activeChatTab == 0,
                onClick = { activeChatTab = 0 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Active Chat", fontWeight = FontWeight.Bold, fontSize = (13 * scaleFactor).sp)
                    }
                }
            )
            Tab(
                selected = activeChatTab == 1,
                onClick = { activeChatTab = 1 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Past Chats (${viewModel.aiConversations.size})", fontWeight = FontWeight.Bold, fontSize = (13 * scaleFactor).sp)
                    }
                }
            )
        }

        if (activeChatTab == 0) {
            // ==========================================
            // ACTIVE CHAT VIEW
            // ==========================================
            
            // Sub-header controls row: Save, Export, Clear
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Current Revision Session",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = (12 * scaleFactor).sp
                        )
                        if (aiChatLimit < 999999) {
                            val remaining = (aiChatLimit - viewModel.aiChatUsedCount.value).coerceAtLeast(0)
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (remaining > 2) PrimaryColor.copy(alpha = 0.15f) else ErrorColor.copy(alpha = 0.15f),
                                        RoundedCornerShape(6.dp)
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "$remaining/$aiChatLimit left",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (remaining > 2) PrimaryColor else ErrorColor,
                                    fontSize = (10 * scaleFactor).sp
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Save chat icon button
                        IconButton(
                            onClick = {
                                if (viewModel.chatHistory.isNotEmpty()) {
                                    // Prepopulate title with first question or default
                                    val firstQuestion = viewModel.chatHistory.firstOrNull { it.second }?.first ?: ""
                                    saveTitle = if (firstQuestion.length > 25) firstQuestion.take(25) + "..." else firstQuestion.ifBlank { "Smart Prep Session" }
                                    isSaveDialogOpen = true
                                } else {
                                    android.widget.Toast.makeText(context, "Chat is empty! Start typing a question.", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.Bookmark, contentDescription = "Save Chat", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }

                        // Download report icon button
                        IconButton(
                            onClick = {
                                if (viewModel.chatHistory.isNotEmpty()) {
                                    downloadAIChat(context, viewModel.chatHistory, student)
                                    android.widget.Toast.makeText(context, "Exporting customized document to Downloads...", android.widget.Toast.LENGTH_LONG).show()
                                } else {
                                    android.widget.Toast.makeText(context, "No chat history to export!", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Export Word Doc", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        }

                        // Clear Chat icon button
                        IconButton(
                            onClick = {
                                viewModel.clearChat()
                                android.widget.Toast.makeText(context, "Chat history cleared!", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Clear Chat", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Scrollable Messages List (resizes automatically)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(listState)
                        .padding(horizontal = 16.dp)
                ) {
                    Spacer(modifier = Modifier.height(4.dp))

                    viewModel.chatHistory.forEach { (text, isUser) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                        ) {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                                ),
                                shape = RoundedCornerShape(
                                    topStart = 12.dp,
                                    topEnd = 12.dp,
                                    bottomStart = if (isUser) 12.dp else 0.dp,
                                    bottomEnd = if (isUser) 0.dp else 12.dp
                                ),
                                border = BorderStroke(
                                    width = 1.5.dp,
                                    color = if (isUser) SecondaryColor else PrimaryColor
                                ),
                                modifier = Modifier.widthIn(max = 280.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (isUser) "You" else "AI Assistant",
                                        fontWeight = FontWeight.Bold,
                                        color = if (isUser) Color.White else MaterialTheme.colorScheme.primary,
                                        fontSize = (11 * scaleFactor).sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val diagramTagRegex = """\[Diagram:\s*([^\]]+)\]""".toRegex()
                                    val hasDiagram = !isUser && diagramTagRegex.containsMatchIn(text)
                                    var cleanText = if (hasDiagram) text.replace(diagramTagRegex, "").trim() else text
                                    
                                    val markdownImageRegex = """!\[[^\]]*\]\([^\)]*\)""".toRegex()
                                    cleanText = cleanText.replace(markdownImageRegex, "").trim()

                                    val rawDiagramName = if (hasDiagram) diagramTagRegex.find(text)?.groupValues?.get(1)?.trim() else null
                                    val isCreatable = if (rawDiagramName != null) {
                                        val dn = rawDiagramName.lowercase().trim()
                                        dn.contains("mosquito") || dn.contains("water cycle") || dn.contains("photosynthesis") || dn.contains("food chain") || dn.contains("food web")
                                    } else false

                                    val diagramName = if (isCreatable) rawDiagramName else null

                                    if (!isCreatable && rawDiagramName != null) {
                                        val lines = cleanText.split("\n")
                                        val filteredLines = lines.filterNot { line ->
                                            val l = line.lowercase()
                                            (l.contains("diagram") || l.contains("figure") || l.contains("drawing") || l.contains("image") || l.contains("illustration")) &&
                                            (l.contains("below") || l.contains("above") || l.contains("see") || l.contains("look at") || l.contains("shown") || l.contains("rendered") || l.contains("visual"))
                                        }
                                        cleanText = filteredLines.joinToString("\n").trim()
                                    }

                                    Text(
                                        text = renderMarkdownAndMath(cleanText, isUser),
                                        color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontSize = (14 * scaleFactor).sp,
                                        lineHeight = 18.sp
                                    )

                                    if (diagramName != null) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        ChatDiagram(diagramName = diagramName)
                                    }
                                }
                            }
                        }
                    }

                    if (viewModel.isChatLoading.value) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                ),
                                shape = RoundedCornerShape(
                                    topStart = 12.dp,
                                    topEnd = 12.dp,
                                    bottomStart = 0.dp,
                                    bottomEnd = 12.dp
                                ),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = PrimaryColor.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier
                                    .widthIn(max = 240.dp)
                                    .testTag("exam_bot_thinking_indicator")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = PrimaryColor
                                    )
                                    Text(
                                        text = "Thinking...",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = (13 * scaleFactor).sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // Suggestions & Bottom Input Row
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.95f))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // Prompt Suggestions Row
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val suggestions = listOf("Define Osmosis", "Calculate 3/4 of 240", "Explain Newton's Laws", "What is an abstract noun?")
                    items(suggestions) { query ->
                        SuggestionChip(
                            onClick = { userText = query },
                            label = { Text(query, fontSize = (11 * scaleFactor).sp) },
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Text Input field, Mic button & send button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = userText,
                        onValueChange = { userText = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_text_field"),
                        placeholder = { Text("Ask something...", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)) },
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = (15 * scaleFactor).sp
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        ),
                        shape = RoundedCornerShape(24.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if (userText.isNotBlank()) {
                                keyboardController?.hide()
                                viewModel.sendChatMessage(userText, purchasedSubjectIds)
                                userText = ""
                                scope.launch { listState.animateScrollTo(listState.maxValue) }
                            }
                        }),
                        maxLines = 4,
                        leadingIcon = {
                            // Pulsing microphone button for browser/device dictation
                            IconButton(
                                onClick = { toggleSpeechInput() },
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(
                                        if (isListening) MaterialTheme.colorScheme.errorContainer else Color.Transparent,
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                                    contentDescription = "Voice Input Dictation",
                                    tint = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = if (isListening) {
                                        Modifier.scale(1.2f)
                                    } else {
                                        Modifier
                                    }
                                )
                            }
                        }
                    )
                    
                    Spacer(modifier = Modifier.width(8.dp))
                    
                    IconButton(
                        onClick = {
                            if (userText.isNotBlank()) {
                                keyboardController?.hide()
                                viewModel.sendChatMessage(userText, purchasedSubjectIds)
                                userText = ""
                                scope.launch { listState.animateScrollTo(listState.maxValue) }
                            }
                        },
                        modifier = Modifier
                            .background(PrimaryColor, CircleShape)
                            .size(48.dp)
                            .testTag("chat_send_button")
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "Send", tint = Color.White)
                    }
                }
            }
        } else {
            // ==========================================
            // PAST DISCUSSIONS LISTING & FILTERING
            // ==========================================
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Text(
                    text = "Saved Revision Discussions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 4.dp),
                    fontSize = (16 * scaleFactor).sp
                )
                Text(
                    text = "Revisit past academic chats, categorized by junior high curriculum subjects.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp),
                    fontSize = (11 * scaleFactor).sp
                )

                // Subject Filter Chips row
                val subjectFilters = listOf(
                    Pair("ALL", "All 📚"),
                    Pair("SCI", "Science 🧪"),
                    Pair("MTH", "Math 📐"),
                    Pair("ENG", "English 📖"),
                    Pair("SOC", "Social 🌍"),
                    Pair("ICT", "ICT 💻"),
                    Pair("RME", "RME 🌟"),
                    Pair("FRN", "French 🇫🇷"),
                    Pair("CAD", "Creative 🎨")
                )

                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(subjectFilters) { (code, label) ->
                        FilterChip(
                            selected = selectedSubjectFilter == code,
                            onClick = { selectedSubjectFilter = code },
                            label = { Text(label, fontSize = (11 * scaleFactor).sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                // Filter list of conversations
                val filteredConversations = if (selectedSubjectFilter == "ALL") {
                    viewModel.aiConversations
                } else {
                    viewModel.aiConversations.filter { it.subjectCode == selectedSubjectFilter }
                }

                if (filteredConversations.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No saved discussions found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                fontSize = (14 * scaleFactor).sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Click Bookmark icon in current chat to save.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                fontSize = (12 * scaleFactor).sp
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredConversations) { conv ->
                            val (primaryColor, cardBg, subjectLabel) = when (conv.subjectCode) {
                                "SCI" -> Triple(PrimaryColor, CardBackground, "🧪 Science")
                                "MTH" -> Triple(PrimaryColor, CardBackground, "📐 Math")
                                "ENG" -> Triple(PrimaryColor, CardBackground, "📖 English")
                                "SOC" -> Triple(PrimaryColor, CardBackground, "🌍 Social Studies")
                                "ICT" -> Triple(PrimaryColor, CardBackground, "💻 ICT")
                                "RME" -> Triple(PrimaryColor, CardBackground, "🌟 RME")
                                "FRN" -> Triple(PrimaryColor, CardBackground, "🇫🇷 French")
                                "CAD" -> Triple(PrimaryColor, CardBackground, "🎨 Creative Arts")
                                else -> Triple(PrimaryColor, CardBackground, "📚 General")
                            }
                            val convDate = remember(conv.createdAt) {
                                SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(conv.createdAt))
                            }

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        previewConversation = conv
                                    },
                                colors = CardDefaults.cardColors(containerColor = cardBg),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.4f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Subject badge
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = primaryColor),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = subjectLabel,
                                                color = Color.White,
                                                fontSize = (9 * scaleFactor).sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }

                                        // Saved Date
                                        Text(
                                            text = convDate,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                            fontSize = (10 * scaleFactor).sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    // Discussion Title
                                    Text(
                                        text = conv.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = (15 * scaleFactor).sp
                                    )

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Action buttons: Open discussion vs delete
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = {
                                                viewModel.loadSavedConversation(conv)
                                                activeChatTab = 0
                                                android.widget.Toast.makeText(context, "Loaded saved revision session: ${conv.title}", android.widget.Toast.LENGTH_SHORT).show()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                                            shape = RoundedCornerShape(16.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.Launch, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Text("Open Chat", fontSize = (11 * scaleFactor).sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        IconButton(
                                            onClick = {
                                                viewModel.deleteSavedConversation(conv.id)
                                                android.widget.Toast.makeText(context, "Discussion deleted!", android.widget.Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ==========================================
    // SAVE DISCUSSION DIALOG
    // ==========================================
    if (isSaveDialogOpen) {
        AlertDialog(
            onDismissRequest = { isSaveDialogOpen = false },
            title = { Text("Save Study Discussion", fontWeight = FontWeight.Bold, fontSize = (16 * scaleFactor).sp) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Store this interactive chat so you can easily review core concepts and definitions again later.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = (12 * scaleFactor).sp
                    )

                    OutlinedTextField(
                        value = saveTitle,
                        onValueChange = { saveTitle = it },
                        label = { Text("Discussion Title") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp)
                    )

                    Text(
                        text = "Choose Academic Subject:",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = (13 * scaleFactor).sp
                    )

                    // Subjects categories grid selection
                    val subjectsList = listOf(
                        Pair("SCI", "🧪 Sci"),
                        Pair("MTH", "📐 Math"),
                        Pair("ENG", "📖 Eng"),
                        Pair("SOC", "🌍 Soc"),
                        Pair("ICT", "💻 ICT"),
                        Pair("RME", "🌟 RME"),
                        Pair("FRN", "🇫🇷 Frn"),
                        Pair("CAD", "🎨 Cad")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (i in 0 until subjectsList.size step 4) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (j in 0 until 4) {
                                    if (i + j < subjectsList.size) {
                                        val (code, nameStr) = subjectsList[i + j]
                                        val isSelected = selectedSubjectCodeForSave == code
                                        OutlinedButton(
                                            onClick = { selectedSubjectCodeForSave = code },
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                            ),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(34.dp),
                                            border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
                                        ) {
                                            Text(nameStr, fontSize = (11 * scaleFactor).sp, fontWeight = FontWeight.Bold)
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (saveTitle.isNotBlank()) {
                            viewModel.saveCurrentConversation(saveTitle, selectedSubjectCodeForSave)
                            isSaveDialogOpen = false
                            android.widget.Toast.makeText(context, "Discussion successfully saved under past academic chats! 🎉", android.widget.Toast.LENGTH_LONG).show()
                        } else {
                            android.widget.Toast.makeText(context, "Please enter a valid title", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { isSaveDialogOpen = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Saved chat preview window
    previewConversation?.let { conv ->
        SavedChatPreviewDialog(
            conv = conv,
            student = student,
            onDismiss = { previewConversation = null },
            scaleFactor = scaleFactor
        )
    }
}

@Composable
fun SavedChatPreviewDialog(
    conv: com.example.data.AIChatConversation,
    student: com.example.data.Student?,
    onDismiss: () -> Unit,
    scaleFactor: Float = 1f
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val history = remember(conv.historyText) {
        if (conv.historyText.isBlank()) emptyList()
        else conv.historyText.split("\u241E").mapNotNull { item ->
            if (item.length >= 2) {
                val isUser = item.startsWith("U:")
                val text = item.substring(2)
                Pair(text, isUser)
            } else null
        }
    }

    val (primaryColor, cardBg, subjectLabel) = when (conv.subjectCode) {
        "SCI" -> Triple(PrimaryColor, CardBackground, "🧪 Science")
        "MTH" -> Triple(PrimaryColor, CardBackground, "📐 Math")
        "ENG" -> Triple(PrimaryColor, CardBackground, "📖 English")
        "SOC" -> Triple(PrimaryColor, CardBackground, "🌍 Social Studies")
        "ICT" -> Triple(PrimaryColor, CardBackground, "💻 ICT")
        "RME" -> Triple(PrimaryColor, CardBackground, "🌟 RME")
        "FRN" -> Triple(PrimaryColor, CardBackground, "🇫🇷 French")
        "CAD" -> Triple(PrimaryColor, CardBackground, "🎨 Creative Arts")
        else -> Triple(PrimaryColor, CardBackground, "📚 General")
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        androidx.compose.material3.Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                    
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = conv.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = (16 * scaleFactor).sp
                        )
                        Card(
                            colors = CardDefaults.cardColors(containerColor = primaryColor),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = subjectLabel,
                                color = Color.White,
                                fontSize = (10 * scaleFactor).sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            downloadAIChat(context, history, student)
                        }
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "Download DOCX", tint = primaryColor)
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                // Scrollable Chat Preview content
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = cardBg),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = primaryColor, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "This is a beautifully formatted revision record. You can download it as a high-quality academic .docx document using the download button in the top right corner.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = primaryColor,
                                    fontSize = (11 * scaleFactor).sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    items(history) { (text, isUser) ->
                        val bubbleBg = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        val bubbleBorderColor = if (isUser) primaryColor.copy(alpha = 0.5f) else Color.LightGray.copy(alpha = 0.5f)
                        val textCol = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        val senderLabel = if (isUser) "Student Question" else "Eself Academic Bot"

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                        ) {
                            Text(
                                text = senderLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isUser) primaryColor else MaterialTheme.colorScheme.secondary,
                                fontSize = (10 * scaleFactor).sp,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                            Card(
                                modifier = Modifier.widthIn(max = 310.dp),
                                colors = CardDefaults.cardColors(containerColor = bubbleBg),
                                shape = RoundedCornerShape(
                                    topStart = 12.dp,
                                    topEnd = 12.dp,
                                    bottomStart = if (isUser) 12.dp else 2.dp,
                                    bottomEnd = if (isUser) 2.dp else 12.dp
                                ),
                                border = BorderStroke(1.dp, bubbleBorderColor)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    val diagramTagRegex = """\[Diagram:\s*([^\]]+)\]""".toRegex()
                                    val hasDiagram = !isUser && diagramTagRegex.containsMatchIn(text)
                                    var cleanText = if (hasDiagram) text.replace(diagramTagRegex, "").trim() else text
                                    
                                    val markdownImageRegex = """!\[[^\]]*\]\([^\)]*\)""".toRegex()
                                    cleanText = cleanText.replace(markdownImageRegex, "").trim()

                                    val rawDiagramName = if (hasDiagram) diagramTagRegex.find(text)?.groupValues?.get(1)?.trim() else null
                                    val isCreatable = if (rawDiagramName != null) {
                                        val dn = rawDiagramName.lowercase().trim()
                                        dn.contains("mosquito") || dn.contains("water cycle") || dn.contains("photosynthesis") || dn.contains("food chain") || dn.contains("food web")
                                    } else false

                                    val diagramName = if (isCreatable) rawDiagramName else null

                                    if (!isCreatable && rawDiagramName != null) {
                                        val lines = cleanText.split("\n")
                                        val filteredLines = lines.filterNot { line ->
                                            val l = line.lowercase()
                                            (l.contains("diagram") || l.contains("figure") || l.contains("drawing") || l.contains("image") || l.contains("illustration")) &&
                                            (l.contains("below") || l.contains("above") || l.contains("see") || l.contains("look at") || l.contains("shown") || l.contains("rendered") || l.contains("visual"))
                                        }
                                        cleanText = filteredLines.joinToString("\n").trim()
                                    }

                                    Text(
                                        text = renderMarkdownAndMath(cleanText, isUser),
                                        color = textCol,
                                        fontSize = (13.5 * scaleFactor).sp,
                                        lineHeight = 18.sp
                                    )

                                    if (diagramName != null) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        ChatDiagram(diagramName = diagramName)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Bottom Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Close Preview")
                    }

                    Button(
                        onClick = {
                            downloadAIChat(context, history, student)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Download (.docx)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// REVISION CENTER & SWIPEABLE FLASHCARDS
// ==========================================
@Composable
fun RevisionScreen(viewModel: AppViewModel) {
    val scaleFactor = viewModel.fontSizeMultiplier.value
    var selectedTab by remember { mutableStateOf(0) } // 0 = Notes, 1 = Flashcards, 2 = Today's Recap

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }) {
                Text("Study Notes", modifier = Modifier.padding(12.dp), fontWeight = FontWeight.Bold, fontSize = (13 * scaleFactor).sp)
            }
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }) {
                Text("Flashcards", modifier = Modifier.padding(12.dp), fontWeight = FontWeight.Bold, fontSize = (13 * scaleFactor).sp)
            }
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }) {
                Text("Today's Recap", modifier = Modifier.padding(12.dp), fontWeight = FontWeight.Bold, fontSize = (13 * scaleFactor).sp)
            }
        }

        when (selectedTab) {
            0 -> StudyNotesView(scaleFactor)
            1 -> FlashcardView(scaleFactor)
            2 -> TodayRecapView(viewModel, scaleFactor)
        }
    }
}

@Composable
fun TodayRecapView(viewModel: AppViewModel, scaleFactor: Float) {
    val todayMidnight = remember {
        val calendar = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        calendar.timeInMillis
    }

    val todaySessions = viewModel.examSessions.filter { it.startedAt >= todayMidnight && !viewModel.clearedSessionIds.value.contains(it.id) }
    val userQuestions = viewModel.chatHistory.filter { it.second }.map { it.first }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Daily Motivation Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🧠",
                        fontSize = 32.sp,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                    Column {
                        Text(
                            text = "Daily Revision Center",
                            fontWeight = FontWeight.Bold,
                            fontSize = (16 * scaleFactor).sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "The secret to scoring Grade 1 in BECE is consistent daily revision of everything you study and practice!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            fontSize = (12 * scaleFactor).sp
                        )
                    }
                }
            }
        }

        // Consolidated End of Day Study Summary Card
        item {
            val finishedTopics = todaySessions.map { session ->
                viewModel.allSubjects.value.find { it.id == session.subjectId }?.name ?: "Practice Exam"
            }.distinct()

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("end_of_day_summary_card"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🌅",
                            fontSize = 24.sp,
                            modifier = Modifier.padding(end = 10.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Consolidated 'End of Day' Study Summary",
                                fontWeight = FontWeight.Bold,
                                fontSize = (15 * scaleFactor).sp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "AI-powered summary of your daily achievements & customized next steps",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = (11 * scaleFactor).sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val summary = viewModel.endOfDaySummary.value
                    val isLoading = viewModel.isSummaryLoading.value

                    if (isLoading) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Analyzing finished exam topics & chat history...",
                                fontWeight = FontWeight.Medium,
                                fontSize = (12 * scaleFactor).sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (summary != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .padding(14.dp)
                        ) {
                            FormattedMarkdownText(text = summary, scaleFactor = scaleFactor)
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                viewModel.generateEndOfDaySummary(finishedTopics, userQuestions)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("regenerate_summary_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Regenerate Summary",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Regenerate Summary",
                                fontWeight = FontWeight.Bold,
                                fontSize = (13 * scaleFactor).sp
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No summary generated yet for today.",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = (13 * scaleFactor).sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Generate a consolidated summary of today's study topics, finished WAEC exams, and AI chat sessions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                textAlign = TextAlign.Center,
                                fontSize = (11 * scaleFactor).sp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    viewModel.generateEndOfDaySummary(finishedTopics, userQuestions)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("generate_summary_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Generate Summary",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Generate End of Day Summary",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (13 * scaleFactor).sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 1: Today's AI Chat Study Topics
        if (userQuestions.isNotEmpty()) {
            item {
                Text(
                    text = "📚 Today's AI Chat Study Topics",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = (15 * scaleFactor).sp
                )
            }
            
            items(userQuestions) { query ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Study",
                            tint = SecondaryColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "You searched/asked about:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = (11 * scaleFactor).sp
                            )
                            Text(
                                text = "\"$query\"",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = (13 * scaleFactor).sp
                            )
                        }
                    }
                }
            }
        }

        // Section 2: Today's Exam Sessions
        item {
            Text(
                text = "✍️ Today's Practice Exam Reviews",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontSize = (15 * scaleFactor).sp
            )
        }

        if (todaySessions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .padding(24.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "📖 No practice exams completed today yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            fontSize = (13 * scaleFactor).sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Take a dynamic WAEC practice exam under the Home tab. When you finish, a detailed recap of all your correct and incorrect responses with step-by-step model explanations will display here instantly!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                            fontSize = (11 * scaleFactor).sp
                        )
                    }
                }
            }
        } else {
            items(todaySessions) { session ->
                var expanded by remember { mutableStateOf(false) }
                var subjectName by remember { mutableStateOf("Loading...") }
                
                LaunchedEffect(session.subjectId) {
                    subjectName = viewModel.getSubjectById(session.subjectId)?.name ?: "Subject"
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = subjectName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (16 * scaleFactor).sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Score: ${session.totalScore} / 46 (${session.percentage.toInt()}%) • Grade ${session.grade}",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = (12 * scaleFactor).sp
                                )
                            }
                            
                            IconButton(onClick = { expanded = !expanded }) {
                                Icon(
                                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = "Expand details",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (expanded) {
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            val answersState = viewModel.getAnswersForSessionFlow(session.id)
                                .collectAsState(initial = emptyList())
                            
                            if (answersState.value.isEmpty()) {
                                Text(
                                    text = "No answers found for this session.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    answersState.value.forEach { answer ->
                                        AnswerRecapItem(answer = answer, viewModel = viewModel, scaleFactor = scaleFactor)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        
        if (todaySessions.isNotEmpty() || userQuestions.isNotEmpty() || viewModel.endOfDaySummary.value != null) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        val sessionIds = todaySessions.map { it.id }
                        viewModel.clearRevision(sessionIds)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("clear_revision_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Clear Revision History",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Mark Revision as Completed & Clear List",
                        fontWeight = FontWeight.Bold,
                        fontSize = (14 * scaleFactor).sp
                    )
                }
            }
        }
    }
}

@Composable
fun FormattedMarkdownText(text: String, scaleFactor: Float) {
    val lines = text.split("\n")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
            } else if (trimmed.startsWith("###") || trimmed.startsWith("##") || trimmed.startsWith("#")) {
                val headingText = trimmed.replace(Regex("^#+\\s*"), "")
                Text(
                    text = headingText,
                    fontWeight = FontWeight.Bold,
                    fontSize = (16 * scaleFactor).sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                )
            } else if (trimmed.startsWith("🌟") || trimmed.startsWith("🎯") || trimmed.startsWith("🔍") || trimmed.startsWith("🚀") || trimmed.startsWith("🌅")) {
                Text(
                    text = parseBoldMarkdown(trimmed),
                    fontWeight = FontWeight.Bold,
                    fontSize = (15 * scaleFactor).sp,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                )
            } else if (trimmed.startsWith("-") || trimmed.startsWith("*")) {
                val bulletText = trimmed.substring(1).trim()
                Row(
                    modifier = Modifier.padding(start = 8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "• ",
                        fontWeight = FontWeight.Bold,
                        fontSize = (14 * scaleFactor).sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = parseBoldMarkdown(bulletText),
                        fontSize = (13 * scaleFactor).sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = (18 * scaleFactor).sp
                    )
                }
            } else if (trimmed.startsWith("1.") || trimmed.startsWith("2.") || trimmed.startsWith("3.") || trimmed.startsWith("4.")) {
                Text(
                    text = parseBoldMarkdown(trimmed),
                    fontSize = (13 * scaleFactor).sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = (18 * scaleFactor).sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
            } else {
                Text(
                    text = parseBoldMarkdown(trimmed),
                    fontSize = (13 * scaleFactor).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = (18 * scaleFactor).sp
                )
            }
        }
    }
}

fun parseBoldMarkdown(text: String): androidx.compose.ui.text.AnnotatedString {
    val builder = androidx.compose.ui.text.AnnotatedString.Builder()
    val parts = text.split("**")
    for (i in parts.indices) {
        if (i % 2 == 1) {
            builder.pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
            builder.append(parts[i])
            builder.pop()
        } else {
            builder.append(parts[i])
        }
    }
    return builder.toAnnotatedString()
}

@Composable
fun AnswerRecapItem(
    answer: StudentAnswer,
    viewModel: AppViewModel,
    scaleFactor: Float
) {
    var question by remember { mutableStateOf<Question?>(null) }
    LaunchedEffect(answer.questionId) {
        question = viewModel.getQuestionById(answer.questionId)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (answer.isCorrect == 1) androidx.compose.ui.graphics.Color(0xFF1E2E1E) else androidx.compose.ui.graphics.Color(0xFF2E1E1E)
        ),
        border = BorderStroke(1.dp, if (answer.isCorrect == 1) androidx.compose.ui.graphics.Color(0xFF6BAF8D) else androidx.compose.ui.graphics.Color(0xFFD4807A))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (answer.isCorrect == 1) Icons.Default.CheckCircle else Icons.Default.Cancel,
                    contentDescription = if (answer.isCorrect == 1) "Correct" else "Incorrect",
                    tint = if (answer.isCorrect == 1) androidx.compose.ui.graphics.Color(0xFF6BAF8D) else androidx.compose.ui.graphics.Color(0xFFD4807A),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (answer.isCorrect == 1) "Correct Answer" else "Incorrect Answer",
                    fontWeight = FontWeight.Bold,
                    color = if (answer.isCorrect == 1) androidx.compose.ui.graphics.Color(0xFF6BAF8D) else androidx.compose.ui.graphics.Color(0xFFD4807A),
                    fontSize = (12 * scaleFactor).sp
                )
                Spacer(modifier = Modifier.weight(1f))
                if (question?.type == "theory") {
                    Text(
                        text = "Marks: ${answer.marksAwarded}/${question?.totalMarks ?: 1}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Question Text
            Text(
                text = question?.questionText ?: "Loading question text...",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                fontSize = (13 * scaleFactor).sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Student's answer
            Text(
                text = "Your Answer: ",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodySmall,
                fontSize = (11 * scaleFactor).sp
            )
            Text(
                text = answer.studentResponse,
                style = MaterialTheme.typography.bodySmall,
                fontSize = (12 * scaleFactor).sp,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (question?.type == "objective") {
                Spacer(modifier = Modifier.height(4.dp))
                val correctLetter = question?.correctAnswer ?: ""
                val correctText = when (correctLetter) {
                    "A" -> question?.optionA
                    "B" -> question?.optionB
                    "C" -> question?.optionC
                    "D" -> question?.optionD
                    else -> null
                }
                Text(
                    text = "Correct Option: $correctLetter - ${correctText ?: ""}",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodySmall,
                    color = androidx.compose.ui.graphics.Color(0xFF6BAF8D),
                    fontSize = (11 * scaleFactor).sp
                )
                if (!question?.explanation.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Explanation: ${question?.explanation}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = (11 * scaleFactor).sp
                    )
                }
            } else {
                // Theory model answer and AI grading feedback
                if (!question?.modelAnswer.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Model Answer / Scheme: ",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodySmall,
                        color = androidx.compose.ui.graphics.Color(0xFF7EB8DA),
                        fontSize = (11 * scaleFactor).sp
                    )
                    Text(
                        text = question?.modelAnswer ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = (11 * scaleFactor).sp
                    )
                }

                if (!answer.aiFeedback.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = "🤖 AI Marking Feedback: ",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = (10 * scaleFactor).sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = answer.aiFeedback ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = (11 * scaleFactor).sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun StudyNotesView(scaleFactor: Float) {
    val topics = listOf(
        StudyTopic(
            subject = "Science",
            title = "Photosynthesis",
            content = "Photosynthesis is the chemical process by which green plants manufacture their food from carbon dioxide and water using sunlight energy absorbed by chlorophyll, producing glucose and releasing oxygen.\n\nRaw Materials:\n1. Carbon Dioxide (from air)\n2. Water (absorbed from soil)\n\nKey Conditions:\n1. Sunlight (energy source)\n2. Chlorophyll (green trapping pigment)\n\nEnd Products:\n1. Glucose (stored food)\n2. Oxygen (released into atmosphere)\n\nCurriculum Reaction Equation:\nCarbon Dioxide + Water —(Sunlight/Chlorophyll)—> Glucose + Oxygen"
        ),
        StudyTopic(
            subject = "Mathematics",
            title = "Algebraic Expressions",
            content = "An algebraic expression is a mathematical statement containing numbers, variables, and operators (like + or -).\n\nKey Concepts:\n1. Terms: The individual parts divided by plus or minus, e.g. in 2x + 5, '2x' and '5' are terms.\n2. Coefficients: The numerical multiplier of a variable term, e.g. in 2x, '2' is the coefficient of x.\n3. Solving Linear Equations: Isolate the variable on one side by balancing operations.\n\nExample Solution for x:\n2x + 5 = 13\nSubtract 5 from both sides: 2x = 8\nDivide by 2: x = 4."
        ),
        StudyTopic(
            subject = "English Language",
            title = "Nouns and Word Classes",
            content = "A noun is a naming word that represents a person, place, thing, or idea. Word classes (parts of speech) help categorize sentence structures.\n\n1. Common Nouns: General names of objects, locations, e.g. market, school, banana.\n2. Proper Nouns: Specific names of persons, places, days, which always begin with a capital letter, e.g. Kofi, Accra, Monday.\n3. Abstract Nouns: Ideas, states, or concepts you cannot touch, e.g. courage, wisdom, honesty."
        )
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(topics) { topic ->
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = topic.subject,
                            color = PrimaryColor,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = (12 * scaleFactor).sp
                        )
                        Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp), tint = PrimaryColor)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = topic.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontSize = (16 * scaleFactor).sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = topic.content,
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 20.sp,
                        fontSize = (14 * scaleFactor).sp
                    )
                }
            }
        }
    }
}

data class StudyTopic(val subject: String, val title: String, val content: String)

@Composable
fun FlashcardView(scaleFactor: Float) {
    var cardsList by remember {
        mutableStateOf(
            com.example.data.FlashcardData.flashcards.map {
                FlashcardItem(it.first, it.second)
            }
        )
    }

    var currentCardIndex by remember { mutableStateOf(0) }
    var showAnswer by remember { mutableStateOf(false) }

    val density = androidx.compose.ui.platform.LocalDensity.current.density

    // Smooth 3D Flip animation
    val rotation by animateFloatAsState(
        targetValue = if (showAnswer) 180f else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "flashcard_3d_rotation"
    )

    val cardBgColor by animateColorAsState(
        targetValue = if (showAnswer) SecondaryColor.copy(alpha = 0.15f) else PrimaryColor.copy(alpha = 0.15f),
        animationSpec = tween(durationMillis = 400),
        label = "flashcard_bg_color"
    )

    val cardBorderColor by animateColorAsState(
        targetValue = if (showAnswer) SecondaryColor else PrimaryColor,
        animationSpec = tween(durationMillis = 400),
        label = "flashcard_border_color"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Tap Card to flip & reveal answer. Swipe or click below to proceed.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            fontSize = (12 * scaleFactor).sp
        )

        // The Flashcard Item with glassy dissolve transition and 3D flip rotation
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .clickable { showAnswer = !showAnswer }
                .testTag("flashcard_box")
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 12f * density
                }
                .background(
                    color = cardBgColor,
                    shape = RoundedCornerShape(16.dp)
                )
                .border(
                    BorderStroke(2.dp, cardBorderColor),
                    RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            val isBack = rotation > 90f
            // Adjust content rotation to prevent mirroring of letters when card is flipped 180 deg
            Box(
                modifier = Modifier.graphicsLayer {
                    rotationY = if (isBack) 180f else 0f
                }
            ) {
                Crossfade(
                    targetState = isBack,
                    animationSpec = tween(durationMillis = 300),
                    label = "flashcard_content_dissolve"
                ) { showingAnswerState ->
                    if (!showingAnswerState) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "QUESTION",
                                fontWeight = FontWeight.Bold,
                                color = PrimaryColor,
                                style = MaterialTheme.typography.labelLarge,
                                fontSize = (12 * scaleFactor).sp
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = cardsList[currentCardIndex].question,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                fontSize = (18 * scaleFactor).sp,
                                lineHeight = 24.sp
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "ANSWER",
                                fontWeight = FontWeight.Bold,
                                color = SecondaryColor,
                                style = MaterialTheme.typography.labelLarge,
                                fontSize = (12 * scaleFactor).sp
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = cardsList[currentCardIndex].answer,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                fontSize = (18 * scaleFactor).sp,
                                lineHeight = 24.sp
                            )
                        }
                    }
                }
            }
        }

        // Navigation controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    showAnswer = false
                    if (currentCardIndex > 0) currentCardIndex-- else currentCardIndex = cardsList.lastIndex
                },
                modifier = Modifier.testTag("flashcard_prev")
            ) {
                Text("Previous")
            }

            TextButton(
                onClick = {
                    showAnswer = false
                    cardsList = cardsList.shuffled()
                    currentCardIndex = 0
                },
                modifier = Modifier.testTag("flashcard_shuffle")
            ) {
                Text("🔀 Shuffle")
            }

            Text(
                text = "${currentCardIndex + 1} / ${cardsList.size}",
                fontWeight = FontWeight.Bold,
                fontSize = (14 * scaleFactor).sp
            )

            TextButton(
                onClick = {
                    showAnswer = false
                    if (currentCardIndex < cardsList.lastIndex) currentCardIndex++ else currentCardIndex = 0
                },
                modifier = Modifier.testTag("flashcard_next")
            ) {
                Text("Next")
            }
        }
    }
}

data class FlashcardItem(val question: String, val answer: String)


// ==========================================
// SETTINGS & RESULTS PROFILE
// ==========================================
@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    student: Student,
    onSaveProfile: (String, String, Int, String, String) -> Unit,
    onResetApp: () -> Unit = {}
) {
    val scaleFactor = viewModel.fontSizeMultiplier.value
    var editName by remember { mutableStateOf(student.name) }
    var editSchool by remember { mutableStateOf(student.school) }
    var editLevel by remember { mutableStateOf(student.jhsLevel) }
    var editPhone by remember { mutableStateOf(student.phone) }
    var editEmail by remember { mutableStateOf(student.email) }

    var selectedTab by remember { mutableStateOf(0) } // 0 = Profile, 1 = Exam Results

    // Hidden activation backdoor state
    var secretClickCount by remember { mutableStateOf(0) }
    var showActivationDialog by remember { mutableStateOf(false) }
    var activationCodeInput by remember { mutableStateOf("") }
    var activationStatusMessage by remember { mutableStateOf("") }

    if (showActivationDialog) {
        AlertDialog(
            onDismissRequest = { 
                showActivationDialog = false
                activationCodeInput = ""
                activationStatusMessage = ""
            },
            title = { Text("Activate Premium Features") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter your activation key to unlock BECE Prep subjects offline.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = activationCodeInput,
                        onValueChange = { activationCodeInput = it },
                        label = { Text("Activation Key") },
                        placeholder = { Text("ESELF-XXXX-XXXX") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (activationStatusMessage.isNotEmpty()) {
                        Text(
                            text = activationStatusMessage,
                            color = if (activationStatusMessage.contains("successfully")) PrimaryColor else MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.activateAppWithCode(activationCodeInput) { success, message ->
                            activationStatusMessage = message
                            if (success) {
                                activationCodeInput = ""
                            }
                        }
                    }
                ) {
                    Text("Activate")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { 
                        showActivationDialog = false
                        activationCodeInput = ""
                        activationStatusMessage = ""
                    }
                ) {
                    Text("Close")
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }) {
                Text("Profile Settings", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold, fontSize = (14 * scaleFactor).sp)
            }
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }) {
                Text("Exam History", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold, fontSize = (14 * scaleFactor).sp)
            }
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text(
                        text = "Interactive Profile Parameters",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = (16 * scaleFactor).sp,
                        modifier = Modifier.clickable {
                            secretClickCount++
                            if (secretClickCount >= 5) {
                                secretClickCount = 0
                                showActivationDialog = true
                            }
                        }
                    )
                }

                item {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Student Name") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_name_input")
                    )
                }

                item {
                    OutlinedTextField(
                        value = editSchool,
                        onValueChange = { editSchool = it },
                        label = { Text("School") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_school_input")
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("JHS Level:", fontWeight = FontWeight.Bold, fontSize = (14 * scaleFactor).sp)
                        Row {
                            listOf(1, 2, 3).forEach { level ->
                                FilterChip(
                                    selected = editLevel == level,
                                    onClick = { editLevel = level },
                                    label = { Text("JHS $level") }
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = editPhone,
                        onValueChange = { editPhone = it },
                        label = { Text("MoMo Wallet Phone") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_phone_input")
                    )
                }

                item {
                    OutlinedTextField(
                        value = editEmail,
                        onValueChange = { editEmail = it },
                        label = { Text("Email Address") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_email_input")
                    )
                }

                item {
                    Button(
                        onClick = { onSaveProfile(editName, editSchool, editLevel, editPhone, editEmail) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_profile_button")
                    ) {
                        Text("Save Profile Changes")
                    }
                }

                item {
                    var showClearConfirm by remember { mutableStateOf(false) }
                    
                    if (showClearConfirm) {
                        AlertDialog(
                            onDismissRequest = { showClearConfirm = false },
                            title = { Text("Clear All Records?") },
                            text = { Text("Are you sure you want to clear your exam session history, notifications, and reset your XP and Streak progress points? This action cannot be undone and will reset your records completely.") },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        showClearConfirm = false
                                        viewModel.clearStudentRecords()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text("Yes, Clear Records")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showClearConfirm = false }) {
                                    Text("Cancel")
                                }
                            }
                        )
                    }

                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clear_records_button"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = "Clear Records")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear Student Records & Progress")
                    }
                }

                item {
                    var showResetConfirm by remember { mutableStateOf(false) }
                    
                    if (showResetConfirm) {
                        AlertDialog(
                            onDismissRequest = { showResetConfirm = false },
                            title = { Text("Reset Entire App?") },
                            text = { Text("Are you sure you want to reset the entire application? This will lock all purchased subjects, clear all history, reset your progress, and restore your profile to the default out-of-the-box state. This cannot be undone.") },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        showResetConfirm = false
                                        viewModel.resetApp()
                                        onResetApp()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text("Yes, Reset Everything")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showResetConfirm = false }) {
                                    Text("Cancel")
                                }
                            }
                        )
                    }

                    Button(
                        onClick = { showResetConfirm = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reset_app_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset App")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Reset App Completely")
                    }
                }

                // Accessibility: Font sizing
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text("Accessibility Sizing Controls", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, fontSize = (16 * scaleFactor).sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Adjust scaling multiplier for easily readable headings and text sheets", style = MaterialTheme.typography.bodySmall, fontSize = (12 * scaleFactor).sp)
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            Triple("Small", 0.85f, "font_small"),
                            Triple("Medium", 1.0f, "font_medium"),
                            Triple("Large", 1.25f, "font_large"),
                            Triple("Extra-Large", 1.45f, "font_xl")
                        ).forEach { (label, mult, tag) ->
                            FilterChip(
                                selected = viewModel.fontSizeMultiplier.value == mult,
                                onClick = { viewModel.fontSizeMultiplier.value = mult },
                                label = { Text(label, fontSize = (11 * scaleFactor).sp) },
                                modifier = Modifier.testTag(tag)
                            )
                        }
                    }
                }
            }
        } else {
            // Exam Results History Tab
            if (viewModel.examSessions.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("No exams completed yet", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = (14 * scaleFactor).sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(viewModel.examSessions) { session ->
                        val dateString = SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault()).format(Date(session.submittedAt))
                        
                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = dateString,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = (11 * scaleFactor).sp
                                    )
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                color = when (session.grade) {
                                                    "A1", "B2", "B3" -> PrimaryColor
                                                    "C4", "C5", "C6" -> SecondaryColor
                                                    else -> Color.Red
                                                },
                                                shape = RoundedCornerShape(4.dp)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(session.grade, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (11 * scaleFactor).sp)
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Exam Session Status: ${session.status.uppercase()}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (14 * scaleFactor).sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Normalized Percentage: ${session.percentage.toInt()}% • Score: ${session.objectiveScore.toInt()} Obj / ${session.theoryScore.toInt()} Theory",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontSize = (13 * scaleFactor).sp
                                )
                                Text(
                                    text = "Total exam duration: ${session.timeTakenSeconds} seconds",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = (11 * scaleFactor).sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


// ==========================================
// ENGLISH COMPREHENSION & LITERATURE HANDLING
// ==========================================

data class EnglishPassage(val title: String, val content: String)

fun getEnglishPassage(question: Question): EnglishPassage? {
    if (question.subjectId != 3) return null
    val qText = question.questionText.lowercase()
    val topic = question.topic.lowercase()
    return when {
        topic.contains("drama") || qText.contains("dilemma of a ghost") -> {
            EnglishPassage(
                title = "Literature (Drama Excerpt): The Dilemma of a Ghost",
                content = "\"EUBA: But who is this stranger?\nATO: She is my wife, Euba.\nEUBA: Your wife? But she is not of our people. Where does she come from?\nATO: She is from America, Euba.\nEUBA: America? Is that not the land of the slaves? Has our son married a descendant of slaves?\nATO: (Defensive) She is a free woman, Euba! She is an educated, modern woman!\""
            )
        }
        topic.contains("poetry") || qText.contains("the sowers") || qText.contains("sun begins to slide") -> {
            EnglishPassage(
                title = "Literature (Poetry Excerpt): The Sowers",
                content = "\"The sun begins to slide,\nAnd all the birds do hide;\nThe sowers walk the field,\nSowing the seeds that yield.\n\nThe river whispers to the breeze,\nIn quiet shadows of the trees,\nAs day turns into starry night,\nAnd shadows chase the fading light.\""
            )
        }
        topic.contains("prose") || qText.contains("sosua") -> {
            EnglishPassage(
                title = "Literature (Prose Excerpt): Sosua and the Magic Bottle",
                content = "Sosua was a lively but incredibly curious girl in a small Ghanaian town. She often searched for adventures in forbidden parts of the forest. One day, deep in the woods, she discovered a small, glowing green bottle buried beneath a tree. Ignoring her grandmother's warnings about forest spirits and greed, she uncorked the bottle. Suddenly, a magical force filled her hands, promising to grant her deepest desires—but with a hidden catch that would test her obedience and change her village forever..."
            )
        }
        topic.contains("comprehension") || topic.contains("vocabulary") || qText.contains("baobab") || qText.contains("passage") -> {
            EnglishPassage(
                title = "English Reading Comprehension: The Village Baobab Tree",
                content = "In our village, the giant baobab tree in the square is the centre of all life. It is under its cool, sprawling shade that the village elders sit daily on smooth wooden benches to discuss community matters, settle disputes, and tell historic tales to the young ones.\n\nOne warm afternoon, as the elders were deep in conversation, the loud grinding noise of an engine disrupted the peace. A passenger lorry, stacked high with cocoa bags and crammed with passengers, ground to a sudden halt right in the middle of the village square. \n\nImmediately, an uproar arose. Hawkers carrying trays of ripe plantains, groundnuts, and sweet water-oranges rushed towards the vehicle, shouting their prices. Inside the bus, passengers craned their necks, and some tried to alight to buy food. However, others blocked the doorway, fearing they might lose their hard-won seats or have their belongings stolen in the commotion.\n\nThe village elders watched the scene with amusement. From where they sat, they could not see the actual breakdown of the lorry’s engine because a pile of cooperative cocoa sacks on the warehouse shed blocked their direct line of sight. Nonetheless, they could hear the driver and his mate shouting back and forth as they opened the steaming bonnet to investigate the fault."
            )
        }
        else -> null
    }
}

@Composable
fun EnglishPassageCard(question: Question, scaleFactor: Float, initiallyExpanded: Boolean = true) {
    val passage = getEnglishPassage(question) ?: return
    var expanded by remember(question.id) { mutableStateOf(initiallyExpanded) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .testTag("english_passage_card_${question.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Book,
                        contentDescription = "Reading Passage",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = passage.title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = (14 * scaleFactor).sp
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                Spacer(modifier = Modifier.height(10.dp))
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(12.dp)
                ) {
                    Text(
                        text = passage.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = (20 * scaleFactor).sp,
                        fontStyle = if (passage.title.contains("Literature")) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
                        fontSize = (13.5 * scaleFactor).sp
                    )
                }
            }
        }
    }
}


// ==========================================
// FRENCH COMPREHENSION HANDLING
// ==========================================

data class FrenchPassage(val title: String, val content: String)

fun getFrenchPassage(question: Question): FrenchPassage? {
    if (question.subjectId != 7) return null
    val qText = question.questionText.lowercase()
    val topic = question.topic.lowercase()
    return when {
        topic.contains("texte 1") || qText.contains("texte 1") || qText.contains("famille tandoh") -> {
            FrenchPassage(
                title = "Texte 1: La Famille de Nana Kwame",
                content = "Nana Kwame parle de sa famille à sa nouvelle correspondante sur Instagram. Lisez son message et répondez aux questions.\n\n" +
                        "Je m'appelle Nana Kwame. Je suis d'une famille nombreuse. Nous sommes cinq frères et deux sœurs. Mes frères s'appellent Kojo, Kwamena, Fiifi et Yaw. Mes sœurs sont Selina et Rosaline, la cadette, qui est née juste après moi. Elles sont toutes les deux infirmières. Les trois premiers frères sont tous hommes d'affaires. Yaw et moi sommes étudiants.\n\n" +
                        "Mes parents viennent de Mampong, près de Kumasi. Mais nous habitons à Winneba. Mon père, M. Tandoh, est médecin comme mon grand-père maternel. Ma mère, Mme Tandoh, est avocate à Swedru."
            )
        }
        topic.contains("texte 2") || qText.contains("texte 2") || qText.contains("allô, rebecca") -> {
            FrenchPassage(
                title = "Texte 2: Dialogue entre Pierre et Rebecca",
                content = "Pierre fixe un rendez-vous avec son amie, Rebecca. Il l'invite à faire du sport avec lui. Lisez le dialogue et répondez aux questions.\n\n" +
                        "Pierre : Allô, Rebecca!\n" +
                        "Rebecca : Allô, Pierre! Comment ça va?\n" +
                        "Pierre : Je me porte bien. Et toi?\n" +
                        "Rebecca : Ça va bien.\n" +
                        "Pierre : Tu es libre ce samedi?\n" +
                        "Rebecca : Non, je dois aller au marché, et après au cinéma le soir.\n" +
                        "Pierre : Je voulais t'inviter au terrain de sport.\n" +
                        "Rebecca : Pour faire quoi?\n" +
                        "Pierre : Jouer au volley-ball, au basket-ball ou au badminton.\n" +
                        "Rebecca : Mais je n'aime pas le sport.\n" +
                        "Pierre : Pourtant tu joues au tennis...\n" +
                        "Rebecca : Non, c'est ma sœur Anastasia qui joue au tennis. Moi, j'aime plutôt écouter de la musique et danser. Je danse la salsa avec Joujou tous les week-ends.\n" +
                        "Pierre : Ah bon! Moi, je n'aime pas danser. Alors, à la prochaine!"
            )
        }
        topic.contains("texte 3") || qText.contains("texte 3") || qText.contains("atsu") -> {
            FrenchPassage(
                title = "Texte 3: Routine Quotidienne d'Atsu",
                content = "Atsu explique à son cousin sur WhatsApp pourquoi il est toujours en retard pour les cours. Lisez le texte et répondez aux questions.\n\n" +
                        "C'est vrai que je suis toujours en retard au cours. Voici pourquoi.\n\n" +
                        "Je me lève de bonne heure. À cinq heures, je balaie la cour et le salon. À six heures moins le quart, je vais chercher de l'eau à la rivière. Puis, je fais la vaisselle. Ensuite, je lave mon petit frère avant de me laver.\n\n" +
                        "Vers sept heures, nous prenons le petit déjeuner. À sept heures et demie, j'emmène mon petit frère à son école avant d'arriver à l'école à pied."
            )
        }
        topic.contains("texte 4") || qText.contains("texte 4") || qText.contains("rentrée") -> {
            FrenchPassage(
                title = "Texte 4: Le Jour de la Rentrée",
                content = "Un journaliste raconte le comportement des élèves le jour de la rentrée. Lisez le texte et répondez aux questions.\n\n" +
                        "Le jour de la rentrée.\n\n" +
                        "Après les vacances, les élèves sont tristes quand ils retournent à l'école. C'est fini, le temps passé à jouer toute la journée avec des amis. Ils quittent leurs parents et amis pour aller à l'école.\n\n" +
                        "Le jour de la rentrée, certains élèves prennent le bus. D'autres arrivent en taxi. Ceux qui habitent près de l'école arrivent un peu fatigués, à vélo ou à pied.\n\n" +
                        "Tous les apprenants sont contents de se retrouver pour continuer les études. Alors, ils s'embrassent et se racontent des histoires drôles tout en riant."
            )
        }
        topic.contains("texte 5") || qText.contains("partie iii") || qText.contains("korley") -> {
            FrenchPassage(
                title = "Texte 5: Korley et son ami",
                content = "Complétez le passage suivant avec les mots qui conviennent le plus en noircissant la lettre de la réponse juste.\n\n" +
                        "Korley et son ami.\n\n" +
                        "Korley est un garçon qui (31) une école primaire (32) beaucoup de parents envoient leurs enfants. Korley veut toujours arriver (33) avance à l'école. Tous les jours, il se lève tôt (34) faire le nettoyage (35) son frère. (36), il se prépare et après le petit déjeuner, il quitte la maison.\n\n" +
                        "En route, il appelle son ami. « Jima, tu (37) là ? » « Oui, et je suis prêt », (38) Jima. Le moment de sortir et les deux marchent vers l'arrêt.\n\n" +
                        "Après les cours, quand (39) ouvre la bibliothèque, Korley et Jima, les deux meilleurs élèves (40) la classe y vont. Là-bas, ils font leurs devoirs avant de rentrer."
            )
        }
        else -> null
    }
}

@Composable
fun FrenchPassageCard(question: Question, scaleFactor: Float, initiallyExpanded: Boolean = true) {
    val passage = getFrenchPassage(question) ?: return
    var expanded by remember(question.id) { mutableStateOf(initiallyExpanded) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .testTag("french_passage_card_${question.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Book,
                        contentDescription = "Reading Passage",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = passage.title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontSize = (14 * scaleFactor).sp
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f))
                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(12.dp)
                ) {
                    Text(
                        text = passage.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = (20 * scaleFactor).sp,
                        fontSize = (13.5 * scaleFactor).sp
                    )
                }
            }
        }
    }
}


// Helper to map index to standard school exam parts like Q1, Q2, etc.
fun getTheoryLabel(question: Question, fallbackIndex: Int = -1): String {
    val text = question.questionText.trim()
    if (text.startsWith("Question", ignoreCase = true)) {
        val parts = text.split(Regex("\\s+"))
        if (parts.size > 1) {
            val numStr = parts[1].filter { it.isDigit() }
            if (numStr.isNotEmpty()) {
                return "Q$numStr"
            }
        }
    }
    return if (fallbackIndex >= 0) "Q${fallbackIndex + 1}" else "Q"
}


// ==========================================
// EXAM SESSION SCREEN (COUNTDOWN & QUESTIONS)
// ==========================================
@Composable
fun ExamSessionScreen(
    viewModel: AppViewModel,
    session: ExamSession,
    onBackToDashboard: () -> Unit
) {
    val scaleFactor = viewModel.fontSizeMultiplier.value
    val remaining = viewModel.examTimeRemaining.value
    
    var currentObjectiveIndex by remember { mutableStateOf(0) }
    var currentTheoryIndex by remember { mutableStateOf(0) }

    var showExitConfirmDialog by remember { mutableStateOf(false) }
    
    // Warn students with interactive dialog popups as time approaches zero
    var hasShownFiveMinWarning by remember { mutableStateOf(false) }
    var hasShownOneMinWarning by remember { mutableStateOf(false) }
    
    if (remaining in 240..300 && !hasShownFiveMinWarning) {
        AlertDialog(
            onDismissRequest = { hasShownFiveMinWarning = true },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("⚠️ 5 Minutes Remaining!")
                }
            },
            text = { Text("Attention Student: You have less than 5 minutes remaining in this section. Please make sure to complete all answers and prepare to finalize.") },
            confirmButton = {
                Button(onClick = { hasShownFiveMinWarning = true }) {
                    Text("I'm on it!")
                }
            }
        )
    }
    
    if (remaining in 1..60 && !hasShownOneMinWarning) {
        AlertDialog(
            onDismissRequest = { hasShownOneMinWarning = true },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("🚨 1 Minute Remaining!")
                }
            },
            text = { Text("CRITICAL WARNING: Under 1 minute left! The system will automatically submit your answers when the timer hits zero.") },
            confirmButton = {
                Button(
                    onClick = { hasShownOneMinWarning = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text("Understood")
                }
            }
        )
    }

    if (showExitConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showExitConfirmDialog = false },
            title = { Text("Exit and Cancel Exam?") },
            text = { Text("Are you sure you want to exit and cancel this active exam session? All answers typed so far will be discarded, and this session will be removed from your profile records.") },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirmDialog = false
                        viewModel.cancelActiveSession()
                        onBackToDashboard()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text("Exit & Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirmDialog = false }) {
                    Text("Keep Writing")
                }
            }
        )
    }
    
    // Header color-changing timer (Green -> Yellow -> Red)
    val timerColor = when {
        remaining > 600 -> PrimaryColor // >10 min
        remaining > 180 -> SecondaryColor // >3 min
        else -> Color.Red
    }

    val minutes = remaining / 60
    val seconds = remaining % 60
    val formattedTime = String.format("%02d:%02d", minutes, seconds)

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // Timer & Status Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Exam In Progress 📝",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = (16 * scaleFactor).sp
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        var showTimerDetailDialog by remember { mutableStateOf(false) }
                        if (showTimerDetailDialog) {
                            AlertDialog(
                                onDismissRequest = { showTimerDetailDialog = false },
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.Timer, contentDescription = null, tint = PrimaryColor)
                                        Text("Exam Countdown Timer")
                                    }
                                },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("This exam follows official WAEC BECE standards with separate time tracking per section:", fontSize = (13 * scaleFactor).sp)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("📝 Objectives section:", fontWeight = FontWeight.Medium)
                                            Text(
                                                text = String.format("%02d:%02d", viewModel.objectiveTimeRemaining.value / 60, viewModel.objectiveTimeRemaining.value % 60),
                                                fontWeight = FontWeight.Bold,
                                                color = if (viewModel.objectiveTimeRemaining.value <= 300) Color.Red else PrimaryColor
                                            )
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("✍️ Theory section:", fontWeight = FontWeight.Medium)
                                            Text(
                                                text = String.format("%02d:%02d", viewModel.theoryTimeRemaining.value / 60, viewModel.theoryTimeRemaining.value % 60),
                                                fontWeight = FontWeight.Bold,
                                                color = if (viewModel.theoryTimeRemaining.value <= 300) Color.Red else PrimaryColor
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = if (viewModel.isObjectivesSection.value) "You are currently writing the Objectives section." else "You are currently writing the Theory section.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = { showTimerDetailDialog = false }) {
                                        Text("Dismiss")
                                    }
                                }
                            )
                        }

                        // Interactive Play/Pause Button
                        IconButton(
                            onClick = {
                                if (viewModel.isTimerRunning.value) {
                                    viewModel.pauseTimer()
                                } else {
                                    viewModel.startTimer()
                                }
                            },
                            modifier = Modifier.testTag("toggle_timer_button").size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (viewModel.isTimerRunning.value) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (viewModel.isTimerRunning.value) "Pause or Resume Timer" else "Resume Timer",
                                tint = timerColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .background(timerColor.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                .border(1.dp, timerColor.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                .clickable { showTimerDetailDialog = true }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = formattedTime,
                                color = timerColor,
                                fontWeight = FontWeight.Black,
                                style = MaterialTheme.typography.titleMedium,
                                fontSize = (18 * scaleFactor).sp
                            )
                        }

                        IconButton(
                            onClick = { showExitConfirmDialog = true },
                            modifier = Modifier.testTag("cancel_exam_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cancel/Exit Exam",
                                tint = Color.Red
                            )
                        }
                    }
                }

                if (remaining in 1..600) {
                    val alertMessage = if (remaining <= 180) {
                        "⚠️ CRITICAL WARNING: Under 3 minutes remaining! Complete and submit your work immediately!"
                    } else {
                        "⚠️ WARNING: Low Time Remaining! Less than 10 minutes left for this section."
                    }
                    val alertBgColor = if (remaining <= 180) Color(0xFF2E1E1E) else Color(0xFF2E2E20)
                    val alertTextColor = if (remaining <= 180) ErrorColor else Color(0xFFD4A060)
                    val alertBorderColor = if (remaining <= 180) ErrorColor else Color(0xFFD4A060)
                    
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .background(alertBgColor, RoundedCornerShape(12.dp))
                            .border(1.dp, alertBorderColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Low Time Warning",
                                tint = alertTextColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = alertMessage,
                                color = alertTextColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = (11 * scaleFactor).sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Section selectors (Objective vs Theory)
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Button(
                        onClick = { 
                            viewModel.isObjectivesSection.value = true 
                            viewModel.examTimeRemaining.value = viewModel.objectiveTimeRemaining.value
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sec_objective_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (viewModel.isObjectivesSection.value) PrimaryColor else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (viewModel.isObjectivesSection.value) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text("Objectives")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { 
                            viewModel.isObjectivesSection.value = false 
                            viewModel.examTimeRemaining.value = viewModel.theoryTimeRemaining.value
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sec_theory_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (!viewModel.isObjectivesSection.value) PrimaryColor else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (!viewModel.isObjectivesSection.value) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text("Theory")
                    }
                }
            }
        }
    ) { padding ->
        if (viewModel.isObjectivesSection.value) {
            // Objectives section
            if (viewModel.activeObjectives.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No objectives questions available.", fontSize = (16 * scaleFactor).sp)
                }
            } else {
                val safeObjectiveIndex = currentObjectiveIndex.coerceIn(0, viewModel.activeObjectives.size - 1)
                val q = viewModel.activeObjectives[safeObjectiveIndex]
                
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 32.dp, top = 16.dp)
                ) {
                    // Visual Progress indicator
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Question ${safeObjectiveIndex + 1} of ${viewModel.activeObjectives.size}",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PrimaryColor,
                                    fontSize = (16 * scaleFactor).sp
                                )
                                Text(
                                    text = "${((safeObjectiveIndex + 1) * 100) / viewModel.activeObjectives.size}% Completed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = (12 * scaleFactor).sp
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { (safeObjectiveIndex + 1).toFloat() / viewModel.activeObjectives.size },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                color = PrimaryColor,
                                trackColor = PrimaryColor.copy(alpha = 0.15f)
                            )
                        }
                    }

                    // Passage Cards (if applicable)
                    item {
                        EnglishPassageCard(q, scaleFactor, initiallyExpanded = true)
                        FrenchPassageCard(q, scaleFactor, initiallyExpanded = true)
                    }

                    // Question Card
                    item {
                        AnimatedContent(
                            targetState = safeObjectiveIndex,
                            transitionSpec = {
                                if (targetState > initialState) {
                                    (slideInHorizontally(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ) { width -> (width * 0.4f).toInt() } + fadeIn(animationSpec = tween(400)) + scaleIn(
                                        initialScale = 0.88f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )).togetherWith(
                                        slideOutHorizontally(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        ) { width -> -(width * 0.4f).toInt() } + fadeOut(animationSpec = tween(200)) + scaleOut(
                                            targetScale = 0.88f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    )
                                } else {
                                    (slideInHorizontally(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ) { width -> -(width * 0.4f).toInt() } + fadeIn(animationSpec = tween(400)) + scaleIn(
                                        initialScale = 0.88f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )).togetherWith(
                                        slideOutHorizontally(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        ) { width -> (width * 0.4f).toInt() } + fadeOut(animationSpec = tween(200)) + scaleOut(
                                            targetScale = 0.88f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    )
                                }.using(
                                    SizeTransform(clip = false)
                                )
                            },
                            label = "objective_question_animation"
                        ) { targetIndex ->
                            val qTarget = viewModel.activeObjectives[targetIndex]
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = qTarget.questionText,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontSize = (16 * scaleFactor).sp
                                    )

                                    Spacer(modifier = Modifier.height(16.dp))

                                    // Options A, B, C, D
                                    listOf(
                                        Pair("A", qTarget.optionA),
                                        Pair("B", qTarget.optionB),
                                        Pair("C", qTarget.optionC),
                                        Pair("D", qTarget.optionD)
                                    ).forEach { (opt, text) ->
                                        text?.let {
                                            val isSelected = viewModel.userAnswers[qTarget.id] == opt
                                            
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { viewModel.userAnswers[qTarget.id] = opt }
                                                    .testTag("q_${qTarget.id}_option_${opt}")
                                                    .background(
                                                        color = if (isSelected) PrimaryColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f),
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                    .border(
                                                        width = if (isSelected) 2.dp else 1.dp,
                                                        color = if (isSelected) PrimaryColor else MaterialTheme.colorScheme.outlineVariant,
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                    .padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                // Modern styled letter badge instead of standard RadioButton
                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .background(
                                                            color = if (isSelected) PrimaryColor else MaterialTheme.colorScheme.surfaceVariant,
                                                            shape = RoundedCornerShape(8.dp)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = opt,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        fontSize = (13 * scaleFactor).sp
                                                    )
                                                }
                                                
                                                Spacer(modifier = Modifier.width(12.dp))
                                                
                                                Text(
                                                    text = it,
                                                    fontSize = (14 * scaleFactor).sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = "Selected",
                                                        tint = PrimaryColor,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(10.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Navigation buttons
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Back Button
                            OutlinedButton(
                                onClick = { if (safeObjectiveIndex > 0) currentObjectiveIndex-- },
                                enabled = safeObjectiveIndex > 0,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("prev_objective_button")
                            ) {
                                Icon(Icons.Default.ArrowBack, null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Previous")
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            // Next / Action Button
                            if (safeObjectiveIndex < viewModel.activeObjectives.size - 1) {
                                Button(
                                    onClick = { currentObjectiveIndex++ },
                                    modifier = Modifier
                                        .weight(1.5f)
                                        .height(48.dp)
                                        .testTag("next_objective_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryColor)
                                ) {
                                    Text("Next Question")
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.Default.ArrowForward, null)
                                }
                            } else {
                                // Last question
                                if (viewModel.activeTheory.isNotEmpty()) {
                                    Button(
                                        onClick = { viewModel.isObjectivesSection.value = false },
                                        modifier = Modifier
                                            .weight(1.5f)
                                            .height(48.dp)
                                            .testTag("go_to_theory_section"),
                                        colors = ButtonDefaults.buttonColors(containerColor = SecondaryColor)
                                    ) {
                                        Text("Proceed to Theory")
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(Icons.Default.ArrowForward, null)
                                    }
                                } else {
                                    Button(
                                        onClick = { viewModel.submitExam() },
                                        modifier = Modifier
                                            .weight(1.5f)
                                            .height(48.dp)
                                            .testTag("submit_exam_button"),
                                        colors = ButtonDefaults.buttonColors(containerColor = SecondaryColor)
                                    ) {
                                        Text("Finalize & Submit")
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(Icons.Default.Check, null)
                                    }
                                }
                            }
                        }
                    }

                    // Question Map / Grid at the bottom (Scrollable Row)
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Objectives: Question Navigation Map",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(viewModel.activeObjectives.size) { mapIndex ->
                                        val qMap = viewModel.activeObjectives[mapIndex]
                                        val isAnswered = viewModel.userAnswers[qMap.id] != null
                                        val isCurrent = mapIndex == safeObjectiveIndex
                                        
                                        val containerCol = when {
                                            isCurrent -> PrimaryColor
                                            isAnswered -> PrimaryColor.copy(alpha = 0.25f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                        
                                        val contentCol = when {
                                            isCurrent -> Color.White
                                            isAnswered -> PrimaryColor
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }

                                        val borderStroke = if (isCurrent) {
                                            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                        } else if (isAnswered) {
                                            BorderStroke(1.dp, PrimaryColor)
                                        } else {
                                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        }

                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .background(containerCol, RoundedCornerShape(8.dp))
                                                .border(borderStroke, RoundedCornerShape(8.dp))
                                                .clickable { currentObjectiveIndex = mapIndex }
                                                .testTag("nav_map_objective_$mapIndex"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${mapIndex + 1}",
                                                fontWeight = FontWeight.Bold,
                                                color = contentCol,
                                                fontSize = 14.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Theory section
            if (viewModel.activeTheory.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("Theory has no questions for this subject.", fontSize = (16 * scaleFactor).sp)
                        Button(
                            onClick = { viewModel.submitExam() },
                            modifier = Modifier.testTag("submit_exam_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = SecondaryColor)
                        ) {
                            Text("Finalize & Submit Exam")
                        }
                    }
                }
            } else {
                val safeTheoryIndex = currentTheoryIndex.coerceIn(0, viewModel.activeTheory.size - 1)
                val q = viewModel.activeTheory[safeTheoryIndex]

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // A. Fixed Header & Progress Indicator
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Theory Question ${getTheoryLabel(q, safeTheoryIndex)}", // Arranged numbers in order
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = TertiaryColor,
                                fontSize = (16 * scaleFactor).sp
                            )
                            Text(
                                text = "${((safeTheoryIndex + 1) * 100) / viewModel.activeTheory.size}% Completed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = (12 * scaleFactor).sp
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (safeTheoryIndex + 1).toFloat() / viewModel.activeTheory.size },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = TertiaryColor,
                            trackColor = TertiaryColor.copy(alpha = 0.15f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // B. Fixed Questions Container (Does not move or resize)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp) // Increased stable height to give more room
                            .background(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .testTag("theory_questions_container")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            // Question content aligned to left with a fixed header and scrollable body
                            AnimatedContent(
                                targetState = safeTheoryIndex,
                                transitionSpec = {
                                    if (targetState > initialState) {
                                        (slideInHorizontally(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ) { width -> (width * 0.4f).toInt() } + fadeIn(animationSpec = tween(400)) + scaleIn(
                                            initialScale = 0.88f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )).togetherWith(
                                            slideOutHorizontally(
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMedium
                                                )
                                            ) { width -> -(width * 0.4f).toInt() } + fadeOut(animationSpec = tween(200)) + scaleOut(
                                                targetScale = 0.88f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMedium
                                                )
                                            )
                                        )
                                    } else {
                                        (slideInHorizontally(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ) { width -> -(width * 0.4f).toInt() } + fadeIn(animationSpec = tween(400)) + scaleIn(
                                            initialScale = 0.88f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )).togetherWith(
                                            slideOutHorizontally(
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMedium
                                                )
                                            ) { width -> (width * 0.4f).toInt() } + fadeOut(animationSpec = tween(200)) + scaleOut(
                                                targetScale = 0.88f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMedium
                                                )
                                            )
                                        )
                                    }.using(
                                        SizeTransform(clip = false)
                                    )
                                },
                                label = "theory_question_animation",
                                modifier = Modifier.fillMaxSize()
                            ) { targetIndex ->
                                val qTarget = viewModel.activeTheory[targetIndex]
                                val parsedParts = parseGeneralTheoryQuestion(qTarget.questionText, targetIndex, isMathematics = qTarget.subjectId == 1)
                                val questionNumberPart = parsedParts.firstOrNull { it.second == 0 }

                                Column(modifier = Modifier.fillMaxSize()) {
                                    // 1. STICKY / FIXED Question Number & Marks
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = questionNumberPart?.first ?: "Question ${targetIndex + 1}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = (16.5 * scaleFactor).sp,
                                            color = TertiaryColor,
                                            textAlign = TextAlign.Left
                                        )
                                        Text(
                                            text = "(${qTarget.totalMarks} Marks)",
                                            fontWeight = FontWeight.Bold,
                                            color = TertiaryColor.copy(alpha = 0.8f),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontSize = (12 * scaleFactor).sp
                                        )
                                    }

                                    // Subtle horizontal line/divider separating sticky header from scrollable questions
                                    HorizontalDivider(
                                        modifier = Modifier.padding(bottom = 8.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                        thickness = 1.dp
                                    )

                                    // 2. SCROLLABLE Questions & Passages
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        // Passage Cards (if applicable) scroll with the questions
                                        EnglishPassageCard(qTarget, scaleFactor, initiallyExpanded = true)
                                        FrenchPassageCard(qTarget, scaleFactor, initiallyExpanded = true)

                                        parsedParts.forEach { (partText, indent) ->
                                            if (indent != 0) {
                                                val paddingStart = when (indent) {
                                                    1 -> 8.dp
                                                    2 -> 24.dp
                                                    else -> 8.dp
                                                }
                                                val isSubSub = indent == 2

                                                Text(
                                                    text = partText,
                                                    fontWeight = if (isSubSub) FontWeight.Normal else FontWeight.SemiBold,
                                                    fontSize = if (isSubSub) (14 * scaleFactor).sp else (15 * scaleFactor).sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    textAlign = TextAlign.Left,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = paddingStart, top = 2.dp, bottom = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // C. Fixed Answer TextBox (Doesn't move!)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        var theoryText by remember(q.id) { mutableStateOf(viewModel.userAnswers[q.id] ?: "") }

                        OutlinedTextField(
                            value = theoryText,
                            onValueChange = {
                                theoryText = it
                                viewModel.userAnswers[q.id] = it
                            },
                            label = { Text("Type your comprehensive BECE theory answer here") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp) // Reduced height for non-moving layout
                                .testTag("q_${q.id}_theory_input"),
                            singleLine = false,
                            maxLines = 6
                        )

                        // OCR scan button with camera or file selector option
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            var ocrAttached by remember(q.id) { mutableStateOf(false) }
                            var showSourceDialog by remember { mutableStateOf(false) }
                            
                            val galleryLauncher = rememberLauncherForActivityResult(
                                contract = ActivityResultContracts.GetContent()
                            ) { uri: Uri? ->
                                if (uri != null) {
                                    ocrAttached = true
                                    val simulatedScan = q.modelAnswer?.take(180) ?: "Scanned handwritten answer successfully from gallery photo..."
                                    theoryText = simulatedScan
                                    viewModel.userAnswers[q.id] = simulatedScan
                                }
                            }
                            
                            val cameraLauncher = rememberLauncherForActivityResult(
                                contract = ActivityResultContracts.TakePicturePreview()
                            ) { bitmap: Bitmap? ->
                                if (bitmap != null) {
                                    ocrAttached = true
                                    val simulatedScan = q.modelAnswer?.take(180) ?: "Scanned handwritten answer successfully from camera photo..."
                                    theoryText = simulatedScan
                                    viewModel.userAnswers[q.id] = simulatedScan
                                }
                            }
                            
                            if (showSourceDialog) {
                                AlertDialog(
                                    onDismissRequest = { showSourceDialog = false },
                                    title = { Text("Select Photo Source") },
                                    text = { Text("How would you like to attach your handwritten solution for OCR scanning?") },
                                    confirmButton = {
                                        Button(
                                            onClick = {
                                                showSourceDialog = false
                                                cameraLauncher.launch()
                                            }
                                        ) {
                                            Icon(Icons.Default.PhotoCamera, null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Use Camera")
                                        }
                                    },
                                    dismissButton = {
                                        Button(
                                            onClick = {
                                                showSourceDialog = false
                                                galleryLauncher.launch("image/*")
                                            }
                                        ) {
                                            Icon(Icons.Default.PhotoLibrary, null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Upload from Gallery")
                                        }
                                    }
                                )
                            }

                            TextButton(
                                onClick = { showSourceDialog = true },
                                modifier = Modifier.testTag("q_${q.id}_scan_momo")
                            ) {
                                Icon(Icons.Default.PhotoCamera, null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (ocrAttached || theoryText.isNotEmpty()) "OCR Photo Attached! ✅" else "Attach Handwritten Solution Photo (OCR Scan)")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // D. Fixed Previous/Next Buttons and Navigation Map (Doesn't move!)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Back Button
                            OutlinedButton(
                                onClick = { if (safeTheoryIndex > 0) currentTheoryIndex-- },
                                enabled = safeTheoryIndex > 0,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("prev_theory_button")
                            ) {
                                Icon(Icons.Default.ArrowBack, null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Previous")
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            // Next / Action Button
                            if (safeTheoryIndex < viewModel.activeTheory.size - 1) {
                                Button(
                                    onClick = { currentTheoryIndex++ },
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(48.dp)
                                        .testTag("next_theory_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = TertiaryColor)
                                ) {
                                    Text("Next")
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.Default.ArrowForward, null)
                                }
                            } else {
                                Button(
                                    onClick = { viewModel.submitExam() },
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(48.dp)
                                        .testTag("submit_exam_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = SecondaryColor)
                                ) {
                                    Text("Submit Exam")
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.Default.Check, null)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Left-aligned horizontal Question Navigation Map (Rearranged numbers in order)
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                        ) {
                            items(viewModel.activeTheory.size) { mapIndex ->
                                val qMap = viewModel.activeTheory[mapIndex]
                                val isAnswered = viewModel.userAnswers[qMap.id]?.isNotEmpty() == true
                                val isCurrent = mapIndex == safeTheoryIndex

                                val containerCol = when {
                                    isCurrent -> TertiaryColor
                                    isAnswered -> TertiaryColor.copy(alpha = 0.25f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }

                                val contentCol = when {
                                    isCurrent -> Color.White
                                    isAnswered -> TertiaryColor
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }

                                val borderStroke = if (isCurrent) {
                                    BorderStroke(2.dp, TertiaryColor)
                                } else if (isAnswered) {
                                    BorderStroke(1.dp, TertiaryColor)
                                } else {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                }

                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(containerCol, RoundedCornerShape(8.dp))
                                        .border(borderStroke, RoundedCornerShape(8.dp))
                                        .clickable { currentTheoryIndex = mapIndex }
                                        .testTag("nav_map_theory_$mapIndex"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = getTheoryLabel(qMap, mapIndex),
                                        fontWeight = FontWeight.Bold,
                                        color = contentCol,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


// ==========================================
// PERFORMANCE REPORT CARD (RESULTS SHEET)
// ==========================================
@Composable
fun ReportCardScreen(
    viewModel: AppViewModel,
    session: ExamSession,
    onBackToDashboard: () -> Unit
) {
    val scaleFactor = viewModel.fontSizeMultiplier.value
    val coroutineScope = rememberCoroutineScope()
    var showExplanationDialog by remember { mutableStateOf(false) }
    var explanationTitle by remember { mutableStateOf("") }
    var explanationText by remember { mutableStateOf("") }
    var isLoadingExplanation by remember { mutableStateOf(false) }
    
    val percentage = session.percentage.toInt()
    val indicatorColor = when {
        percentage >= 70 -> PrimaryColor // Ready (Green)
        percentage >= 45 -> SecondaryColor // Warning (Yellow)
        else -> Color.Red // Critical (Red)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // Grand Heading
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = indicatorColor.copy(alpha = 0.12f))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Official BECE Grade Report Card 🎓",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = indicatorColor,
                        fontSize = (18 * scaleFactor).sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = session.grade,
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Black,
                        color = indicatorColor,
                        fontSize = (72 * scaleFactor).sp
                    )

                    Text(
                        text = "Score: $percentage% (" + when (session.grade) {
                            "A1" -> "Excellent"
                            "B2" -> "Very Good"
                            "B3" -> "Good"
                            "C4", "C5", "C6" -> "Credit"
                            "D7", "E8" -> "Pass"
                            else -> "Fail"
                        } + ")",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge,
                        fontSize = (20 * scaleFactor).sp
                    )
                }
            }
        }

        // Section Breakdown Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Objectives", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${session.objectiveScore.toInt()} Marks", fontWeight = FontWeight.Bold, fontSize = (16 * scaleFactor).sp)
                        Text("Objectives (50%)", style = MaterialTheme.typography.bodySmall, fontSize = (11 * scaleFactor).sp)
                    }
                }

                Card(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Theory", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${String.format("%.1f", session.theoryScore)} Marks", fontWeight = FontWeight.Bold, fontSize = (16 * scaleFactor).sp)
                        Text("Theory (50%)", style = MaterialTheme.typography.bodySmall, fontSize = (11 * scaleFactor).sp)
                    }
                }
            }
        }

        // BECE Readiness Indicators
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, indicatorColor)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(indicatorColor, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("BECE Readiness Status:", fontWeight = FontWeight.Bold, fontSize = (14 * scaleFactor).sp)
                        Text(
                            text = when {
                                percentage >= 70 -> "High Green. You are fully prepared to pass the official examination with honors!"
                                percentage >= 45 -> "Yellow Warning. You have passed, but focus on study summaries to convert credits to A1."
                                else -> "Critical Red. Needs intensive drill revisions and chat bot review prior to the official exams!"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = (12 * scaleFactor).sp
                        )
                    }
                }
            }
        }

        // Solutions Breakdown title
        item {
            Text(
                text = "Detailed AI-Annotated Explanations",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                fontSize = (18 * scaleFactor).sp
            )
        }

        // List objectives/theory evaluation (simulating what we stored in StudentAnswers)
        // For prototype, we show all questions and can view explanations.
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // MCQ Solutions
                viewModel.activeObjectives.forEachIndexed { index, q ->
                    val resp = viewModel.userAnswers[q.id] ?: ""
                    val isCorrect = resp.trim().equals(q.correctAnswer?.trim(), ignoreCase = true)

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Objective Q${index + 1}", fontWeight = FontWeight.Bold, fontSize = (13 * scaleFactor).sp)
                                Box(
                                    modifier = Modifier
                                        .background(if (isCorrect) PrimaryColor.copy(alpha = 0.15f) else Color.Red.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(if (isCorrect) "Correct" else "Wrong", color = if (isCorrect) PrimaryColor else Color.Red, fontWeight = FontWeight.Bold, fontSize = (10 * scaleFactor).sp)
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            EnglishPassageCard(q, scaleFactor, initiallyExpanded = false)
                            FrenchPassageCard(q, scaleFactor, initiallyExpanded = false)
                            Text(q.questionText, style = MaterialTheme.typography.bodyMedium, fontSize = (14 * scaleFactor).sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Your Answer: $resp • Correct Answer: ${q.correctAnswer}", fontWeight = FontWeight.SemiBold, fontSize = (12 * scaleFactor).sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Explanation: ${q.explanation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = (12 * scaleFactor).sp)
                            
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    explanationTitle = "AI Lesson: Objective Q${index + 1}"
                                    explanationText = ""
                                    isLoadingExplanation = true
                                    showExplanationDialog = true
                                    coroutineScope.launch {
                                        try {
                                            val prompt = "You are an expert junior high school teacher in Ghana preparing students for the BECE exams. " +
                                                    "Explain the following question and its solution clearly, breaking it down so a JHS 3 student can understand. " +
                                                    "Here is the question:\n\"${q.questionText}\"\n" +
                                                    "Options:\nA) ${q.optionA}\nB) ${q.optionB}\nC) ${q.optionC}\nD) ${q.optionD}\n" +
                                                    "Correct Answer: ${q.correctAnswer}\n" +
                                                    "Official Brief Explanation: ${q.explanation ?: ""}\n" +
                                                    "Provide a friendly, encouraging, step-by-step lesson explaining why the correct option is the best answer, and why the other options are not correct."
                                            val response = com.example.data.GeminiService.getChatResponse(prompt, emptyList())
                                            explanationText = response
                                        } catch (e: Exception) {
                                            explanationText = "💡 **JHS Lesson Guide (Offline Mode)**\n\n${q.explanation ?: "Please review the Ghanaian BECE curriculum guide."}\n\n*(Note: Real-time interactive AI assistant is currently offline. To enjoy personalized lessons, please ensure your device is connected to the internet.)*"
                                        } finally {
                                            isLoadingExplanation = false
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Let JHS AI Explain This", fontSize = (12 * scaleFactor).sp)
                            }
                        }
                    }
                }

                // Theory Solutions
                viewModel.activeTheory.forEachIndexed { index, q ->
                    val resp = viewModel.userAnswers[q.id] ?: ""

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            val answerObj = viewModel.activeSessionAnswers.find { it.questionId == q.id }
                            val marksAwarded = answerObj?.marksAwarded ?: 0.0
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Theory ${getTheoryLabel(q, index)}", fontWeight = FontWeight.Bold, fontSize = (14 * scaleFactor).sp)
                                Badge(containerColor = TertiaryColor.copy(alpha = 0.15f)) {
                                    Text(
                                        text = "$marksAwarded / ${q.totalMarks} Marks",
                                        color = TertiaryColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            EnglishPassageCard(q, scaleFactor, initiallyExpanded = false)
                            FrenchPassageCard(q, scaleFactor, initiallyExpanded = false)
                            Text(q.questionText, style = MaterialTheme.typography.bodyMedium, fontSize = (14 * scaleFactor).sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Your Submitted Answer:", fontWeight = FontWeight.Bold, fontSize = (12 * scaleFactor).sp)
                            Text(resp.ifBlank { "[No Answer Provided]" }, style = MaterialTheme.typography.bodySmall, fontSize = (12 * scaleFactor).sp)
                            
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Official Model Answer:", fontWeight = FontWeight.Bold, fontSize = (12 * scaleFactor).sp)
                            Text(q.modelAnswer ?: "", style = MaterialTheme.typography.bodySmall, color = PrimaryColor, fontSize = (12 * scaleFactor).sp)

                            val aiFeedbackText = answerObj?.aiFeedback ?: "AI is computing detailed rubric breakdown..."
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Detailed JHS AI Examiner Feedback:", fontWeight = FontWeight.Bold, color = TertiaryColor, fontSize = (12 * scaleFactor).sp)
                            Box(
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = aiFeedbackText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = (12 * scaleFactor).sp
                                )
                            }
                            
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    explanationTitle = "AI Lesson: Theory ${getTheoryLabel(q, index)}"
                                    explanationText = ""
                                    isLoadingExplanation = true
                                    showExplanationDialog = true
                                    coroutineScope.launch {
                                        try {
                                            val prompt = "You are an expert junior high school teacher in Ghana preparing students for the BECE exams. " +
                                                    "Explain the following WAEC theory question and its grading rubric clearly, breaking it down so a JHS 3 student can understand. " +
                                                    "Question:\n\"${q.questionText}\"\n" +
                                                    "Student Answer:\n\"$resp\"\n" +
                                                    "Official Model Answer:\n\"${q.modelAnswer ?: ""}\"\n" +
                                                    "Official Marking Scheme Rubric:\n\"${q.markingScheme ?: ""}\"\n" +
                                                    "Your feedback details:\n\"$aiFeedbackText\"\n" +
                                                    "Provide a friendly, highly educational, encouraging review breaking down how to score maximum marks, explaining each point of the model answer/marking scheme, and giving tips for the actual BECE exam."
                                            val response = com.example.data.GeminiService.getChatResponse(prompt, emptyList())
                                            explanationText = response
                                        } catch (e: Exception) {
                                            explanationText = "💡 **Offline Model Answer & Marking Scheme**\n\n**Official Model Answer:**\n${q.modelAnswer ?: "No model answer provided."}\n\n**Official Marking Scheme Rubric:**\n${q.markingScheme ?: "Award marks based on accuracy."}\n\n*(Note: Real-time AI lesson is currently offline. Setup your Gemini API Key in the Secrets panel to activate full interactive chat.)*"
                                        } finally {
                                            isLoadingExplanation = false
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                            ) {
                                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Let JHS AI Explain Marking Scheme", fontSize = (12 * scaleFactor).sp)
                            }
                        }
                    }
                }
            }
        }

        // Return Button
        item {
            Button(
                onClick = onBackToDashboard,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("back_to_dashboard_button")
            ) {
                Text("Return to Home Dashboard")
            }
        }
    }

    if (showExplanationDialog) {
        AlertDialog(
            onDismissRequest = { showExplanationDialog = false },
            title = { Text(explanationTitle, fontWeight = FontWeight.Bold, fontSize = (16 * scaleFactor).sp) },
            text = {
                Box(modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
                    if (isLoadingExplanation) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(color = PrimaryColor)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("JHS AI Examiner is writing a step-by-step curriculum lesson...", style = MaterialTheme.typography.bodyMedium, fontSize = (14 * scaleFactor).sp, textAlign = TextAlign.Center)
                        }
                    } else {
                        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                            Text(explanationText, style = MaterialTheme.typography.bodyMedium, fontSize = (13 * scaleFactor).sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showExplanationDialog = false }) {
                    Text("Understood")
                }
            }
        )
    }
}

data class ConfettiParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val color: Color,
    val size: Float,
    val rotation: Float,
    val rotationSpeed: Float,
    val shape: Int, // 0 = Rect, 1 = Circle, 2 = Triangle
    val alpha: Float = 1.0f,
    val wobble: Float = 0f,
    val wobbleSpeed: Float = 0.1f
)

@Composable
fun ConfettiCelebration(
    modifier: Modifier = Modifier,
    onFinished: () -> Unit
) {
    val particles = remember {
        mutableStateListOf<ConfettiParticle>().apply {
            val colors = listOf(
                PrimaryColor, // Paystack Teal
                Color(0xFFFFD700), // Gold
                Color(0xFFFF4081), // Pink
                Color(0xFF00E5FF), // Cyan
                Color(0xFF7C4DFF), // Purple
                Color(0xFFFFAB40), // Orange
                Color(0xFF4CAF50), // Green
                Color(0xFFE91E63)  // Crimson Rose
            )
            repeat(160) { i ->
                add(
                    ConfettiParticle(
                        x = -100f,
                        y = -100f,
                        vx = 0f,
                        vy = 0f,
                        color = colors.random(),
                        size = (12..28).random().toFloat(),
                        rotation = (0..360).random().toFloat(),
                        rotationSpeed = (-12..12).random().toFloat(),
                        shape = (0..2).random(),
                        alpha = 1.0f,
                        wobble = (0..360).random().toFloat(),
                        wobbleSpeed = (1..5).random().toFloat() * 0.05f
                    )
                )
            }
        }
    }

    var elapsedFrames by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        while (elapsedFrames < 180) { // approx 3 seconds
            kotlinx.coroutines.delay(16)
            for (i in particles.indices) {
                val p = particles[i]
                val fade = if (elapsedFrames > 120) {
                    (1.0f - (elapsedFrames - 120).toFloat() / 60f).coerceIn(0f, 1f)
                } else {
                    1.0f
                }
                particles[i] = p.copy(
                    x = p.x + p.vx + (kotlin.math.sin(p.wobble) * 2f),
                    y = p.y + p.vy + 0.5f, // gravity
                    vx = p.vx * 0.96f, // air drag
                    vy = p.vy * 0.96f,
                    rotation = p.rotation + p.rotationSpeed,
                    alpha = fade,
                    wobble = p.wobble + p.wobbleSpeed
                )
            }
            elapsedFrames++
        }
        onFinished()
    }

    androidx.compose.foundation.Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        
        if (elapsedFrames == 0) {
            for (i in particles.indices) {
                val p = particles[i]
                // Distribute between left-cannon, right-cannon, and ceiling drop
                val launchType = i % 3
                val rx: Float
                val ry: Float
                val rvx: Float
                val rvy: Float
                
                when (launchType) {
                    0 -> { // Left corner cannon shooting up-right
                        rx = 0f
                        ry = height * 0.2f
                        rvx = (10..24).random().toFloat()
                        rvy = (-30..-10).random().toFloat()
                    }
                    1 -> { // Right corner cannon shooting up-left
                        rx = width
                        ry = height * 0.2f
                        rvx = (-24..-10).random().toFloat()
                        rvy = (-30..-10).random().toFloat()
                    }
                    else -> { // Ceiling drop
                        rx = (0..width.toInt()).random().toFloat()
                        ry = -20f
                        rvx = (-3..3).random().toFloat()
                        rvy = (2..8).random().toFloat()
                    }
                }
                
                particles[i] = p.copy(
                    x = rx,
                    y = ry,
                    vx = rvx,
                    vy = rvy
                )
            }
        }

        particles.forEach { p ->
            if (p.y in -50f..height + 50f && p.x in -50f..width + 50f && p.alpha > 0f) {
                drawContext.canvas.save()
                drawContext.canvas.translate(p.x, p.y)
                drawContext.canvas.rotate(p.rotation)
                
                val sizeToDraw = p.size
                when (p.shape) {
                    0 -> { // Rectangle / Ribbon
                        drawRect(
                            color = p.color.copy(alpha = p.alpha),
                            size = androidx.compose.ui.geometry.Size(sizeToDraw, sizeToDraw * 0.5f)
                        )
                    }
                    1 -> { // Circle / Disc
                        drawCircle(
                            color = p.color.copy(alpha = p.alpha),
                            radius = sizeToDraw * 0.4f
                        )
                    }
                    else -> { // Triangle / Confetti chunk
                        val path = androidx.compose.ui.graphics.Path().apply {
                            moveTo(0f, -sizeToDraw * 0.5f)
                            lineTo(sizeToDraw * 0.5f, sizeToDraw * 0.5f)
                            lineTo(-sizeToDraw * 0.5f, sizeToDraw * 0.5f)
                            close()
                        }
                        drawPath(
                            path = path,
                            color = p.color.copy(alpha = p.alpha)
                        )
                    }
                }
                
                drawContext.canvas.restore()
            }
        }
    }
}

@Composable
fun PremiumExpiryWarningCard(
    expiryTimestamp: Long,
    scaleFactor: Float,
    onNavigateToStore: () -> Unit
) {
    val timeLeftMs = expiryTimestamp - System.currentTimeMillis()
    val hoursLeft = (timeLeftMs / (1000 * 60 * 60)).coerceAtLeast(0)
    val daysLeft = hoursLeft / 24
    val hoursRemainder = hoursLeft % 24

    val timeString = if (daysLeft > 0) {
        "$daysLeft days, $hoursRemainder hours"
    } else {
        "$hoursLeft hours"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("premium_expiry_warning_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        border = BorderStroke(1.dp, PrimaryColor.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(PrimaryColor.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "\u2605",
                    color = PrimaryColor,
                    fontSize = 20.sp
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Subscription Expiring Soon",
                    fontWeight = FontWeight.Bold,
                    fontSize = (14 * scaleFactor).sp,
                    color = PrimaryColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Expires in $timeString. Renew to keep studying.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMutedDark,
                    fontSize = (11.5 * scaleFactor).sp,
                    lineHeight = 16.sp
                )
            }

            Button(
                onClick = onNavigateToStore,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryColor, contentColor = DarkBackground),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "Renew",
                    fontWeight = FontWeight.Bold,
                    fontSize = (12 * scaleFactor).sp
                )
            }
        }
    }
}
