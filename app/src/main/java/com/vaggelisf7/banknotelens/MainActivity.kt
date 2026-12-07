package com.vaggelisf7.banknotelens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Build
import android.text.Html
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var resultText: TextView
    private lateinit var catalogQuery: EditText
    private lateinit var wikidataResults: LinearLayout
    private lateinit var banknoteIndexButton: Button
    private lateinit var imageCapture: ImageCapture
    private lateinit var cameraExecutor: ExecutorService

    private var lastOcrText: String = ""
    private val cameraPermission = 100
    private val mainHandler by lazy { android.os.Handler(mainLooper) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraExecutor = Executors.newSingleThreadExecutor()

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 10, 16, 18)
        }
        val title = TextView(this).apply {
            text = "BANKNOTE LENS"
            textSize = 24f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 8)
        }
        val subtitle = TextView(this).apply {
            text = "Αναγνώριση χαρτονομισμάτων από όλο τον κόσμο"
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 8)
        }
        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        val captureButton = Button(this).apply {
            text = "1. ΦΩΤΟΓΡΑΦΙΣΗ"
            setOnClickListener { takePhoto() }
        }
        resultText = TextView(this).apply {
            text = "Φωτογράφισε ένα χαρτονόμισμα. Το OCR θα προσπαθήσει να διαβάσει επιγραφές, αριθμούς και ονομαστικές αξίες. Δεν αποθηκεύονται φωτογραφίες ή δείγματα στη συσκευή."
            textSize = 14f
            setTextIsSelectable(true)
            setPadding(4, 8, 4, 12)
        }
        val abanknoteButton = Button(this).apply {
            text = "2. ΑΝΑΓΝΩΡΙΣΗ ΦΩΤΟΓΡΑΦΙΑΣ ΜΕ ABANKNOTE"
            setOnClickListener { openExternal("https://abanknote.com/identify") }
        }
        val banknoteMuseumButton = Button(this).apply {
            text = "3. BANK NOTE MUSEUM (BANKNOTE.WS)"
            setOnClickListener { openExternal("https://banknote.ws/") }
        }

        catalogQuery = EditText(this).apply {
            hint = "π.χ. banknote, χώρα ή νόμισμα"
            setSingleLine(true)
            textSize = 14f
        }

        content.addView(title)
        content.addView(subtitle)
        content.addView(previewView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(250)
        ))
        content.addView(captureButton)
        content.addView(resultText)
        content.addView(abanknoteButton)
        content.addView(TextView(this).apply {
            text = "Η ABanknote προσφέρει αναγνώριση με ανέβασμα φωτογραφίας. Η διαδικασία ολοκληρώνεται στον ιστότοπό της και μπορεί να απαιτεί δωρεάν λογαριασμό."
            textSize = 12f
            setPadding(4, 0, 4, 8)
        })
        content.addView(banknoteMuseumButton)
        content.addView(TextView(this).apply {
            text = "Το Bank Note Museum είναι εικονογραφημένος κατάλογος χαρτονομισμάτων ανά ήπειρο και χώρα. Δεν αποτελεί επιβεβαιωμένη υπηρεσία αυτόματης αναγνώρισης φωτογραφίας."
            textSize = 12f
            setPadding(4, 0, 4, 8)
        })
        banknoteIndexButton = Button(this).apply {
            text = "4. ΑΝΑΖΗΤΗΣΗ OCR ΣΤΟ BANKNOTE INDEX"
            isEnabled = false
            setOnClickListener { searchBanknoteIndex() }
        }
        content.addView(banknoteIndexButton)
        content.addView(TextView(this).apply {
            text = "ΑΝΑΖΗΤΗΣΗ ΣΤΗ WIKIDATA"
            textSize = 18f
            setPadding(0, 18, 0, 4)
        })
        content.addView(TextView(this).apply {
            text = "Αναζήτησε εγγραφές για χαρτονομίσματα, νομίσματα, χώρες και εκδότες. Η εφαρμογή εμφανίζει τα διαθέσιμα στοιχεία της Wikidata χωρίς να χρησιμοποιεί το Wikimedia Commons."
            textSize = 13f
        })
        content.addView(catalogQuery)
        content.addView(TextView(this).apply {
            text = "WIKIDATA – ΣΤΟΙΧΕΙΑ ΕΚΔΟΣΕΩΝ ΚΑΙ ΝΟΜΙΣΜΑΤΩΝ"
            textSize = 18f
            setPadding(0, 18, 0, 4)
        })
        content.addView(TextView(this).apply {
            text = "Δεύτερη ανεξάρτητη πηγή για αναζήτηση εγγραφών, εκδοτών, χωρών και νομισμάτων. Τα στοιχεία εξαρτώνται από την πληρότητα της Wikidata."
            textSize = 13f
        })
        val wikidataButton = Button(this).apply {
            text = "5. ΑΝΑΖΗΤΗΣΗ ΣΤΗ WIKIDATA"
            setOnClickListener { searchWikidata() }
        }
        wikidataResults = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(wikidataButton)
        content.addView(wikidataResults)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = true
            overScrollMode = ScrollView.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(content, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        setContentView(scroll)

        // Καθαρισμός τυχόν προσωπικών δειγμάτων από προηγούμενες εκδόσεις.
        getSharedPreferences("visual_samples", MODE_PRIVATE).edit().clear().apply()
        if (hasCameraPermission()) startCamera() else ActivityCompat.requestPermissions(
            this, arrayOf(Manifest.permission.CAMERA), cameraPermission
        )
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun hasCameraPermission() = ContextCompat.checkSelfPermission(
        this, Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == cameraPermission && grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) startCamera()
        else resultText.text = "Απαιτείται άδεια χρήσης της κάμερας."
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
            try {
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
            } catch (e: Exception) {
                resultText.text = "Σφάλμα εκκίνησης κάμερας: ${e.message}"
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        if (!::imageCapture.isInitialized) {
            resultText.text = "Η κάμερα δεν είναι ακόμη έτοιμη."
            return
        }
        lastOcrText = ""
        banknoteIndexButton.isEnabled = false
        resultText.text = "Επεξεργασία φωτογραφίας..."
        imageCapture.takePicture(cameraExecutor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(proxy: ImageProxy) {
                val mediaImage = proxy.image
                if (mediaImage == null) {
                    proxy.close()
                    runOnUiThread { resultText.text = "Δεν ήταν δυνατή η ανάγνωση της φωτογραφίας." }
                    return
                }
                val input = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                val recognizers = listOf(
                    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS),
                    TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build()),
                    TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()),
                    TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build()),
                    TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
                )
                val labels = listOf("Λατινικό", "Κινεζικό", "Ντεβαναγκάρι", "Ιαπωνικό", "Κορεατικό")
                val tasks = recognizers.map { it.process(input) }
                Tasks.whenAllSuccess<Text>(tasks)
                    .addOnSuccessListener { results ->
                        val found = results.mapIndexedNotNull { i, t ->
                            t.text.trim().takeIf { it.isNotBlank() }?.let { "${labels[i]}: $it" }
                        }
                        val searchText = results.map { it.text.trim() }
                            .filter { it.isNotBlank() }
                            .distinct()
                            .joinToString("\n")
                        runOnUiThread {
                            lastOcrText = searchText
                            banknoteIndexButton.isEnabled = searchText.isNotBlank()
                            val ocr = if (found.isEmpty()) "Δεν εντοπίστηκε αναγνώσιμο κείμενο." else
                                "ΣΥΜΠΛΗΡΩΜΑΤΙΚΟ OCR:\n" + found.joinToString("\n")
                            resultText.text = "Η οπτική αποτύπωση ολοκληρώθηκε.\n" +
                                "Χρησιμοποίησε το OCR ως βοήθημα αναζήτησης· δεν αποτελεί βέβαιη ταυτοποίηση.\n\n" + ocr
                        }
                    }
                    .addOnFailureListener { error ->
                        runOnUiThread {
                            lastOcrText = ""
                            banknoteIndexButton.isEnabled = false
                            resultText.text = "Η οπτική αποτύπωση ολοκληρώθηκε. Το OCR απέτυχε: ${error.message}"
                        }
                    }
                    .addOnCompleteListener {
                        recognizers.forEach { it.close() }
                        proxy.close()
                    }
            }

            override fun onError(exception: ImageCaptureException) {
                runOnUiThread { resultText.text = "Αποτυχία φωτογράφισης: ${exception.message}" }
            }
        })
    }

    private fun searchBanknoteIndex() {
        val query = lastOcrText.trim()
        if (query.isBlank()) {
            resultText.text = "Δεν υπάρχει αναγνωρισμένο κείμενο για αναζήτηση."
            banknoteIndexButton.isEnabled = false
            return
        }

        try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val searchUrl = "https://banknoteindex.com/search.mhtml" +
                "?linktype=ReSearchBasic" +
                "&SearchText=$encodedQuery" +
                "&start_search=Search"
            val intent = android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse(searchUrl)
            )
            startActivity(intent)
        } catch (e: Exception) {
            resultText.text = "Δεν ήταν δυνατό να ανοίξει η αναζήτηση: ${e.message}"
        }
    }

    private data class WikidataEntry(
        val id: String, val label: String, val description: String, val pageUrl: String
    )

    private fun searchWikidata() {
        val term = catalogQuery.text.toString().trim()
        if (term.isBlank()) {
            catalogQuery.error = "Γράψε χώρα, νόμισμα ή ονομαστική αξία"
            return
        }
        wikidataResults.removeAllViews()
        wikidataResults.addView(TextView(this).apply { text = "Αναζήτηση στη Wikidata..." })
        Thread {
            try {
                val encoded = URLEncoder.encode("$term banknote", "UTF-8")
                val endpoint = "https://www.wikidata.org/w/api.php?action=wbsearchentities&search=$encoded&language=en&uselang=en&format=json&limit=8"
                val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 20000
                    setRequestProperty("User-Agent", "BanknoteLensAndroid/0.8 (educational banknote reference app)")
                }
                val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                connection.disconnect()
                val results = json.optJSONArray("search")
                val records = mutableListOf<WikidataEntry>()
                if (results != null) {
                    for (i in 0 until results.length()) {
                        val item = results.optJSONObject(i) ?: continue
                        val id = item.optString("id").trim()
                        if (!id.matches(Regex("Q[0-9]+"))) continue
                        records.add(WikidataEntry(id, item.optString("label"),
                            item.optString("description"), item.optString("url")))
                    }
                }
                mainHandler.post {
                    wikidataResults.removeAllViews()
                    if (records.isEmpty()) {
                        wikidataResults.addView(TextView(this).apply {
                            text = "Δεν βρέθηκαν εγγραφές. Δοκίμασε τον όρο στα αγγλικά."
                        })
                    } else {
                        wikidataResults.addView(TextView(this).apply {
                            text = "Εγγραφές Wikidata: ${records.size}. Επίλεξε «ΣΤΟΙΧΕΙΑ ΚΑΙ ΕΙΚΟΝΑ» για αναλυτικότερα δεδομένα."
                            textSize = 13f
                        })
                        records.forEach { entry ->
                            val block = LinearLayout(this).apply {
                                orientation = LinearLayout.VERTICAL
                                setPadding(8, 8, 8, 12)
                            }
                            block.addView(TextView(this).apply {
                                text = "${entry.label} (${entry.id})"
                                textSize = 16f
                            })
                            block.addView(TextView(this).apply {
                                text = entry.description.ifBlank { "Δεν υπάρχει περιγραφή." }
                                textSize = 13f
                            })
                            block.addView(Button(this).apply {
                                text = "ΣΤΟΙΧΕΙΑ ΚΑΙ ΕΙΚΟΝΑ"
                                setOnClickListener { loadWikidataDetails(entry, block) }
                            })
                            block.addView(Button(this).apply {
                                text = "Άνοιγμα εγγραφής Wikidata"
                                setOnClickListener {
                                    if (entry.pageUrl.isNotBlank()) startActivity(
                                        android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(entry.pageUrl))
                                    )
                                }
                            })
                            wikidataResults.addView(block)
                        }
                    }
                }
            } catch (e: Exception) {
                mainHandler.post {
                    wikidataResults.removeAllViews()
                    wikidataResults.addView(TextView(this).apply {
                        text = "Η αναζήτηση Wikidata απέτυχε: ${e.message}"
                    })
                }
            }
        }.start()
    }

    private fun loadWikidataDetails(entry: WikidataEntry, block: LinearLayout) {
        val loading = TextView(this).apply {
            text = "Ανάκτηση στοιχείων από τη Wikidata..."
            textSize = 13f
        }
        block.addView(loading)
        Thread {
            try {
                val endpoint = "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=${entry.id}&props=labels%7Cdescriptions%7Cclaims%7Csitelinks%2Furls&languages=en%7Cel&languagefallback=1&format=json"
                val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 20000
                    setRequestProperty("User-Agent", "BanknoteLensAndroid/0.8 (educational banknote reference app)")
                }
                val response = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                connection.disconnect()
                val entity = response.optJSONObject("entities")?.optJSONObject(entry.id)
                    ?: throw IllegalStateException("Δεν επιστράφηκε η εγγραφή ${entry.id}")
                val claims = entity.optJSONObject("claims") ?: JSONObject()
                val countryId = claimEntityId(claims, "P17")
                val typeId = claimEntityId(claims, "P31")
                val currencyId = claimEntityId(claims, "P38")
                val imageFile = claims.optJSONArray("P18")?.optJSONObject(0)
                    ?.optJSONObject("mainsnak")?.optJSONObject("datavalue")
                    ?.optString("value")?.takeIf { it.isNotBlank() }
                val summary = buildString {
                    append("Wikidata ID: ${entry.id}\\n")
                    append("Χώρα (P17): ${countryId ?: "Δεν δηλώνεται"}\\n")
                    append("Κατηγορία (P31): ${typeId ?: "Δεν δηλώνεται"}\\n")
                    append("Νόμισμα (P38): ${currencyId ?: "Δεν δηλώνεται"}\\n")
                    append("Συνδεδεμένο αρχείο εικόνας (P18): ${imageFile ?: "Δεν υπάρχει"}\\n\\n")
                    append("Η εφαρμογή δεν κατεβάζει ούτε εμφανίζει εικόνες από το Wikimedia Commons.\\n")
                    append("Τα Q-ID είναι αναγνωριστικά οντοτήτων της Wikidata και μπορείς να ανοίξεις την εγγραφή για πλήρη στοιχεία.")
                }
                mainHandler.post {
                    loading.text = summary
                    loading.setTextIsSelectable(true)
                    block.addView(Button(this).apply {
                        text = "Άνοιγμα πλήρους εγγραφής Wikidata"
                        setOnClickListener {
                            startActivity(android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://www.wikidata.org/wiki/${entry.id}")
                            ))
                        }
                    })
                }
            } catch (e: Exception) {
                mainHandler.post {
                    loading.text = "Δεν ήταν δυνατή η ανάκτηση των αναλυτικών στοιχείων: ${e.message}"
                }
            }
        }.start()
    }

    private fun claimEntityId(claims: JSONObject, property: String): String? =
        claims.optJSONArray(property)?.optJSONObject(0)
            ?.optJSONObject("mainsnak")?.optJSONObject("datavalue")
            ?.optJSONObject("value")?.optString("id")?.takeIf { it.matches(Regex("Q[0-9]+")) }

    private fun cleanMetadata(value: String): String =
        value.replace(Regex("<[^>]*>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(500)

    private fun metadataValue(metadata: JSONObject, key: String): String =
        cleanMetadata(metadata.optJSONObject(key)?.optString("value").orEmpty())

    private fun openExternal(url: String) {
        try {
            startActivity(android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse(url)
            ))
        } catch (e: Exception) {
            resultText.text = "Δεν ήταν δυνατό να ανοίξει ο ιστότοπος: ${e.message}"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
    }
}
