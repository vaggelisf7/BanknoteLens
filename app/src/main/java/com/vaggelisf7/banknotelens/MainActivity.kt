package com.vaggelisf7.banknotelens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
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
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var resultText: TextView
    private lateinit var nameInput: EditText
    private lateinit var saveButton: Button
    private lateinit var matchButton: Button
    private lateinit var imageCapture: ImageCapture
    private lateinit var cameraExecutor: ExecutorService

    private var lastDescriptor: FloatArray? = null
    private val cameraPermission = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraExecutor = Executors.newSingleThreadExecutor()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 10, 16, 10)
        }

        val title = TextView(this).apply {
            text = "BANKNOTE LENS"
            textSize = 24f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 8)
        }
        val subtitle = TextView(this).apply {
            text = "Οπτική σύγκριση χαρτονομισμάτων • λειτουργία χωρίς χρέωση"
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
            singleLine = true
            textSize = 14f
        }
        saveButton = Button(this).apply {
            text = "2. ΑΠΟΘΗΚΕΥΣΗ ΩΣ ΔΕΙΓΜΑ"
            isEnabled = false
            setOnClickListener { saveReference() }
        }
        matchButton = Button(this).apply {
            text = "3. ΑΝΑΓΝΩΡΙΣΗ ΑΠΟ ΤΑ ΔΕΙΓΜΑΤΑ ΜΟΥ"
            isEnabled = false
            setOnClickListener { identifyReference() }
        }
        resultText = TextView(this).apply {
            text = "Φωτογράφισε ένα χαρτονόμισμα. Μπορείς να αποθηκεύσεις γνωστά δείγματα και να τα αναγνωρίζεις οπτικά σε επόμενες φωτογραφίες."
            textSize = 14f
            setPadding(4, 8, 4, 8)
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(previewView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        layout.addView(captureButton)
        layout.addView(nameInput)
        layout.addView(saveButton)
        layout.addView(matchButton)
        layout.addView(resultText)
        setContentView(layout)

        updateStoredSampleButtons()
        if (hasCameraPermission()) startCamera() else ActivityCompat.requestPermissions(
            this, arrayOf(Manifest.permission.CAMERA), cameraPermission
        )
    }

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
                        runOnUiThread {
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
            "ΠΙΘΑΝΗ ΟΠΤΙΚΗ ΑΝΤΙΣΤΟΙΧΙΑ\n${best.label}\nΟμοιότητα: ${((1f - best.distance).coerceIn(0f, 1f) * 100).toInt()}%\n\nΗ ένδειξη είναι πειραματική και δεν πιστοποιεί γνησιότητα ή αξία."
        } else {
            "Δεν βρέθηκε αρκετά κοντινό δείγμα.\nΠλησιέστερο: ${best.label}\nΗ φωτογραφία δεν ταυτοποιήθηκε με ασφάλεια."
        }
    }

    private fun storedCount() = VisualMatcher.count(this)

    private fun updateStoredSampleButtons() {
        val count = storedCount()
        matchButton.isEnabled = count > 0 && lastDescriptor != null
        subtitleTextUpdate(count)
    }

    private fun subtitleTextUpdate(count: Int) {
        // Keep the number of local reference samples visible in the result area.
        if (count > 0 && lastDescriptor == null) {
            resultText.text = "Αποθηκευμένα προσωπικά δείγματα: $count. Φωτογράφισε ένα χαρτονόμισμα για σύγκριση."
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
    }
}
