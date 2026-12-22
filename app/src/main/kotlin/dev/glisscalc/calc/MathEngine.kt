package dev.glisscalc.calc

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.cosh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

enum class AngleUnit(val shortLabel: String, val label: String) {
    Deg("DEG", "Degrees"),
    Rad("RAD", "Radians"),
    Grad("GRAD", "Gradians"),
}

sealed class EvalResult {
    data class Value(val decimal: BigDecimal, val doubleVal: Double) : EvalResult()
    data class Error(val message: String) : EvalResult()
}

data class MathConstant(
    val symbol: String,
    val name: String,
    val valueText: String,
    val insertText: String,
    val description: String,
)

object MathConstants {
    val all: List<MathConstant> = listOf(
        MathConstant("π", "Pi", "3.14159265358979", "π", "Ratio of circumference to diameter"),
        MathConstant("e", "Euler’s number", "2.71828182845905", "e", "Base of the natural logarithm"),
        MathConstant("φ", "Golden ratio", "1.61803398874989", "φ", "(1 + √5) / 2"),
        MathConstant("√2", "Pythagoras’ constant", "1.41421356237310", "√(2)", "Principal square root of 2"),
        MathConstant("c", "Speed of light", "299 792 458 m/s", "299792458", "Exact speed of light in vacuum"),
        MathConstant("G", "Gravitational constant", "6.67430×10⁻¹¹", "6.67430E-11", "Newtonian constant (m³·kg⁻¹·s⁻²)"),
        MathConstant("h", "Planck constant", "6.62607015×10⁻³⁴", "6.62607015E-34", "Exact quantum of action (J·s)"),
        MathConstant("Nₐ", "Avogadro constant", "6.02214076×10²³", "6.02214076E23", "Entities per mole (mol⁻¹)"),
        MathConstant("k_B", "Boltzmann constant", "1.380649×10⁻²³", "1.380649E-23", "Exact thermal energy constant (J/K)"),
        MathConstant("g₀", "Standard gravity", "9.80665 m/s²", "9.80665", "Standard acceleration of gravity"),
    )
}

object MathEngine {
    private val MC = MathContext(34, RoundingMode.HALF_UP)
    private val GOLDEN_RATIO = BigDecimal("1.618033988749894848204586834365638")
    private val BIG_PI = BigDecimal("3.141592653589793238462643383279503")
    private val BIG_E = BigDecimal("2.718281828459045235360287471352662")
    private val ZERO = BigDecimal.ZERO
    private val ONE = BigDecimal.ONE
    private val HUNDRED = BigDecimal(100)

    private val SUPERSCRIPTS = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '-' to '⁻', '+' to '⁺',
    )

    private enum class TokenType {
        Number, Ident, Plus, Minus, Mul, Div, Pow, Percent, Bang, LParen, RParen, Comma,
    }

    private data class Token(val type: TokenType, val text: String)

    private data class Num(val dec: BigDecimal?, val dbl: Double) {
        val asDouble: Double get() = dbl
        fun toDecimalOrNull(): BigDecimal? {
            if (dec != null) return dec
            if (!dbl.isFinite()) return null
            return runCatching { BigDecimal.valueOf(dbl).round(MC) }.getOrNull()
        }

        companion object {
            fun exact(d: BigDecimal): Num = Num(d, d.toDouble())
            fun approx(v: Double): Num = Num(null, v)
        }
    }

    fun evaluate(
        expression: String,
        angleUnit: AngleUnit = AngleUnit.Deg,
        ans: BigDecimal = ZERO,
        x: Double? = null,
        autoCloseParens: Boolean = false,
    ): EvalResult {
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) return EvalResult.Value(ZERO, 0.0)

        var normalized = normalize(trimmed)
        if (autoCloseParens) {
            val openCount = normalized.count { it == '(' }
            val closeCount = normalized.count { it == ')' }
            if (openCount > closeCount) {
                normalized += ")".repeat(openCount - closeCount)
            }
        }

        val tokens = try {
            tokenize(normalized)
        } catch (e: IllegalArgumentException) {
            return EvalResult.Error(e.message ?: "Syntax error")
        }
        if (tokens.isEmpty()) return EvalResult.Value(ZERO, 0.0)

        val inserted = insertImplicitMultiplication(tokens)
        val parser = Parser(inserted, angleUnit, ans, x)
        return try {
            val result = parser.parseExpression()
            if (!parser.isAtEnd) {
                EvalResult.Error("Syntax error")
            } else {
                val dbl = result.asDouble
                if (dbl.isNaN()) return EvalResult.Error("Undefined")
                if (dbl.isInfinite()) return EvalResult.Error("Overflow")
                val dec = result.toDecimalOrNull()?.let { snapZero(it) } ?: return EvalResult.Error("Undefined")
                EvalResult.Value(dec, if (abs(dbl) < 1e-15) 0.0 else dbl)
            }
        } catch (e: ArithmeticException) {
            EvalResult.Error(e.message ?: "Math error")
        } catch (e: IllegalArgumentException) {
            EvalResult.Error(e.message ?: "Syntax error")
        }
    }

    fun evaluateDouble(
        expression: String,
        x: Double,
        angleUnit: AngleUnit = AngleUnit.Rad,
    ): Double {
        return when (val r = evaluate(expression, angleUnit = angleUnit, x = x, autoCloseParens = true)) {
            is EvalResult.Value -> r.doubleVal
            is EvalResult.Error -> Double.NaN
        }
    }

    fun formatNumber(
        value: BigDecimal,
        precision: Int = 0,
        grouping: Boolean = true,
    ): String {
        val cleaned = snapZero(value)
        if (cleaned.compareTo(ZERO) == 0) return "0"

        val sigFigs = if (precision <= 0) 12 else precision.coerceIn(4, 18)
        val rounded = cleaned.round(MathContext(sigFigs, RoundingMode.HALF_UP)).stripTrailingZeros()
        val absVal = rounded.abs()
        val useSci = absVal >= BigDecimal("1E12") || (absVal > ZERO && absVal < BigDecimal("1E-6"))

        return if (useSci) {
            val exponent = rounded.precision() - rounded.scale() - 1
            val mantissa = rounded.movePointLeft(exponent).stripTrailingZeros().toPlainString()
            val sup = exponent.toString().map { SUPERSCRIPTS[it] ?: it }.joinToString("")
            "${mantissa}×10$sup"
        } else {
            val plain = rounded.toPlainString()
            if (!grouping) plain else addGrouping(plain)
        }
    }

    fun formatDouble(value: Double, precision: Int = 0, grouping: Boolean = true): String {
        if (!value.isFinite()) return if (value.isNaN()) "Undefined" else "Overflow"
        val dec = runCatching { BigDecimal.valueOf(value) }.getOrNull() ?: return value.toString()
        return formatNumber(dec, precision, grouping)
    }

    fun toFraction(value: BigDecimal, maxDenominator: Long = 10_000L): String? {
        val d = value.toDouble()
        if (!d.isFinite() || abs(d) > 1e7) return null
        val sign = if (d < 0) -1 else 1
        val x0 = abs(d)
        if (abs(x0 - x0.roundToLong()) < 1e-10) return null

        var h0 = 0L
        var h1 = 1L
        var k0 = 1L
        var k1 = 0L
        var x = x0
        for (iter in 0 until 24) {
            val a = floor(x).toLong()
            val h2 = a * h1 + h0
            val k2 = a * k1 + k0
            if (k2 > maxDenominator || k2 <= 0L) break
            h0 = h1
            h1 = h2
            k0 = k1
            k1 = k2
            val frac = h1.toDouble() / k1.toDouble()
            if (abs(frac - x0) < 1e-9) {
                return if (k1 == 1L) null else "${sign * h1}/$k1"
            }
            val rem = x - a
            if (rem < 1e-12) break
            x = 1.0 / rem
        }
        return null
    }

    private fun snapZero(v: BigDecimal): BigDecimal {
        return if (v.abs() < BigDecimal("1E-28")) ZERO else v.stripTrailingZeros()
    }

    private fun addGrouping(plain: String): String {
        val negative = plain.startsWith('-')
        val body = if (negative) plain.substring(1) else plain
        val dot = body.indexOf('.')
        val intPart = if (dot >= 0) body.substring(0, dot) else body
        val fracPart = if (dot >= 0) body.substring(dot) else ""
        if (intPart.length <= 3) return plain
        val sb = StringBuilder()
        if (negative) sb.append('-')
        for (i in intPart.indices) {
            if (i > 0 && (intPart.length - i) % 3 == 0) sb.append(',')
            sb.append(intPart[i])
        }
        sb.append(fracPart)
        return sb.toString()
    }

    private fun normalize(raw: String): String = raw
        .replace(",", "")
        .replace("−", "-")
        .replace("–", "-")
        .replace("×", "*")
        .replace("·", "*")
        .replace("÷", "/")
        .replace("√", "sqrt")
        .replace("∛", "cbrt")
        .replace("π", "pi")
        .replace("φ", "phi")
        .replace("²", "^2")
        .replace("³", "^3")

    private fun tokenize(input: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || c == '.' -> {
                    val start = i
                    var seenDot = (c == '.')
                    i++
                    while (i < input.length && (input[i].isDigit() || (input[i] == '.' && !seenDot))) {
                        if (input[i] == '.') seenDot = true
                        i++
                    }
                    // Support scientific notation like 1.5E-3 (but not 2e or 2exp)
                    if (i < input.length && (input[i] == 'E' || (input[i] == 'e' && i + 1 < input.length && (input[i + 1].isDigit() || input[i + 1] == '+' || input[i + 1] == '-')))) {
                        val eIdx = i
                        var j = i + 1
                        if (j < input.length && (input[j] == '+' || input[j] == '-')) j++
                        if (j < input.length && input[j].isDigit()) {
                            while (j < input.length && input[j].isDigit()) j++
                            i = j
                        } else {
                            i = eIdx
                        }
                    }
                    tokens.add(Token(TokenType.Number, input.substring(start, i)))
                }
                c.isLetter() || c == '_' -> {
                    val start = i
                    while (i < input.length && (input[i].isLetterOrDigit() || input[i] == '_')) i++
                    val word = input.substring(start, i)
                    val lower = word.lowercase()
                    val matchedKw = KEYWORDS.firstOrNull { kw -> lower.startsWith(kw) && lower.length > kw.length && lower.substring(kw.length).all { it.isDigit() } }
                    if (matchedKw != null) {
                        tokens.add(Token(TokenType.Ident, word.substring(0, matchedKw.length)))
                        tokens.add(Token(TokenType.Number, word.substring(matchedKw.length)))
                    } else {
                        tokens.add(Token(TokenType.Ident, word))
                    }
                }
                c == '+' -> { tokens.add(Token(TokenType.Plus, "+")); i++ }
                c == '-' -> { tokens.add(Token(TokenType.Minus, "-")); i++ }
                c == '*' -> { tokens.add(Token(TokenType.Mul, "*")); i++ }
                c == '/' -> { tokens.add(Token(TokenType.Div, "/")); i++ }
                c == '^' -> { tokens.add(Token(TokenType.Pow, "^")); i++ }
                c == '%' -> { tokens.add(Token(TokenType.Percent, "%")); i++ }
                c == '!' -> { tokens.add(Token(TokenType.Bang, "!")); i++ }
                c == '(' -> { tokens.add(Token(TokenType.LParen, "(")); i++ }
                c == ')' -> { tokens.add(Token(TokenType.RParen, ")")); i++ }
                else -> throw IllegalArgumentException("Unexpected character: $c")
            }
        }
        return tokens
    }

    private val FUNCTIONS = setOf(
        "sin", "cos", "tan", "asin", "acos", "atan",
        "sinh", "cosh", "tanh", "ln", "log", "log2",
        "sqrt", "cbrt", "abs", "exp", "floor", "ceil",
    )

    private val KEYWORDS = setOf("mod", "ncr", "npr")

    private fun isValueEnd(t: Token): Boolean = when (t.type) {
        TokenType.Number, TokenType.RParen, TokenType.Percent, TokenType.Bang -> true
        TokenType.Ident -> {
            val lower = t.text.lowercase()
            lower !in FUNCTIONS && lower !in KEYWORDS
        }
        else -> false
    }

    private fun isValueStart(t: Token): Boolean = when (t.type) {
        TokenType.Number, TokenType.LParen -> true
        TokenType.Ident -> t.text.lowercase() !in KEYWORDS
        else -> false
    }

    private fun insertImplicitMultiplication(tokens: List<Token>): List<Token> {
        val out = ArrayList<Token>(tokens.size + 4)
        for (i in tokens.indices) {
            val curr = tokens[i]
            if (i > 0) {
                val prev = tokens[i - 1]
                if (isValueEnd(prev) && isValueStart(curr)) {
                    out.add(Token(TokenType.Mul, "*"))
                }
            }
            out.add(curr)
        }
        return out
    }

    private class Parser(
        private val tokens: List<Token>,
        private val angleUnit: AngleUnit,
        private val ans: BigDecimal,
        private val xVar: Double?,
    ) {
        private var pos = 0
        val isAtEnd: Boolean get() = pos >= tokens.size

        private fun peek(): Token? = tokens.getOrNull(pos)
        private fun advance(): Token = tokens[pos++]

        private fun toRad(v: Double): Double = when (angleUnit) {
            AngleUnit.Deg -> v * PI / 180.0
            AngleUnit.Rad -> v
            AngleUnit.Grad -> v * PI / 200.0
        }

        private fun fromRad(v: Double): Double = when (angleUnit) {
            AngleUnit.Deg -> v * 180.0 / PI
            AngleUnit.Rad -> v
            AngleUnit.Grad -> v * 200.0 / PI
        }

        fun parseExpression(): Num {
            var left = parseTerm()
            while (peek()?.type == TokenType.Plus || peek()?.type == TokenType.Minus) {
                val op = advance().type
                val rightStart = pos
                val right = parseTerm()
                // Contextual percentage: 200 + 15% => 200 + (200 * 0.15)
                val isStandalonePercent = isTrailingPercent(rightStart, pos)
                val effectiveRight = if (isStandalonePercent) {
                    mul(left, right)
                } else {
                    right
                }
                left = if (op == TokenType.Plus) add(left, effectiveRight) else sub(left, effectiveRight)
            }
            return left
        }

        private fun isTrailingPercent(start: Int, end: Int): Boolean {
            return end == start + 2 &&
                tokens[start].type == TokenType.Number &&
                tokens[start + 1].type == TokenType.Percent
        }

        private fun parseTerm(): Num {
            var left = parseUnary()
            while (true) {
                val t = peek() ?: break
                when {
                    t.type == TokenType.Mul -> {
                        advance()
                        left = mul(left, parseUnary())
                    }
                    t.type == TokenType.Div -> {
                        advance()
                        left = div(left, parseUnary())
                    }
                    t.type == TokenType.Ident && t.text.lowercase() == "mod" -> {
                        advance()
                        val right = parseUnary()
                        val r = right.asDouble
                        if (r == 0.0) throw ArithmeticException("Divide by zero")
                        left = Num.approx(left.asDouble % r)
                    }
                    t.type == TokenType.Ident && t.text.lowercase() == "ncr" -> {
                        advance()
                        val right = parseUnary()
                        left = combination(left.asDouble, right.asDouble)
                    }
                    t.type == TokenType.Ident && t.text.lowercase() == "npr" -> {
                        advance()
                        val right = parseUnary()
                        left = permutation(left.asDouble, right.asDouble)
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseUnary(): Num {
            val t = peek()
            return when (t?.type) {
                TokenType.Plus -> {
                    advance()
                    parseUnary()
                }
                TokenType.Minus -> {
                    advance()
                    negate(parseUnary())
                }
                else -> parsePower()
            }
        }

        private fun parsePower(): Num {
            val base = parsePostfix()
            return if (peek()?.type == TokenType.Pow) {
                advance()
                val expVal = parseUnary()
                pow(base, expVal)
            } else {
                base
            }
        }

        private fun parsePostfix(): Num {
            var value = parsePrimary()
            while (true) {
                when (peek()?.type) {
                    TokenType.Percent -> {
                        advance()
                        value = div(value, Num.exact(HUNDRED))
                    }
                    TokenType.Bang -> {
                        advance()
                        value = factorial(value)
                    }
                    else -> break
                }
            }
            return value
        }

        private fun parsePrimary(): Num {
            val t = peek() ?: throw IllegalArgumentException("Incomplete expression")
            return when (t.type) {
                TokenType.Number -> {
                    advance()
                    val dec = runCatching { BigDecimal(t.text, MC) }.getOrNull()
                        ?: throw IllegalArgumentException("Invalid number")
                    Num.exact(dec)
                }
                TokenType.LParen -> {
                    advance()
                    val inner = parseExpression()
                    if (peek()?.type != TokenType.RParen) throw IllegalArgumentException("Unmatched (")
                    advance()
                    inner
                }
                TokenType.Ident -> {
                    advance()
                    val lower = t.text.lowercase()
                    when (lower) {
                        "pi" -> Num.exact(BIG_PI)
                        "e" -> Num.exact(BIG_E)
                        "phi" -> Num.exact(GOLDEN_RATIO)
                        "ans" -> Num.exact(ans)
                        "x" -> {
                            val xv = xVar ?: throw IllegalArgumentException("Variable x only available in Graph")
                            Num.approx(xv)
                        }
                        in FUNCTIONS -> {
                            val arg = if (peek()?.type == TokenType.LParen) {
                                advance()
                                val inner = parseExpression()
                                if (peek()?.type != TokenType.RParen) throw IllegalArgumentException("Unmatched (")
                                advance()
                                inner
                            } else {
                                parseUnary()
                            }
                            applyFunction(lower, arg.asDouble)
                        }
                        else -> throw IllegalArgumentException("Unknown symbol: ${t.text}")
                    }
                }
                else -> throw IllegalArgumentException("Syntax error")
            }
        }

        private fun applyFunction(name: String, v: Double): Num {
            val res = when (name) {
                "sin" -> {
                    val r = toRad(v)
                    val s = sin(r)
                    if (abs(s) < 1e-15) 0.0 else s
                }
                "cos" -> {
                    val r = toRad(v)
                    val c = cos(r)
                    if (abs(c) < 1e-15) 0.0 else c
                }
                "tan" -> {
                    val r = toRad(v)
                    val c = cos(r)
                    if (abs(c) < 1e-14) throw ArithmeticException("Undefined")
                    val t = tan(r)
                    if (abs(t) < 1e-15) 0.0 else t
                }
                "asin" -> {
                    if (v < -1.0 || v > 1.0) throw ArithmeticException("Domain error")
                    fromRad(asin(v))
                }
                "acos" -> {
                    if (v < -1.0 || v > 1.0) throw ArithmeticException("Domain error")
                    fromRad(acos(v))
                }
                "atan" -> fromRad(atan(v))
                "sinh" -> sinh(v)
                "cosh" -> cosh(v)
                "tanh" -> tanh(v)
                "ln" -> {
                    if (v <= 0.0) throw ArithmeticException("Domain error")
                    ln(v)
                }
                "log" -> {
                    if (v <= 0.0) throw ArithmeticException("Domain error")
                    log10(v)
                }
                "log2" -> {
                    if (v <= 0.0) throw ArithmeticException("Domain error")
                    log2(v)
                }
                "sqrt" -> {
                    if (v < 0.0) throw ArithmeticException("Domain error")
                    sqrt(v)
                }
                "cbrt" -> cbrt(v)
                "abs" -> abs(v)
                "exp" -> exp(v)
                "floor" -> floor(v)
                "ceil" -> ceil(v)
                else -> throw IllegalArgumentException("Unknown function: $name")
            }
            return Num.approx(res)
        }

        private fun add(a: Num, b: Num): Num {
            if (a.dec != null && b.dec != null) {
                return Num.exact(a.dec.add(b.dec, MC))
            }
            return Num.approx(a.asDouble + b.asDouble)
        }

        private fun sub(a: Num, b: Num): Num {
            if (a.dec != null && b.dec != null) {
                return Num.exact(a.dec.subtract(b.dec, MC))
            }
            return Num.approx(a.asDouble - b.asDouble)
        }

        private fun mul(a: Num, b: Num): Num {
            if (a.dec != null && b.dec != null) {
                return Num.exact(a.dec.multiply(b.dec, MC))
            }
            return Num.approx(a.asDouble * b.asDouble)
        }

        private fun div(a: Num, b: Num): Num {
            if (b.asDouble == 0.0 && (b.dec == null || b.dec.compareTo(ZERO) == 0)) {
                throw ArithmeticException("Divide by zero")
            }
            if (a.dec != null && b.dec != null) {
                return Num.exact(a.dec.divide(b.dec, MC))
            }
            return Num.approx(a.asDouble / b.asDouble)
        }

        private fun negate(a: Num): Num {
            return if (a.dec != null) Num.exact(a.dec.negate()) else Num.approx(-a.asDouble)
        }

        private fun pow(base: Num, expVal: Num): Num {
            val eDec = expVal.dec
            if (base.dec != null && eDec != null) {
                val stripped = eDec.stripTrailingZeros()
                if (stripped.scale() <= 0) {
                    val intExp = runCatching { stripped.intValueExact() }.getOrNull()
                    if (intExp != null && intExp in -1000..1000) {
                        return if (intExp == 0 && base.dec.compareTo(ZERO) == 0) {
                            Num.exact(ONE)
                        } else {
                            val r = runCatching { base.dec.pow(intExp, MC) }.getOrNull()
                            if (r != null) return Num.exact(r)
                            Num.approx(base.asDouble.pow(expVal.asDouble))
                        }
                    }
                }
            }
            val b = base.asDouble
            val e = expVal.asDouble
            if (b < 0.0 && e != floor(e)) throw ArithmeticException("Domain error")
            return Num.approx(b.pow(e))
        }

        private fun factorial(v: Num): Num {
            val d = v.asDouble
            if (!d.isFinite()) throw ArithmeticException("Undefined")
            if (d < 0.0 && d == floor(d)) throw ArithmeticException("Domain error")
            if (d > 170.0) throw ArithmeticException("Overflow")
            if (d == floor(d)) {
                val n = d.toInt()
                if (n <= 27) {
                    var acc = ONE
                    for (k in 2..n) {
                        acc = acc.multiply(BigDecimal(k), MC)
                    }
                    return Num.exact(acc)
                }
                var acc = 1.0
                for (k in 2..n) acc *= k
                return Num.approx(acc)
            }
            return Num.approx(gamma(d + 1.0))
        }

        private fun combination(nD: Double, rD: Double): Num {
            if (nD != floor(nD) || rD != floor(rD) || nD < 0 || rD < 0 || rD > nD) {
                throw ArithmeticException("Domain error")
            }
            val n = nD.toInt()
            val r = minOf(rD.toInt(), n - rD.toInt())
            var acc = 1.0
            for (i in 1..r) {
                acc = acc * (n - r + i) / i
            }
            return Num.approx(acc)
        }

        private fun permutation(nD: Double, rD: Double): Num {
            if (nD != floor(nD) || rD != floor(rD) || nD < 0 || rD < 0 || rD > nD) {
                throw ArithmeticException("Domain error")
            }
            val n = nD.toInt()
            val r = rD.toInt()
            var acc = 1.0
            for (i in 0 until r) acc *= (n - i)
            return Num.approx(acc)
        }

        private fun gamma(z: Double): Double {
            val p = doubleArrayOf(
                676.5203681218851, -1259.1392167224028, 771.32342877765313,
                -176.61502916214059, 12.507343278686905, -0.13857109526572012,
                9.9843695780195716e-6, 1.5056327351493116e-7,
            )
            return if (z < 0.5) {
                PI / (sin(PI * z) * gamma(1.0 - z))
            } else {
                val zm = z - 1.0
                var x = 0.99999999999980993
                for (i in p.indices) x += p[i] / (zm + i + 1.0)
                val t = zm + p.size - 0.5
                sqrt(2.0 * PI) * t.pow(zm + 0.5) * exp(-t) * x
            }
        }
    }
}
