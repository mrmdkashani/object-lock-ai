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
 * asynchronous inference completes, including failure paths. Detector shutdown
 * is deferred until every in-flight frame has completed.
 */
@OptIn(TransformExperimental::class)
class LiveObjectAnalyzer(
    private val previewView: PreviewView,
    private val detector: ObjectDetector,
    private val callbackExecutor: Executor,
    private val onObjectsDetected: (List<TrackedObjectBox>) -> Unit,
    private val onError: (Throwable) -> Unit
) : ImageAnalysis.Analyzer, AutoCloseable {

    private val transformFactory = ImageProxyTransformFactory().apply {
        setUsingCropRect(true)
        setUsingRotationDegrees(true)
    }
    private val closeRequested = AtomicBoolean(false)
    private val detectorResource = DeferredCloseResource { detector.close() }

    override fun analyze(imageProxy: ImageProxy) {
        val detectorLease = detectorResource.acquire()
        val closeOnce = AtomicBoolean(false)

        fun closeFrame() {
            if (closeOnce.compareAndSet(false, true)) {
                try {
                    imageProxy.close()
                } catch (error: Exception) {
                    dispatchError(error)
                } finally {
                    try {
                        detectorLease?.close()
                    } catch (error: Exception) {
                        dispatchError(error)
                    }
                }
            }
        }

        if (detectorLease == null) {
            closeFrame()
            return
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
            dispatchError(error)
            return
        }

        val inputImage = try {
            InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        } catch (error: Exception) {
            closeFrame()
            dispatchError(error)
            return
        }

        val task = try {
            detector.process(inputImage)
        } catch (error: Exception) {
            closeFrame()
            dispatchError(error)
            return
        }

        // Register completion first: even if a later listener registration fails,
        // the ImageProxy and detector lease are still released when inference ends.
        task.addOnCompleteListener(DIRECT_EXECUTOR) {
            closeFrame()
        }

        try {
            task.addOnSuccessListener(DIRECT_EXECUTOR) { detectedObjects ->
                try {
                    val coordinateTransform = CoordinateTransform(sourceTransform, targetTransform)
                    val boxes = detectedObjects.mapNotNull { detected ->
                        val bounds = android.graphics.RectF(detected.boundingBox)
                        coordinateTransform.mapRect(bounds)
                        val coordinates = listOf(
                            bounds.left, bounds.top, bounds.right, bounds.bottom
                        )
                        if (coordinates.any { !it.isFinite() } ||
                            bounds.left >= bounds.right || bounds.top >= bounds.bottom
                        ) {
                            null
                        } else {
                            TrackedObjectBox(
                                trackingId = detected.trackingId,
                                left = bounds.left,
                                top = bounds.top,
                                right = bounds.right,
                                bottom = bounds.bottom
                            )
                        }
                    }
                    dispatchObjects(boxes)
                } catch (error: Exception) {
                    dispatchError(error)
                }
            }
            task.addOnFailureListener(DIRECT_EXECUTOR) { error ->
                dispatchError(error)
            }
        } catch (error: Exception) {
            dispatchError(error)
        }
    }

    override fun close() {
        if (closeRequested.compareAndSet(false, true)) {
            try {
                detectorResource.close()
            } catch (error: Exception) {
                // The resource is marked released even if the SDK close throws.
                dispatchError(error)
            }
        }
    }

    private fun dispatchObjects(boxes: List<TrackedObjectBox>) {
        if (closeRequested.get()) return
        try {
            callbackExecutor.execute {
                if (!closeRequested.get()) {
                    try {
                        onObjectsDetected(boxes)
                    } catch (error: Exception) {
                        reportErrorSafely(error)
                    }
                }
            }
        } catch (_: Exception) {
            // A disposed UI must not be called from an arbitrary camera thread.
        }
    }

    private fun dispatchError(error: Throwable) {
        if (closeRequested.get()) return
        try {
            callbackExecutor.execute {
                if (!closeRequested.get()) reportErrorSafely(error)
            }
        } catch (_: Exception) {
            // Callback executor may already be shutting down.
        }
    }

    private fun reportErrorSafely(error: Throwable) {
        try {
            onError(error)
        } catch (_: Exception) {
            // Diagnostics must never interrupt frame release.
        }
    }

    companion object {
        private val DIRECT_EXECUTOR = Executor { command -> command.run() }

        fun createStreamDetector(): ObjectDetector {
            val options = ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
                .build()
            return ObjectDetection.getClient(options)
        }
    }
}
