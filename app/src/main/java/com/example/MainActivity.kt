package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.ui.*
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.KarierViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: KarierViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                var currentTab by remember { mutableStateOf("home") }

                // Live values from ViewModel
                val cvData by viewModel.cvState.collectAsState()
                val testResults by viewModel.testResultsState.collectAsState()
                val roadmaps by viewModel.roadmapsState.collectAsState()
                val courses by viewModel.coursesState.collectAsState()

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        NavigationBar(
                            modifier = Modifier.testTag("app_bottom_nav_bar")
                        ) {
                            NavigationBarItem(
                                selected = currentTab == "home",
                                onClick = { currentTab = "home" },
                                icon = { Icon(Icons.Default.Home, contentDescription = "Dashboard") },
                                label = { Text("Home", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("nav_item_home")
                            )
                            NavigationBarItem(
                                selected = currentTab == "roadmap",
                                onClick = { currentTab = "roadmap" },
                                icon = { Icon(Icons.Default.Assessment, contentDescription = "Tes & Peta Belajar") },
                                label = { Text("Tes & Roadmap", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("nav_item_roadmap")
                            )
                            NavigationBarItem(
                                selected = currentTab == "belajar",
                                onClick = { currentTab = "belajar" },
                                icon = { Icon(Icons.Default.Book, contentDescription = "Belajar Skill") },
                                label = { Text("Belajar", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("nav_item_belajar")
                            )
                            NavigationBarItem(
                                selected = currentTab == "cv",
                                onClick = { currentTab = "cv" },
                                icon = { Icon(Icons.Default.Description, contentDescription = "CV Builder") },
                                label = { Text("CV Builder", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("nav_item_cv")
                            )
                            NavigationBarItem(
                                selected = currentTab == "interview",
                                onClick = { currentTab = "interview" },
                                icon = { Icon(Icons.Default.Forum, contentDescription = "Interview Simulator") },
                                label = { Text("Interview", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("nav_item_interview")
                            )
                        }
                    }
                ) { innerPadding ->
                    val screenModifier = Modifier.padding(innerPadding)
                    
                    when (currentTab) {
                        "home" -> {
                            DashboardScreen(
                                cv = cvData,
                                testResults = testResults,
                                roadmaps = roadmaps,
                                onNavigateToTab = { tab -> currentTab = tab },
                                modifier = screenModifier
                            )
                        }
                        "roadmap" -> {
                            AptitudeRoadmapScreen(
                                viewModel = viewModel,
                                testResults = testResults,
                                roadmaps = roadmaps,
                                modifier = screenModifier
                            )
                        }
                        "belajar" -> {
                            BelajarSkillScreen(
                                viewModel = viewModel,
                                courses = courses,
                                modifier = screenModifier
                            )
                        }
                        "cv" -> {
                            CvBuilderScreen(
                                viewModel = viewModel,
                                cv = cvData,
                                modifier = screenModifier
                            )
                        }
                        "interview" -> {
                            InterviewSimulatorScreen(
                                viewModel = viewModel,
                                modifier = screenModifier
                            )
                        }
                    }
                }
            }
        }
    }
}
