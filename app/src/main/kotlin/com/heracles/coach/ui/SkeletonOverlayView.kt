package com.heracles.coach.ui

import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import com.heracles.coach.core.model.Landmark
import com.heracles.coach.data.pose.PoseConnections
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * OpenGL ES overlay for the 33 normalized pose landmarks.
 * Buffers are cached and reused; no allocation happens in onDrawFrame.
 */
class SkeletonOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : GLSurfaceView(context, attrs) {
    private val renderer = SkeletonRenderer()

    init {
        holder.setFormat(PixelFormat.TRANSLUCENT)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setEGLContextClientVersion(2)
        setPreserveEGLContextOnPause(true)
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun setMirrored(mirrored: Boolean) {
        renderer.setMirrored(mirrored)
    }

    fun setLandmarks(landmarks: List<Landmark>) {
        renderer.update(landmarks)
        requestRender()
    }

    fun clear() {
        renderer.clear()
        requestRender()
    }

    private class SkeletonRenderer : GLSurfaceView.Renderer {
        @Volatile
        private var hasPose = false

        @Volatile
        private var mirrored = false

        fun setMirrored(value: Boolean) {
            mirrored = value
        }

        private fun mapX(x: Float): Float {
            val raw = if (mirrored) 1f - x else x
            return raw * 2f - 1f
        }
        private val lineCoords = FloatArray(PoseConnections.LINES.size * 2)
        private val pointCoords = FloatArray(33 * 2)
        private val keyPointCoords = FloatArray(PoseConnections.KEY_JOINTS.size * 2)
        private val lineBuffer = directBuffer(lineCoords.size)
        private val pointBuffer = directBuffer(pointCoords.size)
        private val keyPointBuffer = directBuffer(keyPointCoords.size)

        private var program = 0
        private var positionHandle = 0
        private var colorHandle = 0
        private var pointSizeHandle = 0
        private var isPointHandle = 0

        fun update(landmarks: List<Landmark>) {
            if (landmarks.size != 33) {
                hasPose = false
                return
            }
            val minVisibility = 0.35f
            var write = 0
            for (i in PoseConnections.LINES) {
                val lm = landmarks[i]
                lineCoords[write++] = mapX(lm.x)
                lineCoords[write++] = 1f - lm.y * 2f
            }
            for (i in 0 until 33) {
                val lm = landmarks[i]
                pointCoords[i * 2] = mapX(lm.x)
                pointCoords[i * 2 + 1] = 1f - lm.y * 2f
                if (lm.visibility < minVisibility) {
                    pointCoords[i * 2] = 10f // off-screen for low-visibility joints
                }
            }
            for (j in PoseConnections.KEY_JOINTS.indices) {
                val lm = landmarks[PoseConnections.KEY_JOINTS[j]]
                keyPointCoords[j * 2] = mapX(lm.x)
                keyPointCoords[j * 2 + 1] = 1f - lm.y * 2f
            }
            hasPose = true
        }

        fun clear() {
            hasPose = false
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            positionHandle = GLES20.glGetAttribLocation(program, "a_position")
            colorHandle = GLES20.glGetUniformLocation(program, "u_color")
            pointSizeHandle = GLES20.glGetUniformLocation(program, "u_pointSize")
            isPointHandle = GLES20.glGetUniformLocation(program, "u_isPoint")
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            GLES20.glViewport(0, 0, width, height)
        }

        override fun onDrawFrame(gl: GL10?) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            if (!hasPose) return
            GLES20.glUseProgram(program)
            GLES20.glEnableVertexAttribArray(positionHandle)

            // Skeleton connections
            lineBuffer.put(lineCoords).position(0)
            GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 0, lineBuffer)
            GLES20.glUniform4f(colorHandle, 0.20f, 0.92f, 0.85f, 0.9f)
            GLES20.glUniform1f(pointSizeHandle, 1f)
            GLES20.glUniform1f(isPointHandle, 0f)
            GLES20.glLineWidth(3f)
            GLES20.glDrawArrays(GLES20.GL_LINES, 0, lineCoords.size / 2)

            // All visible joints
            pointBuffer.put(pointCoords).position(0)
            GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 0, pointBuffer)
            GLES20.glUniform4f(colorHandle, 0.15f, 0.70f, 1.0f, 0.95f)
            GLES20.glUniform1f(pointSizeHandle, 10f)
            GLES20.glUniform1f(isPointHandle, 1f)
            GLES20.glDrawArrays(GLES20.GL_POINTS, 0, pointCoords.size / 2)

            // Key squat joints (shoulders, hips, knees, ankles)
            keyPointBuffer.put(keyPointCoords).position(0)
            GLES20.glVertexAttribPointer(positionHandle, 2, GLES20.GL_FLOAT, false, 0, keyPointBuffer)
            GLES20.glUniform4f(colorHandle, 0.45f, 1.0f, 0.45f, 1.0f)
            GLES20.glUniform1f(pointSizeHandle, 18f)
            GLES20.glUniform1f(isPointHandle, 1f)
            GLES20.glDrawArrays(GLES20.GL_POINTS, 0, keyPointCoords.size / 2)

            GLES20.glDisableVertexAttribArray(positionHandle)
        }

        private fun directBuffer(size: Int): FloatBuffer =
            ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

        private fun buildProgram(vertex: String, fragment: String): Int {
            val vs = compile(GLES20.GL_VERTEX_SHADER, vertex)
            val fs = compile(GLES20.GL_FRAGMENT_SHADER, fragment)
            return GLES20.glCreateProgram().also { program ->
                GLES20.glAttachShader(program, vs)
                GLES20.glAttachShader(program, fs)
                GLES20.glLinkProgram(program)
                val linked = IntArray(1)
                GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linked, 0)
                check(linked[0] == GLES20.GL_TRUE) {
                    "Skeleton shader link failed: ${GLES20.glGetProgramInfoLog(program)}"
                }
            }
        }

        private fun compile(type: Int, source: String): Int =
            GLES20.glCreateShader(type).also { shader ->
                GLES20.glShaderSource(shader, source)
                GLES20.glCompileShader(shader)
                val compiled = IntArray(1)
                GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
                check(compiled[0] == GLES20.GL_TRUE) {
                    "Skeleton shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}"
                }
            }

        companion object {
            private const val VERTEX_SHADER = """
                attribute vec2 a_position;
                uniform float u_pointSize;
                void main() {
                    gl_Position = vec4(a_position, 0.0, 1.0);
                    gl_PointSize = u_pointSize;
                }
            """
            private const val FRAGMENT_SHADER = """
                precision mediump float;
                uniform vec4 u_color;
                uniform float u_isPoint;
                void main() {
                    vec2 c = gl_PointCoord - vec2(0.5);
                    if (u_isPoint > 0.5 && dot(c, c) > 0.25) discard;
                    gl_FragColor = u_color;
                }
            """
        }
    }
}
