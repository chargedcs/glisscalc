package dev.glisscalc.calc

import java.math.BigInteger

enum class NumBase(val radix: Int, val label: String) {
    Hex(16, "HEX"),
    Dec(10, "DEC"),
    Oct(8, "OCT"),
    Bin(2, "BIN"),
}

enum class WordSize(val bits: Int, val label: String) {
    QWord(64, "64-bit"),
    DWord(32, "32-bit"),
    Word(16, "16-bit"),
    Byte(8, "8-bit"),
}

enum class BitOp(val symbol: String) {
    Add("+"),
    Sub("−"),
    Mul("×"),
    Div("÷"),
    Mod("mod"),
    And("AND"),
    Or("OR"),
    Xor("XOR"),
    Shl("<<"),
    Shr(">>"),
}

object ProgrammerEngine {
    private val ZERO = BigInteger.ZERO

    fun maskFor(size: WordSize): BigInteger = BigInteger.ONE.shiftLeft(size.bits).subtract(BigInteger.ONE)

    fun mask(value: BigInteger, size: WordSize): BigInteger = value.and(maskFor(size))

    fun toSigned(value: BigInteger, size: WordSize): BigInteger {
        val masked = mask(value, size)
        val signBit = BigInteger.ONE.shiftLeft(size.bits - 1)
        return if (masked.and(signBit) != ZERO) {
            masked.subtract(BigInteger.ONE.shiftLeft(size.bits))
        } else {
            masked
        }
    }

    fun format(
        rawValue: BigInteger,
        base: NumBase,
        wordSize: WordSize,
        signed: Boolean = true,
    ): String {
        val masked = mask(rawValue, wordSize)
        return when (base) {
            NumBase.Hex -> groupChunks(masked.toString(16).uppercase(), 4)
            NumBase.Oct -> groupChunks(masked.toString(8), 3)
            NumBase.Bin -> {
                val rawBin = masked.toString(2)
                val padLen = ((rawBin.length + 3) / 4) * 4
                groupChunks(rawBin.padStart(padLen.coerceAtLeast(4), '0'), 4)
            }
            NumBase.Dec -> {
                val decVal = if (signed) toSigned(masked, wordSize) else masked
                val s = decVal.toString(10)
                if (s.startsWith('-')) "-" + groupChunks(s.substring(1), 3, ',') else groupChunks(s, 3, ',')
            }
        }
    }

    fun parse(text: String, base: NumBase, wordSize: WordSize): BigInteger? {
        val cleaned = text.replace(" ", "").replace(",", "").trim()
        if (cleaned.isEmpty()) return ZERO
        return runCatching { mask(BigInteger(cleaned, base.radix), wordSize) }.getOrNull()
    }

    fun applyBinary(aRaw: BigInteger, bRaw: BigInteger, op: BitOp, wordSize: WordSize, signed: Boolean = true): BigInteger {
        val a = mask(aRaw, wordSize)
        val b = mask(bRaw, wordSize)
        val aS = if (signed) toSigned(a, wordSize) else a
        val bS = if (signed) toSigned(b, wordSize) else b
        val result = when (op) {
            BitOp.Add -> aS.add(bS)
            BitOp.Sub -> aS.subtract(bS)
            BitOp.Mul -> aS.multiply(bS)
            BitOp.Div -> if (bS == ZERO) return ZERO else aS.divide(bS)
            BitOp.Mod -> if (bS == ZERO) return ZERO else aS.remainder(bS)
            BitOp.And -> a.and(b)
            BitOp.Or -> a.or(b)
            BitOp.Xor -> a.xor(b)
            BitOp.Shl -> a.shiftLeft((b.toInt()).coerceIn(0, wordSize.bits))
            BitOp.Shr -> {
                val shift = b.toInt().coerceIn(0, wordSize.bits)
                if (signed) aS.shiftRight(shift) else a.shiftRight(shift)
            }
        }
        return mask(result, wordSize)
    }

    fun bitwiseNot(value: BigInteger, wordSize: WordSize): BigInteger = mask(value.xor(maskFor(wordSize)), wordSize)

    fun negate(value: BigInteger, wordSize: WordSize): BigInteger = mask(value.negate(), wordSize)

    fun toggleBit(value: BigInteger, bitIndex: Int, wordSize: WordSize): BigInteger {
        if (bitIndex !in 0 until wordSize.bits) return mask(value, wordSize)
        return mask(value.xor(BigInteger.ONE.shiftLeft(bitIndex)), wordSize)
    }

    private fun groupChunks(s: String, chunkSize: Int, sep: Char = ' '): String {
        if (s.length <= chunkSize) return s
        val sb = StringBuilder()
        for (i in s.indices) {
            if (i > 0 && (s.length - i) % chunkSize == 0) sb.append(sep)
            sb.append(s[i])
        }
        return sb.toString()
    }
}
