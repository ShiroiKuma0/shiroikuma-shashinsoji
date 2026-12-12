package shiroikuma.shashinsoji.scan

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import java.nio.ByteBuffer
import java.nio.FloatBuffer
import shiroikuma.shashinsoji.core.FaceRead
import shiroikuma.shashinsoji.core.Faces
import shiroikuma.shashinsoji.diag.Diag

/**
 * Reads the faces of the people in a picture: YuNet (run by ONNX Runtime) finds them, and
 * MediaPipe's Face Landmarker says of each how far its lids are down and how much it smiles.
 * Both run on the phone, from the app's own assets.
 */
object FaceReader {
    private var finder: OrtSession? = null
    private var reader: FaceLandmarker? = null

    /** Set when the faces could not be read: bundles are then judged without them. */
    @Volatile var failed = false
        private set

    private fun load(context: Context): Boolean {
        if (finder != null && reader != null) return true
        if (failed) return false
        return try {
            finder = OrtEnvironment.getEnvironment().createSession(context.assets.open("yunet.onnx").use { it.readBytes() }, OrtSession.SessionOptions().apply { setIntraOpNumThreads(2) })
            val model = context.assets.open("face-landmarker.task").use { it.readBytes() }
            val options = FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetBuffer(ByteBuffer.allocateDirect(model.size).apply { put(model); rewind() }).build())
                .setRunningMode(RunningMode.IMAGE).setNumFaces(1).setOutputFaceBlendshapes(true).build()
            reader = FaceLandmarker.createFromOptions(context, options)
            true
        } catch (e: Throwable) {
            failed = true
            Diag.work(context, "faces not loaded: ${e.javaClass.simpleName} ${e.message}")
            false
        }
    }

    /** What the faces in [upright] show; null where the faces cannot be read at all. */
    @Synchronized fun read(context: Context, upright: Bitmap): FaceRead? {
        if (!load(context)) return null
        return try {
            var seen = 0
            var closed = 0
            var smiles = 0f
            find(upright).forEach { box ->
                val w = box.x1 - box.x0
                val h = box.y1 - box.y0
                if (w < Faces.SMALLEST) return@forEach
                // The face with room around it, as the reader was taught.
                val x0 = (box.x0 - 0.35f * w).toInt().coerceIn(0, upright.width - 1)
                val y0 = (box.y0 - 0.35f * h).toInt().coerceIn(0, upright.height - 1)
                val x1 = (box.x1 + 0.35f * w).toInt().coerceIn(x0 + 1, upright.width)
                val y1 = (box.y1 + 0.35f * h).toInt().coerceIn(y0 + 1, upright.height)
                var face = Bitmap.createBitmap(upright, x0, y0, x1 - x0, y1 - y0)
                if (face.width < 256) face = Bitmap.createScaledBitmap(face, 256, (256L * face.height / face.width).toInt().coerceAtLeast(1), true)
                val shapes = reader!!.detect(BitmapImageBuilder(face).build()).faceBlendshapes()
                if (!shapes.isPresent || shapes.get().isEmpty()) return@forEach
                var left = 0f; var right = 0f; var smile = 0f
                shapes.get()[0].forEach { c ->
                    when (c.categoryName()) {
                        "eyeBlinkLeft" -> left = c.score()
                        "eyeBlinkRight" -> right = c.score()
                        "mouthSmileLeft", "mouthSmileRight" -> smile += c.score() / 2f
                    }
                }
                seen++
                if (Faces.closed(left, right, smile)) closed++
                smiles += smile
            }
            FaceRead(seen, closed, if (seen > 0) smiles / seen else 0f)
        } catch (e: Throwable) {
            if (!failed) { failed = true; Diag.work(context, "faces failed: ${e.javaClass.simpleName} ${e.message}") }
            null
        }
    }

    /** The faces in [picture], in its own points. */
    private fun find(picture: Bitmap): List<Faces.Box> {
        val side = Faces.SIDE
        val scale = minOf(side.toFloat() / picture.width, side.toFloat() / picture.height)
        val w = (picture.width * scale).toInt().coerceIn(1, side)
        val h = (picture.height * scale).toInt().coerceIn(1, side)
        val small = Bitmap.createScaledBitmap(picture, w, h, true)
        val points = IntArray(w * h)
        small.getPixels(points, 0, w, 0, 0, w, h)
        if (small !== picture) small.recycle()
        // Blue, green, red, each from 0 to 255; what the picture does not fill stays black.
        val values = FloatBuffer.allocate(3 * side * side)
        for (channel in 0 until 3) {
            val shift = 8 * channel
            for (y in 0 until h) for (x in 0 until w) values.put(channel * side * side + y * side + x, ((points[y * w + x] shr shift) and 255).toFloat())
        }
        val session = finder!!
        return OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), values, longArrayOf(1, 3, side.toLong(), side.toLong())).use { tensor ->
            session.run(mapOf(session.inputNames.first() to tensor)).use { result ->
                @Suppress("UNCHECKED_CAST")
                fun flat(name: String): FloatArray {
                    val rows = (result.get(name).get().value as Array<Array<FloatArray>>)[0]
                    val width = rows[0].size
                    return FloatArray(rows.size * width) { rows[it / width][it % width] }
                }
                Faces.boxes(listOf(flat("cls_8"), flat("cls_16"), flat("cls_32")), listOf(flat("obj_8"), flat("obj_16"), flat("obj_32")), listOf(flat("bbox_8"), flat("bbox_16"), flat("bbox_32")), scale)
            }
        }
    }
}
