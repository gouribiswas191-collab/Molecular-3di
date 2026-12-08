package com.molecule3d

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// ---------------------------------------------------------------- screen

class MainActivity : Activity() {
    private lateinit var molView: MoleculeView
    private lateinit var details: TextView
    private lateinit var selText: TextView
    private lateinit var input: EditText
    private lateinit var detailsScroll: ScrollView
    private val builtins = buildMolecules()
    private var searchId = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density

        molView = MoleculeView(this)
        selText = TextView(this)
        selText.setTextColor(Color.YELLOW)
        selText.textSize = 14f
        selText.setPadding((12 * d).toInt(), (4 * d).toInt(), (12 * d).toInt(), (4 * d).toInt())
        selText.minLines = 2
        molView.onSelect = { text -> selText.text = text }

        details = TextView(this)
        details.setTextColor(Color.LTGRAY)
        details.textSize = 15f
        details.setPadding((12 * d).toInt(), (8 * d).toInt(), (12 * d).toInt(), (24 * d).toInt())
        detailsScroll = ScrollView(this)
        detailsScroll.addView(details)

        input = EditText(this)
        input.hint = "Type a molecule or protein name"
        input.setHintTextColor(Color.GRAY)
        input.setTextColor(Color.WHITE)
        input.setSingleLine(true)
        input.imeOptions = EditorInfo.IME_ACTION_SEARCH
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                doSearch(input.text.toString())
                true
            } else {
                false
            }
        }
        val go = Button(this)
        go.text = "Search"
        go.setOnClickListener { doSearch(input.text.toString()) }
        val searchRow = LinearLayout(this)
        searchRow.orientation = LinearLayout.HORIZONTAL
        searchRow.addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        searchRow.addView(go, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val chipRow = LinearLayout(this)
        chipRow.orientation = LinearLayout.HORIZONTAL
        val examples = listOf(
            "Water", "Caffeine", "Aspirin", "Glucose", "Dopamine", "Cholesterol",
            "Penicillin", "Insulin", "Hemoglobin", "Titin"
        )
        for (name in examples) {
            val b = Button(this)
            b.text = name
            b.setAllCaps(false)
            b.setOnClickListener {
                input.setText(name)
                doSearch(name)
            }
            chipRow.addView(b)
        }
        val chips = HorizontalScrollView(this)
        chips.addView(chipRow)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.BLACK)
        root.addView(searchRow, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(chips, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(molView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 5f))
        root.addView(selText, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(detailsScroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 4f))
        setContentView(root)

        molView.setStructure(builtins[0])
        val sb = SpannableStringBuilder()
        Compose.title(sb, "Molecule 3D")
        sb.append("Type any molecule or protein name above (for example caffeine, vitamin C, adrenaline, hemoglobin or titin) and press Search. ")
        sb.append("You get its 3D structure plus where it is found, what it does, its properties and safety notes. ")
        sb.append("A 4-character PDB code such as 1TIT also works.\n\n")
        sb.append("Controls: drag to rotate, pinch to zoom, tap an atom, bond or residue to identify it. ")
        sb.append("Searching needs an internet connection. Water, carbon dioxide, methane, ethanol and benzene also work offline with basic 3D models.")
        details.text = sb
    }

    private fun doSearch(raw: String) {
        val q = raw.trim()
        if (q.isEmpty()) return
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(input.windowToken, 0)
        searchId++
        val myId = searchId
        details.text = "Searching for \"" + q + "\" ... this can take a few seconds."
        selText.text = ""
        Thread {
            var found: Loaded? = null
            try {
                found = Loader.loadAny(q)
            } catch (e: Throwable) {
                found = null
            }
            val result = found
            runOnUiThread {
                if (myId == searchId) {
                    val local = builtins.firstOrNull { it.name.equals(q, ignoreCase = true) }
                    if (result != null) {
                        molView.setStructure(result.structure)
                        details.text = result.details
                        detailsScroll.scrollTo(0, 0)
                    } else if (local != null) {
                        molView.setStructure(local)
                        details.text = "Built-in offline model of " + local.name + ". Connect to the internet for the full description."
                        detailsScroll.scrollTo(0, 0)
                    } else {
                        details.text = "Nothing found for \"" + q + "\". Check the spelling and your internet connection. " +
                            "Try a common name (caffeine), a protein (hemoglobin) or a PDB code (1TIT)."
                    }
                }
            }
        }.start()
    }
}
