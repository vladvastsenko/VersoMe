package fi.vladi.versome.avatar

import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

sealed interface FaceAnalysis {
    data class Ready(val geometry: FaceShape): FaceAnalysis
    enum class Problem: FaceAnalysis { NO_FACE, MULTIPLE_FACES, TOO_SMALL, TURNED_FACE, MISSING_FEATURES }
}

/**
 * Bundled model; photo processing is on-device (SDK may send technical usage metrics). Caller owns the upright, bounded bitmap and
 * must release it after analysis. This adapter does not read/write photo files.
 * No classification, tracking, identity matching or raw landmark persistence.
 */
object LocalFaceDetector {
    suspend fun analyze(bitmap: Bitmap): FaceAnalysis = withContext(Dispatchers.IO) {
        require(bitmap.width in 1..2048 && bitmap.height in 1..2048)
        val image = InputImage.fromBitmap(bitmap,0)
        // Contour mode only returns the most prominent face; check face count separately.
        val countDetector = FaceDetection.getClient(FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setMinFaceSize(.10f).build())
        val faces = try { Tasks.await(countDetector.process(image)) } finally { countDetector.close() }
        if (faces.isEmpty()) return@withContext FaceAnalysis.Problem.NO_FACE
        if (faces.size != 1) return@withContext FaceAnalysis.Problem.MULTIPLE_FACES
        val box = faces.single().boundingBox
        if (box.width() < 200 || box.height() < 200) return@withContext FaceAnalysis.Problem.TOO_SMALL
        val face = faces.single()
        if (abs(face.headEulerAngleY)>16f || abs(face.headEulerAngleX)>15f || abs(face.headEulerAngleZ)>12f)
            return@withContext FaceAnalysis.Problem.TURNED_FACE
        val contourDetector = FaceDetection.getClient(FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL).build())
        val contourFace = try { Tasks.await(contourDetector.process(image)).singleOrNull() }
            finally { contourDetector.close() }
            ?: return@withContext FaceAnalysis.Problem.MISSING_FEATURES
        fun points(type: Int) = contourFace.getContour(type)?.points?.map { Pt(it.x,it.y) }.orEmpty()
        val shape = FaceGeometry.measure(FaceContours(
            points(FaceContour.FACE),points(FaceContour.LEFT_EYE),points(FaceContour.RIGHT_EYE),
            points(FaceContour.NOSE_BRIDGE),points(FaceContour.NOSE_BOTTOM),
            points(FaceContour.UPPER_LIP_TOP),points(FaceContour.LOWER_LIP_BOTTOM),
            points(FaceContour.LEFT_EYEBROW_TOP),points(FaceContour.RIGHT_EYEBROW_TOP)
        ))
        if (shape == null) FaceAnalysis.Problem.MISSING_FEATURES else FaceAnalysis.Ready(shape)
    }
}
