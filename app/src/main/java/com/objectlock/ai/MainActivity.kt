package com.objectlock.ai

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.objectlock.ai.gallery.CaptureStorage
import com.objectlock.ai.gallery.LocalMediaRepository
import com.objectlock.ai.gallery.MediaKind
import com.objectlock.ai.core.LiveObjectAnalyzer
import com.objectlock.ai.core.TrackedObjectBox
import java.util.concurrent.Executors
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { CameraHome() } }
    }
}

@Composable
private fun CameraHome() {
    val context = LocalContext.current
    val showGallery = remember { mutableStateOf(false) }
    val granted = remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted.value = it }

    LaunchedEffect(Unit) {
        if (!granted.value) launcher.launch(Manifest.permission.CAMERA)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("OBJECT LOCK AI", style = MaterialTheme.typography.titleLarge)
                    Text("Smart camera", style = MaterialTheme.typography.bodyMedium)
                }
                Button(onClick = { showGallery.value = !showGallery.value }) {
                    Text(if (showGallery.value) "Camera" else "Gallery")
                }
            }
            if (showGallery.value) {
                MediaGallery(onBack = { showGallery.value = false })
            } else if (granted.value) {
                CameraPreview(modifier = Modifier.fillMaxWidth().weight(1f))
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Camera permission is required to show preview.")
                        Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) {
                            Text("Grant camera access")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaGallery(onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = remember {
        LocalMediaRepository(File(context.filesDir, "captures"))
    }
    val media = remember { mutableStateOf(repository.list()) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Local captures", style = MaterialTheme.typography.titleMedium)
            Button(onClick = onBack) { Text("Back") }
        }
        if (media.value.isEmpty()) {
            Text("No photos or videos saved yet.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(media.value, key = { it.file.absolutePath }) { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.file.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${item.kind} · ${item.sizeBytes} bytes",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(onClick = {
                            try {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    item.file
                                )
                                val mime = if (item.kind == MediaKind.PHOTO) "image/*" else "video/*"
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, mime)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(intent)
                            } catch (error: ActivityNotFoundException) {
                                Toast.makeText(context, "No app can open this media.", Toast.LENGTH_SHORT).show()
                            } catch (error: IllegalArgumentException) {
                                Toast.makeText(context, "Media file is unavailable.", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Text("Open")
                        }
                        Button(onClick = {
                            if (repository.delete(item)) media.value = repository.list()
                        }) {
                            Text("Delete")
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun CameraPreview(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val captureStorage = remember { CaptureStorage(File(context.filesDir, "captures")) }
    val previewView = remember { PreviewView(context) }
    val detectedBoxes = remember { mutableStateOf<List<TrackedObjectBox>>(emptyList()) }
    val selectedTrackingId = remember { mutableStateOf<Int?>(null) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val liveAnalyzerState = remember { mutableStateOf<LiveObjectAnalyzer?>(null) }
    val analysisState = remember { mutableStateOf<ImageAnalysis?>(null) }
    val cameraError = remember { mutableStateOf<String?>(null) }
    val captureMessage = remember { mutableStateOf<String?>(null) }
    val imageCaptureState = remember { mutableStateOf<ImageCapture?>(null) }
    val videoCaptureState = remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    val recordingState = remember { mutableStateOf<Recording?>(null) }
    val audioGranted = remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val audioPermissionAsked = remember { mutableStateOf(audioGranted.value) }
    val audioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        audioPermissionAsked.value = true
        audioGranted.value = granted
        if (!granted) captureMessage.value = "Microphone denied; next recording will be silent."
    }

    DisposableEffect(lifecycleOwner, previewView) {
        val future = ProcessCameraProvider.getInstance(context)
        var disposed = false
        var provider: ProcessCameraProvider? = null
        future.addListener({
            if (!disposed) {
                try {
                    provider = future.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val imageCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    val recorder = Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(Quality.SD))
                        .build()
                    val videoCapture = VideoCapture.withOutput(recorder)
                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    val liveAnalyzer = LiveObjectAnalyzer(
                        previewView = previewView,
                        detector = LiveObjectAnalyzer.createStreamDetector(),
                        callbackExecutor = ContextCompat.getMainExecutor(context),
                        onObjectsDetected = { boxes ->
                            detectedBoxes.value = boxes
                            if (selectedTrackingId.value != null &&
                                boxes.none { it.trackingId == selectedTrackingId.value }
                            ) {
                                selectedTrackingId.value = null
                            }
                        },
                        onError = { error ->
                            cameraError.value = error.message ?: "Object analysis failed."
                        }
                    )
                    liveAnalyzerState.value = liveAnalyzer
                    imageAnalysis.setAnalyzer(analysisExecutor, liveAnalyzer)
                    analysisState.value = imageAnalysis
                    imageCaptureState.value = imageCapture
                    videoCaptureState.value = videoCapture
                    provider?.unbindAll()

                    val bindRunnable = object : Runnable {
                        private var attempts = 0

                        override fun run() {
                            if (disposed) return
                            val viewPort = previewView.viewPort
                            if (viewPort == null) {
                                if (attempts++ < 20) {
                                    previewView.postDelayed(this, 50L)
                                } else {
                                    imageAnalysis.clearAnalyzer()
                                    provider?.unbindAll()
                                    liveAnalyzerState.value?.close()
                                    liveAnalyzerState.value = null
                                    analysisState.value = null
                                    imageCaptureState.value = null
                                    videoCaptureState.value = null
                                    cameraError.value = "Camera preview did not become ready."
                                }
                                return
                            }
                            try {
                                val useCaseGroup = UseCaseGroup.Builder()
                                    .setViewPort(viewPort)
                                    .addUseCase(preview)
                                    .addUseCase(imageCapture)
                                    .addUseCase(videoCapture)
                                    .addUseCase(imageAnalysis)
                                    .build()
                                provider?.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    useCaseGroup
                                )
                                cameraError.value = null
                            } catch (error: Exception) {
                                imageAnalysis.clearAnalyzer()
                                provider?.unbindAll()
                                liveAnalyzerState.value?.close()
                                liveAnalyzerState.value = null
                                analysisState.value = null
                                imageCaptureState.value = null
                                videoCaptureState.value = null
                                cameraError.value = error.message ?: "Unable to bind camera analysis."
                            }
                        }
                    }
                    previewView.post(bindRunnable)
                } catch (error: Exception) {
                    analysisState.value?.clearAnalyzer()
                    provider?.unbindAll()
                    liveAnalyzerState.value?.close()
                    liveAnalyzerState.value = null
                    analysisState.value = null
                    imageCaptureState.value = null
                    videoCaptureState.value = null
                    cameraError.value = error.message ?: "Unable to start camera."
                }
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            disposed = true
            recordingState.value?.stop()
            recordingState.value = null
            analysisState.value?.clearAnalyzer()
            analysisState.value = null
            provider?.unbindAll()
            liveAnalyzerState.value?.close()
            liveAnalyzerState.value = null
            imageCaptureState.value = null
            videoCaptureState.value = null
            detectedBoxes.value = emptyList()
            analysisExecutor.shutdown()
        }
    }

    Box(modifier = modifier) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        Canvas(
            modifier = Modifier.fillMaxSize().pointerInput(detectedBoxes.value) {
                detectTapGestures { tap ->
                    val hit = detectedBoxes.value.lastOrNull {
                        it.contains(tap.x, tap.y) && it.trackingId != null
                    }
                    selectedTrackingId.value = hit?.trackingId
                }
            }
        ) {
            detectedBoxes.value.forEach { box ->
                val selected = box.trackingId != null &&
                    box.trackingId == selectedTrackingId.value
                drawRect(
                    color = if (selected) Color.Yellow else Color.Cyan,
                    topLeft = Offset(box.left, box.top),
                    size = Size(box.right - box.left, box.bottom - box.top),
                    style = Stroke(width = if (selected) 4.dp.toPx() else 2.dp.toPx())
                )
            }
        }
        cameraError.value?.let { message ->
            Text(
                text = message,
                modifier = Modifier.align(Alignment.Center)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                    .padding(12.dp),
                color = MaterialTheme.colorScheme.error
            )
        }
        captureMessage.value?.let { message ->
            Text(
                text = message,
                modifier = Modifier.align(Alignment.TopCenter)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                    .padding(8.dp)
            )
        }
        Row(
            modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val capture = imageCaptureState.value
                    if (capture == null) {
                        captureMessage.value = "Camera is not ready."
                    } else {
                        val photo = captureStorage.newPhotoFile()
                        if (photo == null) {
                            captureMessage.value = "Unable to access private capture storage."
                        } else {
                            val options = ImageCapture.OutputFileOptions.Builder(photo).build()
                            try {
                                capture.takePicture(
                                    options,
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(
                                            output: ImageCapture.OutputFileResults
                                        ) {
                                            captureMessage.value = "Photo saved locally."
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            captureStorage.deleteIncomplete(photo)
                                            captureMessage.value =
                                                exception.message ?: "Photo capture failed."
                                        }
                                    }
                                )
                            } catch (error: Exception) {
                                captureStorage.deleteIncomplete(photo)
                                captureMessage.value = error.message ?: "Photo capture failed."
                            }
                        }
                    }
                }
            ) {
                Text("Photo")
            }
            Button(
                onClick = {
                    val activeRecording = recordingState.value
                    if (activeRecording != null) {
                        activeRecording.stop()
                    } else if (!audioGranted.value && !audioPermissionAsked.value) {
                        audioLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        val videoCapture = videoCaptureState.value
                        if (videoCapture == null) {
                            captureMessage.value = "Camera is not ready."
                        } else {
                            val video = captureStorage.newVideoFile()
                            if (video == null) {
                                captureMessage.value = "Unable to access private capture storage."
                            } else {
                                val options = FileOutputOptions.Builder(video).build()
                                try {
                                    val pending = videoCapture.output.prepareRecording(context, options)
                                    val prepared = if (audioGranted.value) {
                                        pending.withAudioEnabled()
                                    } else {
                                        pending
                                    }
                                    recordingState.value = prepared.start(
                                        ContextCompat.getMainExecutor(context)
                                    ) { event ->
                                        when (event) {
                                            is VideoRecordEvent.Start ->
                                                captureMessage.value = "Recording video."
                                            is VideoRecordEvent.Finalize -> {
                                                recordingState.value = null
                                                captureMessage.value = if (event.hasError()) {
                                                    captureStorage.deleteIncomplete(video)
                                                    "Video recording failed: ${event.error}"
                                                } else {
                                                    "Video saved locally."
                                                }
                                            }
                                            else -> Unit
                                        }
                                    }
                                } catch (error: Exception) {
                                    recordingState.value = null
                                    captureStorage.deleteIncomplete(video)
                                    captureMessage.value =
                                        error.message ?: "Unable to start recording."
                                }
                            }
                        }
                    }
                }
            ) {
                Text(if (recordingState.value == null) "Record" else "Stop")
            }
        }
    }
}
