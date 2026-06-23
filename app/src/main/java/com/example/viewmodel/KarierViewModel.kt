package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.data.api.RetrofitClient
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class KarierViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = CareerRepository(db.careerDao())

    // Live States from Room
    val cvState: StateFlow<CvEntity?> = repository.cv.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val roadmapsState: StateFlow<List<RoadmapEntity>> = repository.roadmaps.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val testResultsState: StateFlow<List<TestResultEntity>> = repository.testResults.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val interviewSessionsState: StateFlow<List<InterviewSessionEntity>> = repository.interviews.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val coursesState: StateFlow<List<CourseEntity>> = repository.courses.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // --- UI Active States ---
    private val _isAnalyzingTest = MutableStateFlow(false)
    val isAnalyzingTest: StateFlow<Boolean> = _isAnalyzingTest.asStateFlow()

    private val _testError = MutableStateFlow<String?>(null)
    val testError: StateFlow<String?> = _testError.asStateFlow()

    private val _isGeneratingRoadmap = MutableStateFlow(false)
    val isGeneratingRoadmap: StateFlow<Boolean> = _isGeneratingRoadmap.asStateFlow()

    private val _roadmapError = MutableStateFlow<String?>(null)
    val roadmapError: StateFlow<String?> = _roadmapError.asStateFlow()

    // --- Active Interview Simulation State ---
    private val _activeInterviewSession = MutableStateFlow<ActiveInterview?>(null)
    val activeInterviewSession: StateFlow<ActiveInterview?> = _activeInterviewSession.asStateFlow()

    private val _isInterviewSending = MutableStateFlow(false)
    val isInterviewSending: StateFlow<Boolean> = _isInterviewSending.asStateFlow()

    private val _isDemoMode = MutableStateFlow(false)
    val isDemoMode: StateFlow<Boolean> = _isDemoMode.asStateFlow()

    init {
        // Initialize default courses if database is empty
        viewModelScope.launch(Dispatchers.IO) {
            repository.courses.first().let {
                if (it.isEmpty()) {
                    populateInitialCourses()
                }
            }
        }
    }

    private suspend fun populateInitialCourses() {
        val initialCourses = listOf(
            CourseEntity(
                id = "tech_kotlin",
                title = "Pemrograman Kotlin Dasar",
                description = "Kuasai sintaks dasar Kotlin, OOP, dan dasar pengembangan aplikasi Android modern.",
                category = "Teknologi",
                level = "Pemula",
                modulesJson = "Pengenalan Kotlin & IDE|Variabel dan Tipe Data|Struktur Kontrol & Loop|Fungsi & OOP Sederhana|Pengantar Jetpack Compose"
            ),
            CourseEntity(
                id = "tech_ai",
                title = "Pengenalan Artificial Intelligence",
                description = "Pelajari dasar-dasar kecerdasan buatan, machine learning, dan cara memanfaatkan Gemini API.",
                category = "Teknologi",
                level = "Pemula",
                modulesJson = "Apa itu AI & ML?|Dasar Generative AI|Prompt Engineering Kunci|Integrasi Gemini SDK|Etika & Masa Depan AI"
            ),
            CourseEntity(
                id = "bisnis_dm",
                title = "Dasar Digital Marketing",
                description = "Strategi pemasaran digital terlengkap: SEO, Content Marketing, Social Media Strategy, dan Analytics.",
                category = "Bisnis",
                level = "Pemula",
                modulesJson = "Prinsip Utama Marketing|Strategi Konten Kreatif|Dasar SEO & SEM|Social Media Advertising|Analisis Data Google Analytics"
            ),
            CourseEntity(
                id = "desain_uiux",
                title = "UI/UX Design untuk Pemula",
                description = "Rancang antarmuka aplikasi yang intuitif melalui wireframing, prototyping, dan user research.",
                category = "Desain",
                level = "Pemula",
                modulesJson = "Pengenalan UI vs UX|User Research & Persona|Wireframing & Layouting|Desain Visual di Figma|Prototyping & Usability Testing"
            ),
            CourseEntity(
                id = "com_speaking",
                title = "Teknik Public Speaking & Presentasi",
                description = "Bangun kepercayaan diri dan teknik penyampaian ide yang persuasif di depan audiens.",
                category = "Komunikasi",
                level = "Pemula",
                modulesJson = "Menaklukkan Demam Panggung|Struktur Presentasi Efektif|Bahasa Tubuh & Intonasi Suara|Mendesain Slide Menarik|Menjawab Tanya Jawab Sulit"
            )
        )
        repository.insertCourses(initialCourses)
    }

    // --- CV BUILDER ---
    fun saveCv(
        name: String,
        email: String,
        phone: String,
        summary: String,
        education: String,
        experience: String,
        skills: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val cv = CvEntity(
                fullName = name,
                email = email,
                phone = phone,
                summary = summary,
                education = education,
                experience = experience,
                skills = skills
            )
            repository.saveCv(cv)
        }
    }

    // --- COURSE MODULE PROGRESS ---
    fun markModuleCompleted(courseId: String, currentProgress: Int, totalModules: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val stepSize = 100 / totalModules
            val newProgress = (currentProgress + stepSize).coerceAtMost(100)
            val isCompleted = newProgress >= 100
            repository.updateCourseProgress(courseId, newProgress, isCompleted)
        }
    }

    fun resetCourseProgress(courseId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateCourseProgress(courseId, 0, false)
        }
    }

    // --- APTITUDE / INTEREST TEST ---
    fun submitAptitudeTest(category: String, selectedInterests: List<String>) {
        if (selectedInterests.isEmpty()) {
            _testError.value = "Pilih paling sedikit 1 minat untuk dianalisis."
            return
        }

        _isAnalyzingTest.value = true
        _testError.value = null

        viewModelScope.launch(Dispatchers.IO) {
            try {
                _isDemoMode.value = false
                val interestsString = selectedInterests.joinToString(", ")
                val systemPrompt = "Anda adalah Konsultan Karier AI Indonesia profesional berpangkat tinggi. Jawaban harus mendalam, memotivasi, dan terstruktur dengan rapi menggunakan bahasa Indonesia yang santun namun tegas."
                
                val userPrompt = """
                    Saya adalah seorang $category.
                    Minat dan bakat yang saya miliki saat ini adalah: $interestsString.
                    
                    Tolong lakukan analisis komparatif dan rekomendasikan 1 bidang karier terpenting yang sangat cocok untuk saya tekuni.
                    Berikan output dalam struktur format JSON objek seperti berikut:
                    {
                      "recommendedCareer": "Nama Karier Rekomendasi (Misal: Software Engineer)",
                      "description": "Deskripsi singkat bidang karier ini.",
                      "reasoning": "Alasan detail mengapa karier ini cocok berdasarkan minat pengguna ($interestsString) dan tingkat pendidikannya ($category)."
                    }
                    Pastikan output valid JSON murni tanpa tag markdown ```json atau apapun, langsung mulai dengan kurung kurawal.
                """.trimIndent()

                val apiKey = BuildConfig.GEMINI_API_KEY
                val jsonResult = if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
                    _isDemoMode.value = true
                    generateMockAptitudeTest(category, selectedInterests)
                } else {
                    try {
                        val apiOutput = RetrofitClient.getGeminiResponse(
                            prompt = userPrompt,
                            systemInstruction = systemPrompt,
                            isJson = true
                        )
                        cleanJson(apiOutput)
                    } catch (apiEx: Exception) {
                        _isDemoMode.value = true
                        generateMockAptitudeTest(category, selectedInterests)
                    }
                }

                val jsonObject = JSONObject(jsonResult)
                val career = jsonObject.optString("recommendedCareer", "Karier Rekomendasi")
                val desc = jsonObject.optString("description", "Deskripsi karier.")
                val details = jsonObject.optString("reasoning", "Penjelasan AI.")

                val entity = TestResultEntity(
                    category = category,
                    answersJson = JSONArray(selectedInterests).toString(),
                    recommendedCareer = career,
                    description = desc,
                    reasoning = details
                )

                repository.insertTestResult(entity)
                _isAnalyzingTest.value = false
            } catch (e: Exception) {
                _testError.value = "Gagal menganalisis minat bakat: ${e.localizedMessage ?: "Kesalahan koneksi"}"
                _isAnalyzingTest.value = false
            }
        }
    }

    // --- AI CARREER ROADMAP ---
    fun generateAILoadmap(careerTitle: String, category: String) {
        if (careerTitle.isBlank()) {
            _roadmapError.value = "Masukkan target karier terlebih dahulu."
            return
        }

        _isGeneratingRoadmap.value = true
        _roadmapError.value = null

        viewModelScope.launch(Dispatchers.IO) {
            try {
                _isDemoMode.value = false
                val systemPrompt = "Anda adalah Ahli Desain Kurikulum dan Career Coach terkemuka dari Indonesia. Buat peta jalan belajar yang sistematis dan praktis."
                
                val userPrompt = """
                    Pengguna adalah seorang $category yang ingin merintis karier sebagai: $careerTitle.
                    Buat peta jalan (roadmap) berisikan minimal 4 langkah berurutan untuk mencapainya.
                    
                    Output harus dalam format JSON objek dengan skema berikut:
                    {
                      "title": "$careerTitle Roadmap",
                      "description": "Gambaran umum perjalanan karier untuk posisi ini.",
                      "steps": [
                        {
                          "title": "Nama Langkah Belajar (Misal: Pelajari HTML & CSS)",
                          "desc": "Detail penjelasan apa saja yang dipelajari di tahap ini.",
                          "resources": "Rekomendasi sumber belajar spesifik Indonesia (Misal: Kelas Dicoding / Youtube / W3Schools)",
                          "completed": false
                        }
                      ]
                    }
                    Harap pastikan output adalah JSON murni yang valid, tanpa tambahan teks pengantar atau penutup. Tanggapi langsung dengan JSON.
                """.trimIndent()

                val apiKey = BuildConfig.GEMINI_API_KEY
                val jsonResult = if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
                    _isDemoMode.value = true
                    generateMockRoadmap(careerTitle, category)
                } else {
                    try {
                        val apiOutput = RetrofitClient.getGeminiResponse(
                            prompt = userPrompt,
                            systemInstruction = systemPrompt,
                            isJson = true
                        )
                        cleanJson(apiOutput)
                    } catch (apiEx: Exception) {
                        _isDemoMode.value = true
                        generateMockRoadmap(careerTitle, category)
                    }
                }

                val jsonObject = JSONObject(jsonResult)
                val title = jsonObject.optString("title", "$careerTitle Roadmap")
                val desc = jsonObject.optString("description", "Langkah terstruktur menuju sukses karier.")
                val stepsArr = jsonObject.optJSONArray("steps")?.toString() ?: "[]"

                val entity = RoadmapEntity(
                    title = title,
                    description = desc,
                    category = category,
                    stepsJson = stepsArr
                )

                repository.insertRoadmap(entity)
                _isGeneratingRoadmap.value = false
            } catch (e: Exception) {
                _roadmapError.value = "Gagal membuat roadmap: ${e.localizedMessage ?: "Kesalahan koneksi"}"
                _isGeneratingRoadmap.value = false
            }
        }
    }

    fun toggleRoadmapStep(roadmap: RoadmapEntity, stepIndex: Int, isCompleted: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val array = JSONArray(roadmap.stepsJson)
                if (stepIndex in 0 until array.length()) {
                    val stepObj = array.getJSONObject(stepIndex)
                    stepObj.put("completed", isCompleted)
                    
                    val updatedRoadmap = roadmap.copy(stepsJson = array.toString())
                    repository.insertRoadmap(updatedRoadmap)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun deleteRoadmap(id: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteRoadmap(id)
        }
    }

    // --- INTERVIEW SIMULATOR ---
    fun startNewInterview(jobPosition: String, difficulty: String) {
        if (jobPosition.isBlank()) return

        val initialMessages = listOf(
            ChatMessage(role = "ai", message = "Halo! Terima kasih sudah bersedia hadir. Saya adalah pewawancara AI Anda dari KarierKu AI. Hari ini kita akan melakukan wawancara untuk posisi **$jobPosition** dengan tingkat kesulitan **$difficulty**.\n\nMari kita mulai dengan pertanyaan pertama: **Bisakah Anda memperkenalkan diri secara profesional?**")
        )

        _activeInterviewSession.value = ActiveInterview(
            jobPosition = jobPosition,
            difficulty = difficulty,
            messages = initialMessages,
            currentQuestionNum = 1,
            isFinished = false,
            evaluation = null
        )
    }

    fun sendInterviewResponse(userText: String) {
        val currentSession = _activeInterviewSession.value ?: return
        if (currentSession.isFinished || userText.isBlank()) return

        _isInterviewSending.value = true

        val updatedMessages = currentSession.messages + ChatMessage(role = "user", message = userText)
        _activeInterviewSession.value = currentSession.copy(messages = updatedMessages)

        viewModelScope.launch(Dispatchers.IO) {
            try {
                _isDemoMode.value = false
                val questionIndex = currentSession.currentQuestionNum + 1
                val systemPrompt = "Anda adalah Pewawancara Kerja (HRD) profesional dari perusahaan papan atas di Indonesia. Jaga perilaku wawancara yang tegas, autentik, profesional namun suportif. Berikan pertanyaan relevan sesuai target posisi."
                
                val apiKey = BuildConfig.GEMINI_API_KEY
                val isRealAI = !apiKey.isEmpty() && apiKey != "MY_GEMINI_API_KEY"

                if (questionIndex <= 4) {
                    val nextQuestion = if (isRealAI) {
                        try {
                            val context = updatedMessages.joinToString("\n") { "${it.role}: ${it.message}" }
                            val userPrompt = """
                                Ini adalah transkrip wawancara untuk posisi ${currentSession.jobPosition} (${currentSession.difficulty}):
                                $context
                                
                                Sekarang, tanggapi jawaban terakhir pelamar secara profesional (singkat sekira 1-2 kalimat apresiasi/tindak lanjut), lalu ajukan pertanyaan interview berikutnya (Pertanyaan ke-$questionIndex dari total 4 pertanyaan).
                            """.trimIndent()
                            RetrofitClient.getGeminiResponse(userPrompt, systemPrompt)
                        } catch (apiEx: Exception) {
                            _isDemoMode.value = true
                            generateMockInterviewQuestion(currentSession.jobPosition, questionIndex)
                        }
                    } else {
                        _isDemoMode.value = true
                        generateMockInterviewQuestion(currentSession.jobPosition, questionIndex)
                    }

                    val finalMessages = updatedMessages + ChatMessage(role = "ai", message = nextQuestion)
                    _activeInterviewSession.value = currentSession.copy(
                        messages = finalMessages,
                        currentQuestionNum = questionIndex
                    )
                } else {
                    val evaluationResult = if (isRealAI) {
                        try {
                            val context = updatedMessages.joinToString("\n") { "${it.role}: ${it.message}" }
                            val userPrompt = """
                                Simulasi interview untuk posisi ${currentSession.jobPosition} (${currentSession.difficulty}) telah selesai.
                                Ini adalah seluruh transkrip percakapannya:
                                $context
                                
                                Tolong lakukan evaluasi profesional terhadap jawaban pelamar dan buat scorecard ringkas berbahasa Indonesia.
                                Format output harus dalam bentuk JSON objek terstruktur persis seperti berikut:
                                {
                                  "score": 85, // Angka integer 0-100
                                  "strength": "Kekuatan utama jawaban pengguna...",
                                  "improvement": "Kekurangan utama yang perlu diperbaiki...",
                                  "suggestion": "Contoh kalimat jawaban terbaik / taktik emas menghadapi pertanyaan ini."
                                }
                                Kembalikan valid JSON murni langsung tanpa tag markdown atau teks pengantar.
                            """.trimIndent()
                            cleanJson(RetrofitClient.getGeminiResponse(userPrompt, systemPrompt, isJson = true))
                        } catch (apiEx: Exception) {
                            _isDemoMode.value = true
                            generateMockEvaluation(currentSession.jobPosition)
                        }
                    } else {
                        _isDemoMode.value = true
                        generateMockEvaluation(currentSession.jobPosition)
                    }

                    val jsonObject = JSONObject(evaluationResult)
                    val score = jsonObject.optInt("score", 75)
                    val strength = jsonObject.optString("strength", "Kekuatan komunikasi verbal yang lugas.")
                    val improvement = jsonObject.optString("improvement", "Struktur jawaban yang bersandarkan teknik STAR.")
                    val suggestion = jsonObject.optString("suggestion", "Tunjukkan lebih banyak pencapaian metric terukur.")

                    val evaluation = InterviewEvaluation(score, strength, improvement, suggestion)
                    
                    val transcriptJsonArray = JSONArray()
                    updatedMessages.forEach { msg ->
                        val obj = JSONObject()
                        obj.put("role", msg.role)
                        obj.put("text", msg.message)
                        transcriptJsonArray.put(obj)
                    }

                    val feedbackText = """
                        Skor Evaluasi: $score/100
                        Kekuatan: $strength
                        Perlu Perbaikan: $improvement
                        Rekomendasi Terbaik: $suggestion
                    """.trimIndent()

                    val sessionEntity = InterviewSessionEntity(
                        jobPosition = currentSession.jobPosition,
                        difficulty = currentSession.difficulty,
                        transcriptJson = transcriptJsonArray.toString(),
                        evaluationScore = score,
                        feedbackText = feedbackText
                    )

                    repository.insertInterview(sessionEntity)

                    _activeInterviewSession.value = currentSession.copy(
                        messages = updatedMessages + ChatMessage(role = "ai", message = "Terima kasih banyak! Sesi interview telah berakhir. Hasil asesmen AI Anda telah keluar. Anda sukses menyelesaikan simulasi!"),
                        isFinished = true,
                        evaluation = evaluation
                    )
                }
                _isInterviewSending.value = false
            } catch (e: Exception) {
                val errorMsg = ChatMessage(role = "ai", message = "Mohon maaf, terjadi gangguan koneksi atau kegagalan analisis: ${e.localizedMessage}. Sesi terpaksa dijeda, silakan kirim ulang jawaban Anda.")
                _activeInterviewSession.value = currentSession.copy(
                    messages = updatedMessages + errorMsg
                )
                _isInterviewSending.value = false
            }
        }
    }

    fun endInterviewSession() {
        _activeInterviewSession.value = null
    }

    private fun cleanJson(input: String): String {
        var s = input.trim()
        if (s.startsWith("```")) {
            val firstNewline = s.indexOf("\n")
            if (firstNewline != -1) {
                s = s.substring(firstNewline).trim()
            } else {
                s = s.removePrefix("```json").removePrefix("```").trim()
            }
        }
        if (s.endsWith("```")) {
            s = s.substring(0, s.length - 3).trim()
        }
        return s.trim()
    }

    private fun generateMockAptitudeTest(category: String, selectedInterests: List<String>): String {
        val interestsString = selectedInterests.joinToString(", ")
        val isCoding = selectedInterests.any { it.contains("Coding", ignoreCase = true) || it.contains("Sains", ignoreCase = true) || it.contains("Tekno", ignoreCase = true) }
        val isDesign = selectedInterests.any { it.contains("Desain", ignoreCase = true) || it.contains("Seni", ignoreCase = true) }
        val isData = selectedInterests.any { it.contains("Analisis", ignoreCase = true) || it.contains("Menghitung", ignoreCase = true) }
        val isBusiness = selectedInterests.any { it.contains("Bisnis", ignoreCase = true) || it.contains("Negosiasi", ignoreCase = true) || it.contains("Investasi", ignoreCase = true) }
        val isContent = selectedInterests.any { it.contains("Menulis", ignoreCase = true) || it.contains("Public", ignoreCase = true) }

        return when {
            isCoding -> """
                {
                  "recommendedCareer": "Software Engineer (Android Developer)",
                  "description": "Profesional yang merancang, mengembangkan, dan mengoptimalkan aplikasi mobile Android berkualitas tinggi menggunakan Kotlin dan Jetpack Compose.",
                  "reasoning": "Sesuai dengan ketertarikan Anda pada '$interestsString', bidang rekayasa perangkat lunak menawarkan wadah eksplorasi teknologi paling tepat. Sebagai seorang $category, mempelajari mobile development akan memberikan gerbang karier global dengan permintaan tinggi di industri masa depan."
                }
            """.trimIndent()
            isDesign -> """
                {
                  "recommendedCareer": "UI/UX Designer",
                  "description": "Desainer produk digital yang bertugas menyelaraskan estetika visual antarmuka dengan kemudahan pengalaman pengguna agar produk nyaman digunakan.",
                  "reasoning": "Minat Anda pada '$interestsString' membuktikan bahwa Anda memiliki naluri visual dan empati pengguna yang kuat. Posisi UI/UX Designer merupakan jembatan emas bagi $category dengan ketertarikan seni kreatif untuk berkembang pesat di industri teknologi digital modern."
                }
            """.trimIndent()
            isData -> """
                {
                  "recommendedCareer": "Data Scientist / Business Analyst",
                  "description": "Spesialis pengolah data kompleks yang mengekstrak insight berharga guna merumuskan rekomendasi strategi bisnis strategis bagi masa depan perusahaan.",
                  "reasoning": "Dengan preferensi Anda pada '$interestsString', ketelitian berhitung dan analisis data adalah bakat alami Anda. Bidang ini menduduki posisi prestisius yang sangat dicari oleh startup maupun korporasi internasional saat ini."
                }
            """.trimIndent()
            isBusiness -> """
                {
                  "recommendedCareer": "Performance Marketer & Growth Strategist",
                  "description": "Profesional yang merancang kampanye iklan digital berorientasi ROI tinggi, melakukan pengujian konversi, dan mempercepat pertumbuhan bisnis produk digital.",
                  "reasoning": "Ketertarikan Anda pada '$interestsString' menandakan jiwa kepemimpinan dan naluri komersial yang kuat. Memasuki dunia Growth Marketing akan menyalurkan bakat ekspansif Anda ke pertumbuhan bisnis nyata yang dinamis."
                }
            """.trimIndent()
            isContent -> """
                {
                  "recommendedCareer": "Creative Content Creator & Copywriter",
                  "description": "Ahli pembuat konten digital yang meracik narasi edukatif, menghibur, dan persuasif di platform media sosial guna mendongkrak brand engagement.",
                  "reasoning": "Kombinasi ketertarikan Anda pada '$interestsString' menunjukkan keunggulan pada aspek linguistik dan komunikasi persuasif. Sebagai seorang $category, mengasah keterampilan konten dapat melambungkan nama Anda di lingkup industri kreatif mutakhir."
                }
            """.trimIndent()
            else -> """
                {
                  "recommendedCareer": "Digital Product Manager",
                  "description": "Pemimpin taktis produk digital yang menyelaraskan gerak tim teknologi, tim bisnis, dan tim desain demi menghadirkan inovasi produk pemecah masalah pasar.",
                  "reasoning": "Minat multi-dimensi Anda pada '$interestsString' adalah bekal istimewa untuk memimpin orkestrasi lintas divisi. Peran Product Manager menuntut pandangan strategis holistik yang sangat cocok dengan kemampuan komunikasi dan pemetaan logis Anda."
                }
            """.trimIndent()
        }
    }

    private fun generateMockRoadmap(careerTitle: String, category: String): String {
        val titleClean = if (careerTitle.isBlank()) "Target" else careerTitle
        val isAndroid = titleClean.contains("Android", ignoreCase = true) || titleClean.contains("Kotlin", ignoreCase = true) || titleClean.contains("Developer", ignoreCase = true)
        val isUiUx = titleClean.contains("UI", ignoreCase = true) || titleClean.contains("UX", ignoreCase = true) || titleClean.contains("Desain", ignoreCase = true) || titleClean.contains("Design", ignoreCase = true)
        val isData = titleClean.contains("Data", ignoreCase = true) || titleClean.contains("Analyst", ignoreCase = true) || titleClean.contains("Analysis", ignoreCase = true)

        return when {
            isAndroid -> """
                {
                  "title": "$titleClean Roadmap",
                  "description": "Panduan peta belajar sistematis bertenaga AI untuk menguasai kompetensi $titleClean dari nol menuju level siap kerja.",
                  "steps": [
                    {
                      "title": "Fase 1: Dasar Pemrograman Kotlin & OOP",
                      "desc": "Pahami sintaks, variabel, kontrol alur, lambda, functional programming, dan penerapan Object-Oriented Programming (OOP) menggunakan bahasa Kotlin.",
                      "resources": "Dicoding Indonesia (Memulai Pemrograman Kotlin) atau Kotlin Academy",
                      "completed": false
                    },
                    {
                      "title": "Fase 2: Jetpack Compose & UI Laying out",
                      "desc": "Kuasai cara merancang UI deklaratif modern, manajemen state (remember, mutableStateOf), tema Material Design 3, dan navigasi antarscreen.",
                      "resources": "Android Developers: Jetpack Compose Pathway & dokumentasi resmi",
                      "completed": false
                    },
                    {
                      "title": "Fase 3: Local Persistence & Networking",
                      "desc": "Implementasikan Room Database untuk penyimpanan luring lokal, Retrofit untuk integrasi REST API, dan optimalisasi request JSON dengan Moshi/Kotlinx Serialization.",
                      "resources": "Android Codelabs: Room with a view & Retrofit networking",
                      "completed": false
                    },
                    {
                      "title": "Fase 4: Arsitektur Modern & Asynchronous Flow",
                      "desc": "Terapkan arsitektur MVVM (Model-View-ViewModel), manajemen asinkron aman dengan Kotlin Coroutines dan StateFlow, serta penulisan Unit Testing dasar.",
                      "resources": "Youtube Channel: Philip Lackner / Android Developers Guide",
                      "completed": false
                    }
                  ]
                }
            """.trimIndent()
            isUiUx -> """
                {
                  "title": "$titleClean Roadmap",
                  "description": "Langkah terpandu membekali Anda dengan naluri riset, estetika visual, dan keterampilan mendesain produk digital interaktif.",
                  "steps": [
                    {
                      "title": "Fase 1: Fondasi UX & Riset Pengguna",
                      "desc": "Pahami dasar human-centered design, menyusun user persona, melakukan wawancara riset pengguna, serta memetakan user journey map.",
                      "resources": "Google UX Design Certificate via Coursera atau Interaction Design Foundation",
                      "completed": false
                    },
                    {
                      "title": "Fase 2: Wireframing & Penguasaan Figma",
                      "desc": "Pelajari wireframe hitam putih berkualitas rendah, disusul penguasaan teknik dasar Figma meliputi Frame, Auto-Layout, Component, dan State.",
                      "resources": "Figma Youtube Channel & Figma Learning Portal",
                      "completed": false
                    },
                    {
                      "title": "Fase 3: Pembuatan UI Kit & Design System",
                      "desc": "Bangun perpustakaan komponen UI (button, text field, card) yang modular, konsisten, menggunakan Typography & Color token yang terstandarisasi.",
                      "resources": "Medium publications: Adele Design Systems / Youtube tutorials",
                      "completed": false
                    },
                    {
                      "title": "Fase 4: Prototyping Interaktif & Handoff Developer",
                      "desc": "Rancang animasi perpindahan layar mikro-interaksi canggih dan kuasai cara kolaborasi handoff visual ke pengembang aplikasi (Android/Web).",
                      "resources": "Youtube: Figma Prototyping Masterclass",
                      "completed": false
                    }
                  ]
                }
            """.trimIndent()
            isData -> """
                {
                  "title": "$titleClean Roadmap",
                  "description": "Arah terstruktur mengubah data mentah menjadi wawasan bisnis bernilai tinggi.",
                  "steps": [
                    {
                      "title": "Fase 1: Penguasaan SQL & Dasar Database",
                      "desc": "Pelajari cara berinteraksi dengan database relasional menggunakan Structured Query Language (SQL): SELECT, JOIN, AGGREGATION, dan sub-queries.",
                      "resources": "W3Schools SQL, Mode Analytics, atau HackerRank SQL Track",
                      "completed": false
                    },
                    {
                      "title": "Fase 2: Pemrograman Python untuk Data Science",
                      "desc": "Mulai memanipulasi data berskala menengah hingga besar dengan library Python terkemuka: Pandas, NumPy, serta visualisasi data dengan Matplotlib.",
                      "resources": "Kaggle Learn: Python & Pandas Courses",
                      "completed": false
                    },
                    {
                      "title": "Fase 3: Visualisasi Data & BI Dashboard",
                      "desc": "Asah teknik bercerita lewat diagram visual interaktif yang memikat jajaran eksekutif menggunakan Tableau atau Microsoft Power BI.",
                      "resources": "Youtube: Power BI Indonesia Tutorial / Tableau Public",
                      "completed": false
                    },
                    {
                      "title": "Fase 4: Dasar Statistika & Case Studies",
                      "desc": "Pelajari korelasi, regresi linier, pengujian hipotesis (A/B testing), dan pecahkan kasus bisnis nyata untuk portofolio andalan.",
                      "resources": "Google Data Analytics Professional Certificate",
                      "completed": false
                    }
                  ]
                }
            """.trimIndent()
            else -> """
                {
                  "title": "$titleClean Roadmap",
                  "description": "Peta jalan belajar khusus ke arah profesi impian Anda ($titleClean) dirancang sistematis bagi jenjang $category.",
                  "steps": [
                    {
                      "title": "Fase 1: Fondasi & Konsep Inti Industri",
                      "desc": "Kuasai dasar-dasar, istilah baku, tren terkini, dan ruang lingkup tanggung jawab profesi $titleClean.",
                      "resources": "Coursera / Udemy / Indonesia Mengajar",
                      "completed": false
                    },
                    {
                      "title": "Fase 2: Penguasaan Instrumen & Software Wajib",
                      "desc": "Latihan praktis mengoperasikan perangkat keras, sistem, atau aplikasi andalan harian yang wajib dikuasai pelamar kerja.",
                      "resources": "Tutorial Youtube spesifik atau Bootcamp bersertifikat",
                      "completed": false
                    },
                    {
                      "title": "Fase 3: Proyek Studi Kasus Portofolio Mandiri",
                      "desc": "Kerjakan minimal 2 proyek independen yang menggambarkan penyelesaian masalah nyata, unggah hasilnya ke LinkedIn / GitHub / Behance.",
                      "resources": "GitHub & Portofolio Showcase",
                      "completed": false
                    },
                    {
                      "title": "Fase 4: Optimalisasi Resume, CV & Persiapan Apply",
                      "desc": "Kemasi pencapaian kerja, buat CV ATS-Friendly, rapikan portofolio digital, dan lakukan simulasi interview kerja.",
                      "resources": "CV Builder & Simulasi Wawancara Kerja KarierKu AI",
                      "completed": false
                    }
                  ]
                }
            """.trimIndent()
        }
    }

    private fun generateMockInterviewQuestion(job: String, index: Int): String {
        return when (index) {
            2 -> "Bagus sekali perkenalan dirinya. Pertanyaan kedua: Mengapa Anda tertarik mendaftarkan diri pada posisi **$job** di perusahaan kami, dan apa motivasi terbesar Anda?"
            3 -> "Sangat menarik. Pertanyaan ketiga: Sebutkan kekuatan dan kelemahan terbesar Anda secara jujur, serta bagaimana upaya nyata Anda dalam mengelola kelemahan tersebut?"
            4 -> "Bagus. Pertanyaan terakhir/keempat: Ceritakan satu situasi sulit atau rintangan berat yang pernah Anda temui saat mengerjakan tugas atau project, dan bagaimana tindakan Anda bermigrasi menyelesaikannya?"
            else -> "Terima kasih atas jawaban Anda yang luar biasa."
        }
    }

    private fun generateMockEvaluation(job: String): String {
        return """
            {
              "score": 85,
              "strength": "Anda memaparkan perkenalan dengan runut, menyoroti soft skill & hard skill dasar yang tepat untuk posisi $job.",
              "improvement": "Kurang membawa contoh metric keberhasilan terukur (angka/persentase) pada pembuktian solusi tantangan masa lalu.",
              "suggestion": "Terapkan framework STAR (Situation, Task, Action, Result) disertai metric numerik (misal: sukses meningkatkan interaksi media sosial sebesar 25%) agar terkesan bernilai tinggi di hadapan perekrut."
            }
        """.trimIndent()
    }
}

// --- EXTENSION MODEL FOR INTERVIEW ACTIVE STATE ---
data class ActiveInterview(
    val jobPosition: String,
    val difficulty: String,
    val messages: List<ChatMessage>,
    val currentQuestionNum: Int,
    val isFinished: Boolean,
    val evaluation: InterviewEvaluation?
)

data class ChatMessage(
    val role: String, // ai or user
    val message: String
)

data class InterviewEvaluation(
    val score: Int,
    val strength: String,
    val improvement: String,
    val suggestion: String
)
