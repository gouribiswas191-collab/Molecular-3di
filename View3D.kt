package com.molecule3d

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// ---------------------------------------------------------------- 3D view

class MoleculeView(c: Context) : View(c) {
    var onSelect: ((String) -> Unit)? = null
    private var st = Structure("", "", "", emptyList(), emptyList(), emptyList(), false)
    private var ox = 0f
    private var oy = 0f
    private var oz = 0f
    private var extent = 1f
    private var rotX = 0.3f
    private var rotY = 0.5f
    private var zoom = 1f
    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private var multi = false
    private var selAtom = -1
    private var selBond = -1
    private var px = FloatArray(0)
    private var py = FloatArray(0)
    private var pz = FloatArray(0)
    private var pr = FloatArray(0)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = c.resources.displayMetrics.density
    private val slop = ViewConfiguration.get(c).scaledTouchSlop

    private val scaleDetector = ScaleGestureDetector(c,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(det: ScaleGestureDetector): Boolean {
                zoom = (zoom * det.scaleFactor).coerceIn(0.3f, 8f)
                invalidate()
                return true
            }
        })

    fun setStructure(s: Structure) {
        st = s
        val n = max(s.atoms.size, 1)
        var sx = 0f
        var sy = 0f
        var sz = 0f
        for (a in s.atoms) {
            sx += a.x
            sy += a.y
            sz += a.z
        }
        ox = sx / n
        oy = sy / n
        oz = sz / n
        var ext = 1f
        for (a in s.atoms) {
            val dx = a.x - ox
            val dy = a.y - oy
            val dz = a.z - oz
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            if (dist > ext) ext = dist
        }
        extent = ext + (if (s.isProtein) 2f else 0.5f)
        zoom = 1f
        rotX = 0.3f
        rotY = 0.5f
        selAtom = -1
        selBond = -1
        invalidate()
        onSelect?.invoke(describe())
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x
                downY = e.y
                lastX = e.x
                lastY = e.y
                moved = false
                multi = false
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                multi = true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val idx = if (e.actionIndex == 0) 1 else 0
                lastX = e.getX(idx)
                lastY = e.getY(idx)
            }
            MotionEvent.ACTION_MOVE -> {
                if (e.pointerCount == 1 && !scaleDetector.isInProgress) {
                    if (!moved && hypot(e.x - downX, e.y - downY) > slop) moved = true
                    if (moved) {
                        rotY += (e.x - lastX) * 0.01f
                        rotX += (e.y - lastY) * 0.01f
                        invalidate()
                    }
                    lastX = e.x
                    lastY = e.y
                }
            }
            MotionEvent.ACTION_UP -> {
                if (!moved && !multi) handleTap(e.x, e.y)
            }
        }
        return true
    }

    private fun segDist(x: Float, y: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val l2 = dx * dx + dy * dy
        var t = if (l2 == 0f) 0f else ((x - x1) * dx + (y - y1) * dy) / l2
        t = max(0f, min(1f, t))
        return hypot(x - (x1 + t * dx), y - (y1 + t * dy))
    }

    private fun handleTap(x: Float, y: Float) {
        project()
        var bestAtom = -1
        var bestZ = -1e9f
        for (i in st.atoms.indices) {
            val reach = max(pr[i], 22f * d)
            if (hypot(x - px[i], y - py[i]) <= reach && pz[i] > bestZ) {
                bestZ = pz[i]
                bestAtom = i
            }
        }
        selAtom = bestAtom
        selBond = -1
        if (bestAtom < 0 && !st.isProtein) {
            var bestDist = 18f * d
            for (i in st.bonds.indices) {
                val b = st.bonds[i]
                val dist = segDist(x, y, px[b.a], py[b.a], px[b.b], py[b.b])
                if (dist < bestDist) {
                    bestDist = dist
                    selBond = i
                }
            }
        }
        invalidate()
        onSelect?.invoke(describe())
    }

    private fun orderName(o: Int): String = when (o) {
        1 -> "Single"
        2 -> "Double"
        3 -> "Triple"
        else -> "Bond"
    }

    private fun describe(): String {
        if (selAtom >= 0 && selAtom < st.atoms.size) {
            if (st.isProtein) {
                val r = st.residues[selAtom]
                val full = AMINO[r.name] ?: r.name
                val chain = if (r.chain.isEmpty()) "-" else r.chain
                return "Residue " + r.seq + ": " + full + " (" + r.name + "), chain " + chain +
                    "\nPosition " + (selAtom + 1) + " of " + st.atoms.size + " shown"
            }
            val a = st.atoms[selAtom]
            val nb = ArrayList<String>()
            for (b in st.bonds) {
                if (b.a == selAtom) nb.add(st.atoms[b.b].el.sym)
                if (b.b == selAtom) nb.add(st.atoms[b.a].el.sym)
            }
            return a.el.name + " (" + a.el.sym + "), atomic number " + a.el.num +
                ", atomic mass " + a.el.mass + " u\nAtom " + (selAtom + 1) + ", bonded to: " +
                (if (nb.isEmpty()) "none" else nb.joinToString(", "))
        }
        if (selBond >= 0 && selBond < st.bonds.size) {
            val b = st.bonds[selBond]
            val a1 = st.atoms[b.a]
            val a2 = st.atoms[b.b]
            val dx = a1.x - a2.x
            val dy = a1.y - a2.y
            val dz = a1.z - a2.z
            val len = sqrt(dx * dx + dy * dy + dz * dz)
            return orderName(b.order) + " bond: " + a1.el.sym + "-" + a2.el.sym +
                "\nLength " + String.format(Locale.US, "%.2f", len) + " \u00C5, shared electron pairs: " + b.order
        }
        return "Tap an atom, bond or residue for details.\nDrag to rotate, pinch to zoom."
    }

    private fun project() {
        val n = st.atoms.size
        if (px.size != n) {
            px = FloatArray(n)
            py = FloatArray(n)
            pz = FloatArray(n)
            pr = FloatArray(n)
        }
        val s = min(width, height) * 0.36f / extent * zoom
        val cx = width / 2f
        val cy = height * 0.55f
        val cosY = cos(rotY)
        val sinY = sin(rotY)
        val cosX = cos(rotX)
        val sinX = sin(rotX)
        for (i in 0 until n) {
            val a = st.atoms[i]
            val x = a.x - ox
            val y = a.y - oy
            val z = a.z - oz
            val x1 = x * cosY + z * sinY
            val z1 = -x * sinY + z * cosY
            val y1 = y * cosX - z1 * sinX
            val z2 = y * sinX + z1 * cosX
            px[i] = cx + x1 * s
            py[i] = cy - y1 * s
            pz[i] = z2
            pr[i] = a.rad * s * 0.45f
        }
    }

    private fun drawBond(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float,
                         order: Int, color: Int, lineWidth: Float) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = hypot(dx, dy)
        if (len < 1f) return
        val nx = -dy / len
        val ny = dx / len
        val gap = lineWidth * 1.4f
        val offsets = when (order) {
            2 -> floatArrayOf(-gap, gap)
            3 -> floatArrayOf(-gap * 1.6f, 0f, gap * 1.6f)
            else -> floatArrayOf(0f)
        }
        paint.style = Paint.Style.STROKE
        paint.color = color
        paint.strokeWidth = if (order == 1) lineWidth else lineWidth * 0.7f
        for (o in offsets) {
            canvas.drawLine(x1 + nx * o, y1 + ny * o, x2 + nx * o, y2 + ny * o, paint)
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        project()
        val protein = st.isProtein

        for (i in st.bonds.indices) {
            val b = st.bonds[i]
            val sel = i == selBond
            val col = if (sel) Color.YELLOW else if (protein) st.atoms[b.a].color else Color.LTGRAY
            val w = if (protein) (if (sel) 5f else 3f) * d else (if (sel) 7f else 4f) * d
            drawBond(canvas, px[b.a], py[b.a], px[b.b], py[b.b], b.order, col, w)
        }

        for (i in st.atoms.indices.sortedBy { pz[it] }) {
            val a = st.atoms[i]
            if (pr[i] < 1.5f && i != selAtom) continue
            paint.style = Paint.Style.FILL
            paint.color = a.color
            canvas.drawCircle(px[i], py[i], pr[i], paint)
            if (!protein) {
                paint.color = Color.argb(70, 255, 255, 255)
                canvas.drawCircle(px[i] - pr[i] * 0.3f, py[i] - pr[i] * 0.3f, pr[i] * 0.35f, paint)
                if (pr[i] > 11f * d) {
                    paint.color = if (a.el.sym == "H" || a.el.sym == "C") Color.BLACK else Color.WHITE
                    paint.textAlign = Paint.Align.CENTER
                    paint.typeface = Typeface.DEFAULT_BOLD
                    paint.textSize = 16f * d
                    canvas.drawText(a.el.sym, px[i], py[i] - (paint.descent() + paint.ascent()) / 2f, paint)
                }
            }
            if (i == selAtom) {
                paint.style = Paint.Style.STROKE
                paint.color = Color.YELLOW
                paint.strokeWidth = 3f * d
                canvas.drawCircle(px[i], py[i], max(pr[i], 6f * d) + 6f * d, paint)
            }
        }

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = 18f * d
        paint.color = Color.WHITE
        canvas.drawText(st.name, 12f * d, 26f * d, paint)
        paint.typeface = Typeface.DEFAULT
        paint.textSize = 15f * d
        paint.color = Color.CYAN
        canvas.drawText(st.line1, 12f * d, 47f * d, paint)
    }
}
