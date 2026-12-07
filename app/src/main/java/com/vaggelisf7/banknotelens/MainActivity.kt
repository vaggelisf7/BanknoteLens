package com.vaggelisf7.banknotelens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Build
import android.text.Html
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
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
    private lateinit var nameInput: EditText
    private lateinit var catalogQuery: EditText
    private lateinit var catalogResults: LinearLayout
    private lateinit var wikidataResults: LinearLayout
    private lateinit var saveButton: Button
    private lateinit var matchButton: Button
    private lateinit var banknoteIndexButton: Button
    private lateinit var imageCapture: ImageCapture
    private lateinit var cameraExecutor: ExecutorService

    private var lastDescriptor: FloatArray? = null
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
            text = "Οπτική σύγκριση χαρτονομισμάτων • χωρίς συνδρομή"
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
        nameInput = EditText(this).apply {
            hint = "Ονομασία δείγματος (π.χ. 10 ευρώ, εμπρός)"
            isSingleLine = true
            textSize = 14f
        }
        saveButton = Button(this).apply {
            text = "2. ΑΠΟΘΗΚΕΥΣΗ ΩΣ ΔΕΙΓΜΑ"
            isEnabled = false
            setOnClickListener { saveReference() }
        }
        matchButton = Button(this).apply {
            text = "3. ΣΥΓΚΡΙΣΗ ΜΕ ΤΑ ΔΕΙΓΜΑΤΑ ΜΟΥ"
            isEnabled = false
            setOnClickListener { identifyReference() }
        }
        resultText = TextView(this).apply {
            text = "Φωτογράφισε ένα χαρτονόμισμα. Μπορείς να αποθηκεύσεις γνωστά δείγματα και να τα συγκρίνεις με επόμενες φωτογραφίες."
            textSize = 14f
            setTextIsSelectable(true)
            setPadding(4, 8, 4, 12)
        }

        val catalogTitle = TextView(this).apply {
            text = "ΕΞΩΤΕΡΙΚΟΣ ΚΑΤΑΛΟΓΟΣ – WIKIMEDIA COMMONS"
            textSize = 18f
            setPadding(0, 18, 0, 4)
        }
        val catalogInfo = TextView(this).apply {
            text = "Αναζήτησε εικόνες χαρτονομισμάτων από το δημόσιο αποθετήριο Wikimedia Commons. Εμφανίζονται μόνο αποτελέσματα με δηλωμένα στοιχεία άδειας. Η αναζήτηση βοηθά στην έρευνα, δεν ταυτοποιεί αυτόματα τη φωτογραφία."
            textSize = 13f
        }
        catalogQuery = EditText(this).apply {
            hint = "π.χ. Greek drachma banknote ή 100 euro"
            setSingleLine(true)
            textSize = 14f
        }
        val catalogButton = Button(this).apply {
            text = "5. ΑΝΑΖΗΤΗΣΗ ΣΤΟΝ ΕΞΩΤΕΡΙΚΟ ΚΑΤΑΛΟΓΟ"
            setOnClickListener { searchCommons() }
        }
        catalogResults = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        content.addView(title)
        content.addView(subtitle)
        content.addView(previewView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(250)
        ))
        content.addView(captureButton)
        content.addView(nameInput)
        content.addView(saveButton)
        content.addView(matchButton)
        content.addView(resultText)
        banknoteIndexButton = Button(this).apply {
            text = "4. ΑΝΑΖΗΤΗΣΗ OCR ΣΤΟ BANKNOTE INDEX"
            isEnabled = false
            setOnClickListener { searchBanknoteIndex() }
        }
        content.addView(banknoteIndexButton)
        content.addView(catalogTitle)
        content.addView(catalogInfo)
        content.addView(catalogQuery)
        content.addView(catalogButton)
        content.addView(catalogResults)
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
            text = "6. ΑΝΑΖΗΤΗΣΗ ΣΤΗ WIKIDATA"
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

        updateStoredSampleButtons()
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
                val descriptor = VisualMatcher.describe(proxy)
                val mediaImage = proxy.image
                if (mediaImage == null) {
                    proxy.close()
                    runOnUiThread { resultText.text = "Δεν ήταν δυνατή η ανάγνωση της φωτογραφίας." }
                    return
                }
                lastDescriptor = descriptor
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
                            saveButton.isEnabled = true
                            matchButton.isEnabled = storedCount() > 0
                            val ocr = if (found.isEmpty()) "Δεν εντοπίστηκε αναγνώσιμο κείμενο." else
                                "ΣΥΜΠΛΗΡΩΜΑΤΙΚΟ OCR:\n" + found.joinToString("\n")
                            resultText.text = "Η οπτική αποτύπωση ολοκληρώθηκε.\n" +
                                "Μπορείς να αποθηκεύσεις το χαρτονόμισμα ως δείγμα ή να το συγκρίνεις με ήδη αποθηκευμένα δείγματα.\n\n" + ocr
                        }
                    }
                    .addOnFailureListener { error ->
                        runOnUiThread {
                            lastOcrText = ""
                            banknoteIndexButton.isEnabled = false
                            saveButton.isEnabled = true
                            matchButton.isEnabled = storedCount() > 0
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

    private fun saveReference() {
        val descriptor = lastDescriptor ?: return
        val label = nameInput.text.toString().trim()
        if (label.isBlank()) {
            nameInput.error = "Δώσε μια ονομασία για το δείγμα"
            return
        }
        VisualMatcher.save(this, label, descriptor)
        nameInput.text.clear()
        updateStoredSampleButtons()
        resultText.text = "Αποθηκεύτηκε το δείγμα «$label» στη συσκευή. Η αποθήκευση γίνεται τοπικά."
    }

    private fun identifyReference() {
        val descriptor = lastDescriptor ?: return
        val best = VisualMatcher.findBest(this, descriptor)
        if (best == null) {
            resultText.text = "Δεν υπάρχουν αποθηκευμένα δείγματα."
            return
        }
        resultText.text = if (best.distance <= 0.22f) {
            "ΠΙΘΑΝΗ ΟΠΤΙΚΗ ΑΝΤΙΣΤΟΙΧΙΑ\n${best.label}\nΠειραματική ένδειξη ομοιότητας: ${((1f - best.distance).coerceIn(0f, 1f) * 100).toInt()}%\n\nΗ ένδειξη δεν πιστοποιεί ταυτότητα, γνησιότητα ή αξία."
        } else {
            "Δεν βρέθηκε αρκετά κοντινό δείγμα.\nΠλησιέστερο: ${best.label}\nΗ φωτογραφία δεν ταυτοποιήθηκε με ασφάλεια."
        }
    }

    private fun searchCommons() {
        val term = catalogQuery.text.toString().trim()
        if (term.isBlank()) {
            catalogQuery.error = "Γράψε χώρα, νόμισμα ή ονομαστική αξία"
            return
        }
        catalogResults.removeAllViews()
        catalogResults.addView(TextView(this).apply { text = "Αναζήτηση στο Wikimedia Commons..." })
        Thread {
            try {
                val encoded = URLEncoder.encode("banknote $term", "UTF-8")
                val endpoint = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrsearch=$encoded&gsrnamespace=6&gsrlimit=8&prop=imageinfo&iiprop=url%7Cextmetadata&iiurlwidth=420&iiextmetadatafilter=LicenseShortName%7CArtist%7CCredit%7CLicenseUrl%7CImageDescription&format=json"
                val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 20000
                    setRequestProperty("User-Agent", "BanknoteLensAndroid/0.4 (educational banknote reference app)")
                }
                val json = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val pages = JSONObject(json).optJSONObject("query")?.optJSONObject("pages")
                val entries = mutableListOf<CommonsEntry>()
                if (pages != null) {
                    val keys = pages.keys()
                    while (keys.hasNext()) {
                        val page = pages.optJSONObject(keys.next()) ?: continue
                        val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                        val meta = info.optJSONObject("extmetadata") ?: continue
                        val license = meta.optJSONObject("LicenseShortName")?.optString("value", "")?.trim().orEmpty()
                        val licenseUrl = meta.optJSONObject("LicenseUrl")?.optString("value", "")?.trim().orEmpty()
                        if (license.isBlank() || licenseUrl.isBlank()) continue
                        entries.add(CommonsEntry(
                            page.optString("title"),
                            info.optString("thumburl", info.optString("url")),
                            info.optString("descriptionurl"),
                            license,
                            cleanMetadata(meta.optJSONObject("Artist")?.optString("value", "") ?: ""),
                            cleanMetadata(meta.optJSONObject("Credit")?.optString("value", "") ?: ""),
                            cleanMetadata(meta.optJSONObject("ImageDescription")?.optString("value", "") ?: "")
                        ))
                    }
                }
                mainHandler.post {
                    catalogResults.removeAllViews()
                    if (entries.isEmpty()) {
                        catalogResults.addView(TextView(this).apply {
                            text = "Δεν βρέθηκαν εικόνες με συμπληρωμένα στοιχεία άδειας. Δοκίμασε διαφορετική γραφή ή όνομα νομίσματος."
                        })
                    } else {
                        catalogResults.addView(TextView(this).apply {
                            text = "Βρέθηκαν ${entries.size} αποτελέσματα με δηλωμένη άδεια. Έλεγξε πάντα τους όρους στην αρχική σελίδα."
                            textSize = 13f
                        })
                        entries.forEach { addCommonsCard(it) }
                    }
                }
            } catch (e: Exception) {
                mainHandler.post {
                    catalogResults.removeAllViews()
                    catalogResults.addView(TextView(this).apply {
                        text = "Η αναζήτηση απέτυχε: ${e.message}\nΈλεγξε τη σύνδεση στο διαδίκτυο και δοκίμασε ξανά."
                    })
                }
            }
        }.start()
    }

    private fun cleanMetadata(value: String): String =
        (if (Build.VERSION.SDK_INT >= 24) Html.fromHtml(value, Html.FROM_HTML_MODE_LEGACY) else Html.fromHtml(value)).toString().trim().take(350)

    private data class CommonsEntry(
        val title: String, val thumbnail: String, val pageUrl: String,
        val license: String, val artist: String, val credit: String, val description: String
    )

    private fun addCommonsCard(entry: CommonsEntry) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 10, 10, 14)
        }
        val heading = TextView(this).apply {
            text = entry.title.removePrefix("File:")
            textSize = 16f
        }
        card.addView(heading)
        val image = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(170))
        }
        card.addView(image)
        card.addView(TextView(this).apply {
            text = "Άδεια: ${entry.license}\nΔημιουργός: ${entry.artist.ifBlank { "Δεν αναφέρεται" }}\nΠηγή/πίστωση: ${entry.credit.ifBlank { "Δεν αναφέρεται" }}\n${entry.description}"
            textSize = 13f
            setTextIsSelectable(true)
        })
        card.addView(Button(this).apply {
            text = "Άνοιγμα πρωτότυπης σελίδας και όρων"
            setOnClickListener {
                if (entry.pageUrl.isNotBlank()) {
                    startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(entry.pageUrl)))
                }
            }
        })
        catalogResults.addView(card)
        Thread {
            try {
                val connection = (URL(entry.thumbnail).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000
                    readTimeout = 15000
                    setRequestProperty("User-Agent", "BanknoteLensAndroid/0.4")
                }
                val bitmap = connection.inputStream.use { BitmapFactory.decodeStream(it) }
                connection.disconnect()
                if (bitmap != null) mainHandler.post { image.setImageBitmap(bitmap) }
            } catch (_: Exception) { }
        }.start()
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
                    setRequestProperty("User-Agent", "BanknoteLensAndroid/0.5 (educational banknote reference app)")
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
            text = "Ανάκτηση στοιχείων και ελέγχου εικόνας..."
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
                    setRequestProperty("User-Agent", "BanknoteLensAndroid/0.5 (educational banknote reference app)")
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
                var imageBitmap: android.graphics.Bitmap? = null
                var imageDetails = "Δεν υπάρχει συνδεδεμένη εικόνα P18 στη Wikidata."
                var imagePage = ""
                if (imageFile != null) {
                    val title = URLEncoder.encode("File:$imageFile", "UTF-8")
                    val commonsUrl = "https://commons.wikimedia.org/w/api.php?action=query&titles=$title&prop=imageinfo&iiprop=url%7Cextmetadata&iiurlwidth=640&format=json"
                    val commonsConnection = (URL(commonsUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15000
                        readTimeout = 20000
                        setRequestProperty("User-Agent", "BanknoteLensAndroid/0.5 (educational banknote reference app)")
                    }
                    val commonsJson = JSONObject(commonsConnection.inputStream.bufferedReader().use { it.readText() })
                    commonsConnection.disconnect()
                    val pages = commonsJson.optJSONObject("query")?.optJSONObject("pages")
                    val pageKeys = pages?.keys()
                    val page = if (pages != null && pageKeys != null && pageKeys.hasNext()) pages.optJSONObject(pageKeys.next()) else null
                    val info = page?.optJSONArray("imageinfo")?.optJSONObject(0)
                    val meta = info?.optJSONObject("extmetadata")
                    val license = meta?.let { metadataValue(it, "LicenseShortName") }.orEmpty()
                    val licenseUrl = meta?.let { metadataValue(it, "LicenseUrl") }.orEmpty()
                    imagePage = info?.optString("descriptionurl").orEmpty()
                    if (info != null && license.isNotBlank() && licenseUrl.isNotBlank()) {
                        val thumb = info.optString("thumburl", info.optString("url"))
                        if (thumb.isNotBlank()) {
                            val imageConnection = (URL(thumb).openConnection() as HttpURLConnection).apply {
                                connectTimeout = 12000
                                readTimeout = 15000
                                setRequestProperty("User-Agent", "BanknoteLensAndroid/0.5")
                            }
                            imageBitmap = imageConnection.inputStream.use { BitmapFactory.decodeStream(it) }
                            imageConnection.disconnect()
                        }
                        val artist = meta?.let { metadataValue(it, "Artist") }.orEmpty()
                        val credit = meta?.let { metadataValue(it, "Credit") }.orEmpty()
                        val description = meta?.let { metadataValue(it, "ImageDescription") }.orEmpty()
                        imageDetails = "Αρχείο: $imageFile\nΆδεια: $license\nΣύνδεσμος άδειας: $licenseUrl\nΔημιουργός: ${artist.ifBlank { "Δεν αναφέρεται" }}\nΠίστωση: ${credit.ifBlank { "Δεν αναφέρεται" }}\n$description\n\nΈλεγξε την πρωτότυπη σελίδα πριν από οποιαδήποτε επαναχρησιμοποίηση."
                    } else {
                        imageDetails = "Βρέθηκε αρχείο εικόνας ($imageFile), αλλά λείπουν πλήρη στοιχεία άδειας. Δεν εμφανίζεται ως εγκεκριμένη εικόνα αναφοράς."
                    }
                }
                val summary = buildString {
                    append("Wikidata ID: ${entry.id}\n")
                    append("Χώρα (P17): ${countryId ?: "Δεν δηλώνεται"}\n")
                    append("Κατηγορία (P31): ${typeId ?: "Δεν δηλώνεται"}\n")
                    append("Νόμισμα (P38): ${currencyId ?: "Δεν δηλώνεται"}\n\n")
                    append(imageDetails)
                }
                mainHandler.post {
                    loading.text = summary
                    loading.setTextIsSelectable(true)
                    imageBitmap?.let { bitmap ->
                        val preview = ImageView(this).apply {
                            adjustViewBounds = true
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            setImageBitmap(bitmap)
                        }
                        block.addView(preview, block.indexOfChild(loading))
                    }
                    if (imagePage.isNotBlank()) {
                        block.addView(Button(this).apply {
                            text = "Άνοιγμα πρωτότυπης εικόνας και άδειας"
                            setOnClickListener {
                                startActivity(android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(imagePage)
                                ))
                            }
                        })
                    }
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

    private fun metadataValue(metadata: JSONObject, key: String): String =
        cleanMetadata(metadata.optJSONObject(key)?.optString("value").orEmpty())

    private fun storedCount() = VisualMatcher.count(this)

    private fun updateStoredSampleButtons() {
        val count = storedCount()
        matchButton.isEnabled = count > 0 && lastDescriptor != null
        if (count > 0 && lastDescriptor == null) {
            resultText.text = "Αποθηκευμένα προσωπικά δείγματα: $count. Φωτογράφισε ένα χαρτονόμισμα για σύγκριση."
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
    }
}
