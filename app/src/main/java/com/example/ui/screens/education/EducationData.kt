package com.example.ui.screens.education

data class ChemicalElement(val number: Int, val symbol: String, val name: String, val mass: String, val group: String)
data class FormulaEntry(val subject: String, val title: String, val formula: String, val note: String)

object EducationData {
    val formulas = listOf(
        FormulaEntry("Math", "Quadratic Formula", "x = (-b ± √(b² - 4ac)) / 2a", "Roots of ax² + bx + c = 0"),
        FormulaEntry("Math", "Pythagorean Theorem", "a² + b² = c²", "Right-triangle hypotenuse"),
        FormulaEntry("Math", "Circle Area", "A = πr²", "Circumference: C = 2πr"),
        FormulaEntry("Math", "Sphere Volume", "V = (4/3)πr³", "Surface area: 4πr²"),
        FormulaEntry("Math", "Compound Interest", "A = P(1 + r/n)^(nt)", "Periodic compounding"),
        FormulaEntry("Physics", "Newton's Second Law", "F = ma", "Force = mass × acceleration"),
        FormulaEntry("Physics", "Kinetic Energy", "KE = ½mv²", "Joules (J)"),
        FormulaEntry("Physics", "Gravitational PE", "PE = mgh", "g ≈ 9.81 m/s²"),
        FormulaEntry("Physics", "Ohm's Law", "V = I × R", "Voltage = Current × Resistance"),
        FormulaEntry("Physics", "Mass-Energy", "E = mc²", "c ≈ 3×10⁸ m/s"),
        FormulaEntry("Chemistry", "Ideal Gas Law", "PV = nRT", "R = 8.314 J/(mol·K)"),
        FormulaEntry("Chemistry", "Molarity", "M = n / V", "moles of solute per liter"),
        FormulaEntry("Chemistry", "Density", "ρ = m / V", "Mass per unit volume"),
        FormulaEntry("Constants", "Speed of Light (c)", "299,792,458 m/s", "In vacuum"),
        FormulaEntry("Constants", "Avogadro's Number", "6.022 × 10²³ mol⁻¹", "Entities per mole"),
        FormulaEntry("Constants", "Planck's Constant (h)", "6.626 × 10⁻³⁴ J·s", "Quantum action"),
        FormulaEntry("Constants", "Euler's Number (e)", "2.7182818", "Natural log base")
    )

    val unitReference = listOf(
        "Length: 1 km = 1000 m = 0.6214 mi | 1 in = 2.54 cm | 1 ft = 30.48 cm",
        "Mass: 1 kg = 1000 g = 2.2046 lb | 1 oz = 28.35 g",
        "Volume: 1 L = 1000 mL = 0.2642 gal (US)",
        "Energy: 1 cal = 4.184 J | 1 kWh = 3.6 MJ",
        "Pressure: 1 atm = 101.325 kPa = 760 mmHg = 14.696 psi",
        "Power: 1 hp ≈ 745.7 W",
        "Data: 1 KB = 1000 B | 1 KiB = 1024 B | 1 MB = 1000 KB"
    )

    val elements = listOf(
        ChemicalElement(1, "H", "Hydrogen", "1.008", "Nonmetal"),
        ChemicalElement(2, "He", "Helium", "4.003", "Noble Gas"),
        ChemicalElement(3, "Li", "Lithium", "6.94", "Alkali Metal"),
        ChemicalElement(4, "Be", "Beryllium", "9.012", "Alkaline Earth"),
        ChemicalElement(5, "B", "Boron", "10.81", "Metalloid"),
        ChemicalElement(6, "C", "Carbon", "12.01", "Nonmetal"),
        ChemicalElement(7, "N", "Nitrogen", "14.01", "Nonmetal"),
        ChemicalElement(8, "O", "Oxygen", "16.00", "Nonmetal"),
        ChemicalElement(9, "F", "Fluorine", "19.00", "Halogen"),
        ChemicalElement(10, "Ne", "Neon", "20.18", "Noble Gas"),
        ChemicalElement(11, "Na", "Sodium", "22.99", "Alkali Metal"),
        ChemicalElement(12, "Mg", "Magnesium", "24.31", "Alkaline Earth"),
        ChemicalElement(13, "Al", "Aluminium", "26.98", "Post-Transition"),
        ChemicalElement(14, "Si", "Silicon", "28.09", "Metalloid"),
        ChemicalElement(15, "P", "Phosphorus", "30.97", "Nonmetal"),
        ChemicalElement(16, "S", "Sulfur", "32.06", "Nonmetal"),
        ChemicalElement(17, "Cl", "Chlorine", "35.45", "Halogen"),
        ChemicalElement(18, "Ar", "Argon", "39.95", "Noble Gas"),
        ChemicalElement(19, "K", "Potassium", "39.10", "Alkali Metal"),
        ChemicalElement(20, "Ca", "Calcium", "40.08", "Alkaline Earth"),
        ChemicalElement(21, "Sc", "Scandium", "44.96", "Transition Metal"),
        ChemicalElement(22, "Ti", "Titanium", "47.87", "Transition Metal"),
        ChemicalElement(23, "V", "Vanadium", "50.94", "Transition Metal"),
        ChemicalElement(24, "Cr", "Chromium", "52.00", "Transition Metal"),
        ChemicalElement(25, "Mn", "Manganese", "54.94", "Transition Metal"),
        ChemicalElement(26, "Fe", "Iron", "55.85", "Transition Metal"),
        ChemicalElement(27, "Co", "Cobalt", "58.93", "Transition Metal"),
        ChemicalElement(28, "Ni", "Nickel", "58.69", "Transition Metal"),
        ChemicalElement(29, "Cu", "Copper", "63.55", "Transition Metal"),
        ChemicalElement(30, "Zn", "Zinc", "65.38", "Transition Metal"),
        ChemicalElement(31, "Ga", "Gallium", "69.72", "Post-Transition"),
        ChemicalElement(32, "Ge", "Germanium", "72.63", "Metalloid"),
        ChemicalElement(33, "As", "Arsenic", "74.92", "Metalloid"),
        ChemicalElement(34, "Se", "Selenium", "78.97", "Nonmetal"),
        ChemicalElement(35, "Br", "Bromine", "79.90", "Halogen"),
        ChemicalElement(36, "Kr", "Krypton", "83.80", "Noble Gas"),
        ChemicalElement(37, "Rb", "Rubidium", "85.47", "Alkali Metal"),
        ChemicalElement(38, "Sr", "Strontium", "87.62", "Alkaline Earth"),
        ChemicalElement(47, "Ag", "Silver", "107.87", "Transition Metal"),
        ChemicalElement(50, "Sn", "Tin", "118.71", "Post-Transition"),
        ChemicalElement(53, "I", "Iodine", "126.90", "Halogen"),
        ChemicalElement(54, "Xe", "Xenon", "131.29", "Noble Gas"),
        ChemicalElement(56, "Ba", "Barium", "137.33", "Alkaline Earth"),
        ChemicalElement(74, "W", "Tungsten", "183.84", "Transition Metal"),
        ChemicalElement(78, "Pt", "Platinum", "195.08", "Transition Metal"),
        ChemicalElement(79, "Au", "Gold", "196.97", "Transition Metal"),
        ChemicalElement(80, "Hg", "Mercury", "200.59", "Transition Metal"),
        ChemicalElement(82, "Pb", "Lead", "207.2", "Post-Transition"),
        ChemicalElement(86, "Rn", "Radon", "222", "Noble Gas"),
        ChemicalElement(88, "Ra", "Radium", "226", "Alkaline Earth"),
        ChemicalElement(92, "U", "Uranium", "238.03", "Actinide"),
        ChemicalElement(94, "Pu", "Plutonium", "244", "Actinide"),
        ChemicalElement(118, "Og", "Oganesson", "294", "Noble Gas")
    )
}
