package com.molecule3d

import android.text.SpannableStringBuilder
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

val KNOWN_PROTEINS: Map<String, String> = mapOf(
    "insulin" to "4INS", "hemoglobin" to "2HHB", "haemoglobin" to "2HHB", "myoglobin" to "1MBN",
    "titin" to "1TIT", "lysozyme" to "1LYZ", "collagen" to "1CAG", "gfp" to "1EMA",
    "green fluorescent protein" to "1EMA", "ubiquitin" to "1UBQ", "trypsin" to "2PTN",
    "hiv protease" to "1HVR", "cytochrome c" to "1HRC", "catalase" to "8CAT", "actin" to "1ATN",
    "spike protein" to "6VXX", "p53" to "1TUP", "albumin" to "1AO6", "ribonuclease" to "7RSA",
    "streptavidin" to "1STP", "thrombin" to "1PPB", "ferritin" to "1FHA", "rubisco" to "1RCX",
    "antibody" to "1IGT", "immunoglobulin" to "1IGT", "amylase" to "1SMD"
)

object Loader {
    private const val PUG = "https://pubchem.ncbi.nlm.nih.gov/rest/pug"

    fun loadAny(q: String, log: ArrayList<String>): Loaded? {
        if (Regex("^[0-9][A-Za-z0-9]{3}$").matches(q)) {
            val r = tryProtein(q.uppercase(), q, log)
            if (r != null) return r
        }
        val known = KNOWN_PROTEINS[q.trim().lowercase()]
        if (known != null) {
            val r = tryProtein(known, q, log)
            if (r != null) return r
        }

        var c: Loaded? = null
        try {
            c = loadCompound(q, log)
        } catch (e: Throwable) {
            log.add("PubChem lookup crashed: " + e)
        }
        if (c != null) return c

        val alt = suggest(q)
        if (alt != null && !alt.equals(q, ignoreCase = true)) {
            log.add("Trying the spelling suggestion: " + alt)
            try {
                c = loadCompound(alt, log)
            } catch (e: Throwable) {
                log.add("PubChem lookup crashed: " + e)
            }
            if (c != null) return c
        }

        val ids = searchPdbIds(q, log)
        var tries = 0
        for (id in ids) {
            if (tries >= 4) break
            tries++
            val r = tryProtein(id, q, log)
            if (r != null) return r
        }
        return null
    }

    private fun suggest(q: String): String? {
        val t = Net.get("https://pubchem.ncbi.nlm.nih.gov/rest/autocomplete/compound/" + Net.enc(q) + "/json?limit=3")
        if (t == null) return null
        try {
            val arr = JSONObject(t).getJSONObject("dictionary_terms").getJSONArray("compound")
            if (arr.length() > 0) return arr.getString(0)
        } catch (e: Exception) {
        }
        return null
    }

    private fun loadCompound(q: String, log: ArrayList<String>): Loaded? {
        val cidText = Net.get(PUG + "/compound/name/" + Net.enc(q) + "/cids/JSON")
        if (cidText == null) {
            log.add("PubChem name search for \"" + q + "\": " + Net.last)
            return null
        }
        val ids = JSONObject(cidText).getJSONObject("IdentifierList").getJSONArray("CID")
        if (ids.length() == 0) {
            log.add("PubChem has no compound called \"" + q + "\"")
            return null
        }
        val cid = ids.getLong(0)
        if (cid <= 0L) {
            log.add("PubChem returned no usable compound for \"" + q + "\"")
            return null
        }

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
        if (sdf == null) {
            log.add("PubChem compound " + cid + " has no structure file (" + Net.last + ")")
            return null
        }
        val fText = if (formula.isEmpty()) "" else subDigits(formula)
        val mText = if (weight.isEmpty()) "" else "Molar mass: " + weight + " g/mol"
        val st = parseSdf(sdf, title, fText, mText)
        if (st == null) {
            log.add("Could not read the PubChem structure file for CID " + cid)
            return null
        }
        if (!is3d && st.atoms.size > 400) {
            log.add("PubChem compound " + cid + " is too large for a molecule view, trying protein databases")
            return null
        }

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

        var wiki = loadWiki(title)
        if (wiki == null && !title.equals(q, ignoreCase = true)) wiki = loadWiki(q)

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
        Compose.wiki(sb, wiki, descs.joinToString(" ") { it.first })
        Compose.footer(sb, "PubChem (NIH/NLM), Wikipedia (CC BY-SA 4.0)")
        return Loaded(st, sb)
    }

    private fun tryProtein(id: String, q: String, log: ArrayList<String>): Loaded? {
        val s = loadPdb(id)
        if (s == null) {
            log.add("PDB entry " + id + " could not be loaded (" + Net.last + ")")
            return null
        }
        return proteinResult(s, q)
    }

    private fun searchPdbIds(q: String, log: ArrayList<String>): List<String> {
        val out = ArrayList<String>()

        val query = JSONObject()
        query.put("type", "terminal")
        query.put("service", "full_text")
        query.put("parameters", JSONObject().put("value", q))
        val paging = JSONObject().put("start", 0).put("rows", 5)
        val req = JSONObject()
        req.put("query", query)
        req.put("return_type", "entry")
        req.put("request_options", JSONObject().put("paging", paging))
        val text = Net.get("https://search.rcsb.org/rcsbsearch/v2/query?json=" + URLEncoder.encode(req.toString(), "UTF-8"))
        if (text == null) {
            log.add("RCSB protein search: " + Net.last)
        } else {
            try {
                val arr = JSONObject(text).optJSONArray("result_set")
                if (arr != null) {
                    for (i in 0 until arr.length()) out.add(arr.getJSONObject(i).getString("identifier"))
                }
            } catch (e: Exception) {
                log.add("RCSB protein search gave an unreadable answer")
            }
        }

        val pdbeUrl = "https://www.ebi.ac.uk/pdbe/search/pdb/select?wt=json&rows=5&fl=pdb_id&q=" +
            Net.enc("molecule_name:\"" + q + "\"")
        val pt = Net.get(pdbeUrl)
        if (pt == null) {
            log.add("PDBe protein search: " + Net.last)
        } else {
            try {
                val docs = JSONObject(pt).getJSONObject("response").getJSONArray("docs")
                for (i in 0 until docs.length()) {
                    val id = docs.getJSONObject(i).optString("pdb_id", "").uppercase()
                    if (id.length == 4 && !out.contains(id)) out.add(id)
                }
            } catch (e: Exception) {
                log.add("PDBe protein search gave an unreadable answer")
            }
        }
        if (out.isEmpty()) log.add("No protein entries found for \"" + q + "\"")
        return out
    }

    private fun loadPdb(id: String): Structure? {
        var conn: HttpURLConnection? = null
        try {
            conn = URL("https://files.rcsb.org/download/" + id + ".pdb").openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 60000
            conn.setRequestProperty("User-Agent", UA)
            val code = conn.responseCode
            if (code != 200) {
                Net.last = "HTTP " + code
                return null
            }
            val result = BufferedReader(InputStreamReader(conn.inputStream, "UTF-8")).use { r -> parsePdb(r, id) }
            if (result == null) Net.last = "file has no protein backbone atoms"
            return result
        } catch (e: Exception) {
            Net.last = e.javaClass.simpleName + " " + (e.message ?: "")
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
