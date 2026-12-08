package com.molecule3d

import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

const val UA = "Molecule3D-Android/1.0 (educational app)"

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
                sub(sb, s.first)
                sb.append(clip(s.second, 900) + "\n")
            }
        }
    }

    fun footer(sb: SpannableStringBuilder, sources: String) {
        sb.append("\n")
        val start = sb.length
        sb.append("Sources: " + sources + ". Information is for education only, not medical or safety advice.")
        sb.setSpan(ForegroundColorSpan(Color.GRAY), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}

// ---------------------------------------------------------------- loading

object Loader {
    private const val PUG = "https://pubchem.ncbi.nlm.nih.gov/rest/pug"

    fun loadAny(q: String): Loaded? {
        if (Regex("^[0-9][A-Za-z0-9]{3}$").matches(q)) {
            val s = loadPdb(q.uppercase())
            if (s != null) return proteinResult(s, q)
        }
        val c = loadCompound(q)
        if (c != null) return c
        return loadProtein(q)
    }

    private fun loadCompound(q: String): Loaded? {
        val cidText = Net.get(PUG + "/compound/name/" + Net.enc(q) + "/cids/JSON") ?: return null
        val ids = JSONObject(cidText).getJSONObject("IdentifierList").getJSONArray("CID")
        if (ids.length() == 0) return null
        val cid = ids.getLong(0)
        if (cid <= 0L) return null

        var title = q
        var formula = ""
        var weight = ""
        var iupac = ""
        var logp = ""
        var tpsa = ""
        var hbd = ""
        var hba = ""
        var propText = Net.get(
            PUG + "/compound/cid/" + cid +
                "/property/Title,MolecularFormula,MolecularWeight,IUPACName,XLogP,TPSA,HBondDonorCount,HBondAcceptorCount/JSON"
        )
        if (propText == null) {
            propText = Net.get(PUG + "/compound/cid/" + cid + "/property/Title,MolecularFormula,MolecularWeight,IUPACName/JSON")
        }
        if (propText != null) {
            try {
                val p = JSONObject(propText).getJSONObject("PropertyTable").getJSONArray("Properties").getJSONObject(0)
                title = p.optString("Title", q)
                formula = p.optString("MolecularFormula", "")
                weight = p.optString("MolecularWeight", "")
                iupac = p.optString("IUPACName", "")
                logp = p.optString("XLogP", "")
                tpsa = p.optString("TPSA", "")
                hbd = p.optString("HBondDonorCount", "")
                hba = p.optString("HBondAcceptorCount", "")
            } catch (e: Exception) {
            }
        }

        var is3d = true
        var sdf = Net.get(PUG + "/compound/cid/" + cid + "/SDF?record_type=3d")
        if (sdf == null) {
            sdf = Net.get(PUG + "/compound/cid/" + cid + "/SDF?record_type=2d")
            is3d = false
        }
        if (sdf == null) return null
        val fText = if (formula.isEmpty()) "" else subDigits(formula)
        val mText = if (weight.isEmpty()) "" else "Molar mass: " + weight + " g/mol"
        val st = parseSdf(sdf, title, fText, mText) ?: return null
        if (!is3d && st.atoms.size > 400) return null

        val syns = ArrayList<String>()
        var cas = ""
        val synText = Net.get(PUG + "/compound/cid/" + cid + "/synonyms/JSON")
        if (synText != null) {
            try {
                val arr = JSONObject(synText).getJSONObject("InformationList")
                    .getJSONArray("Information").getJSONObject(0).getJSONArray("Synonym")
                val casRegex = Regex("^\\d{2,7}-\\d{2}-\\d$")
                for (i in 0 until arr.length()) {
                    val s = arr.getString(i)
                    if (cas.isEmpty() && casRegex.matches(s)) cas = s
                    if (syns.size < 6 && s.length < 40 && s.none { it.isDigit() } && !s.equals(title, ignoreCase = true)) {
                        syns.add(s)
                    }
                }
            } catch (e: Exception) {
            }
        }

        val descs = ArrayList<Pair<String, String>>()
        val dText = Net.get(PUG + "/compound/cid/" + cid + "/description/JSON")
        if (dText != null) {
            try {
                val arr = JSONObject(dText).getJSONObject("InformationList").getJSONArray("Information")
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val t = o.optString("Description", "")
                    if (t.isNotEmpty() && descs.size < 3) descs.add(Pair(t, o.optString("DescriptionSourceName", "")))
                }
            } catch (e: Exception) {
            }
        }

        val wiki = loadWiki(title)

        val sb = SpannableStringBuilder()
        Compose.title(sb, title)
        Compose.line(sb, "Formula", fText)
        Compose.line(sb, "Molar mass", if (weight.isEmpty()) "" else weight + " g/mol")
        Compose.line(sb, "Chemical (IUPAC) name", iupac)
        Compose.line(sb, "Also called", syns.joinToString(", "))
        Compose.line(sb, "CAS number", cas)
        Compose.line(sb, "LogP (fat vs water affinity)", logp)
        Compose.line(sb, "Polar surface area", if (tpsa.isEmpty()) "" else tpsa + " \u00C5\u00B2")
        Compose.line(sb, "H-bond donors / acceptors", if (hbd.isEmpty() || hba.isEmpty()) "" else hbd + " / " + hba)
        Compose.line(sb, "Atoms / bonds shown", st.atoms.size.toString() + " / " + st.bonds.size)
        Compose.line(sb, "Structure", if (is3d) "3D conformer from PubChem (CID " + cid + ")" else "Flat 2D layout only; no 3D conformer exists (CID " + cid + ")")
        if (descs.isNotEmpty()) {
            Compose.heading(sb, "OVERVIEW (PubChem)")
            for (d in descs) {
                sb.append(clip(d.first, 900))
                if (d.second.isNotEmpty()) sb.append("  [" + d.second + "]")
                sb.append("\n\n")
            }
        }
        Compose.wiki(sb, wiki)
        Compose.footer(sb, "PubChem (NIH/NLM), Wikipedia (CC BY-SA 4.0)")
        return Loaded(st, sb)
    }

    private fun loadProtein(q: String): Loaded? {
        val ids = searchPdbIds(q)
        for (id in ids) {
            val s = loadPdb(id)
            if (s != null) return proteinResult(s, q)
        }
        return null
    }

    private fun searchPdbIds(q: String): List<String> {
        val query = JSONObject()
        query.put("type", "terminal")
        query.put("service", "full_text")
        query.put("parameters", JSONObject().put("value", q))
        val paging = JSONObject().put("start", 0).put("rows", 5)
        val req = JSONObject()
        req.put("query", query)
        req.put("return_type", "entry")
        req.put("request_options", JSONObject().put("paging", paging))
        val out = ArrayList<String>()
        val text = Net.get(
            "https://search.rcsb.org/rcsbsearch/v2/query?json=" + URLEncoder.encode(req.toString(), "UTF-8")
        ) ?: return out
        try {
            val arr = JSONObject(text).optJSONArray("result_set") ?: return out
            for (i in 0 until arr.length()) out.add(arr.getJSONObject(i).getString("identifier"))
        } catch (e: Exception) {
        }
        return out
    }

    private fun loadPdb(id: String): Structure? {
        var conn: HttpURLConnection? = null
        try {
            conn = URL("https://files.rcsb.org/download/" + id + ".pdb").openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 60000
            conn.setRequestProperty("User-Agent", UA)
            if (conn.responseCode != 200) return null
            val result = BufferedReader(InputStreamReader(conn.inputStream, "UTF-8")).use { r -> parsePdb(r, id) }
            return result
        } catch (e: Exception) {
            return null
        } finally {
            conn?.disconnect()
        }
    }

    private fun proteinResult(s: Structure, q: String): Loaded {
        val wiki = loadWiki(q)
        val sb = SpannableStringBuilder()
        Compose.title(sb, s.name)
        Compose.line(sb, "Entry title", s.line2)
        Compose.line(sb, "Shown", s.line1 + " (alpha-carbon backbone, colored blue at the start to red at the end)")
        Compose.line(sb, "Note", "Very large proteins are often only partly solved in the PDB, so you may see one piece (a domain or fragment) of the whole protein. Tap a dot to identify a residue.")
        Compose.wiki(sb, wiki)
        Compose.footer(sb, "RCSB Protein Data Bank (CC0), Wikipedia (CC BY-SA 4.0)")
        return Loaded(s, sb)
    }
}
