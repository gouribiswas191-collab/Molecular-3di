package com.molecule3d

import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

const val UA = "Molecule3D/1.0 (Android educational app; https://github.com/gouribiswas191-collab/Molecular-3di)"

// ---------------------------------------------------------------- network

object Net {
    @Volatile
    var last = ""

    fun get(url: String): String? {
        var conn: HttpURLConnection? = null
        try {
            if (url.contains("pubchem")) Thread.sleep(220)
            conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.setRequestProperty("User-Agent", UA)
            val code = conn.responseCode
            if (code != 200) {
                last = "HTTP " + code
                return null
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            last = e.javaClass.simpleName + " " + (e.message ?: "")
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
    "obtained from", "native to", "abundant", "secreted", "made by", "synthesized"
)
val USE_WORDS = listOf(
    "used", "treat", "relieve", "function", "role", "helps", "regulat", "important",
    "essential", "acts", "prevent", "reduce", "pain", "energy", "therapy", "medicine"
)

fun loadWiki(query: String): Wiki? {
    try {
        var title = query
        val s = Net.get(
            "https://en.wikipedia.org/w/api.php?action=query&list=search&srlimit=1&format=json&srsearch=" +
                Net.enc(query)
        )
        if (s != null) {
            try {
                val hits = JSONObject(s).getJSONObject("query").getJSONArray("search")
                if (hits.length() > 0) title = hits.getJSONObject(0).getString("title")
            } catch (e: Exception) {
            }
        }
        val t = Net.get(
            "https://en.wikipedia.org/w/api.php?action=query&prop=extracts&explaintext=1&redirects=1&format=json&titles=" +
                Net.enc(title)
        )
        if (t != null) {
            try {
                val pages = JSONObject(t).getJSONObject("query").getJSONObject("pages")
                val key = pages.keys().next()
                val text = pages.getJSONObject(key).optString("extract", "")
                if (text.isNotBlank()) return parseWiki(title, text)
            } catch (e: Exception) {
            }
        }
        val r = Net.get("https://en.wikipedia.org/api/rest_v1/page/summary/" + Net.enc(title))
        if (r != null) {
            val ex = JSONObject(r).optString("extract", "")
            if (ex.isNotBlank()) return Wiki(title, ex, emptyList())
        }
        return null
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

fun pickSentences(text: String, words: List<String>, maxN: Int): String {
    val out = ArrayList<String>()
    for (raw in text.split(Regex("(?<=[.!?])\\s+"))) {
        val s = raw.trim()
        if (s.length < 25) continue
        if (words.any { s.contains(it, ignoreCase = true) } && !out.contains(s)) out.add(s)
        if (out.size >= maxN) break
    }
    return out.joinToString(" ")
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

    fun wiki(sb: SpannableStringBuilder, w: Wiki?, extra: String = "") {
        val where = ArrayList<Pair<String, String>>()
        val uses = ArrayList<Pair<String, String>>()
        val safety = ArrayList<Pair<String, String>>()
        var intro = ""
        if (w != null) {
            intro = w.intro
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
        } else {
            heading(sb, "ABOUT")
            sb.append("No Wikipedia article could be loaded for this name.\n")
        }
        val pool = intro + " " + extra

        heading(sb, "WHERE IT IS FOUND")
        if (where.isNotEmpty()) {
            for (s in where) {
                sub(sb, s.first)
                sb.append(clip(s.second, 1000) + "\n")
            }
        } else {
            val t = pickSentences(pool, WHERE_WORDS, 3)
            if (t.isNotEmpty()) sb.append(t + "\n") else sb.append("No information about where it occurs was found for this entry.\n")
        }

        heading(sb, "WHAT IT DOES AND HOW IT IS USED")
        if (uses.isNotEmpty()) {
            for (s in uses) {
                sub(sb, s.first)
                sb.append(clip(s.second, 1000) + "\n")
            }
        } else {
            val t = pickSentences(pool, USE_WORDS, 4)
            if (t.isNotEmpty()) sb.append(t + "\n") else sb.append("No information about its uses or function was found for this entry.\n")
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
