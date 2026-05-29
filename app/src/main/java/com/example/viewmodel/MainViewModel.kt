package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.api.GeminiClient
import com.example.api.JobScraper
import com.example.data.AppDatabase
import com.example.data.JobEntity
import com.example.data.JobRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "MainViewModel"
    private val database = AppDatabase.getDatabase(application)
    private val repository = JobRepository(database.jobDao())

    // UI Navigation State
    private val _currentTab = MutableStateFlow("Discovery") // "Profile", "Discovery", "Assets"
    val currentTab = _currentTab.asStateFlow()

    // Base Resume content state - initialized with specified default
    private val _baseResume = MutableStateFlow(DEFAULT_RESUME)
    val baseResume = _baseResume.asStateFlow()

    // Custom API Key (for user manual bypass if build-config is default)
    private val _customApiKey = MutableStateFlow("")
    val customApiKey = _customApiKey.asStateFlow()

    // Loading & Operation Status
    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage = _statusMessage.asStateFlow()

    // Active Selected Job for Optimization details
    private val _selectedJob = MutableStateFlow<JobEntity?>(null)
    val selectedJob = _selectedJob.asStateFlow()

    // Combining repository job flow with in-memory states to provide reactive job stream
    val jobs: StateFlow<List<JobEntity>> = repository.allJobs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        // Run initial scan in background so the database isn't empty on launch
        viewModelScope.launch {
            try {
                // Populate initial mock data if database is empty
                repository.allJobs.collect { list ->
                    if (list.isEmpty()) {
                        Log.i(TAG, "Initializing database with mock backup job stream")
                        _isLoading.value = true
                        val initialJobs = JobScraper.scrapeJobs(getApplication())
                        repository.insertJobs(initialJobs)
                        _isLoading.value = false
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Database check failed", e)
            }
        }
    }

    fun selectTab(tab: String) {
        _currentTab.value = tab
    }

    fun updateBaseResume(newText: String) {
        _baseResume.value = newText
    }

    fun updateCustomApiKey(key: String) {
        _customApiKey.value = key
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun selectJob(job: JobEntity?) {
        _selectedJob.value = job
    }

    // Scan live jobs via Arbeitnow API (returns combined actual & backup mock jobs)
    fun scanLiveJobs() {
        viewModelScope.launch {
            _isLoading.value = true
            _statusMessage.value = "Scanning live job openings..."
            try {
                val scraped = withContext(Dispatchers.IO) {
                    JobScraper.scrapeJobs(getApplication())
                }
                repository.insertJobs(scraped)
                _statusMessage.value = "Successfully refreshed list! Scanned ${scraped.size} total active roles."
            } catch (e: Exception) {
                _statusMessage.value = "Scan timed out. Loaded backup job stream matching constraints."
                Log.e(TAG, "Error scraping live jobs", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    // Toggle job tracker selection
    fun toggleJobTracking(job: JobEntity, isTracked: Boolean) {
        viewModelScope.launch {
            val updated = job.copy(
                isTracked = isTracked,
                status = if (isTracked) "Tracking" else "Discovered",
                timestamp = System.currentTimeMillis()
            )
            repository.updateJob(updated)
            // If active selected, update in-memory as well
            if (_selectedJob.value?.id == job.id) {
                _selectedJob.value = updated
            }
        }
    }

    // Clean tracking list or reload defaults
    fun clearDiscoveredJobs() {
        viewModelScope.launch {
            repository.clearDiscoveredJobs()
            _statusMessage.value = "Cleared all discovered untracked listings."
        }
    }

    // Run AI Optimization via Gemini API
    fun runAiOptimization(job: JobEntity) {
        viewModelScope.launch {
            val key = getEffectiveApiKey()
            if (key.isEmpty() || key == "MY_GEMINI_API_KEY") {
                _statusMessage.value = "Error: Gemini API Key is missing. Please set it in AI Studio Secrets or enter a custom key."
                return@launch
            }

            _isLoading.value = true
            _statusMessage.value = "Triggering Gemini AI analysis & structured payload generator..."
            try {
                val response = withContext(Dispatchers.IO) {
                    GeminiClient.optimizeResume(
                        apiKey = key,
                        baseResume = _baseResume.value,
                        jobTitle = job.title,
                        company = job.company,
                        jobDesc = job.description
                    )
                }

                if (response != null) {
                    // Convert list of matched and missing skills into safely-formatted lists
                    val matchedJson = JSONArray().apply { response.ats_matched_skills.forEach { put(it) } }.toString()
                    val missingJson = JSONArray().apply { response.missing_skills.forEach { put(it) } }.toString()

                    val optimized = job.copy(
                        isTracked = true,
                        status = "Applying",
                        matchScore = response.match_score,
                        matchedSkillsJson = matchedJson,
                        missingSkillsJson = missingJson,
                        optimizedResume = response.optimized_resume,
                        optimizedCoverLetter = response.optimized_cover_letter,
                        timestamp = System.currentTimeMillis()
                    )

                    repository.insertJob(optimized)
                    _selectedJob.value = optimized
                    _statusMessage.value = "Success! Generated personalized resume & cover letter for ${job.title} at ${job.company} with ${response.match_score}% ATS match score."
                    
                    // Automatically shift to Assets view tab so user can view/download
                    _currentTab.value = "Assets"
                } else {
                    _statusMessage.value = "AI Optimization failed. Please check your network and ensure your Gemini API key is active."
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed AI Optimization step", e)
                _statusMessage.value = "Unexpected error running AI Optimization: ${e.localizedMessage}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    // Parser for raw resume / PDF text extraction
    fun parseCustomResumeText(rawContent: String) {
        viewModelScope.launch {
            val key = getEffectiveApiKey()
            if (key.isEmpty() || key == "MY_GEMINI_API_KEY") {
                _statusMessage.value = "Error: Gemini API Key is missing. Please set it to parse text automatically."
                return@launch
            }

            _isLoading.value = true
            _statusMessage.value = "Parsing resume structure via Gemini AI..."
            try {
                val parsed = withContext(Dispatchers.IO) {
                    GeminiClient.parseResumeContent(key, rawContent)
                }
                if (!parsed.isNullOrEmpty()) {
                    _baseResume.value = parsed
                    _statusMessage.value = "Successfully extracted skills, internships, and education from text."
                } else {
                    _statusMessage.value = "Could not parse text. Set base resume field manually."
                }
            } catch (e: Exception) {
                Log.e(TAG, "Parser step failed", e)
                _statusMessage.value = "Parsing error: ${e.localizedMessage}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun getEffectiveApiKey(): String {
        val custom = _customApiKey.value.trim()
        if (custom.isNotEmpty()) return custom
        return BuildConfig.GEMINI_API_KEY
    }

    companion object {
        const val DEFAULT_RESUME = """PROFESSIONAL SUMMARY
Data analyst with hands-on experience in end-to-end data processing, validation, and quality assurance across large datasets using Advanced Excel, Python (Pandas), SQL, and Power BI. Experienced in process automation, structured documentation, and delivering analytical insights to global cross-functional stakeholders — including international teams across South Korea and Germany. Proficient in generative AI tools and eager to apply technical and analytical skills within a data-intensive, globally collaborative environment.

SKILLS
Analytics & BI Tools: Power BI (DAX, KPI Dashboards, Data Modelling), Advanced Excel (Power Query, PivotTables, MIS Reporting, VLOOKUP, Index-Match), SQL, Python (Pandas), Google Sheets, Data Visualisation
Business & Domain Skills: End-to-End Data Processing, Data Quality Assurance, Data Validation & Correction, Portfolio Data Management, Process Automation, Documentation & Reporting, Stakeholder Communication, Cross-functional Collaboration, Root Cause Analysis, Operational Efficiency, Attention to Detail
Productivity & Project Tools: MS Office Suite, Monday.com, Agile (Jira), Generative AI Tools, AI-assisted Workflow Automation

EXPERIENCE
Business Analysis Intern  |  SmartED Innovations  |  Karnataka, Remote  |  Mar – Jul 2025
•	Executed end-to-end data analysis across multi-source business performance datasets—building quality-validated KPI dashboards and structured analytical reports in Power BI and Excel to deliver accurate, insight-ready outputs for stakeholder and leadership decision-making.
•	Gathered cross-functional data requirements, maintained comprehensive BRD/FRD documentation, and translated complex business data needs into clearly structured, stakeholder-ready analytical reporting outputs with high accuracy and attention to detail.

Data & Automation Intern  |  Callus Inc.  |  South Korea, Remote  |  Jun – Nov 2024
•	Built a Python-based end-to-end data extraction, cleaning, and validation pipeline processing structured participant records from Excel—independently owning the full data processing workflow from raw ingestion through quality-assured, validated output delivery.
•	Integrated data processing, automated report generation, and verification modules into a single Streamlit-deployed workflow—reducing manual processing effort, improving data accuracy, and ensuring consistent, quality-controlled output across all records.

Business Process Automation Intern  |  Neurosense  |  Munich, Germany, Remote  |  Apr – Jun 2024
•	Identified a high-volume operational data processing inefficiency in legal document comparison and independently delivered a scalable automated solution across PDF, DOCX, and HTML formats—significantly improving data accuracy and compliance process quality.
•	Applied NLP-based text analysis to systematically extract, compare, and document critical clause-level data differences—delivering a quality-assured, data-driven compliance tool to support operational standardization and process improvement.

PROJECTS
SurgeFlow – End-to-End Mobility Analytics | SQL · Python · Power BI  |  Feb 2026
•	Queried, processed, and validated 10,000+ ride-trip records using SQL and Python — building structured analytical models to identify segment-level performance patterns, data quality issues, and operational insights for business planning.
•	Developed Power BI dashboards tracking validated KPIs, including pricing trends and route profitability—translating quality-assured, processed data into actionable, management-ready performance insights for strategic decision-making.

E-Commerce Analytics Dashboard | Excel · Power Query · Pivot Tables | Jan 2026
•	Built and maintained data quality and performance trackers across 2,400+ transaction records in advanced Excel—independently identifying data errors, processing inconsistencies, and KPI gaps across product and logistics datasets with high accuracy.
•	Automated data processing and reporting workflows using Power Query — reducing manual processing latency, improving data correction efficiency, and enabling consistent, quality-validated performance monitoring aligned with operational objectives.

Shipment & Revenue Analytics | Power BI | Dec 2025
•	Processed and validated 21,000+ shipment records and $141M revenue data — building cross-regional quality-assured data trackers monitoring volume patterns, cancellation rates, and revenue trends across 3 global regions for management reporting.
•	Automated data processing and reporting workflows in Power BI, reducing manual effort by 30% — delivering consistently accurate, stakeholder-ready KPI outputs and enabling reliable operational performance monitoring across regions.

EDUCATION
MBA – Business Analytics  |  Manipal Academy of Higher Education  |  CGPA: 9.2  |  (Online)	Oct 2025 – Dec 2027
B.E. – Electronics & Communication Engineering  |  East West College of Engineering  |  CGPA: 7.8	Dec 2021 – Jul 2025

CERTIFICATIONS
•	Google Certified AI Professional 
•	Business Analytics – Simplilearn (May 2025)
•	Generative AI Fundamentals – GUVI × HCL Tech (Oct 2024)  
•	Business Analysis Fundamentals – Microsoft/Coursera 
•	Agile with Atlassian Jira-Coursera
•	Internship Completion Certificates & LORs – Neurosense (Germany), Callus Inc. (South Korea)"""
    }
}
