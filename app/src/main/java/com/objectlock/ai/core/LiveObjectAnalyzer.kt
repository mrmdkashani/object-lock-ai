package com.objectlock.ai.core

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.view.PreviewView
import androidx.camera.view.TransformExperimental
import androidx.camera.view.transform.CoordinateTransform
import androidx.camera.view.transform.ImageProxyTransformFactory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.ObjectDetector
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runs ML Kit object detection on live CameraX frames and maps detections into
 * PreviewView coordinates so the UI can draw and hit-test tracking overlays.
 * Stream mode intentionally tracks the prominent object only to protect frame rate.
 *
 * ImageProxy ownership stays here: each frame is closed exactly once after
 * asynchronous inference completes, including failure paths.
 */
@OptIn(TransformExperimental::class)
class LiveObjectAnalyzer(
    private val previewView: PreviewView,
    private val detector: ObjectDetector,
    private val callbackExecutor: Executor,
    private val onObjectsDetected: (List<TrackedObjectBox>) -> Unit,
    private val onError: (Throwable) -> Unit
) : ImageAnalysis.Analyzer {

    private val transformFactory = ImageProxyTransformFactory().apply {
        setUsingCropRect(true)
        setUsingRotationDegrees(true)
    }

    override fun analyze(imageProxy: ImageProxy) {
        val closeOnce = AtomicBoolean(false)
        fun closeFrame() {
            if (closeOnce.compareAndSet(false, true)) {
                try {
                    imageProxy.close()
                } catch (error: Exception) {
                    reportError(error)
                }
            }
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            closeFrame()
            return
        }

        val targetTransform = previewView.outputTransform
        if (targetTransform == null) {
            closeFrame()
            return
        }

        val sourceTransform = try {
            transformFactory.getOutputTransform(imageProxy)
        } catch (error: Exception) {
            closeFrame()
            reportError(error)
            return
        }

        val inputImage = try {
            InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        } catch (error: Exception) {
            closeFrame()
            reportError(error)
            return
        }

        try {
            detector.process(inputImage)
                .addOnSuccessListener(callbackExecutor) { detectedObjects ->
                    try {
                        val coordinateTransform =
                            CoordinateTransform(sourceTransform, targetTransform)
                        val boxes = detectedObjects.map { detected ->
                            val bounds = android.graphics.RectF(detected.boundingBox)
                            coordinateTransform.mapRect(bounds)
                            TrackedObjectBox(
                                trackingId = detected.trackingId,
                                left = bounds.left,
                                top = bounds.top,
                                right = bounds.right,
                                bottom = bounds.bottom
                            )
                        }
                        onObjectsDetected(boxes)
                    } catch (error: Exception) {
                        reportError(error)
                    }
                }
                .addOnFailureListener(callbackExecutor) { error ->
                    reportError(error)
                }
                .addOnCompleteListener(callbackExecutor) {
                    closeFrame()
                }
        } catch (error: Exception) {
            closeFrame()
            reportError(error)
        }
    }

    private fun reportError(error: Throwable) {
        try {
            onError(error)
        } catch (_: Exception) {
            // Diagnostics must not interrupt ImageProxy release.
        }
    }

    companion object {
        fun createStreamDetector(): ObjectDetector {
            val options = ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
                .build()
            return ObjectDetection.getClient(options)
        }
    }
}
