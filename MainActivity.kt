package com.molecule3d

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val APP_TAG = "Molecule3D"
private const val PUBCHEM_BASE = "https://pubchem.ncbi.nlm.nih.gov/rest/pug"
private const val RCSB_BASE = "https://files.rcsb.org/download/"

// -----------------------------------------------------------------------------
// Chemical data
// -----------------------------------------------------------------------------

private data class ElementInfo(
    val symbol: String,
    val name: String,
    val atomicNumber: Int,
    val atomicMass: Double,
    val color: Int,
    val covalentRadius: Float
)

private object PeriodicTable {
    private val bySymbol = HashMap<String, ElementInfo>()
    private val byNumber = HashMap<Int, ElementInfo>()

    private fun add(
        symbol: String,
        name: String,
        number: Int,
        mass: Double,
        hex: Long,
        radius: Float
    ) {
        val color = Color.rgb(
            ((hex shr 16) and 0xFF).toInt(),
            ((hex shr 8) and 0xFF).toInt(),
            (hex and 0xFF).toInt()
        )
        val element = ElementInfo(symbol, name, number, mass, color, radius)
        bySymbol[symbol] = element
        byNumber[number] = element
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

    fun get(symbol: String): ElementInfo {
        return bySymbol[symbol] ?: ElementInfo(
            symbol, symbol, 0, 0.0, Color.rgb(255, 20, 147), 0.9f
        )
    }

    fun get(atomicNumber: Int): ElementInfo {
        return byNumber[atomicNumber] ?: get("C")
    }
}

private data class Atom3D(
    val element: ElementInfo,
    val x: Float,
    val y: Float,
    val z: Float
)

private data class Bond3D(val first: Int, val second: Int, val order: Int)

private data class ResidueInfo(val name: String, val number: Int, val chain: String)

private data class Molecule(
    val name: String,
    val formula: String,
    val molarMass: Double,
    val atoms: List<Atom3D>,
    val bonds: List<Bond3D>,
    val description: String,
    val source: String = "Built-in molecule",
    val residues: List<ResidueInfo> = emptyList(),
    val isProtein: Boolean = false
)

private fun makeAtom(symbol: String, x: Double, y: Double, z: Double): Atom3D {
    return Atom3D(PeriodicTable.get(symbol), x.toFloat(), y.toFloat(), z.toFloat())
}

private fun hillFormula(atoms: List<Atom3D>): String {
    val counts = LinkedHashMap<String, Int>()
    atoms.forEach { atom ->
        val symbol = atom.element.symbol
        counts[symbol] = (counts[symbol] ?: 0) + 1
    }
    val hasCarbon = counts.containsKey("C")
    val symbols = counts.keys.sortedWith(
        compareBy<String>(
            { if (hasCarbon && it == "C") 0 else if (hasCarbon && it == "H") 1 else 2 },
            { it }
        )
    )
    return buildString {
        symbols.forEach { symbol ->
            append(symbol)
            val count = counts[symbol] ?: 0
            if (count > 1) append(count)
        }
    }
}

private fun massOf(atoms: List<Atom3D>): Double = atoms.sumOf { it.element.atomicMass }

private fun molecule(
    name: String,
    atoms: List<Atom3D>,
    bonds: List<Bond3D>,
    description: String
): Molecule {
    return Molecule(name, hillFormula(atoms), massOf(atoms), atoms, bonds, description)
}

private fun createBuiltInMolecules(): List<Molecule> {
    val water = molecule(
        "Water",
        listOf(
            makeAtom("O", 0.0, 0.0, 0.0),
            makeAtom("H", 0.76, 0.59, 0.0),
            makeAtom("H", -0.76, 0.59, 0.0)
        ),
        listOf(Bond3D(0, 1, 1), Bond3D(0, 2, 1)),
        "Water is a polar molecule made of two hydrogen atoms bonded to one oxygen atom."
    )

    val carbonDioxide = molecule(
        "Carbon dioxide",
        listOf(
            makeAtom("C", 0.0, 0.0, 0.0),
            makeAtom("O", 1.16, 0.0, 0.0),
            makeAtom("O", -1.16, 0.0, 0.0)
        ),
        listOf(Bond3D(0, 1, 2), Bond3D(0, 2, 2)),
        "Carbon dioxide is a linear molecule with two carbon–oxygen double bonds."
    )

    val methane = molecule(
        "Methane",
        listOf(
            makeAtom("C", 0.0, 0.0, 0.0),
            makeAtom("H", 0.63, 0.63, 0.63),
            makeAtom("H", -0.63, -0.63, 0.63),
            makeAtom("H", -0.63, 0.63, -0.63),
            makeAtom("H", 0.63, -0.63, -0.63)
        ),
        listOf(
            Bond3D(0, 1, 1), Bond3D(0, 2, 1),
            Bond3D(0, 3, 1), Bond3D(0, 4, 1)
        ),
        "Methane is the simplest alkane. Its four C–H bonds form a tetrahedral arrangement."
    )

    val ethanol = molecule(
        "Ethanol",
        listOf(
            makeAtom("C", 0.878, 0.878, 0.878),
            makeAtom("C", 0.0, 0.0, 0.0),
            makeAtom("O", 0.826, -0.826, -0.826),
            makeAtom("H", -0.629, 0.629, -0.629),
            makeAtom("H", -0.629, -0.629, 0.629),
            makeAtom("H", 0.249, 1.507, 1.507),
            makeAtom("H", 1.507, 0.249, 1.507),
            makeAtom("H", 1.507, 1.507, 0.249),
            makeAtom("H", 1.380, -1.380, -0.272)
        ),
        listOf(
            Bond3D(0, 1, 1), Bond3D(1, 2, 1),
            Bond3D(1, 3, 1), Bond3D(1, 4, 1),
            Bond3D(0, 5, 1), Bond3D(0, 6, 1),
            Bond3D(0, 7, 1), Bond3D(2, 8, 1)
        ),
        "Ethanol is an alcohol containing a hydroxyl (–OH) group."
    )

    val ammonia = molecule(
        "Ammonia",
        listOf(
            makeAtom("N", 0.0, 0.0, 0.0),
            makeAtom("H", 0.94, 0.0, -0.33),
            makeAtom("H", -0.47, 0.81, -0.33),
            makeAtom("H", -0.47, -0.81, -0.33)
        ),
        listOf(Bond3D(0, 1, 1), Bond3D(0, 2, 1), Bond3D(0, 3, 1)),
        "Ammonia has a trigonal-pyramidal shape, with nitrogen at the centre."
    )

    val oxygen = molecule(
        "Oxygen gas",
        listOf(makeAtom("O", -0.60, 0.0, 0.0), makeAtom("O", 0.60, 0.0, 0.0)),
        listOf(Bond3D(0, 1, 2)),
        "An oxygen molecule contains two oxygen atoms joined by a double bond."
    )

    val nitrogen = molecule(
        "Nitrogen gas",
        listOf(makeAtom("N", -0.60, 0.0, 0.0), makeAtom("N", 0.60, 0.0, 0.0)),
        listOf(Bond3D(0, 1, 3)),
        "A nitrogen molecule contains two nitrogen atoms joined by a triple bond."
    )

    val benzeneAtoms = ArrayList<Atom3D>()
    val benzeneBonds = ArrayList<Bond3D>()
    for (index in 0 until 6) {
        val angle = index * PI / 3.0
        benzeneAtoms.add(makeAtom("C", 1.39 * cos(angle), 1.39 * sin(angle), 0.0))
    }
    for (index in 0 until 6) {
        val angle = index * PI / 3.0
        benzeneAtoms.add(makeAtom("H", 2.48 * cos(angle), 2.48 * sin(angle), 0.0))
    }
    for (index in 0 until 6) {
        benzeneBonds.add(Bond3D(index, (index + 1) % 6, if (index % 2 == 0) 2 else 1))
        benzeneBonds.add(Bond3D(index, 6 + index, 1))
    }
    val benzene = molecule(
        "Benzene", benzeneAtoms, benzeneBonds,
        "Benzene is a planar aromatic ring with six carbon atoms and six hydrogen atoms."
    )

    return listOf(water, carbonDioxide, methane, ethanol, ammonia, oxygen, nitrogen, benzene)
}

// -----------------------------------------------------------------------------
// Network helpers: PubChem compound search and RCSB PDB protein search
// -----------------------------------------------------------------------------

private object ChemistryNetwork {
    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun getText(address: String): String {
        val connection = (URL(address).openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 25000
            connection.setRequestProperty("User-Agent", "Molecule3D-Android/1.0")
            connection.setRequestProperty("Accept", "application/json,text/plain,*/*")
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Server returned HTTP $code")
            }
            return text
        } finally {
            connection.disconnect()
        }
    }

    fun searchCompound(query: String): Molecule {
        val encoded = encode(query.trim())
        val address3d = "$PUBCHEM_BASE/compound/name/$encoded/record/JSON?record_type=3d"
        val jsonText = try {
            getText(address3d)
        } catch (_: Exception) {
            val address2d = "$PUBCHEM_BASE/compound/name/$encoded/record/JSON"
            getText(address2d)
        }
        val root = JSONObject(jsonText)
        val compounds = root.optJSONArray("PC_Compounds")
            ?: throw IllegalStateException("No compound record was returned for '$query'.")
        if (compounds.length() == 0) {
            throw IllegalStateException("No compound was found for '$query'.")
        }
        val compound = compounds.getJSONObject(0)
        val atomsObject = compound.getJSONObject("atoms")
        val elements = atomsObject.getJSONArray("element")
        val coordinateData = compound.optJSONArray("coords")
            ?: throw IllegalStateException("PubChem returned no 3D coordinates for this compound.")

        var xValues: JSONArray? = null
        var yValues: JSONArray? = null
        var zValues: JSONArray? = null
        for (coordinateIndex in 0 until coordinateData.length()) {
            val coordinate = coordinateData.optJSONObject(coordinateIndex) ?: continue
            val conformers = coordinate.optJSONArray("conformers") ?: continue
            if (conformers.length() == 0) continue
            val conformer = conformers.optJSONObject(0) ?: continue
            val x = conformer.optJSONArray("x")
            val y = conformer.optJSONArray("y")
            val z = conformer.optJSONArray("z")
            if (x != null && y != null && z != null) {
                xValues = x
                yValues = y
                zValues = z
                break
            }
        }
        if (xValues == null || yValues == null || zValues == null) {
            throw IllegalStateException("A 3D structure is not available for '$query' in PubChem.")
        }

        val atomCount = min(elements.length(), min(xValues.length(), min(yValues.length(), zValues.length())))
        if (atomCount == 0) throw IllegalStateException("The compound has no readable atoms.")
        if (atomCount > 1500) throw IllegalStateException("This molecule is too large for the mobile 3D viewer.")

        val atoms = ArrayList<Atom3D>(atomCount)
        for (index in 0 until atomCount) {
            val atomicNumber = elements.optInt(index, 6)
            atoms.add(
                Atom3D(
                    PeriodicTable.get(atomicNumber),
                    xValues.optDouble(index, 0.0).toFloat(),
                    yValues.optDouble(index, 0.0).toFloat(),
                    zValues.optDouble(index, 0.0).toFloat()
                )
            )
        }

        val bonds = ArrayList<Bond3D>()
        val bondsObject = compound.optJSONObject("bonds")
        if (bondsObject != null) {
            val firstArray = bondsObject.optJSONArray("aid1")
            val secondArray = bondsObject.optJSONArray("aid2")
            val orderArray = bondsObject.optJSONArray("order")
            if (firstArray != null && secondArray != null) {
                val count = min(firstArray.length(), secondArray.length())
                for (index in 0 until count) {
                    val first = firstArray.optInt(index, 0) - 1
                    val second = secondArray.optInt(index, 0) - 1
                    val order = orderArray?.optInt(index, 1) ?: 1
                    if (first in atoms.indices && second in atoms.indices && first != second) {
                        bonds.add(Bond3D(first, second, order.coerceIn(1, 3)))
                    }
                }
            }
        }

        val name = getCompoundProperty(query, "IUPACName") ?: query.trim()
        val formula = getCompoundProperty(query, "MolecularFormula") ?: hillFormula(atoms)
        val massText = getCompoundProperty(query, "MolecularWeight")
        val mass = massText?.toDoubleOrNull() ?: massOf(atoms)
        val safeName = if (name.length > 90) query.trim() else name
        return Molecule(
            safeName,
            formula,
            mass,
            atoms,
            bonds,
            "3D structure retrieved from PubChem. Rotate the model and tap atoms to inspect their element details.",
            "PubChem"
        )
    }

    private fun getCompoundProperty(query: String, property: String): String? {
        return try {
            val encoded = encode(query.trim())
            val address = "$PUBCHEM_BASE/compound/name/$encoded/property/$property/JSON"
            val root = JSONObject(getText(address))
            val properties = root.getJSONObject("PropertyTable").getJSONArray("Properties")
            if (properties.length() == 0) null else properties.getJSONObject(0).optString(property).takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun searchProtein(rawId: String): Molecule {
        val id = rawId.trim().uppercase(Locale.US)
        if (!id.matches(Regex("[A-Z0-9]{4}"))) {
            throw IllegalArgumentException("Enter a four-character PDB ID, for example PDB:1CRN.")
        }
        val pdbText = getText("$RCSB_BASE$id.pdb")
        val atoms = ArrayList<Atom3D>()
        val residues = ArrayList<ResidueInfo>()
        val bonds = ArrayList<Bond3D>()
        val previousByChain = HashMap<String, Int>()
        val previousCoords = HashMap<String, FloatArray>()

        for (line in pdbText.lineSequence()) {
            if (!line.startsWith("ATOM  ") || line.length < 54) continue
            val atomName = line.substring(12, 16).trim()
            if (atomName != "CA") continue
            val alternate = line.getOrNull(16) ?: ' '
            if (alternate != ' ' && alternate != 'A') continue
            val residueName = line.substring(17, 20).trim()
            val chain = line.substring(21, 22).trim().ifEmpty { "A" }
            val residueNumber = line.substring(22, 26).trim().toIntOrNull() ?: continue
            val x = line.substring(30, 38).trim().toFloatOrNull() ?: continue
            val y = line.substring(38, 46).trim().toFloatOrNull() ?: continue
            val z = line.substring(46, 54).trim().toFloatOrNull() ?: continue

            val index = atoms.size
            if (previousByChain.containsKey(chain)) {
                val previousIndex = previousByChain[chain] ?: -1
                val previous = previousCoords[chain]
                if (previous != null && previousIndex >= 0) {
                    val dx = x - previous[0]
                    val dy = y - previous[1]
                    val dz = z - previous[2]
                    if (sqrt(dx * dx + dy * dy + dz * dz) < 4.6f) {
                        bonds.add(Bond3D(previousIndex, index, 1))
                    }
                }
            }
            atoms.add(Atom3D(PeriodicTable.get("C"), x, y, z))
            residues.add(ResidueInfo(residueName, residueNumber, chain))
            previousByChain[chain] = index
            previousCoords[chain] = floatArrayOf(x, y, z)
            if (atoms.size >= 1800) break
        }
        if (atoms.size < 2) {
            throw IllegalStateException("No protein backbone atoms were found for PDB ID $id.")
        }
        val chains = residues.map { it.chain }.distinct().size
        val formula = "Protein backbone (${atoms.size} Cα points)"
        return Molecule(
            "PDB $id",
            formula,
            0.0,
            atoms,
            bonds,
            "Protein backbone view using alpha-carbon (Cα) positions. This is a simplified trace, not an all-atom protein model.",
            "RCSB Protein Data Bank",
            residues,
            true
        ).copy(description = "Protein backbone view with ${atoms.size} alpha-carbon positions across $chains chain(s). This is a simplified trace, not an all-atom protein model.")
    }
}

// -------------------------
