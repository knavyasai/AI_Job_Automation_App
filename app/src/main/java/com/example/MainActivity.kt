package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.JobEntity
import com.example.ui.theme.MyApplicationTheme
import com.example.utils.ExportUtils
import com.example.viewmodel.MainViewModel
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    MainScreen(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val currentTab by viewModel.currentTab.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    // Clean self-dismissing Toast logic for compiler feedback
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearStatusMessage()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Branded Header matching the Design HTML specs
        HeaderComponent()

        // Content Area depending on Active Tab Selector
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (currentTab) {
                "Profile" -> ProfileTabScreen(viewModel = viewModel)
                "Discovery" -> DiscoveryTabScreen(viewModel = viewModel)
                "Assets" -> AssetsTabScreen(viewModel = viewModel)
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.3f))
                        .clickable(enabled = false) {},
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 4.dp
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Optimizing via Gemini API...",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Custom High Density Bottom Navigation Bar
        BottomNavigationBar(
            currentTab = currentTab,
            onTabSelected = { viewModel.selectTab(it) }
        )
    }
}

@Composable
fun HeaderComponent() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(MaterialTheme.colorScheme.background)
            .border(width = 0.5.dp, color = Color(0xFFCAC4D0))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Visual circle brand avatar
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "A",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }

            Column {
                Text(
                    text = "JobHunter AI",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "Fresher Analytics Hub",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Right hand ID badge
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "JD",
                color = MaterialTheme.colorScheme.onSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// ------------------ TAB 1: BASE PROFILE SETUP ------------------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileTabScreen(viewModel: MainViewModel) {
    val baseResume by viewModel.baseResume.collectAsState()
    val customApiKey by viewModel.customApiKey.collectAsState()
    var rawInputText by remember { mutableStateOf("") }
    var selectedFileUri by remember { mutableStateOf<Uri?>(null) }
    var showApiKeySetup by remember { mutableStateOf(false) }

    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .background(MaterialTheme.colorScheme.background),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // API Key settings segment card
        Card(
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showApiKeySetup = !showApiKeySetup },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.VpnKey,
                        contentDescription = "API Settings",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Gemini API Key Connection",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(
                        imageVector = if (showApiKeySetup) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                        contentDescription = "Expand API",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                if (showApiKeySetup) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "By default, the app compiles using the AI Studio system key securely injected via BuildConfig. If needed, override it below.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    OutlinedTextField(
                        value = customApiKey,
                        onValueChange = { viewModel.updateCustomApiKey(it) },
                        label = { Text("Custom Gemini API Key", fontSize = 11.sp) },
                        placeholder = { Text("AIzaSy...") },
                        leadingIcon = { Icon(Icons.Default.Key, "Key", modifier = Modifier.size(16.dp)) },
                        singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_api_key_input"),
                        textStyle = LocalTextStyle.current.copy(fontSize = 12.sp)
                    )
                }
            }
        }

        // Feature 5: Resume content parsing tool that extracts key skills and experience from existing files
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, Color(0xFFCAC4D0))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Resume PDF/Text Extraction Parser Tools",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Import details from an existing file by pasting raw text to let Gemini parse, organize and rebuild the core schemas below.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = rawInputText,
                    onValueChange = { rawInputText = it },
                    placeholder = { Text("Paste your raw resume text here (e.g. from PDF, Docx, or LinkedIn)...", fontSize = 12.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .testTag("pdf_paste_area"),
                    textStyle = LocalTextStyle.current.copy(fontSize = 12.sp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (rawInputText.trim().isEmpty()) {
                                Toast.makeText(context, "Please paste resume text first to parse!", Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.parseCustomResumeText(rawInputText)
                                rawInputText = ""
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("parse_pasted_button"),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, "Parse", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("AI Extract & Format", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            // Raw file selection mock data filler to simulate direct extraction
                            rawInputText = """
                                KEVIN SHAWN - DATA ANALYST
                                Email: kevin@shawndata.com | Phone: +91 999 888 7777
                                EXPERIENCE:
                                Data Analyst Intern at DeltaCorp (Aug 2024 - Dec 2024)
                                - Extracted structured records and designed Tableau visualizations.
                                - Wrote SQL scripts to optimize query processing.
                                PROJECTS:
                                - Stock Price Forecaster: Python and Pandas pipeline.
                                EDUCATION:
                                - B.Tech in Computer Science, Manipal Academy (GPA: 8.8)
                            """.trimIndent()
                            Toast.makeText(context, "Loaded resume file simulation data!", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("mock_file_upload"),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Default.UploadFile, "Upload", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Simulate PDF File", fontSize = 11.sp)
                    }
                }
            }
        }

        // Core Base Resume Setup Card containing large text area
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0xFFCAC4D0))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = "Resume Edit",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Core Factual Base Resume Profile",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "This base is used strictly as the factual anchor for all optimizations. Fictional experiences are never generated.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = baseResume,
                    onValueChange = { viewModel.updateBaseResume(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp)
                        .testTag("base_resume_text_area"),
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 100
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = {
                            viewModel.updateBaseResume(MainViewModel.DEFAULT_RESUME)
                            Toast.makeText(context, "Resettled default South Korea/Germany Fresher Resume profile!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("reset_resume_button")
                    ) {
                        Icon(Icons.Default.Refresh, "Reset", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset to Default Placeholder", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSecondary)
                    }
                }
            }
        }
    }
}

// ------------------ TAB 2: JOB DISCOVERY & TRACKER ------------------
@Composable
fun DiscoveryTabScreen(viewModel: MainViewModel) {
    val jobs by viewModel.jobs.collectAsState()
    val selectedJob by viewModel.selectedJob.collectAsState()
    var searchKeyword by remember { mutableStateOf("") }
    var showOnlyTracked by remember { mutableStateOf(false) }

    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // High Density Branded Scan opportunities button
        Button(
            onClick = { viewModel.scanLiveJobs() },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary
            ),
            border = BorderStroke(2.dp, Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)))),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .testTag("scan_live_jobs_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Scan icon",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Scan Live Job Openings",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Fetches matches on Arbeitnow API & fallback streams",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                    )
                }
            }
        }

        // Section Title with Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Live Feed (Bangalore / Remote)",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.secondary)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "LAST SCAN: Just Now",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondary
                )
            }
        }

        // Quick Filters and search box row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchKeyword,
                onValueChange = { searchKeyword = it },
                placeholder = { Text("Filter keywords: Remote, SQL, Excel...", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp)
                    .testTag("search_filter_input"),
                textStyle = LocalTextStyle.current.copy(fontSize = 11.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color(0xFFCAC4D0)
                )
            )

            // Tracked toggle switch row
            Row(
                modifier = Modifier
                    .weight(0.9f)
                    .height(48.dp)
                    .border(1.dp, Color(0xFFCAC4D0), RoundedCornerShape(10.dp))
                    .clickable { showOnlyTracked = !showOnlyTracked }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = showOnlyTracked,
                    onCheckedChange = { showOnlyTracked = it },
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Tracked", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Filter and iterate the jobs dynamically
        val filteredJobs = jobs.filter {
            val matchesSearch = it.title.contains(searchKeyword, true) ||
                    it.company.contains(searchKeyword, true) ||
                    it.description.contains(searchKeyword, true) ||
                    it.location.contains(searchKeyword, true)
            val matchesTracking = if (showOnlyTracked) it.isTracked else true
            matchesSearch && matchesTracking
        }

        if (filteredJobs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .border(1.dp, Color(0xFFCAC4D0).copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.FindInPage,
                        "Empty",
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No jobs found.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Click 'Scan Live Job Openings' above to scrape active opportunities.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("job_feed_list"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredJobs) { job ->
                    JobRowCard(
                        job = job,
                        isSelected = selectedJob?.id == job.id,
                        onSelect = { viewModel.selectJob(job) },
                        onOptimize = { viewModel.runAiOptimization(job) },
                        onToggleTrack = { viewModel.toggleJobTracking(job, !job.isTracked) },
                        onOpenUrl = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(job.applyUrl))
                            context.startActivity(intent)
                        }
                    )
                }
            }
        }

        // Collapsible Detail view for selected job description
        AnimatedVisibility(
            visible = selectedJob != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            selectedJob?.let { job ->
                SelectedJobDetailSheet(
                    job = job,
                    onClose = { viewModel.selectJob(null) },
                    onOptimize = { viewModel.runAiOptimization(job) },
                    onToggleTrack = { viewModel.toggleJobTracking(job, !job.isTracked) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JobRowCard(
    job: JobEntity,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onOptimize: () -> Unit,
    onToggleTrack: () -> Unit,
    onOpenUrl: () -> Unit
) {
    val isUnoptimized = job.matchScore < 0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .testTag("job_card_${job.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.05f) else Color.White
        ),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (isSelected) MaterialTheme.colorScheme.primary else Color(0xFFCAC4D0)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header: title, company & Match Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = job.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${job.company} • ${job.location}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                    Text(
                        text = "Entry Level • 0-1 Years",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Track star
                Icon(
                    imageVector = if (job.isTracked) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Tracked status",
                    tint = if (job.isTracked) Color(0xFFFFB300) else Color.Gray,
                    modifier = Modifier
                        .size(24.dp)
                        .clickable { onToggleTrack() }
                )

                Spacer(modifier = Modifier.width(6.dp))

                // Match Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isUnoptimized) MaterialTheme.colorScheme.secondary
                            else Color(0xFFD1E1FF)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isUnoptimized) "MATCH N/A" else "${job.matchScore}% MATCH",
                        color = if (isUnoptimized) MaterialTheme.colorScheme.onSecondary else Color(0xFF001D35),
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Skill Chip indicators
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Matched block
                Column(modifier = Modifier.weight(1f)) {
                    Text("ATS MATCHED", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val matched = parseSkillsJson(job.matchedSkillsJson)
                        if (matched.isEmpty()) {
                            Text("—", fontSize = 10.sp, color = Color.Gray)
                        } else {
                            matched.take(3).forEach { skill ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFFE8F5E9))
                                        .border(0.5.dp, Color(0xFFC8E6C9), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(skill, fontSize = 9.sp, color = Color(0xFF2E7D32), fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                // Missing block
                Column(modifier = Modifier.weight(1f)) {
                    Text("MISSING IN PROFILE", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val missing = parseSkillsJson(job.missingSkillsJson)
                        if (missing.isEmpty()) {
                            Text("0 Missing", fontSize = 10.sp, color = Color(0xFF2E7D32))
                        } else {
                            missing.take(3).forEach { skill ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFFFFEBEE))
                                        .border(0.5.dp, Color(0xFFFFCDD2), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(skill, fontSize = 9.sp, color = Color(0xFFC62828), fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Footer control buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { onOptimize() },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                ) {
                    Icon(
                        imageVector = if (isUnoptimized) Icons.Default.AutoAwesome else Icons.Default.Visibility,
                        contentDescription = "Optimize",
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isUnoptimized) "Optimize Resume" else "View Generated Resume",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = { onOpenUrl() },
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, Color(0xFFCAC4D0)),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.Default.Launch, "Apply", modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Apply", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun SelectedJobDetailSheet(
    job: JobEntity,
    onClose: () -> Unit,
    onOptimize: () -> Unit,
    onToggleTrack: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 240.dp)
            .testTag("job_detail_collapse"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Job Description Preview",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onClose, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, "Close")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Role: ${job.title}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Company: ${job.company}",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = Color.Gray
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = job.description,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action line
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        onOptimize()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AutoAwesome, "Auto", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Run Optimizer Engine", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = onToggleTrack,
                    modifier = Modifier.weight(0.8f)
                ) {
                    Icon(
                        imageVector = if (job.isTracked) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Track"
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (job.isTracked) "Untrack" else "Track Job", fontSize = 11.sp)
                }
            }
        }
    }
}

private fun parseSkillsJson(json: String): List<String> {
    return try {
        val arr = JSONArray(json)
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            list.add(arr.getString(i))
        }
        list
    } catch (e: Exception) {
        emptyList()
    }
}

// ------------------ TAB 3: GENERATED ASSETS VIEW ------------------
@Composable
fun AssetsTabScreen(viewModel: MainViewModel) {
    val jobs by viewModel.jobs.collectAsState()
    val selectedJob by viewModel.selectedJob.collectAsState()

    val context = LocalContext.current

    // Keep list of optimized jobs
    val optimizedJobs = jobs.filter { it.optimizedResume.isNotEmpty() }
    var expandedJobDropdown by remember { mutableStateOf(false) }
    var activeAssetSubTab by remember { mutableStateOf("Resume") } // "Resume", "CoverLetter"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Universal Download segment: Download Overall Tracker DB CSV file
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Global CSV Tracking Database",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Exports total of ${jobs.size} tracked & scanned roles history.",
                        fontSize = 10.sp,
                        color = Color.Gray
                    )
                }

                Button(
                    onClick = {
                        val csvContent = ExportUtils.convertJobsToCsv(jobs)
                        ExportUtils.saveToDownloads(context, "job_tracker.csv", csvContent)
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.height(36.dp).testTag("download_db_button")
                ) {
                    Icon(Icons.Default.Download, "Download", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Download .csv", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (optimizedJobs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .border(1.dp, Color(0xFFCAC4D0).copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Description,
                        "Assets",
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "No Optimized Assets Found",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Select an active job in are 'Discovery' tab, click 'Optimize Resume', and let Gemini compile your custom files.",
                        fontSize = 11.sp,
                        color = Color.Gray,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { viewModel.selectTab("Discovery") },
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text("Go to Discovery", fontSize = 11.sp)
                    }
                }
            }
        } else {
            // Find current active job asset to display
            val activeJob = selectedJob?.takeIf { it.optimizedResume.isNotEmpty() } ?: optimizedJobs.first()

            // Company Selector Dropdown Menu
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Select Active Optimization Target:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFFCAC4D0), RoundedCornerShape(8.dp))
                        .clickable { expandedJobDropdown = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(activeJob.title, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("${activeJob.company} • ${activeJob.location}", fontSize = 10.sp, color = Color.Gray)
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Icon(Icons.Default.ArrowDropDown, "Open Dropdown")
                    }

                    DropdownMenu(
                        expanded = expandedJobDropdown,
                        onDismissRequest = { expandedJobDropdown = false }
                    ) {
                        optimizedJobs.forEach { job ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(job.title, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(job.company, fontSize = 10.sp, color = Color.Gray)
                                    }
                                },
                                onClick = {
                                    viewModel.selectJob(job)
                                    expandedJobDropdown = false
                                }
                            )
                        }
                    }
                }
            }

            // Sub Tab Toggle of Resume vs Cover Letter Assets
            TabRow(
                selectedTabIndex = if (activeAssetSubTab == "Resume") 0 else 1,
                containerColor = Color.Transparent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = activeAssetSubTab == "Resume",
                    onClick = { activeAssetSubTab = "Resume" },
                    text = { Text("ATS Compliance Resume", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = activeAssetSubTab == "CoverLetter",
                    onClick = { activeAssetSubTab = "CoverLetter" },
                    text = { Text("Corporate Cover Letter", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                )
            }

            // Target Text Assets Preview Box
            val assetContent = if (activeAssetSubTab == "Resume") activeJob.optimizedResume else activeJob.optimizedCoverLetter
            val assetFilename = if (activeAssetSubTab == "Resume") {
                "${activeJob.company.replace(" ", "_")}_${activeJob.title.replace(" ", "_")}_Resume.txt"
            } else {
                "${activeJob.company.replace(" ", "_")}_${activeJob.title.replace(" ", "_")}_CoverLetter.txt"
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFFCAC4D0), RoundedCornerShape(12.dp))
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Terminal, "Script", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(assetFilename, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(
                        Icons.Default.ContentCopy,
                        "Copy",
                        modifier = Modifier
                            .size(18.dp)
                            .clickable {
                                ExportUtils.copyToClipboard(context, activeAssetSubTab, assetContent)
                            },
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp)
                ) {
                    Text(
                        text = assetContent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("asset_text_preview")
                    )
                }
            }

            // Specific Individual Asset Download Utility Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        ExportUtils.saveToDownloads(context, assetFilename, assetContent)
                    },
                    modifier = Modifier
                        .weight(1.1f)
                        .height(44.dp)
                        .testTag("download_asset_button")
                ) {
                    Icon(Icons.Default.Download, "Download")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download txt", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        ExportUtils.shareTextFile(context, assetFilename, assetContent)
                    },
                    modifier = Modifier
                        .weight(0.9f)
                        .height(44.dp)
                        .testTag("share_asset_button"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.Share, "Share")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Share / Save", fontSize = 11.sp)
                }
            }
        }
    }
}

// Custom Bottom Nav pill selector matching M3 guidelines and edge-to-edge constraints
@Composable
fun BottomNavigationBar(
    currentTab: String,
    onTabSelected: (String) -> Unit
) {
    NavigationBar(
        containerColor = Color(0xFFF3EDF7),
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        NavigationBarItem(
            selected = currentTab == "Profile",
            onClick = { onTabSelected("Profile") },
            icon = { Icon(Icons.Default.Person, contentDescription = "Profile Setup") },
            label = { Text("Profile Setup", fontSize = 10.sp) },
            modifier = Modifier.testTag("tab_button_profile")
        )
        NavigationBarItem(
            selected = currentTab == "Discovery",
            onClick = { onTabSelected("Discovery") },
            icon = { Icon(Icons.Default.Work, contentDescription = "Discovery Feed") },
            label = { Text("Job Discovery", fontSize = 10.sp) },
            modifier = Modifier.testTag("tab_button_discovery")
        )
        NavigationBarItem(
            selected = currentTab == "Assets",
            onClick = { onTabSelected("Assets") },
            icon = { Icon(Icons.Default.FileDownload, contentDescription = "Generated Assets") },
            label = { Text("Generated Assets", fontSize = 10.sp) },
            modifier = Modifier.testTag("tab_button_assets")
        )
    }
}
