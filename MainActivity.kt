package com.molecule3d

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

const val UA = "Molecule3D-Android/1.0 (educational app)"

// ---------------------------------------------------------------- elements

class El(val sym: String, val name: String, val num: Int, val mass: Double, val color: Int, val r: Float)

object Elements {
    private val table = HashMap<String, El>()

    private fun add(sym: String, name: String, num: Int, mass: Double, hex: Int, r: Float) {
        val col = Color.rgb((hex shr 16) and 255, (hex shr 8) and 255, hex and 255)
        table[sym] = El(sym, name, num, mass, col, r)
    }

    init {
        add("H", "Hydrogen", 1, 1.008, 0xFFFFFF, 0.31f)
        add("He", "Helium", 2, 4.0026, 0xD9FFFF, 0.28f)
        add("Li", "Lithium", 3, 6.94, 0xCC80FF, 1.28f)
        add("Be", "Beryllium", 4, 9.0122, 0xC2FF00, 0.96f)
        add("B", "Boron", 5, 10.81, 0xFFB5B5, 0.84f)
        add("C", "Carbon", 6, 12.011, 0x909090, 0.76f)
        add("N", "Nitrogen", 7, 14.007, 0x3050F8, 0.71f)
        add("O", "Oxygen", 8, 15.999, 0xFF0D0D, 0.66f)
        add("F", "Fluorine", 9, 18.998, 0x90E050, 0.57f)
        add("Ne", "Neon", 10, 20.180, 0xB3E3F5, 0.58f)
        add("Na", "Sodium", 11, 22.990, 0xAB5CF2, 1.66f)
        add("Mg", "Magnesium", 12, 24.305, 0x8AFF00, 1.41f)
        add("Al", "Aluminium", 13, 26.982, 0xBFA6A6, 1.21f)
        add("Si", "Silicon", 14, 28.085, 0xF0C8A0, 1.11f)
        add("P", "Phosphorus", 15, 30.974, 0xFF8000, 1.07f)
        add("S", "Sulfur", 16, 32.06, 0xFFFF30, 1.05f)
        add("Cl", "Chlorine", 17, 35.45, 0x1FF01F, 1.02f)
        add("Ar", "Argon", 18, 39.948, 0x80D1E3, 1.06f)
        add("K", "Potassium", 19, 39.098, 0x8F40D4, 2.03f)
        add("Ca", "Calcium", 20, 40.078, 0x3DFF00, 1.76f)
        add("Ti", "Titanium", 22, 47.867, 0xBFC2C7, 1.60f)
        add("V", "Vanadium", 23, 50.942, 0xA6A6AB, 1.53f)
        add("Cr", "Chromium", 24, 51.996, 0x8A99C7, 1.39f)
        add("Mn", "Manganese", 25, 54.938, 0x9C7AC7, 1.39f)
        add("Fe", "Iron", 26, 55.845, 0xE06633, 1.32f)
        add("Co", "Cobalt", 27, 58.933, 0xF090A0, 1.26f)
        add("Ni", "Nickel", 28, 58.693, 0x50D050, 1.24f)
        add("Cu", "Copper", 29, 63.546, 0xC88033, 1.32f)
        add("Zn", "Zinc", 30, 65.38, 0x7D80B0, 1.22f)
        add("Ga", "Gallium", 31, 69.723, 0xC28F8F, 1.22f)
        add("Ge", "Germanium", 32, 72.630, 0x668F8F, 1.20f)
        add("As", "Arsenic", 33, 74.922, 0xBD80E3, 1.19f)
        add("Se", "Selenium", 34, 78.971, 0xFFA100, 1.20f)
        add("Br", "Bromine", 35, 79.904, 0xA62929, 1.20f)
        add("Kr", "Krypton", 36, 83.798, 0x5CB8D1, 1.16f)
        add("Mo", "Molybdenum", 42, 95.95, 0x54B5B5, 1.54f)
        add("Ag", "Silver", 47, 107.87, 0xC0C0C0, 1.45f)
        add("Cd", "Cadmium", 48, 112.41, 0xFFD98F, 1.44f)
        add("Sn", "Tin", 50, 118.71, 0x668080, 1.39f)
        add("I", "Iodine", 53, 126.90, 0x940094, 1.39f)
        add("Xe", "Xenon", 54, 131.29, 0x429EB0, 1.40f)
        add("Pt", "Platinum", 78, 195.08, 0xD0D0E0, 1.36f)
        add("Au", "Gold", 79, 196.97, 0xFFD123, 1.36f)
        add("Hg", "Mercury", 80, 200.59, 0xB8B8D0, 1.32f)
        add("Pb", "Lead", 82, 207.2, 0x575961, 1.46f)
        add("U", "Uranium", 92, 238.03, 0x008FFF, 1.96f)
    }

    fun get(sym: String): El = table[sym] ?: El(sym, sym, 0, 0.0, Color.rgb(255, 20, 147), 0.9f)
}

val AMINO: Map<String, String> = mapOf(
    "ALA" to "Alanine", "ARG" to "Arginine", "ASN" to "Asparagine", "ASP" to "Aspartic acid",
    "CYS" to "Cysteine", "GLN" to "Glutamine", "GLU" to "Glutamic acid", "GLY" to "Glycine",
    "HIS" to "Histidine", "ILE" to "Isoleucine", "LEU" to "Leucine", "LYS" to "Lysine",
    "MET" to "Methionine", "PHE" to "Phenylalanine", "PRO" to "Proline", "SER" to "Serine",
    "THR" to "Threonine", "TRP" to "Tryptophan", "TYR" to "Tyrosine", "VAL" to "Valine",
    "MSE" to "Selenomethionine"
)

// ---------------------------------------------------------------- model

class Atom(val el: El, val x: Float, val y: Float, val z: Float, val color: Int, val rad: Float)
class Bond(val a: Int, val b: Int, val order: Int)
class Residue(val name: String, val seq: Int, val chain: String)
class Structure(
    val name: String,
    val line1: String,
    val line2: String,
    val atoms: List<Atom>,
    val bonds: List<Bond>,
    val residues: List<Residue>,
    val isProtein: Boolean
)
class Loaded(val structure: Structure, val details: CharSequence)

fun atom(sym: String, x: Double, y: Double, z: Double): Atom {
    val e = Elements.get(sym)
    return Atom(e, x.toFloat(), y.toFloat(), z.toFloat(), e.color, e.r)
}

fun subDigits(s: String): String {
    val sb = StringBuilder()
    for (ch in s) {
        if (ch in '0'..'9') sb.append((0x2080 + (ch - '0')).toChar()) else sb.append(ch)
    }
    return sb.toString()
}

fun formulaOf(atoms: List<Atom>): String {
    val counts = LinkedHashMap<String, Int>()
    for (a in atoms) counts[a.el.sym] = (counts[a.el.sym] ?: 0) + 1
    val hasC = counts.containsKey("C")
    val keys = counts.keys.sortedWith(compareBy<String>(
        { if (hasC && it == "C") 0 else if (hasC && it == "H") 1 else 2 },
        { it }
    ))
    val sb = StringBuilder()
    for (k in keys) {
        sb.append(k)
        val n = counts.getValue(k)
        if (n > 1) sb.append(subDigits(n.toString()))
    }
    return sb.toString()
}

fun builtin(name: String, atoms: List<Atom>, bonds: List<Bond>): Structure {
    var total = 0.0
    for (a in atoms) total += a.el.mass
    val mass = "Molar mass: " + String.format(Locale.US, "%.3f", total) + " g/mol"
    return Structure(name, formulaOf(atoms), mass, atoms, bonds, emptyList(), false)
}

fun buildMolecules(): List<Structure> {
    val water = builtin(
        "Water",
        listOf(atom("O", 0.0, 0.0, 0.0), atom("H", 0.76, 0.59, 0.0), atom("H", -0.76, 0.59, 0.0)),
        listOf(Bond(0, 1, 1), Bond(0, 2, 1))
    )
    val co2 = builtin(
        "Carbon dioxide",
        listOf(atom("C", 0.0, 0.0, 0.0), atom("O", 1.16, 0.0, 0.0), atom("O", -1.16, 0.0, 0.0)),
        listOf(Bond(0, 1, 2), Bond(0, 2, 2))
    )
    val methane = builtin(
        "Methane",
        listOf(
            atom("C", 0.0, 0.0, 0.0),
            atom("H", 0.63, 0.63, 0.63),
            atom("H", -0.63, -0.63, 0.63),
            atom("H", -0.63, 0.63, -0.63),
            atom("H", 0.63, -0.63, -0.63)
        ),
        listOf(Bond(0, 1, 1), Bond(0, 2, 1), Bond(0, 3, 1), Bond(0, 4, 1))
    )
    val ethanol = builtin(
        "Ethanol",
        listOf(
            atom("C", 0.878, 0.878, 0.878),
            atom("C", 0.0, 0.0, 0.0),
            atom("O", 0.826, -0.826, -0.826),
            atom("H", -0.629, 0.629, -0.629),
            atom("H", -0.629, -0.629, 0.629),
            atom("H", 0.249, 1.507, 1.507),
            atom("H", 1.507, 0.249, 1.507),
            atom("H", 1.507, 1.507, 0.249),
            atom("H", 1.380, -1.380, -0.272)
        ),
        listOf(
            Bond(0, 1, 1), Bond(1, 2, 1), Bond(1, 3, 1), Bond(1, 4, 1),
            Bond(0, 5, 1), Bond(0, 6, 1), Bond(0, 7, 1), Bond(2, 8, 1)
        )
    )
    val ringAtoms = ArrayList<Atom>()
    val ringBonds = ArrayList<Bond>()
    for (k in 0 until 6) {
        val ang = k * PI / 3.0
        ringAtoms.add(atom("C", 1.39 * cos(ang), 1.39 * sin(ang), 0.0))
    }
    for (k in 0 until 6) {
        val ang = k * PI / 3.0
        ringAtoms.add(atom("H", 2.48 * cos(ang), 2.48 * sin(ang), 0.0))
    }
    for (k in 0 until 6) {
        ringBonds.add(Bond(k, (k + 1) % 6, if (k % 2 == 0) 2 else 1))
        ringBonds.add(Bond(k, 6 + k, 1))
    }
    val benzene = builtin("Benzene", ringAtoms, ringBonds)
    return listOf(water, co2, methane, ethanol, benzene)
}

// ---------------------------------------------------------------- parsing

fun parseSdf(text: String, name: String, line1: String, line2: String): Structure? {
    val lines = text.split("\n")
    if (lines.size < 5) return null
    val counts = lines[3]
    if (counts.length < 3) return null
    val na = counts.substring(0, 3).trim().toIntOrNull() ?: return null
    val nb = if (counts.length >= 6) (counts.substring(3, 6).trim().toIntOrNull() ?: 0) else 0
    if (na <= 0 || lines.size < 4 + na + nb) return null
    val atoms = ArrayList<Atom>()
    for (i in 0 until na) {
        val t = lines[4 + i].trim().split(Regex("\\s+"))
        if (t.size < 4) return null
        val x = t[0].toFloatOrNull() ?: return null
        val y = t[1].toFloatOrNull() ?: return null
        val z = t[2].toFloatOrNull() ?: return null
        val el = Elements.get(t[3])
        atoms.add(Atom(el, x, y, z, el.color, el.r))
    }
    val bonds = ArrayList<Bond>()
    for (i in 0 until nb) {
        val ln = lines[4 + na + i]
        if (ln.length < 9) continue
        val a = ln.substring(0, 3).trim().toIntOrNull() ?: continue
        val b = ln.substring(3, 6).trim().toIntOrNull() ?: continue
        val ty = ln.substring(6, 9).trim().toIntOrNull() ?: 1
        if (a < 1 || b < 1 || a > na || b > na) continue
        bonds.add(Bond(a - 1, b - 1, if (ty == 2 || ty == 3) ty else 1))
    }
    return Structure(name, line1, line2, atoms, bonds, emptyList(), false)
}

fun parsePdb(reader: BufferedReader, id: String): Structure? {
    val xs = ArrayList<Float>()
    val ys = ArrayList<Float>()
    val zs = ArrayList<Float>()
    val residues = ArrayList<Residue>()
    val title = StringBuilder()
    while (true) {
        val line = reader.readLine() ?: break
        if (line.startsWith("TITLE")) {
            if (line.length > 10) title.append(line.substring(10).trim()).append(' ')
        } else if (line.startsWith("ENDMDL")) {
            break
        } else if (line.startsWith("ATOM") && line.length >= 54) {
            if (line.substring(12, 16).trim() != "CA") continue
            val alt = line[16]
            if (alt != ' ' && alt != 'A') continue
            val x = line.substring(30, 38).trim().toFloatOrNull() ?: continue
            val y = line.substring(38, 46).trim().toFloatOrNull() ?: continue
            val z = line.substring(46, 54).trim().toFloatOrNull() ?: continue
            val resName = line.substring(17, 20).trim()
            val chain = line.substring(21, 22).trim()
            val seq = line.substring(22, 26).trim().toIntOrNull() ?: 0
            xs.add(x)
            ys.add(y)
            zs.add(z)
            residues.add(Residue(resName, seq, chain))
            if (xs.size >= 9000) break
        }
    }
    val n = xs.size
    if (n < 10) return null
    val ca = Elements.get("C")
    val atoms = ArrayList<Atom>()
    for (i in 0 until n) {
        val hue = 240f * (1f - i.toFloat() / max(n - 1, 1).toFloat())
        val col = Color.HSVToColor(floatArrayOf(hue, 0.85f, 1f))
        atoms.add(Atom(ca, xs[i], ys[i], zs[i], col, 1.6f))
    }
    val bonds = ArrayList<Bond>()
    val chains = HashSet<String>()
    chains.add(residues[0].chain)
    for (i in 1 until n) {
        chains.add(residues[i].chain)
        if (residues[i].chain == residues[i - 1].chain) {
            val dx = xs[i] - xs[i - 1]
            val dy = ys[i] - ys[i - 1]
            val dz = zs[i] - zs[i - 1]
            if (sqrt(dx * dx + dy * dy + dz * dz) < 4.6f) bonds.add(Bond(i - 1, i, 1))
        }
    }
    val line1 = n.toString() + " residues, " + chains.size + " chain(s)"
    return Structure("PDB " + id, line1, title.toString().trim(), atoms, bonds, residues, true)
}

// ---------------------------------------------------------------- network

object Net {
    fun get(url: String): String? {
        var conn: HttpURLConnection? = null
        try {
            if (url.contains("pubchem")) Thread.sleep(220)
            conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.setRequestProperty("User-Agent", UA)
            if (conn.responseCode != 200) return null
            return conn.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            return null
        } finally {
            conn?.disconnect()
        }
    }

    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}

// ---------------------------------------------------------------- wikipedia

class Wiki(val title: String, val intro: String, val sections: List<Pair<String, String>>)

val WHERE_KEYS = listOf(
    "occurrence", "natural", "distribution", "found", "source", "abundance",
    "habitat", "biosynthesis", "production", "synthesis", "manufactur"
)
val USE_KEYS = listOf(
    "use", "application", "medic", "biological", "function", "role", "pharmac",
    "mechanism", "metabolism", "effect", "physiolog", "action"
)
val SAFETY_KEYS = listOf("safety", "toxic", "hazard", "health", "side effect", "adverse", "risk")
val SKIP_KEYS = listOf("reference", "see also", "external link", "further reading", "notes", "bibliography", "citation")
val WHERE_WORDS = listOf(
    "found", "occurs", "naturally", "produced by", "present in", "derived from",
    "obtained from", "native to", "abundant"
)

fun loadWiki(query: String): Wiki? {
    try {
        val s = Net.get(
            "https://en.wikipedia.org/w/api.php?action=query&list=search&srlimit=1&format=json&srsearch=" +
                Net.enc(query)
        ) ?: return null
        val hits = JSONObject(s).getJSONObject("query").getJSONArray("search")
        if (hits.length() == 0) return null
        val title = hits.getJSONObject(0).getString("title")
        val t = Net.get(
            "https://en.wikipedia.org/w/api.php?action=query&prop=extracts&explaintext=1&redirects=1&format=json&titles=" +
                Net.enc(title)
        ) ?: return null
        val pages = JSONObject(t).getJSONObject("query").getJSONObject("pages")
        val key = pages.keys().next()
        val text = pages.getJSONObject(key).optString("extract", "")
        if (text.isBlank()) return null
        return parseWiki(title, text)
    } catch (e: Exception) {
        return null
    }
}

fun parseWiki(title: String, text: String): Wiki {
    val intro = StringBuilder()
    val secs = ArrayList<Pair<String, String>>()
    var curHead: String? = null
    val cur = StringBuilder()
    for (raw in text.split("\n")) {
        val line = raw.trim()
        if (line.startsWith("==")) {
            val h = curHead
            if (h != null) secs.add(Pair(h, cur.toString().trim())) else intro.append(cur.toString())
            cur.setLength(0)
            curHead = line.trim('=', ' ')
        } else {
            cur.append(raw).append('\n')
        }
    }
    val h = curHead
    if (h != null) secs.add(Pair(h, cur.toString().trim())) else intro.append(cur.toString())
    return Wiki(title, intro.toString().trim(), secs)
}

fun clip(s: String, n: Int): String {
    val t = s.replace(Regex("\n{3,}"), "\n\n").trim()
    if (t.length <= n) return t
    val cut = t.lastIndexOf(". ", n)
    if (cut >= n / 2) return t.substring(0, cut + 1)
    val sp = t.lastIndexOf(' ', n)
    return t.substring(0, if (sp > 0) sp else n) + "..."
}

// ---------------------------------------------------------------- details text

object Compose {
    fun title(sb: SpannableStringBuilder, text: String) {
        val start = sb.length
        sb.append(text)
        sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(RelativeSizeSpan(1.35f), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(ForegroundColorSpan(Color.WHITE), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.append("\n")
    }

    fun heading(sb: SpannableStringBuilder, text: String) {
        sb.append("\n")
        val start = sb.length
        sb.append(text)
        sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(ForegroundColorSpan(Color.CYAN), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.append("\n")
    }

    fun sub(sb: SpannableStringBuilder, text: String) {
        val start = sb.length
        sb.append(text)
        sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(ForegroundColorSpan(Color.WHITE), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.append("\n")
    }

    fun line(sb: SpannableStringBuilder, label: String, value: String) {
        if (value.isEmpty()) return
        val start = sb.length
        sb.append(label + ": ")
        sb.setSpan(StyleSpan(Typeface.BOLD), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.setSpan(ForegroundColorSpan(Color.WHITE), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sb.append(value + "\n")
    }

    fun wiki(sb: SpannableStringBuilder, w: Wiki?) {
        if (w == null) return
        val where = ArrayList<Pair<String, String>>()
        val uses = ArrayList<Pair<String, String>>()
        val safety = ArrayList<Pair<String, String>>()
        for (s in w.sections) {
            val h = s.first.lowercase()
            if (s.second.length < 40) continue
            if (SKIP_KEYS.any { h.contains(it) }) continue
            if (SAFETY_KEYS.any { h.contains(it) }) {
                if (safety.size < 2) safety.add(s)
            } else if (WHERE_KEYS.any { h.contains(it) }) {
                if (where.size < 3) where.add(s)
            } else if (USE_KEYS.any { h.contains(it) }) {
                if (uses.size < 3) uses.add(s)
            }
        }

        heading(sb, "ABOUT (Wikipedia: " + w.title + ")")
        sb.append(clip(w.intro, 1400) + "\n")

        heading(sb, "WHERE IT IS FOUND")
        if (where.isNotEmpty()) {
            for (s in where) {
                sub(sb, s.first)
                sb.append(clip(s.second, 1000) + "\n")
            }
        } else {
            val sentences = w.intro.split(". ")
            val hits = sentences.filter { sen -> WHERE_WORDS.any { sen.contains(it, ignoreCase = true) } }
            if (hits.isNotEmpty()) {
                sb.append(hits.take(3).joinToString(". ").trim() + (if (hits.size > 0) "." else "") + "\n")
            } else {
                sb.append("No dedicated section about natural occurrence was found for this entry.\n")
            }
        }

        heading(sb, "WHAT IT DOES AND HOW IT IS USED")
        if (uses.isNotEmpty()) {
            for (s in uses) {
                sub(sb, s.first)
                sb.append(clip(s.second, 1000) + "\n")
            }
        } else {
            sb.append("See the overview above. No dedicated uses section was found for this entry.\n")
        }

        if (safety.isNotEmpty()) {
            heading(sb, "SAFETY AND HEALTH")
            for (s in safety) {
                sub(sb, s.first
