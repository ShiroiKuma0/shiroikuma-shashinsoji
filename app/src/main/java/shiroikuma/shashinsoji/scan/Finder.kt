package shiroikuma.shashinsoji.scan

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.nio.FloatBuffer
import shiroikuma.shashinsoji.core.Picture
import shiroikuma.shashinsoji.core.Subjects
import shiroikuma.shashinsoji.diag.Diag

/**
 * Finds the animals and the people of a photo: YOLOX-Nano run by ONNX Runtime, on the phone, from
 * the app's own assets. It says where they are; how sharp they are is measured there afterwards.
 */
object Finder {
    private const val MODEL = "yolox-nano.onnx"
    private var session: OrtSession? = null
    private var input = "images"

    /** Set when the finder could not be loaded or run: photos are then judged as a whole. */
    @Volatile var failed = false
        private set

    @Synchronized private fun session(context: Context): OrtSession? {
        session?.let { return it }
        if (failed) return null
        return try {
            val bytes = context.assets.open(MODEL).use { it.readBytes() }
            OrtEnvironment.getEnvironment().createSession(bytes, OrtSession.SessionOptions().apply { setIntraOpNumThreads(2) }).also {
                session = it
                input = it.inputNames.firstOrNull() ?: input
            }
        } catch (e: Throwable) {
            failed = true
            Diag.index(context, "finder not loaded: ${e.javaClass.simpleName} ${e.message}")
            null
        }
    }

    /** The subjects of [upright], a picture that stands the right way up, each with its detail; empty where the finder cannot be run. */
    fun find(context: Context, upright: Picture): FloatArray {
        val session = session(context) ?: return FloatArray(0)
        return try {
            Subjects.measured(run(session, input, upright), upright)
        } catch (e: Throwable) {
            if (!failed) { failed = true; Diag.index(context, "finder failed: ${e.javaClass.simpleName} ${e.message}") }
            FloatArray(0)
        }
    }

    /** One run of the finder in [session], whose input is named [input]: the frames of what it found in [p]. */
    fun run(session: OrtSession, input: String, p: Picture): FloatArray {
        val (rgb, scale) = Subjects.letterbox(p)
        val area = Subjects.SIDE * Subjects.SIDE
        val values = FloatBuffer.allocate(3 * area)
        // The finder was taught on blue, green, red, each from 0 to 255.
        for (channel in 0 until 3) {
            val shift = 8 * channel
            for (i in 0 until area) values.put(channel * area + i, ((rgb[i] shr shift) and 255).toFloat())
        }
        return OnnxTensor.createTensor(OrtEnvironment.getEnvironment(), values, longArrayOf(1, 3, Subjects.SIDE.toLong(), Subjects.SIDE.toLong())).use { tensor ->
            session.run(mapOf(input to tensor)).use { result ->
                @Suppress("UNCHECKED_CAST")
                Subjects.frames((result[0].value as Array<Array<FloatArray>>)[0], scale, p.width, p.height)
            }
        }
    }
}
