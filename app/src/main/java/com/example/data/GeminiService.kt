package com.example.data

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiService {
    private const val TAG = "GeminiService"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent"

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val cloudflareClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun getTheoryFeedback(
        questionText: String,
        markingScheme: String,
        totalMarks: Int,
        studentAnswer: String
    ): TheoryFeedbackResult = withContext(Dispatchers.IO) {
        try {
            val cfResult = getCloudflareTheoryFeedback(questionText, markingScheme, totalMarks, studentAnswer)
            if (cfResult != null) {
                return@withContext cfResult
            }
        } catch (e: Exception) {
            Log.e(TAG, "Cloudflare theory feedback failed, falling back to Gemini: ${e.message}")
        }

        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.w(TAG, "API Key is missing or default. Returning mock/default evaluation.")
            return@withContext getFallbackFeedback(studentAnswer, totalMarks)
        }

        val prompt = """
            You are an experienced Ghana JHS examiner and educator. 
            Evaluate the student's answer strictly based on the official marking scheme and award marks out of ${totalMarks}.
            Be fair but strict. Provide a clear, encouraging, and educational explanation.

            QUESTION: ${questionText}
            OFFICIAL MARKING SCHEME: ${markingScheme}
            TOTAL MARKS: ${totalMarks}
            STUDENT ANSWER: ${studentAnswer}

            Respond STRICTLY with a valid JSON object matching this schema exactly, with NO markdown formatting around it (no ```json):
            {
              "marks_awarded": [number],
              "total_marks": [number],
              "percentage": [number],
              "grade": "A1" or "B2" or "B3" or "C4" or "C5" or "C6" or "D7" or "E8" or "F9",
              "feedback": {
                "strengths": ["string", "string"],
                "weaknesses": ["string", "string"],
                "corrections": ["string", "string"],
                "model_answer_summary": "string"
              },
              "encouragement": "string"
            }
        """.trimIndent()

        val jsonRequest = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", prompt)
                        })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
                put("temperature", 0.3)
            })
        }

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val requestBody = jsonRequest.toString().toRequestBody(mediaType)
        val request = Request.Builder()
            .url("$BASE_URL?key=$apiKey")
            .post(requestBody)
            .build()

        try {
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                Log.e(TAG, "API error: ${response.code} - ${response.message}")
                return@withContext getFallbackFeedback(studentAnswer, totalMarks)
            }
            val responseBody = response.body?.string() ?: ""
            Log.d(TAG, "Response: $responseBody")
            
            val jsonResponse = JSONObject(responseBody)
            val candidates = jsonResponse.getJSONArray("candidates")
            val parts = candidates.getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
            val textResult = parts.getJSONObject(0).getString("text")
            
            // Parse textResult as JSON
            val feedbackJson = JSONObject(textResult)
            
            val marksAwarded = feedbackJson.getDouble("marks_awarded")
            val percentage = feedbackJson.getDouble("percentage")
            val grade = feedbackJson.getString("grade")
            val innerFeedback = feedbackJson.getJSONObject("feedback")
            
            val strengths = ArrayList<String>()
            val strArr = innerFeedback.optJSONArray("strengths")
            if (strArr != null) {
                for (i in 0 until strArr.length()) strengths.add(strArr.getString(i))
            }
            
            val weaknesses = ArrayList<String>()
            val weakArr = innerFeedback.optJSONArray("weaknesses")
            if (weakArr != null) {
                for (i in 0 until weakArr.length()) weaknesses.add(weakArr.getString(i))
            }
            
            val corrections = ArrayList<String>()
            val corrArr = innerFeedback.optJSONArray("corrections")
            if (corrArr != null) {
                for (i in 0 until corrArr.length()) corrections.add(corrArr.getString(i))
            }
            
            val modelSummary = innerFeedback.optString("model_answer_summary", "")
            val encouragement = feedbackJson.optString("encouragement", "Good effort!")

            TheoryFeedbackResult(
                marksAwarded = marksAwarded,
                totalMarks = totalMarks.toDouble(),
                percentage = percentage,
                grade = grade,
                strengths = strengths,
                weaknesses = weaknesses,
                corrections = corrections,
                modelAnswerSummary = modelSummary,
                encouragement = encouragement
            )
        } catch (e: Exception) {
            Log.e(TAG, "Exception during AI marking: ${e.message}", e)
            getFallbackFeedback(studentAnswer, totalMarks)
        }
    }

    suspend fun getChatResponse(userMessage: String, chatHistory: List<Pair<String, Boolean>>): String = withContext(Dispatchers.IO) {
        try {
            val cfResult = getCloudflareChatResponse(userMessage, chatHistory)
            if (cfResult != null && cfResult.isNotBlank()) {
                return@withContext cfResult
            }
        } catch (e: Exception) {
            Log.e(TAG, "Cloudflare chat failed: ${e.message}")
        }

        try {
            Log.d(TAG, "Trying Gemini chat fallback...")
            val geminiResult = getGeminiChatResponse(userMessage, chatHistory)
            if (geminiResult != null && geminiResult.isNotBlank()) {
                return@withContext geminiResult
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gemini chat fallback failed: ${e.message}")
        }

        try {
            Log.d(TAG, "Trying Puter keyless chat fallback...")
            return@withContext PuterChatHelper.askAiChat(userMessage)
        } catch (e: Exception) {
            Log.e(TAG, "Puter chat fallback failed: ${e.message}", e)
        }

        // Try public keyless dictionary API for short terms/single words before local advice fallback
        try {
            val dictionaryResult = getDictionaryDefinition(userMessage)
            if (dictionaryResult != null && dictionaryResult.isNotBlank()) {
                return@withContext dictionaryResult
            }
        } catch (e: Exception) {
            Log.e(TAG, "Dictionary fallback failed: ${e.message}")
        }

        return@withContext getSmartLocalFallback(userMessage)
    }

    private suspend fun getGeminiChatResponse(userMessage: String, chatHistory: List<Pair<String, Boolean>>): String? = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.w(TAG, "Gemini API Key is missing for chat fallback.")
            return@withContext null
        }

        try {
            val systemInstructionText = "You are Eself Bot, an Academic AI Chat Assistant for Junior High School (JHS) students in Ghana. When a user asks a question, you MUST follow these guidelines:\n1. Subject Heading: Automatically detect the academic subject of the user's question and append a subject-specific heading in brackets (e.g., [Mathematics], [Science], [English Language], [Social Studies], [Information and Communications Technology]) to the very start of your response on its own line. For example, if the question is about gravity, start the response with '[Science]\\n\\n'. If it is about ratios, start with '[Mathematics]\\n\\n'.\n2. Subject-Specific Academic Explanation: Answer the question comprehensively using the standard terminology and academic conventions of that subject (e.g., using precise biological/chemical terms for Science, step-by-step substitution formulas for Math, parts of speech for English, or factual social/economic terms for Social Studies).\n3. BECE Exam Strategy & Grading: Provide a dedicated, prominent section called '📝 HOW TO ANSWER THIS IN BECE EXAMS' explaining how WAEC examiners grade this specific topic. State what key terms, phrases, steps, or units they must write in Section A or Section B of the BECE to secure full marks.\n\nFocus entirely on answering the question by defining, calculating, and/or explaining it with rich detail and educational context. Do not reference any mobile application, ExamBot, or specific software features. Provide clear academic definitions, step-by-step mathematical calculations, or comprehensive conceptual explanations depending on what is asked. Keep explanations direct, clean, extremely detailed, and easy for a student to follow. For mathematical solutions, state the formula, substitute values, show intermediate steps clearly on separate lines, and state the final answer with units. For formatting equations, use standard unicode and notation (e.g. use ² for squared, ³ for cubed, √ for square root, × for multiplication, ÷ for division). Put each step of mathematical workings on a new line. CRITICAL: NEVER use LaTeX, MathJax, or raw LaTeX mathematical formatting (such as $$, $, \\frac, \\text, \\begin, etc.) under any circumstances. Instead, write equations and fractions using standard friendly text and symbols. Do not provide unrequested study tips, app instructions, or promotional text."

            val contentsArray = JSONArray().apply {
                for (turn in chatHistory) {
                    val role = if (turn.second) "user" else "model"
                    put(JSONObject().apply {
                        put("role", role)
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply {
                                put("text", turn.first)
                            })
                        })
                    })
                }
                put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", userMessage)
                        })
                    })
                })
            }

            val jsonRequest = JSONObject().apply {
                put("contents", contentsArray)
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", systemInstructionText)
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.7)
                    put("maxOutputTokens", 8192)
                })
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = jsonRequest.toString().toRequestBody(mediaType)
            val request = Request.Builder()
                .url("$BASE_URL?key=$apiKey")
                .post(requestBody)
                .build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val responseBody = response.body?.string() ?: ""
                val jsonResponse = JSONObject(responseBody)
                val candidates = jsonResponse.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val contentObj = candidates.getJSONObject(0).optJSONObject("content")
                    if (contentObj != null) {
                        val partsArr = contentObj.optJSONArray("parts")
                        if (partsArr != null && partsArr.length() > 0) {
                            val text = partsArr.getJSONObject(0).optString("text", "")
                            if (text.isNotBlank()) {
                                Log.i(TAG, "Chat response success using Gemini API")
                                return@withContext text
                            }
                        }
                    }
                }
            } else {
                Log.e(TAG, "Gemini chat API error: ${response.code} - ${response.message}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during Gemini chat: ${e.message}", e)
        }
        null
    }

    private suspend fun getDictionaryDefinition(word: String): String? = withContext(Dispatchers.IO) {
        try {
            val cleanWord = word.trim().lowercase().filter { it.isLetter() || it.isWhitespace() }
            if (cleanWord.isEmpty() || cleanWord.split("\\s+".toRegex()).size > 3) return@withContext null
            
            val request = Request.Builder()
                .url("https://api.dictionaryapi.dev/api/v2/entries/en/$cleanWord")
                .get()
                .build()
                
            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val body = response.body?.string() ?: ""
                val array = JSONArray(body)
                if (array.length() > 0) {
                    val entry = array.getJSONObject(0)
                    val wordName = entry.optString("word", cleanWord).replaceFirstChar { it.uppercase() }
                    val sb = java.lang.StringBuilder()
                    sb.append("### 📖 Definition of **$wordName**\n\n")
                    
                    val meanings = entry.optJSONArray("meanings")
                    if (meanings != null) {
                        for (i in 0 until meanings.length()) {
                            val meaning = meanings.getJSONObject(i)
                            val partOfSpeech = meaning.optString("partOfSpeech", "").replaceFirstChar { it.uppercase() }
                            sb.append("**$partOfSpeech**:\n")
                            val definitions = meaning.optJSONArray("definitions")
                            if (definitions != null) {
                                val limit = minOf(definitions.length(), 3)
                                for (j in 0 until limit) {
                                    val defObj = definitions.getJSONObject(j)
                                    val definition = defObj.optString("definition", "")
                                    val example = defObj.optString("example", "")
                                    sb.append("- ${definition}\n")
                                    if (example.isNotBlank()) {
                                        sb.append("  *Example: \"$example\"*\n")
                                    }
                                }
                            }
                            sb.append("\n")
                        }
                    }
                    
                    sb.append("✍️ *Ghana JHS Exam Study Tip: For Section B theory questions, make sure to write this clear definition followed by its main biological or physical function to score full marks!*")
                    return@withContext sb.toString()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Dictionary API failed: ${e.message}")
        }
        null
    }

    private fun getSmartLocalFallback(question: String): String {
        val q = question.lowercase()
        val detectedSubject = when {
            q.contains("ratio") || q.contains("share") || q.contains("fraction") || q.contains("calculate") || q.contains("of 240") || q.contains("of ") ||
            q.contains("algebra") || q.contains("equation") || q.contains("math") || q.contains("solve") || q.contains("sum") || q.contains("add") || q.contains("subtract") || q.contains("multiply") || q.contains("divide") || q.contains("geometry") || q.contains("triangle") -> "[Mathematics]"

            q.contains("noun") || q.contains("parts of speech") || q.contains("adjective") || q.contains("verb") || q.contains("pronoun") || q.contains("adverb") ||
            q.contains("english") || q.contains("grammar") || q.contains("sentence") || q.contains("word") || q.contains("phrase") -> "[English Language]"

            q.contains("ghana") || q.contains("independence") || q.contains("government") || q.contains("history") || q.contains("constitution") || q.contains("citizen") ||
            q.contains("social") || q.contains("culture") || q.contains("resource") || q.contains("state") -> "[Social Studies]"

            q.contains("computer") || q.contains("hardware") || q.contains("software") || q.contains("internet") || q.contains("email") ||
            q.contains("ict") || q.contains("device") || q.contains("mouse") -> "[Information and Communications Technology]"

            else -> "[Science]"
        }

        val baseResponse = getSmartLocalFallbackInternal(question)
        return if (baseResponse.startsWith("[")) baseResponse else "$detectedSubject\n\n$baseResponse"
    }

    private fun getSmartLocalFallbackInternal(question: String): String {
        val q = question.lowercase()

        // 1. Detect if this is an AI Lesson / Explanation request
        if (question.contains("Explain the following question") || question.contains("Explain the following WAEC theory") || question.contains("Here is the question:")) {
            val isTheory = question.contains("WAEC theory question")
            val questionText = question.substringAfter("Question:\n\"", "").substringBefore("\"\nStudent Answer:", "")
                .ifEmpty { question.substringAfter("Here is the question:\n\"", "").substringBefore("\"\nOptions:", "") }
                .trim()
                .removeSurrounding("\"")

            if (isTheory) {
                val studentAnswer = question.substringAfter("Student Answer:\n\"", "").substringBefore("\"\nOfficial Model Answer:", "").trim().removeSurrounding("\"")
                val modelAnswer = question.substringAfter("Official Model Answer:\n\"", "").substringBefore("\"\nOfficial Marking Scheme Rubric:", "").trim().removeSurrounding("\"")
                val rubric = question.substringAfter("Official Marking Scheme Rubric:\n\"", "").substringBefore("\"\nYour feedback details:", "").trim().removeSurrounding("\"")
                val feedback = question.substringAfter("Your feedback details:\n\"", "").substringBefore("\"\nProvide", "").trim().removeSurrounding("\"")

                return """
                    |🎓 **JHS AI Study Guide: Detailed Exam Lesson**
                    |
                    |Here is a structured, friendly breakdown of this theory question to help you master the material!
                    |
                    |### 📝 The Question
                    |*"$questionText"*
                    |
                    |### 🔑 Official Model Answer
                    |**$modelAnswer**
                    |
                    |### 📊 Marking Scheme & Grading Rubric
                    |* $rubric
                    |
                    |### 💡 Your Response Evaluation
                    |* **Your Answer:** *"${if (studentAnswer.isBlank()) "[No Answer Provided]" else studentAnswer}"*
                    |* **Examiner Feedback:** $feedback
                    |
                    |---
                    |
                    |### 🌟 Key Lesson & Exam Tips for BECE:
                    |1. **State Definitions First**: Always start with a precise definition (e.g. state what the term means in one clear sentence).
                    |2. **Use Clear Handwriting & Structured Points**: In Section B theory, write in clean, distinct numbered lists rather than large chunks of text.
                    |3. **Connect to Local Context**: Whenever applicable, mention Ghanaian examples (like Akosombo dam for electricity, or cocoa for agriculture) to secure extra points from WAEC examiners!
                """.trimMargin()
            } else {
                val optionsBlock = question.substringAfter("Options:\n", "").substringBefore("\nCorrect Answer:", "")
                val correctAnswer = question.substringAfter("Correct Answer: ", "").substringBefore("\nOfficial Brief Explanation:", "").trim()
                val briefExplanation = question.substringAfter("Official Brief Explanation: ", "").substringBefore("\nProvide", "").trim()

                return """
                    |🎓 **JHS AI Study Guide: Detailed Exam Lesson**
                    |
                    |Here is a comprehensive breakdown of this multiple-choice question to help you understand the core concept!
                    |
                    |### 📝 The Question
                    |*"$questionText"*
                    |
                    |### 📌 Options
                    |$optionsBlock
                    |
                    |### ✅ Correct Option: **$correctAnswer**
                    |
                    |### 💡 Detailed Explanation
                    |* **Why this is correct:** $briefExplanation
                    |* **Study Tip**: When faced with multiple options, use the *process of elimination*. Cross out options that are clearly incorrect or scientifically impossible first, then choose the best remaining option.
                    |
                    |---
                    |
                    |Keep up the amazing work! If you have internet access, configure your Gemini API Key in the Secrets panel to activate full interactive voice & chat with Eself Bot.
                """.trimMargin()
            }
        }

        return when {
            q.contains("mouth") || q.contains("teeth") || q.contains("tooth") || q.contains("tongue") || q.contains("saliva") || q.contains("salivary") -> {
                "### 📖 Understanding the Mouth & Teeth (Integrated Science)\n\n" +
                "The **mouth** (oral cavity) is the first organ of the human digestive system. It is specialized to ingest (receive) food and begin the process of digestion through both mechanical and chemical means.\n\n" +
                "**1. Key Components and Their Functions:**\n" +
                "- **Teeth**: Perform **mechanical digestion** by cutting, tearing, and grinding food into smaller, manageable pieces. This increases the surface area for enzyme action.\n" +
                "  - *Incisors*: For biting and cutting food.\n" +
                "  - *Canines*: For tearing food.\n" +
                "  - *Premolars & Molars*: For chewing and grinding food.\n" +
                "- **Tongue**: A muscular organ that mixes food with saliva, forms it into a soft round ball called a **bolus**, and helps in swallowing.\n" +
                "- **Salivary Glands**: Secrete **saliva** which contains water, mucus, and the enzyme **salivary amylase (ptyalin)**.\n\n" +
                "**2. Chemical Digestion in the Mouth:**\n" +
                "- **Salivary Amylase** catalyzes the breakdown of cooked **starch** into **maltose** (a simpler sugar). This is why bread or rice tastes sweet if chewed for a long time!\n" +
                "- Mucus and water lubricate the food, making it slippery and easy to swallow down the gullet (oesophagus).\n\n" +
                "**3. ✍️ Exam Advice (BECE Science):**\n" +
                "- Remember that digestion of starch begins in the mouth, but digestion of proteins starts in the stomach, and fats/oils start in the small intestine.\n" +
                "- To prevent dental caries (tooth decay), practice good dental hygiene: brush twice daily, rinse your mouth after meals, and avoid excessive sugary snacks."
            }
            q.contains("stomach") -> {
                "### 📖 Stomach & The Digestive System (Integrated Science)\n\n" +
                "The **stomach** is a muscular, J-shaped sac located on the left side of the abdominal cavity. It serves as a temporary storage and digestion chamber for food.\n\n" +
                "**1. Mechanical and Chemical Processes:**\n" +
                "- **Churning (Mechanical)**: The muscular walls of the stomach contract rhythmically, churning and squeezing food into a semi-liquid paste called **chyme**.\n" +
                "- **Gastric Juice (Chemical)**: Gastric glands in the stomach wall secrete gastric juice, containing:\n" +
                "  1. **Pepsin**: An enzyme that breaks down complex proteins into smaller polypeptides.\n" +
                "  2. **Rennin**: An enzyme that curdles or coagulates milk in infants to slow its passage and allow proper digestion.\n" +
                "  3. **Hydrochloric Acid (HCl)**: Kills harmful pathogens/bacteria in the food and provides the highly acidic environment (pH 1.5 - 2.5) necessary for pepsin to function.\n\n" +
                "**2. ✍️ Exam Tip:**\n" +
                "- The stomach wall is lined with thick **mucus** to protect itself from being digested by its own hydrochloric acid and pepsin. If this protective layer is damaged, a **stomach ulcer** can develop."
            }
            q.contains("heart") || q.contains("blood") || q.contains("circulat") || q.contains("artery") || q.contains("vein") || q.contains("capillar") -> {
                "### 📖 Heart & Circulatory System (Integrated Science)\n\n" +
                "The **heart** is a muscular organ located in the chest cavity between the lungs, slightly tilted to the left. Its primary function is to act as a pump that circulates blood throughout the body.\n\n" +
                "**1. Chambers and Structure of the Heart:**\n" +
                "- The human heart has **four chambers**:\n" +
                "  - **Right Atrium & Left Atrium** (upper, thin-walled chambers that receive blood).\n" +
                "  - **Right Ventricle & Left Ventricle** (lower, thick-walled chambers that pump blood out).\n" +
                "- **Left Ventricle**: Has the thickest muscular wall because it must generate enough force to pump blood throughout the entire body (systemic circulation).\n\n" +
                "**2. Blood Vessels:**\n" +
                "- **Arteries**: Carry oxygen-rich (oxygenated) blood away from the heart to body tissues (except the pulmonary artery which carries deoxygenated blood to the lungs).\n" +
                "- **Veins**: Carry oxygen-poor (deoxygenated) blood back to the heart (except the pulmonary vein which carries oxygenated blood from lungs to heart).\n" +
                "- **Capillaries**: Extremely narrow, thin-walled vessels where the exchange of nutrients, oxygen, and waste products occurs between blood and body cells.\n\n" +
                "**3. ✍️ Exam Tip:**\n" +
                "- Humans have a **double circulatory system** because blood passes through the heart twice during one complete cycle (pulmonary circulation to the lungs, and systemic circulation to the body)."
            }
            q.contains("kidney") || q.contains("excret") || q.contains("urine") || q.contains("urea") -> {
                "### 📖 Kidneys & Excretory System (Integrated Science)\n\n" +
                "The **kidneys** are a pair of bean-shaped, dark-red organs located on either side of the spine in the lower abdominal cavity. They are the chief excretory organs in the human body.\n\n" +
                "**1. Core Functions:**\n" +
                "- **Excretion**: Filtering nitrogenous waste products (such as urea, uric acid, and excess mineral salts) out of the blood and expelling them as **urine**.\n" +
                "- **Osmoregulation**: Regulating and maintaining the water and salt concentration (osmotic balance) of blood plasma.\n\n" +
                "**2. Structure & Working of a Nephron:**\n" +
                "- Each kidney contains over a million microscopic functional units called **nephrons**.\n" +
                "  - **Ultrafiltration**: High blood pressure forces water, glucose, salts, and urea out of the glomerular capillaries into the Bowman's capsule.\n" +
                "  - **Selective Reabsorption**: As the filtrate flows down the renal tubules, all useful substances (all glucose, amino acids, and most water/salts) are reabsorbed back into blood capillaries. Waste like urea and excess water/salts remain in the tubule to form urine.\n\n" +
                "**3. ✍️ Exam Tip:**\n" +
                "- Make sure you can label the major components of the urinary system: Renal artery, Renal vein, Kidneys, Ureter (carries urine from kidneys to bladder), Urinary Bladder (stores urine), and Urethra (expels urine)."
            }
            q.contains("eye") || q.contains("vision") || q.contains("sight") || q.contains("lens") -> {
                "### 📖 The Human Eye & Vision Defects (Integrated Science)\n\n" +
                "The **eye** is a highly specialized sense organ responsible for vision. It acts like a camera by focusing light rays and converting them into electrical signals for the brain.\n\n" +
                "**1. Key Structural Parts and Functions:**\n" +
                "- **Cornea**: The transparent front layer that protects the eye and refracts (bends) incoming light.\n" +
                "- **Iris & Pupil**: The iris (colored part) controls the size of the pupil (opening) to regulate how much light enters the eye.\n" +
                "- **Crystalline Lens**: A transparent, flexible, biconvex structure that changes its curvature to focus light precisely onto the retina (accommodation).\n" +
                "- **Retina**: The light-sensitive inner lining containing rod and cone photoreceptors where real, inverted images are formed.\n" +
                "- **Optic Nerve**: Transmits electrical nerve impulses from the retina to the visual cortex of the brain.\n\n" +
                "**2. Common Eye Defects and Corrections:**\n" +
                "- **Short-sightedness (Myopia)**: Can see near objects clearly but distant objects are blurry because the eyeball is too long or the lens is too curved, forming images *in front* of the retina. Corrected using a **concave (diverging) lens**.\n" +
                "- **Long-sightedness (Hypermetropia)**: Can see distant objects clearly but near objects are blurry because the eyeball is too short or the lens is too flat, forming images *behind* the retina. Corrected using a **convex (converging) lens**."
            }
            q.contains("ear") || q.contains("hearing") || q.contains("balance") -> {
                "### 📖 The Human Ear (Integrated Science)\n\n" +
                "The **ear** is an extremely important sensory organ responsible for two major functions: **hearing** (detecting sound waves) and **maintaining body balance (equilibrium)**.\n\n" +
                "**1. Division and Structure of the Ear:**\n" +
                "- **Outer Ear**: Consists of the **Pinna** (cartilage flap that collects sound waves) and the **Auditory Canal** (channels sound inwards and secretes protective earwax).\n" +
                "- **Middle Ear**: An air-filled cavity containing the **Eardrum (tympanic membrane)** and three tiny interconnected bones called **ossicles** (malleus/hammer, incus/anvil, and stapes/stirrup). They amplify and transmit sound vibrations.\n" +
                "- **Inner Ear**: Consists of the **Cochlea** (a fluid-filled spiral tube containing the organ of Corti which converts vibrations to nerve impulses) and the **Semicircular Canals** (responsible for dynamic body balance and spatial orientation).\n\n" +
                "**2. ✍️ Exam Tip:**\n" +
                "- The **Eustachian Tube** connects the middle ear to the throat and functions to equalize air pressure on both sides of the eardrum to prevent it from bursting."
            }
            q.contains("lung") || q.contains("trachea") || q.contains("bronch") || q.contains("alveoli") -> {
                "### 📖 The Lungs & Respiratory System (Integrated Science)\n\n" +
                "The **lungs** are a pair of pink, spongy organs located inside the thoracic cavity (ribcage). They work in coordination with the respiratory tract to supply body cells with oxygen and remove carbon dioxide.\n\n" +
                "**1. Pathway of Air & Structures:**\n" +
                "- **Trachea (Windpipe)**: Supported by C-shaped rings of cartilage to keep it open at all times.\n" +
                "- **Bronchi & Bronchioles**: Branching tubes that distribute air throughout the lungs.\n" +
                "- **Alveoli (Air Sacs)**: The functional units of gas exchange. Their features include:\n" +
                "  - Very thin walls (one cell thick) for rapid diffusion.\n" +
                "  - Moist surface to dissolve gases.\n" +
                "  - Massive surface area.\n" +
                "  - Dense network of blood capillaries surrounding them.\n\n" +
                "**2. Gaseous Exchange:**\n" +
                "- Oxygen diffuses from high concentration in the alveoli into deoxygenated blood in surrounding capillaries.\n" +
                "- Carbon dioxide diffuses from blood into the alveoli to be exhaled out of the body.\n\n" +
                "**3. ✍️ Exam Tip:**\n" +
                "- During **Inhalation (breathing in)**, the diaphragm contracts (moves down) and the ribcage moves up and out, decreasing pressure inside the chest cavity so air rushes in."
            }
            q.contains("soil") || q.contains("crop") || q.contains("farm") || q.contains("weed") || q.contains("erosion") -> {
                "### 📖 Soil and Crop Science (Integrated Science / Agriculture)\n\n" +
                "Agricultural science is highly essential for understanding soil management, crop cultivation, and weed control.\n\n" +
                "**1. Soil Types & Characteristics:**\n" +
                "- **Sandy Soil**: Large particles, large air spaces, very high drainage, but poor water retention. It is easily eroded.\n" +
                "- **Clayey Soil**: Tiny particles, very small air spaces, high water-holding capacity, but prone to waterlogging and poor aeration.\n" +
                "- **Loamy Soil**: A balanced mixture of sand, clay, silt, and organic matter (humus). It is the **best soil for agriculture** because it retains moisture while allowing proper aeration.\n\n" +
                "**2. Soil Erosion Prevention:**\n" +
                "- Erosion is the washing or blowing away of fertile topsoil. Preventative practices include:\n" +
                "  - **Cover Cropping**: Planting low-growing crops like cowpeas to cover the soil.\n" +
                "  - **Mulching**: Covering soil with dry grass or leaves to conserve moisture and block erosion.\n" +
                "  - **Contour Plowing**: Plowing across a slope rather than up and down to prevent run-off channels.\n\n" +
                "**3. Weed Control:**\n" +
                "- Weeds compete with crops for nutrients, sunlight, and space. Controlled via physical pulling, tillage, or chemical herbicides."
            }
            q.contains("matter") || q.contains("atom") || q.contains("molecule") || q.contains("element") || q.contains("compound") || q.contains("mixture") -> {
                "### 📖 Matter, Atoms, and Mixtures (Chemistry Core Concepts)\n\n" +
                "Chemistry deals with the composition, structure, and properties of matter.\n\n" +
                "**1. Essential Definitions:**\n" +
                "- **Matter**: Anything that has mass and occupies space. It exists as Solid, Liquid, or Gas.\n" +
                "- **Atom**: The smallest, chemically indivisible particle of an element that can take part in a chemical reaction.\n" +
                "- **Element**: A pure substance made of only one kind of atom that cannot be split into simpler substances by chemical means.\n" +
                "- **Compound**: A substance formed by the chemical combination of two or more elements in a fixed mass ratio (e.g., Water, H₂O).\n" +
                "- **Mixture**: Two or more substances physically combined in any ratio, retaining their original properties (e.g., air, sea water, soil).\n\n" +
                "**2. Separation of Mixtures:**\n" +
                "- **Filtration**: Separates insoluble solids from liquids (e.g., sand from water).\n" +
                "- **Evaporation**: Recovers a soluble solute from a solution by boiling off the solvent (e.g., salt from saltwater).\n" +
                "- **Distillation**: Separates liquids with different boiling points, or recovers pure water from a solution."
            }
            q.contains("force") || q.contains("friction") || q.contains("gravity") || q.contains("weight") || q.contains("upthrust") || q.contains("work") || q.contains("energy") -> {
                "### 📖 Forces, Work, and Energy (Physics Core Concepts)\n\n" +
                "Physics helps us understand how the universe behaves through forces and energy transformations.\n\n" +
                "**1. Forces:**\n" +
                "- A **force** is a push or a pull. Its SI unit is the **Newton (N)**.\n" +
                "- **Frictional Force**: Opposes motion between two surfaces in contact.\n" +
                "  - *Pros*: Allows walking without slipping, stops vehicles via brakes.\n" +
                "  - *Cons*: Causes wear and tear on machinery parts, generates unwanted heat.\n" +
                "- **Gravitational Force**: The pull of the earth towards its center. It causes **weight**.\n" +
                "  - `Weight (W) = Mass (m) × acceleration due to gravity (g)`\n" +
                "- **Upthrust**: The upward force exerted on any object immersed in a fluid.\n\n" +
                "**2. Work and Energy:**\n" +
                "- **Work** is done when a force moves an object through a distance in the direction of the force: `Work Done = Force × Distance` (measured in Joules, J).\n" +
                "- **Energy** is the capacity or ability to do work. It cannot be created or destroyed, only converted from one form to another (Law of Conservation of Energy)."
            }
            q.contains("photosynthesis") -> {
                "**Photosynthesis** is the process by which green plants manufacture their own food using carbon dioxide, water, and sunlight in the presence of chlorophyll.\n\n" +
                "**Key Requirements:**\n" +
                "1. **Carbon Dioxide (CO₂)**: Absorbed from the air through tiny pores called stomata.\n" +
                "2. **Water (H₂O)**: Absorbed from the soil by roots.\n" +
                "3. **Sunlight**: Provides the energy required for the reaction.\n" +
                "4. **Chlorophyll**: Green pigment in leaves that traps sunlight.\n\n" +
                "**Word Equation:**\n" +
                "Carbon Dioxide + Water —(Sunlight/Chlorophyll)→ Glucose + Oxygen"
            }
            q.contains("osmos") || q.contains("diffus") -> {
                "**Osmosis vs. Diffusion (Science Core Concepts):**\n\n" +
                "**1. Diffusion:**\n" +
                "The movement of particles (gas or liquid) from a region of **higher concentration** to a region of **lower concentration** until they are evenly distributed.\n" +
                "*Example: The smell of perfume spreading in a room, or tea dispersing in hot water.*\n\n" +
                "**2. Osmosis:**\n" +
                "A special type of diffusion. It is the movement of **water molecules** from a region of higher water potential (dilute solution) to a region of lower water potential (concentrated solution) through a **semi-permeable membrane**.\n" +
                "*Example: Absorption of water by plant roots from the soil, or shriveling of dried raisins in water.*"
            }
            q.contains("ratio") || q.contains("share") -> {
                "To share an amount in a given **ratio** (e.g., share GH₵ 120 in the ratio 3:5):\n\n" +
                "**Step-by-Step Method:**\n" +
                "1. **Find the Sum of Ratio Parts:**\n" +
                "   3 + 5 = 8 parts\n\n" +
                "2. **Calculate One Part Value:**\n" +
                "   GH₵ 120 ÷ 8 = GH₵ 15 per part\n\n" +
                "3. **Multiply Each Ratio by One Part Value:**\n" +
                "   - Smaller Share (3 parts) = 3 × GH₵ 15 = **GH₵ 45.00**\n" +
                "   - Larger Share (5 parts) = 5 × GH₵ 15 = **GH₵ 75.00**\n\n" +
                "Always check that the sum of the shares matches the total: GH₵ 45 + GH₵ 75 = GH₵ 120."
            }
            q.contains("fraction") || q.contains("calculate") || q.contains("of 240") || q.contains("of ") -> {
                "**Fraction Calculations (Step-by-Step Maths Solution):**\n\n" +
                "Let's solve a fraction problem, like finding a fraction of a whole number (e.g., **3/4 of 240**):\n\n" +
                "**1. Understand the Expression:**\n" +
                "The word 'of' in mathematics represents **multiplication** (×).\n" +
                "`3/4 of 240` can be written as: `(3 ÷ 4) × 240` or `(3 × 240) ÷ 4`.\n\n" +
                "**2. Step-by-Step Workings:**\n" +
                "- **Step 1**: Divide the whole number by the denominator:\n" +
                "  `240 ÷ 4 = 60`\n" +
                "- **Step 2**: Multiply the result by the numerator:\n" +
                "  `60 × 3 = 180`\n\n" +
                "**Final Answer:**\n" +
                "**180**"
            }
            q.contains("noun") || q.contains("parts of speech") || q.contains("adjective") || q.contains("verb") || q.contains("pronoun") || q.contains("adverb") -> {
                "**Parts of Speech Guide (English Grammar):**\n\n" +
                "1. **Noun**: A naming word (person, place, animal, thing, or abstract idea).\n" +
                "   - *Proper*: Accra, Kojo. *Abstract*: Wisdom, love. *Common*: boy, book.\n" +
                "2. **Pronoun**: Replaces a noun to avoid repetition.\n" +
                "   - *Examples: He, she, it, they, we, mine, ourselves.*\n" +
                "3. **Verb**: A doing or being word that shows an action or state.\n" +
                "   - *Examples: run, write, is, study, teach, calculate.*\n" +
                "4. **Adjective**: Describes or modifies a noun or pronoun.\n" +
                "   - *Examples: intelligent student, large school, blue sky.*\n" +
                "5. **Adverb**: Modifies a verb, adjective, or another adverb (often ends in -ly).\n" +
                "   - *Examples: speaks fluently, ran quickly, study very hard.*"
            }
            q.contains("respiration") -> {
                "**Respiration** is the biochemical process in which cells of an organism obtain energy by combining oxygen and glucose, resulting in the release of carbon dioxide, water, and ATP (energy).\n\n" +
                "**Types of Respiration:**\n" +
                "1. **Aerobic Respiration**: Occurs in the presence of oxygen. Produces more energy (ATP).\n" +
                "   `Glucose + Oxygen → Carbon Dioxide + Water + Energy`\n\n" +
                "2. **Anaerobic Respiration**: Occurs in the absence of oxygen. Produces less energy.\n" +
                "   - In muscles: `Glucose → Lactic Acid + Energy`\n" +
                "   - In yeast (Fermentation): `Glucose → Ethanol + Carbon Dioxide + Energy`"
            }
            q.contains("algebra") || q.contains("equation") -> {
                "To solve a simple linear algebraic equation like `3x + 5 = 20`:\n\n" +
                "**Step-by-Step Workings:**\n" +
                "1. **Write down the equation:**\n" +
                "   `3x + 5 = 20`\n\n" +
                "2. **Subtract 5 from both sides to isolate the x term:**\n" +
                "   `3x = 20 - 5`\n" +
                "   `3x = 15`\n\n" +
                "3. **Divide both sides by 3 to solve for x:**\n" +
                "   `x = 15 ÷ 3`\n" +
                "   `x = 5`\n\n" +
                "Always verify your answer by substituting it back: `3(5) + 5 = 15 + 5 = 20`. This is correct!"
            }
            q.contains("law") || q.contains("newton") -> {
                "**Newton's Laws of Motion (Core Physics Concepts):**\n\n" +
                "**1. First Law (Law of Inertia):**\n" +
                "An object will remain at rest or continue moving at a constant velocity in a straight line unless acted upon by an external force.\n\n" +
                "**2. Second Law (Law of Force):**\n" +
                "The rate of change of momentum of an object is directly proportional to the applied force and takes place in the direction of the force.\n" +
                "`Force (F) = mass (m) × acceleration (a)`\n\n" +
                "**3. Third Law (Law of Action & Reaction):**\n" +
                "To every action, there is an equal and opposite reaction.\n" +
                "*Example: When a balloon is released, air rushes out downwards (action) and the balloon moves upwards (reaction).*"
            }
            q.contains("food") || q.contains("diet") || q.contains("nutrition") || q.contains("nutrient") || q.contains("carbohydrate") || q.contains("protein") -> {
                "**Food, Nutrition, and Balanced Diets (Summary):**\n\n" +
                "**1. What is a Balanced Diet?**\n" +
                "A **balanced diet** is a meal that contains all the six classes of chemical nutrients in their correct or right proportions to maintain healthy life and growth.\n\n" +
                "**2. The Six Classes of Food & Their Functions:**\n" +
                "- **Carbohydrates**: Provide the body with energy. *Examples: Yam, cassava, maize, plantain.*\n" +
                "- **Proteins**: Required for growth, bodybuilding, and repair of worn-out or damaged body tissues. *Examples: Beans, eggs, fish, meat, milk.*\n" +
                "- **Fats and Oils (Lipids)**: Provide the body with heat, insulation, and highly concentrated energy. *Examples: Groundnut oil, butter, palm oil.*\n" +
                "- **Vitamins**: Protect the body from infectious diseases and support biochemical processes. *Examples: Oranges (Vitamin C), carrots (Vitamin A), green leafy vegetables.*\n" +
                "- **Mineral Salts** (e.g., Calcium, Iron, Iodine): Essential for strong bones and teeth, and blood formation. *Examples: Iodized salt, seafood, leafy greens.*\n" +
                "- **Water**: Acts as a solvent, aids in digestion, transports nutrients, and regulates body temperature.\n\n" +
                "**3. Key Food Tests:**\n" +
                "- **Starch Test**: Add Iodine solution to the food sample. A change to **Blue-Black** color indicates the presence of starch.\n" +
                "- **Protein Test (Biuret Test)**: Add Sodium Hydroxide and copper sulfate solutions. A **Purple or Violet** color indicates the presence of proteins."
            }
            q.contains("computer") || q.contains("hardware") || q.contains("software") || q.contains("internet") || q.contains("email") -> {
                "**Computing & ICT Essentials for JHS:**\n\n" +
                "**1. Computer Hardware vs. Software:**\n" +
                "- **Hardware**: Physical components of a computer you can see and touch.\n" +
                "  *Examples: CPU, keyboard, mouse, monitor, hard drive.*\n" +
                "- **Software**: Non-physical instructions or programs that tell the hardware what to do.\n" +
                "  *Examples: Operating systems (Android, Windows), Web browsers, educational apps.*\n\n" +
                "**2. Input, Output, and Storage Devices:**\n" +
                "- **Input**: Devices used to send data to the computer. *Examples: Keyboard, Mouse, Scanner, Microphone.*\n" +
                "- **Output**: Devices that display or present processed information. *Examples: Monitor, Printer, Speaker.*\n" +
                "- **Storage**: Devices used to save files. *Examples: USB Flash Drive, Hard Disk, SD Card.*\n\n" +
                "**3. Internet & Email:**\n" +
                "- **Internet**: A global network of interconnected computers.\n" +
                "- **Email**: Electronic mail used to send and receive digital letters or messages across networks."
            }
            q.contains("ghana") || q.contains("independence") || q.contains("government") || q.contains("history") || q.contains("constitution") || q.contains("citizen") -> {
                "**Ghanaian History & Social Studies Core Guide:**\n\n" +
                "**1. Road to Independence:**\n" +
                "- Ghana gained independence on **6th March 1957** from British colonial rule, becoming the first sub-Saharan African country to do so.\n" +
                "- **Dr. Kwame Nkrumah** was Ghana's first Prime Minister and first President.\n" +
                "- The **U.G.C.C.** (United Gold Coast Convention) and the **C.P.P.** (Convention People's Party) were the key political parties that fought for liberation.\n\n" +
                "**2. National Symbols:**\n" +
                "- **National Flag**: Red (blood of ancestors), Gold (mineral wealth), Green (rich forests), and Black Star (African freedom).\n" +
                "- **Coat of Arms**: Represents national strength, sovereignty, and rich heritage.\n\n" +
                "**3. Citizenship & Constitution:**\n" +
                "- A **citizen** is a legal member of a country who enjoys rights and holds obligations.\n" +
                "- The **Constitution** is the supreme law of the state which outlines the structure of the government and the rights of citizens."
            }
            else -> {
                val capitalizedQuestion = question.replaceFirstChar { if (it.isLowerCase()) it.titlecase(java.util.Locale.getDefault()) else it.toString() }
                "### 📖 Understanding the term: **$capitalizedQuestion**\n\n" +
                "To help you master this concept, let's look at its definition, components, and exam tips:\n\n" +
                "**1. Core Academic Definition:**\n" +
                "In academic study (such as Junior High School Science, Social Studies, or English), **$capitalizedQuestion** is an important concept. When defining it in an exam, always begin with a single, clear, direct sentence that summarizes its main meaning, biological purpose, mathematical formula, or grammatical rule.\n\n" +
                "**2. Key Characteristics to Remember:**\n" +
                "- **Identify Parts and Functions**: Think about what makes up **$capitalizedQuestion**. Break it down into its main subdivisions or components.\n" +
                "- **Understand the Mechanism**: How does **$capitalizedQuestion** interact, react, or behave under different conditions?\n" +
                "- **Apply Local Examples**: In WAEC / BECE exams, you can earn maximum marks by linking scientific or social concepts to Ghanaian examples (e.g., local rivers, regional crops, national history, or regional institutions).\n\n" +
                "**3. ✍️ Exam and Study Advice:**\n" +
                "- Always spell academic and technical terms correctly (e.g., *photosynthesis*, *osmosis*, *adjective*).\n" +
                "- For Science topics, practice drawing clear, large, and fully-labeled diagrams.\n" +
                "- For Mathematics topics, show your step-by-step working: write the formula, substitute the values, calculate intermediate values on separate lines, and state your final answer with correct units!"
            }
        }
    }

    private fun getFallbackFeedback(studentAnswer: String, totalMarks: Int): TheoryFeedbackResult {
        val score = if (studentAnswer.length > 50) {
            (totalMarks * 0.8).coerceAtMost(totalMarks.toDouble())
        } else if (studentAnswer.length > 20) {
            (totalMarks * 0.6).coerceAtMost(totalMarks.toDouble())
        } else {
            (totalMarks * 0.3).coerceAtMost(totalMarks.toDouble())
        }
        val pct = (score / totalMarks) * 100.0
        val grade = when {
            pct >= 80.0 -> "A1"
            pct >= 70.0 -> "B2"
            pct >= 60.0 -> "B3"
            pct >= 50.0 -> "C5"
            else -> "D7"
        }

        return TheoryFeedbackResult(
            marksAwarded = score,
            totalMarks = totalMarks.toDouble(),
            percentage = pct,
            grade = grade,
            strengths = listOf("Provided a response", "Used clear handwriting/input"),
            weaknesses = listOf("Missing depth in technical terms", "Check spelling and units"),
            corrections = listOf("Expand more on the definition of raw materials", "Write equations with balanced coefficients if applicable"),
            modelAnswerSummary = "Ensure all components are labeled and key steps are explained step-by-step.",
            encouragement = "Great effort! (AI feedback offline fallback mode activated. Setup Gemini API Key for real-time intelligent grading)."
        )
    }

    private var cachedAccountId: String? = "4ae30fa5020a08979e1478890914beed"

    private suspend fun getCloudflareAccountId(cfToken: String): String? = withContext(Dispatchers.IO) {
        try { com.example.BuildConfig.CLOUDFLARE_ACCOUNT_ID.trim() } catch (e: Exception) { null }
    }

    private suspend fun getCloudflareChatResponse(userMessage: String, chatHistory: List<Pair<String, Boolean>>): String? = withContext(Dispatchers.IO) {
        val cfToken = try { com.example.BuildConfig.CLOUDFLARE_API_TOKEN.trim() } catch (e: Exception) { return@withContext null }
        if (cfToken.isBlank() || cfToken == "your_cloudflare_api_token_here") return@withContext null
        val accountId = getCloudflareAccountId(cfToken) ?: return@withContext null
        
        val modelsToTry = listOf(
            "@cf/meta/llama-3.1-8b-instruct",
            "@cf/zhipuai/glm-4.7-flash",
            "@cf/zhipuai/glm-4-9b-chat"
        )
        
        for (modelName in modelsToTry) {
            try {
                val messagesArray = JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "system")
                        put("content", "You are Eself Bot, an Academic AI Chat Assistant for Junior High School (JHS) students in Ghana. When a user asks a question, you MUST follow these guidelines:\n1. Subject Heading: Automatically detect the academic subject of the user's question and append a subject-specific heading in brackets (e.g., [Mathematics], [Science], [English Language], [Social Studies], [Information and Communications Technology]) to the very start of your response on its own line. For example, if the question is about gravity, start the response with '[Science]\\n\\n'. If it is about ratios, start with '[Mathematics]\\n\\n'.\n2. Subject-Specific Academic Explanation: Answer the question comprehensively using the standard terminology and academic conventions of that subject (e.g., using precise biological/chemical terms for Science, step-by-step substitution formulas for Math, parts of speech for English, or factual social/economic terms for Social Studies).\n3. BECE Exam Strategy & Grading: Provide a dedicated, prominent section called '📝 HOW TO ANSWER THIS IN BECE EXAMS' explaining how WAEC examiners grade this specific topic. State what key terms, phrases, steps, or units they must write in Section A or Section B of the BECE to secure full marks.\n\nFocus entirely on answering the question by defining, calculating, and/or explaining it with rich detail and educational context. Do not reference any mobile application, ExamBot, or specific software features. Provide clear academic definitions, step-by-step mathematical calculations, or comprehensive conceptual explanations depending on what is asked. Keep explanations direct, clean, extremely detailed, and easy for a student to follow. For mathematical solutions, state the formula, substitute values, show intermediate steps clearly on separate lines, and state the final answer with units. For formatting equations, use standard unicode and notation (e.g. use ² for squared, ³ for cubed, √ for square root, × for multiplication, ÷ for division). Put each step of mathematical workings on a new line. CRITICAL: NEVER use LaTeX, MathJax, or raw LaTeX mathematical formatting (such as $$, $, \\frac, \\text, \\begin, etc.) under any circumstances. Instead, write equations and fractions using standard friendly text and symbols. Do not provide unrequested study tips, app instructions, or promotional text.")
                    })
                    for (turn in chatHistory) {
                        put(JSONObject().apply {
                            put("role", if (turn.second) "user" else "assistant")
                            put("content", turn.first)
                        })
                    }
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", userMessage)
                    })
                }
                
                val mediaType = "application/json; charset=utf-8".toMediaType()
                
                // Try OpenAI-compatible chat completions first
                val chatEndpoint = "https://api.cloudflare.com/client/v4/accounts/$accountId/ai/v1/chat/completions"
                val jsonPayload = JSONObject().apply {
                    put("model", modelName)
                    put("messages", messagesArray)
                    put("max_tokens", 4096)
                }
                
                val chatRequest = Request.Builder()
                    .url(chatEndpoint)
                    .header("Authorization", "Bearer $cfToken")
                    .post(jsonPayload.toString().toRequestBody(mediaType))
                    .build()
                    
                val chatResponse = cloudflareClient.newCall(chatRequest).execute()
                if (chatResponse.isSuccessful) {
                    val chatResponseBody = chatResponse.body?.string() ?: ""
                    val chatResponseJson = JSONObject(chatResponseBody)
                    val choices = chatResponseJson.optJSONArray("choices")
                    if (choices != null && choices.length() > 0) {
                        val firstChoice = choices.getJSONObject(0)
                        val message = firstChoice.optJSONObject("message")
                        if (message != null) {
                            val content = message.optString("content", "")
                            if (content.isNotBlank()) {
                                Log.i(TAG, "Chat response success using model: $modelName via chat completion")
                                return@withContext content
                            }
                        }
                    }
                } else {
                    val errorBody = chatResponse.body?.string() ?: "no error body"
                    Log.w(TAG, "OpenAI-compatible chat completion failed for model $modelName, status: ${chatResponse.code}, body: $errorBody")
                }
                
                // Fallback to direct run endpoint
                val runEndpoint = "https://api.cloudflare.com/client/v4/accounts/$accountId/ai/run/$modelName"
                val runPayload = JSONObject().apply {
                    put("messages", messagesArray)
                    put("max_tokens", 4096)
                }
                val runRequest = Request.Builder()
                    .url(runEndpoint)
                    .header("Authorization", "Bearer $cfToken")
                    .post(runPayload.toString().toRequestBody(mediaType))
                    .build()
                    
                val runResponse = cloudflareClient.newCall(runRequest).execute()
                if (runResponse.isSuccessful) {
                    val runBodyStr = runResponse.body?.string() ?: ""
                    val runJson = JSONObject(runBodyStr)
                    val runResult = runJson.optJSONObject("result")
                    if (runResult != null && runResult.has("response")) {
                        val response = runResult.getString("response")
                        if (response.isNotBlank()) {
                            Log.i(TAG, "Chat response success using model: $modelName via direct run")
                            return@withContext response
                        }
                    }
                } else {
                    val errorBody = runResponse.body?.string() ?: "no error body"
                    Log.e(TAG, "Direct run endpoint failed for model $modelName, status: ${runResponse.code}, body: $errorBody")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Cloudflare Workers AI chat failed for model $modelName: ${e.message}", e)
            }
        }
        null
    }

    private suspend fun getCloudflareTheoryFeedback(
        questionText: String,
        markingScheme: String,
        totalMarks: Int,
        studentAnswer: String
    ): TheoryFeedbackResult? = withContext(Dispatchers.IO) {
        val cfToken = try { com.example.BuildConfig.CLOUDFLARE_API_TOKEN.trim() } catch (e: Exception) { return@withContext null }
        if (cfToken.isBlank() || cfToken == "your_cloudflare_api_token_here") return@withContext null
        val accountId = getCloudflareAccountId(cfToken) ?: return@withContext null
        
        val prompt = """
            You are an experienced Ghana JHS examiner and educator. 
            Evaluate the student's answer strictly based on the official marking scheme and award marks out of ${totalMarks}.
            Be fair but strict. Provide a clear, encouraging, and educational explanation.

            QUESTION: ${questionText}
            OFFICIAL MARKING SCHEME: ${markingScheme}
            TOTAL MARKS: ${totalMarks}
            STUDENT ANSWER: ${studentAnswer}

            Respond STRICTLY with a valid JSON object matching this schema exactly, with NO markdown formatting around it (no ```json):
            {
              "marks_awarded": [number],
              "total_marks": [number],
              "percentage": [number],
              "grade": "A1" or "B2" or "B3" or "C4" or "C5" or "C6" or "D7" or "E8" or "F9",
              "feedback": {
                "strengths": ["string", "string"],
                "weaknesses": ["string", "string"],
                "corrections": ["string", "string"],
                "model_answer_summary": "string"
              },
              "encouragement": "string"
            }
        """.trimIndent()
        
        val mediaType = "application/json; charset=utf-8".toMediaType()
        
        val modelsToTry = listOf(
            "@cf/meta/llama-3.1-8b-instruct",
            "@cf/zhipuai/glm-4.7-flash",
            "@cf/zhipuai/glm-4-9b-chat"
        )
        
        for (modelName in modelsToTry) {
            try {
                val runEndpoint = "https://api.cloudflare.com/client/v4/accounts/$accountId/ai/run/$modelName"
                val runPayload = JSONObject().apply {
                    put("messages", JSONArray().apply {
                        put(JSONObject().apply {
                            put("role", "system")
                            put("content", "You are a professional JHS exam grading assistant. Always return response in raw valid JSON format matching the schema requested.")
                        })
                        put(JSONObject().apply {
                            put("role", "user")
                            put("content", prompt)
                        })
                    })
                }
                
                val runRequest = Request.Builder()
                    .url(runEndpoint)
                    .header("Authorization", "Bearer $cfToken")
                    .post(runPayload.toString().toRequestBody(mediaType))
                    .build()
                    
                val runResponse = cloudflareClient.newCall(runRequest).execute()
                if (runResponse.isSuccessful) {
                    val runBodyStr = runResponse.body?.string() ?: ""
                    val runJson = JSONObject(runBodyStr)
                    val runResult = runJson.optJSONObject("result") ?: continue
                    val textResult = runResult.optString("response", "").trim()
                    if (textResult.isEmpty()) continue
                    
                    var cleanJson = textResult
                    if (cleanJson.contains("```")) {
                        if (cleanJson.contains("```json")) {
                            cleanJson = cleanJson.substringAfter("```json").substringBefore("```").trim()
                        } else {
                            cleanJson = cleanJson.substringAfter("```").substringBefore("```").trim()
                        }
                    }
                    
                    val firstBrace = cleanJson.indexOf('{')
                    val lastBrace = cleanJson.lastIndexOf('}')
                    if (firstBrace != -1 && lastBrace != -1 && lastBrace > firstBrace) {
                        cleanJson = cleanJson.substring(firstBrace, lastBrace + 1)
                    }
                    
                    val feedbackJson = JSONObject(cleanJson)
                    val marksAwarded = feedbackJson.getDouble("marks_awarded")
                    val percentage = feedbackJson.getDouble("percentage")
                    val grade = feedbackJson.getString("grade")
                    val innerFeedback = feedbackJson.getJSONObject("feedback")
                    
                    val strengths = ArrayList<String>()
                    val strArr = innerFeedback.optJSONArray("strengths")
                    if (strArr != null) {
                        for (i in 0 until strArr.length()) strengths.add(strArr.getString(i))
                    }
                    
                    val weaknesses = ArrayList<String>()
                    val weakArr = innerFeedback.optJSONArray("weaknesses")
                    if (weakArr != null) {
                        for (i in 0 until weakArr.length()) weaknesses.add(weakArr.getString(i))
                    }
                    
                    val corrections = ArrayList<String>()
                    val corrArr = innerFeedback.optJSONArray("corrections")
                    if (corrArr != null) {
                        for (i in 0 until corrArr.length()) corrections.add(corrArr.getString(i))
                    }
                    
                    val modelSummary = innerFeedback.optString("model_answer_summary", "")
                    val encouragement = feedbackJson.optString("encouragement", "Good effort!")

                    Log.i(TAG, "Grading feedback success using model: $modelName")
                    return@withContext TheoryFeedbackResult(
                        marksAwarded = marksAwarded,
                        totalMarks = totalMarks.toDouble(),
                        percentage = percentage,
                        grade = grade,
                        strengths = strengths,
                        weaknesses = weaknesses,
                        corrections = corrections,
                        modelAnswerSummary = modelSummary,
                        encouragement = encouragement
                    )
                } else {
                    Log.w(TAG, "Direct run endpoint failed for grading on model $modelName, status: ${runResponse.code}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Theory feedback failed for model $modelName: ${e.message}", e)
            }
        }
        null
    }

    suspend fun getEndOfDaySummary(
        finishedTopics: List<String>,
        chatQueries: List<String>
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext getOfflineEndOfDaySummary(finishedTopics, chatQueries)
        }
        
        val prompt = """
            You are an Academic AI Coach for Ghanaian Junior High School (JHS) students preparing for their BECE (Basic Education Certificate Examination).
            Your job is to generate a consolidated, inspiring, and actionable "End of Day Study Summary" based on the student's daily activities.
            
            DAILY ACTIVITY DETAILS:
            - Practice Exam Topics Finished Today: ${if (finishedTopics.isEmpty()) "None yet" else finishedTopics.joinToString(", ")}
            - AI Chat Questions / Topics Searched Today: ${if (chatQueries.isEmpty()) "None yet" else chatQueries.joinToString(", ")}
            
            Please provide a structured response with the following sections using friendly, clear, and encouraging tone:
            
            1. 🌟 TODAY'S ACCOMPLISHMENTS: Summarize what they did today (exams taken and questions asked) and congratulate them on their hard work.
            2. 🎯 CORE TOPICS MASTERED: Give a clear explanation of the main concepts they worked on today (e.g., in Integrated Science, Maths, or English).
            3. 🔍 CHALLENGE AREAS & KEY REVISIONS: Based on the topics/queries, highlight what important JHS definitions or calculations they should review before sleeping.
            4. 🚀 ACTION PLAN FOR TOMORROW: Provide 3 clear, small, and highly actionable steps for their studies tomorrow to keep their momentum.
            
            Use bold headings, bullet points, and clean unicode spacing. Keep it direct, beautifully formatted with markdown, and empowering for a JHS student!
        """.trimIndent()

        val jsonRequest = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", prompt)
                        })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.7)
            })
        }

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val requestBody = jsonRequest.toString().toRequestBody(mediaType)
        val request = Request.Builder()
            .url("$BASE_URL?key=$apiKey")
            .post(requestBody)
            .build()

        try {
            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val responseBody = response.body?.string() ?: ""
                val jsonResponse = JSONObject(responseBody)
                val candidates = jsonResponse.getJSONArray("candidates")
                val text = candidates.getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
                text
            } else {
                getOfflineEndOfDaySummary(finishedTopics, chatQueries)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate AI End of Day Summary: ${e.message}", e)
            getOfflineEndOfDaySummary(finishedTopics, chatQueries)
        }
    }

    fun getOfflineEndOfDaySummary(finishedTopics: List<String>, chatQueries: List<String>): String {
        val sb = java.lang.StringBuilder()
        sb.append("🌅 **Your Consolidated 'End of Day' Study Summary**\n\n")
        
        sb.append("### 🌟 Today's Accomplishments\n")
        if (finishedTopics.isEmpty() && chatQueries.isEmpty()) {
            sb.append("You haven't completed any exam sessions or asked any questions in the AI Chat today yet. Start practicing and learning to build your end-of-day summary!\n\n")
            sb.append("Consistent daily practice is the key to unlocking your maximum potential and scoring Grade 1 in the BECE exams.\n\n")
        } else {
            sb.append("Fantastic job studying today! Here is what you achieved:\n")
            if (finishedTopics.isNotEmpty()) {
                sb.append("- Completed **${finishedTopics.size} WAEC practice exam sessions** covering topics like: ${finishedTopics.joinToString(", ")}.\n")
            }
            if (chatQueries.isNotEmpty()) {
                 sb.append("- Consulted **Eself Bot ${chatQueries.size} times** to learn about: ${chatQueries.joinToString(", ")}.\n")
            }
            sb.append("\nYour dedication to learning today is highly commendable. You are one step closer to your academic dreams!\n\n")
        }
        
        sb.append("### 🎯 Core Topics Mastered & Subject Insights\n")
        if (finishedTopics.isEmpty() && chatQueries.isEmpty()) {
            sb.append("- **Integrated Science**: General revision of environmental, living, and physical systems.\n")
            sb.append("- **Mathematics**: Fundamental arithmetic, fractions, and algebraic equations.\n")
            sb.append("- **English Language**: Key parts of speech, vocabulary, and sentence structures.\n\n")
        } else {
            val allTopics = (finishedTopics + chatQueries).distinct()
            for (topic in allTopics.take(3)) {
                sb.append("- **$topic**: ")
                val t = topic.lowercase()
                when {
                    t.contains("teeth") || t.contains("mouth") || t.contains("digest") -> {
                        sb.append("You reviewed the structure of the mouth, functions of teeth (incisors, canines, premolars, molars), mechanical chewing, and salivary enzyme actions in starch digestion.\n")
                    }
                    t.contains("kidney") || t.contains("excret") -> {
                        sb.append("You learned about kidneys, ultrafiltration in nephrons, selective reabsorption, osmoregulation, and the pathways of ureter, bladder, and urethra.\n")
                    }
                    t.contains("heart") || t.contains("circulat") -> {
                        sb.append("You studied the four chambers of the heart, difference between thick-walled arteries and thin veins, and human double circulation.\n")
                    }
                    t.contains("photosynthesis") -> {
                        sb.append("You mastered the green plant food manufacturing formula: Carbon Dioxide + Water in the presence of Sunlight & Chlorophyll produces Glucose + Oxygen.\n")
                    }
                    t.contains("ratio") || t.contains("share") -> {
                        sb.append("You practiced step-by-step ratio calculations: finding total parts, calculating the value of one part, and multiplying back.\n")
                    }
                    t.contains("fraction") || t.contains("calculate") -> {
                        sb.append("You worked through fraction simplification, order of operations, and finding fractional portions of whole numbers.\n")
                    }
                    t.contains("noun") || t.contains("verb") || t.contains("parts of speech") -> {
                        sb.append("You reviewed the English parts of speech (nouns, pronouns, verbs, adjectives, adverbs) and their grammatical applications.\n")
                    }
                    t.contains("force") || t.contains("energy") || t.contains("law") -> {
                        sb.append("You explored forces (friction, gravity, upthrust), Newton's three laws of motion, and energy conservation.\n")
                    }
                    else -> {
                        sb.append("You analyzed key educational definitions, core structures, and practical JHS applications associated with this topic.\n")
                    }
                }
            }
            sb.append("\n")
        }
        
        sb.append("### 🔍 Challenge Areas & Key Revisions\n")
        sb.append("Before you go to sleep tonight, make sure to read and review these JHS exam concepts:\n")
        sb.append("1. **State Definitions Clearly**: In WAEC Section B, always write out complete, formal definitions rather than partial/vague phrases.\n")
        sb.append("2. **Show Workings**: For all Mathematics questions, write down the formula, show every substitution step, and add the final units (e.g., GH₵, cm², kg).\n")
        sb.append("3. **Scientific Diagrams**: Practice drawing and labeling basic biological diagrams (like the human eye, the nephron, or the respiratory system).\n\n")
        
        sb.append("### 🚀 Action Plan for Tomorrow\n")
        sb.append("1. **Re-take Weak Exams**: Open the Practice tab and re-attempt any exam where you scored less than 80% to achieve mastery.\n")
        sb.append("2. **Ask AI Chat for Elaborations**: If any concept from today remains confusing, type it into the AI Chat to get detailed examples.\n")
        sb.append("3. **Discuss with a Friend**: Teaching a classmate what you learned today is the ultimate way to lock the knowledge in your memory!\n\n")
        
        sb.append("Keep up the outstanding effort! Consistently revising each day is what separates average results from Grade 1 excellence in your JHS exams.")
        return sb.toString()
    }
}

data class TheoryFeedbackResult(
    val marksAwarded: Double,
    val totalMarks: Double,
    val percentage: Double,
    val grade: String,
    val strengths: List<String>,
    val weaknesses: List<String>,
    val corrections: List<String>,
    val modelAnswerSummary: String,
    val encouragement: String
)
