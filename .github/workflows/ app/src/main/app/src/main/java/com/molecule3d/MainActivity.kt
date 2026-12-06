package com.molecule3d

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class MoleculeView(c: Context) : View(c) {
    data class Atom(val el: String, val x: Float, val y: Float, val z: Float, val color: Int, val r: Float)

    private val atoms = listOf(
        Atom("O", 0f, 0f, 0f, Color.RED, 0.66f),
        Atom("H", 0.76f, 0.59f, 0f, Color.WHITE, 0.31f),
        Atom("H", -0.76f, 0.59f, 0f, Color.WHITE, 0.31f)
    )
    private val bonds = listOf(0 to 1, 0 to 2)
    private var rotX = 0f
    private var rotY = 0f
    private var zoom = 1f
    private var lastX = 0f
    private var lastY = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val scaleDetector = ScaleGestureDetector(c,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(d: ScaleGestureDetector): Boolean {
                zoom = (zoom * d.scaleFactor).coerceIn(0.3f, 6f)
                invalidate()
                return true
            }
        })

    override fun onTouchEvent(e: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(e)
        if (e.pointerCount != 1 || e.actionMasked == MotionEvent.ACTION_DOWN) {
            lastX = e.x
            lastY = e.y
        } else if (!scaleDetector.isInProgress && e.actionMasked == MotionEvent.ACTION_MOVE) {
            rotY += (e.x - lastX) * 0.01f
            rotX += (e.y - lastY) * 0.01f
            lastX = e.x
            lastY = e.y
            invalidate()
        }
        return true
    }

    private fun rot(a: Atom): FloatArray {
        val cy = cos(rotY); val sy = sin(rotY)
        val cx = cos(rotX); val sx = sin(rotX)
        val x1 = a.x * cy + a.z * sy
        val z1 = -a.x * sy + a.z * cy
        val y1 = a.y * cx - z1 * sx
        val z2 = a.y * sx + z1 * cx
        return floatArrayOf(x1, y1, z2)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        val s = min(width, height) / 4f * zoom
        val cx = width / 2f
        val cy = height / 2f
        val p = atoms.map { rot(it) }

        paint.color = Color.GRAY
        paint.strokeWidth = 10f
        for ((a, b) in bonds) {
            canvas.drawLine(cx + p[a][0] * s, cy + p[a][1] * s,
                cx + p[b][0] * s, cy + p[b][1] * s, paint)
        }
        for (i in atoms.indices.sortedBy { p[it][2] }) {
            val a = atoms[i]
            paint.color = a.color
            canvas.drawCircle(cx + p[i][0] * s, cy + p[i][1] * s, a.r * s * 0.45f, paint)
            paint.color = Color.CYAN
            paint.textSize = 40f
            canvas.drawText(a.el, cx + p[i][0] * s - 12f, cy + p[i][1] * s - a.r * s * 0.5f - 10f, paint)
        }
    }
}

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(MoleculeView(this))
    }
}
