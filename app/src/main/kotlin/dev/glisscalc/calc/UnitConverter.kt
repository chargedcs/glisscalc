package dev.glisscalc.calc

data class UnitDef(
    val id: String,
    val name: String,
    val symbol: String,
    val toBase: (Double) -> Double,
    val fromBase: (Double) -> Double,
) {
    constructor(id: String, name: String, symbol: String, factorToBase: Double) : this(
        id = id,
        name = name,
        symbol = symbol,
        toBase = { it * factorToBase },
        fromBase = { it / factorToBase },
    )
}

data class UnitCategory(
    val id: String,
    val name: String,
    val defaultFromId: String,
    val defaultToId: String,
    val units: List<UnitDef>,
)

data class UnitSearchMatch(
    val category: UnitCategory,
    val unit: UnitDef,
)

data class TipSplitResult(
    val tipAmount: Double,
    val totalAmount: Double,
    val perPersonTotal: Double,
    val perPersonTip: Double,
)

object UnitConverter {
    val categories: List<UnitCategory> = listOf(
        UnitCategory(
            id = "length", name = "Length", defaultFromId = "km", defaultToId = "mi",
            units = listOf(
                UnitDef("mm", "Millimetre", "mm", 0.001),
                UnitDef("cm", "Centimetre", "cm", 0.01),
                UnitDef("m", "Metre", "m", 1.0),
                UnitDef("km", "Kilometre", "km", 1000.0),
                UnitDef("in", "Inch", "in", 0.0254),
                UnitDef("ft", "Foot", "ft", 0.3048),
                UnitDef("yd", "Yard", "yd", 0.9144),
                UnitDef("mi", "Mile", "mi", 1609.344),
                UnitDef("nmi", "Nautical mile", "nmi", 1852.0),
            ),
        ),
        UnitCategory(
            id = "mass", name = "Mass", defaultFromId = "kg", defaultToId = "lb",
            units = listOf(
                UnitDef("mg", "Milligram", "mg", 1e-6),
                UnitDef("g", "Gram", "g", 0.001),
                UnitDef("kg", "Kilogram", "kg", 1.0),
                UnitDef("t", "Metric tonne", "t", 1000.0),
                UnitDef("oz", "Ounce", "oz", 0.028349523125),
                UnitDef("lb", "Pound", "lb", 0.45359237),
                UnitDef("st", "Stone", "st", 6.35029318),
            ),
        ),
        UnitCategory(
            id = "temperature", name = "Temperature", defaultFromId = "c", defaultToId = "f",
            units = listOf(
                UnitDef("c", "Celsius", "°C", { it }, { it }),
                UnitDef("f", "Fahrenheit", "°F", { (it - 32.0) * 5.0 / 9.0 }, { it * 9.0 / 5.0 + 32.0 }),
                UnitDef("k", "Kelvin", "K", { it - 273.15 }, { it + 273.15 }),
                UnitDef("r", "Rankine", "°R", { (it - 491.67) * 5.0 / 9.0 }, { (it + 273.15) * 9.0 / 5.0 }),
            ),
        ),
        UnitCategory(
            id = "area", name = "Area", defaultFromId = "m2", defaultToId = "ft2",
            units = listOf(
                UnitDef("cm2", "Square centimetre", "cm²", 1e-4),
                UnitDef("m2", "Square metre", "m²", 1.0),
                UnitDef("km2", "Square kilometre", "km²", 1e6),
                UnitDef("ha", "Hectare", "ha", 10_000.0),
                UnitDef("ac", "Acre", "ac", 4046.8564224),
                UnitDef("ft2", "Square foot", "ft²", 0.09290304),
                UnitDef("in2", "Square inch", "in²", 0.00064516),
                UnitDef("mi2", "Square mile", "mi²", 2_589_988.110336),
            ),
        ),
        UnitCategory(
            id = "volume", name = "Volume", defaultFromId = "l", defaultToId = "gal",
            units = listOf(
                UnitDef("ml", "Millilitre", "mL", 0.001),
                UnitDef("l", "Litre", "L", 1.0),
                UnitDef("m3", "Cubic metre", "m³", 1000.0),
                UnitDef("tsp", "Teaspoon (US)", "tsp", 0.00492892159375),
                UnitDef("tbsp", "Tablespoon (US)", "tbsp", 0.01478676478125),
                UnitDef("cup", "Cup (metric)", "cup", 0.25),
                UnitDef("floz", "Fluid ounce (US)", "fl oz", 0.0295735295625),
                UnitDef("pt", "Pint (US)", "pt", 0.473176473),
                UnitDef("gal", "Gallon (US)", "gal", 3.785411784),
            ),
        ),
        UnitCategory(
            id = "speed", name = "Speed", defaultFromId = "kmh", defaultToId = "mph",
            units = listOf(
                UnitDef("ms", "Metres per second", "m/s", 1.0),
                UnitDef("kmh", "Kilometres per hour", "km/h", 1.0 / 3.6),
                UnitDef("mph", "Miles per hour", "mph", 0.44704),
                UnitDef("kn", "Knot", "kn", 1852.0 / 3600.0),
                UnitDef("mach", "Mach (std)", "Ma", 340.29),
            ),
        ),
        UnitCategory(
            id = "time", name = "Time", defaultFromId = "h", defaultToId = "min",
            units = listOf(
                UnitDef("ms", "Millisecond", "ms", 0.001),
                UnitDef("s", "Second", "s", 1.0),
                UnitDef("min", "Minute", "min", 60.0),
                UnitDef("h", "Hour", "h", 3600.0),
                UnitDef("d", "Day", "d", 86_400.0),
                UnitDef("wk", "Week", "wk", 604_800.0),
                UnitDef("yr", "Year (365 d)", "yr", 31_536_000.0),
            ),
        ),
        UnitCategory(
            id = "data", name = "Data", defaultFromId = "gb", defaultToId = "gib",
            units = listOf(
                UnitDef("b", "Bit", "b", 0.125),
                UnitDef("B", "Byte", "B", 1.0),
                UnitDef("kb", "Kilobyte (10³)", "KB", 1_000.0),
                UnitDef("kib", "Kibibyte (2¹⁰)", "KiB", 1_024.0),
                UnitDef("mb", "Megabyte (10⁶)", "MB", 1_000_000.0),
                UnitDef("mib", "Mebibyte (2²⁰)", "MiB", 1_048_576.0),
                UnitDef("gb", "Gigabyte (10⁹)", "GB", 1_000_000_000.0),
                UnitDef("gib", "Gibibyte (2³⁰)", "GiB", 1_073_741_824.0),
                UnitDef("tb", "Terabyte (10¹²)", "TB", 1_000_000_000_000.0),
                UnitDef("tib", "Tebibyte (2⁴⁰)", "TiB", 1_099_511_627_776.0),
            ),
        ),
        UnitCategory(
            id = "pressure", name = "Pressure", defaultFromId = "kpa", defaultToId = "psi",
            units = listOf(
                UnitDef("pa", "Pascal", "Pa", 1.0),
                UnitDef("kpa", "Kilopascal", "kPa", 1_000.0),
                UnitDef("bar", "Bar", "bar", 100_000.0),
                UnitDef("atm", "Atmosphere", "atm", 101_325.0),
                UnitDef("psi", "PSI", "psi", 6_894.757293168),
                UnitDef("mmhg", "mmHg", "mmHg", 133.322387415),
            ),
        ),
        UnitCategory(
            id = "energy", name = "Energy", defaultFromId = "kcal", defaultToId = "kj",
            units = listOf(
                UnitDef("j", "Joule", "J", 1.0),
                UnitDef("kj", "Kilojoule", "kJ", 1_000.0),
                UnitDef("cal", "Calorie", "cal", 4.184),
                UnitDef("kcal", "Kilocalorie", "kcal", 4_184.0),
                UnitDef("wh", "Watt-hour", "Wh", 3_600.0),
                UnitDef("kwh", "Kilowatt-hour", "kWh", 3_600_000.0),
                UnitDef("btu", "BTU (IT)", "BTU", 1_055.05585262),
            ),
        ),
        UnitCategory(
            id = "power", name = "Power", defaultFromId = "kw", defaultToId = "hp",
            units = listOf(
                UnitDef("w", "Watt", "W", 1.0),
                UnitDef("kw", "Kilowatt", "kW", 1_000.0),
                UnitDef("mw", "Megawatt", "MW", 1_000_000.0),
                UnitDef("hp", "Horsepower (mech)", "hp", 745.6998715822702),
                UnitDef("btuh", "BTU/hour", "BTU/h", 0.2930710701722222),
            ),
        ),
        UnitCategory(
            id = "angle", name = "Angle", defaultFromId = "deg", defaultToId = "rad",
            units = listOf(
                UnitDef("deg", "Degree", "°", 1.0),
                UnitDef("rad", "Radian", "rad", 180.0 / Math.PI),
                UnitDef("grad", "Gradian", "grad", 0.9),
                UnitDef("turn", "Turn", "rev", 360.0),
                UnitDef("arcmin", "Arcminute", "′", 1.0 / 60.0),
                UnitDef("arcsec", "Arcsecond", "″", 1.0 / 3600.0),
            ),
        ),
    )

    fun categoryById(id: String): UnitCategory = categories.firstOrNull { it.id == id } ?: categories.first()

    fun convert(value: Double, from: UnitDef, to: UnitDef): Double = to.fromBase(from.toBase(value))

    fun convertAll(value: Double, from: UnitDef, category: UnitCategory): List<Pair<UnitDef, Double>> {
        val base = from.toBase(value)
        return category.units.map { unit -> unit to unit.fromBase(base) }
    }

    fun searchUnits(query: String): List<UnitSearchMatch> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val results = mutableListOf<UnitSearchMatch>()
        for (cat in categories) {
            val catMatches = cat.name.lowercase().contains(q)
            for (unit in cat.units) {
                if (catMatches || unit.name.lowercase().contains(q) || unit.symbol.lowercase().contains(q)) {
                    results.add(UnitSearchMatch(cat, unit))
                }
            }
        }
        return results.take(20)
    }

    fun calculateTipSplit(bill: Double, tipPercent: Double, people: Int): TipSplitResult {
        val safeBill = bill.coerceAtLeast(0.0)
        val safeTip = tipPercent.coerceAtLeast(0.0)
        val safePeople = people.coerceAtLeast(1)
        val tipAmount = safeBill * safeTip / 100.0
        val totalAmount = safeBill + tipAmount
        return TipSplitResult(
            tipAmount = tipAmount,
            totalAmount = totalAmount,
            perPersonTotal = totalAmount / safePeople,
            perPersonTip = tipAmount / safePeople,
        )
    }
}
