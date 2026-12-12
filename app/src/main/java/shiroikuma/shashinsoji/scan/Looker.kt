package shiroikuma.shashinsoji.scan

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.nio.FloatBuffer
import kotlin.math.sqrt
import shiroikuma.shashinsoji.diag.Diag

/**
 * What a photo looks like to the model: DINOv2 (ViT-S/14, quantised to 8 bits) run by ONNX Runtime,
 * on the phone, from the app's own assets. Two photos of the same scene come out as nearly the
 * same direction, whatever moved in between; the bundling compares those directions.
 */
object Looker {
    /** The side of the square the model is shown. */
    const val SIDE = 224
    private const val MODEL = "dinov2-small-int8.onnx"
    private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val SPREAD = floatArrayOf(0.229f, 0.224f, 0.225f)

    private var session: OrtSession? = null
    private var input = "pixel_values"

    /** Set when the model could not be loaded or run: the photos are then bundled by colours and layout alone. */
    @Volatile var failed = false
        private set

    @Synchronized private fun session(context: Context): OrtSession? {
        session?.let { return it }
        if (failed) return null
        return try {
            val started = System.currentTimeMillis()
            val bytes = context.assets.open(MODEL).use { it.readBytes() }
            // Three photos are read side by side; each run keeps to two threads.
            val options = OrtSession.SessionOptions().apply { setIntraOpNumThreads(2) }
            OrtEnvironment.getEnvironment().createSession(bytes, options).also {
                session = it
                input = it.inputNames.firstOrNull() ?: input
                Diag.index(context, "model loaded, ${bytes.size} bytes, ${System.currentTimeMillis() - started} ms")
            }
        } catch (e: Throwable) {
            failed = true
            Diag.index(context, "model not loaded: ${e.javaClass.simpleName} ${e.message}")
            null
        }
    }

    /** The look of the picture whose colours (0xRRGGBB) are in [rgb], [SIDE] × [SIDE] of them; empty where the model cannot be run. */
    fun look(context: Context, rgb: IntArray): FloatArray {
        val session = session(context) ?: return FloatArray(0)
        return try {
            run(session, input, rgb)
        } catch (e: Throwable) {
            if (!failed) { failed = true; Diag.index(context, "model failed: ${e.javaClass.simpleName} ${e.message}") }
            FloatArray(0)
        }
    }

    /** One run of the model in [session], whose input is named [input]. */
    fun run(session: OrtSession, input: String, rgb: IntArray): FloatArray {
        val area = SIDE * SIDE
        val values = FloatBuffer.allocate(3 * area)
        for (channel in 0 until 3) {
            val shift = 16 - 8 * channel
            for (i in 0 until area) values.put(channel * area + i, (((rgb[i] shr shift) and 255) / 255f - MEAN[channel]) / SPREAD[channel])
        }
        return OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), values, longArrayOf(1, 3, SIDE.toLong(), SIDE.toLong())).use { tensor ->
            session.run(mapOf(input to tensor)).use { result ->
                // The first of the model's answers stands for the whole picture.
                @Suppress("UNCHECKED_CAST")
                val out = ((result[0].value as Array<Array<FloatArray>>)[0][0]).copyOf()
                var sum = 0f
                for (v in out) sum += v * v
                val length = sqrt(sum)
                if (length > 0f) for (i in out.indices) out[i] /= length
                out
            }
        }
    }
}
