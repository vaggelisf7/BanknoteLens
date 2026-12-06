package com.vaggelisf7.banknotelens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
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
    private lateinit var imageCapture: ImageCapture
    private lateinit var cameraExecutor: ExecutorService

    private val cameraPermission = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        cameraExecutor = Executors.newSingleThreadExecutor()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 20)
        }

        val title = TextView(this).apply {
            text = "BANKNOTE LENS"
            textSize = 25f
            gravity = Gravity.CENTER
            setPadding(0, 15, 0, 20)
        }

        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }

        val captureButton = Button(this).apply {
            text = "ΦΩΤΟΓΡΑΦΙΣΗ ΧΑΡΤΟΝΟΜΙΣΜΑΤΟΣ"
            setOnClickListener {
                takePhoto()
            }
        }

        resultText = TextView(this).apply {
            text = "Τοποθέτησε ένα χαρτονόμισμα μπροστά στην κάμερα."
            textSize = 16f
            setPadding(5, 20, 5, 10)
        }

        layout.addView(title)

        layout.addView(
            previewView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        layout.addView(captureButton)
        layout.addView(resultText)

        setContentView(layout)

        if (hasCameraPermission()) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.CAMERA),
                cameraPermission
            )
        }
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == cameraPermission &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            resultText.text = "Απαιτείται άδεια χρήσης της κάμερας."
        }
    }

    private fun startCamera() {

        val cameraProviderFuture =
            ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({

            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder()
                .build()
                .also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

            imageCapture = ImageCapture.Builder()
                .setCaptureMode(
                    ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                )
                .build()

            try {

                cameraProvider.unbindAll()

                cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )

            } catch (e: Exception) {

                resultText.text =
                    "Σφάλμα εκκίνησης κάμερας: ${e.message}"

            }

        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {

        if (!::imageCapture.isInitialized) {
            resultText.text = "Η κάμερα δεν είναι ακόμη έτοιμη."
            return
        }

        resultText.text = "Ανάγνωση κειμένου σε πολλές γραφές..."

        imageCapture.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {

                override fun onCaptureSuccess(imageProxy: ImageProxy) {

                    val mediaImage = imageProxy.image

                    if (mediaImage == null) {
                        imageProxy.close()
                        runOnUiThread {
                            resultText.text = "Δεν ήταν δυνατή η ανάγνωση της φωτογραφίας."
                        }
                        return
                    }

                    val image = InputImage.fromMediaImage(
                        mediaImage,
                        imageProxy.imageInfo.rotationDegrees
                    )

                    val recognizers = listOf(
                        TextRecognition.getClient(
                            TextRecognizerOptions.DEFAULT_OPTIONS
                        ),
                        TextRecognition.getClient(
                            ChineseTextRecognizerOptions.Builder().build()
                        ),
                        TextRecognition.getClient(
                            DevanagariTextRecognizerOptions.Builder().build()
                        ),
                        TextRecognition.getClient(
                            JapaneseTextRecognizerOptions.Builder().build()
                        ),
                        TextRecognition.getClient(
                            KoreanTextRecognizerOptions.Builder().build()
                        )
                    )

                    val scriptNames = listOf(
                        "Λατινικό αλφάβητο",
                        "Κινεζική γραφή",
                        "Ντεβαναγκάρι (π.χ. Χίντι)",
                        "Ιαπωνική γραφή",
                        "Κορεατική γραφή"
                    )

                    val tasks = recognizers.map { recognizer ->
                        recognizer.process(image)
                    }

                    Tasks.whenAllSuccess<Text>(tasks)
                        .addOnSuccessListener { results ->

                            val sections = results.mapIndexedNotNull { index, visionText ->
                                val recognized = visionText.text.trim()

                                if (recognized.isBlank()) {
                                    null
                                } else {
                                    "${scriptNames[index]}:\n${recognized}"
                                }
                            }

                            runOnUiThread {
                                resultText.text =
                                    if (sections.isEmpty()) {
                                        "Δεν εντοπίστηκε κείμενο. Δοκίμασε ξανά με καλύτερο φωτισμό και χωρίς αντανακλάσεις."
                                    } else {
                                        "ΚΕΙΜΕΝΟ ΠΟΥ ΑΝΑΓΝΩΡΙΣΤΗΚΕ:\n\n" +
                                            sections.joinToString("\n\n")
                                    }
                            }
                        }
                        .addOnFailureListener { error ->
                            runOnUiThread {
                                resultText.text =
                                    "Σφάλμα αναγνώρισης: ${error.message}"
                            }
                        }
                        .addOnCompleteListener {
                            recognizers.forEach { it.close() }
                            imageProxy.close()
                        }
                }

                override fun onError(
                    exception: ImageCaptureException
                ) {

                    runOnUiThread {
                        resultText.text =
                            "Αποτυχία φωτογράφισης: ${exception.message}"
                    }
                }
            }
        )
    }

    override fun onDestroy() {
        super.onDestroy()

        if (::cameraExecutor.isInitialized) {
            cameraExecutor.shutdown()
        }
    }
}
