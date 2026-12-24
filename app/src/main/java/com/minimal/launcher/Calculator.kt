package com.minimal.launcher

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * The "=" calculator: + - * / ^, brackets and percentages, in decimal arithmetic (0,1 + 0,2 is 0,3).
 * A percentage after + or - is of what comes before it (200 + 10% = 220), written "10%" or "%10".
 */
object Calculator {
    sealed class Result {
        /** [shown] has thousands separators; [plain] doesn't, for the clipboard. */
        class Value(val shown: String, val plain: String) : Result()
        object Empty : Result()
        object DivideByZero : Result()
        object Invalid : Result()
    }

    private class DivideByZero : Exception()
    private class Invalid : Exception()

    private const val MAX_LENGTH = 200
    private const val MAX_EXPONENT = 9999
    private val MC = MathContext.DECIMAL128
    private val HUNDRED = BigDecimal(100)
    private val PLAIN_BELOW = BigDecimal("1E21")
    private val PLAIN_FROM = BigDecimal("0.001")

    // The keyboard may add a space after a separator: "3, 5"
    private val SPACE_AFTER_SEPARATOR = Regex("(?<=\\d[.,])\\s+(?=\\d)")

    // A "%" with nothing after it yet, as in "200+%"; the one in "10%" is complete
    private val OPEN_PERCENT = Regex("(^|[-+−–*×xX/÷:^(])\\s*%\\s*$")

    fun run(raw: String, locale: Locale = Locale.getDefault()): Result {
        if (raw.length > MAX_LENGTH) return Result.Invalid
        // Still typing: "12*7+" shows 12*7
        val text = raw.replace(SPACE_AFTER_SEPARATOR, "").replace(OPEN_PERCENT, "$1").trimEnd { it.isWhitespace() || it in "+-−–*×xX/÷:^(=" }
        if (text.isBlank()) return Result.Empty
        val symbols = DecimalFormatSymbols.getInstance(locale)
        return try {
            val v = Parser(text, symbols.decimalSeparator).parse()
            Result.Value(format(v, symbols, grouping = true), format(v, symbols, grouping = false))
        } catch (_: DivideByZero) {
            Result.DivideByZero
        } catch (_: Invalid) {
            Result.Invalid
        } catch (_: ArithmeticException) {
            Result.Invalid
        } catch (_: NumberFormatException) {
            Result.Invalid
        }
    }

    private fun format(v: BigDecimal, symbols: DecimalFormatSymbols, grouping: Boolean): String {
        val abs = v.abs()
        val pattern = when {
            v.signum() == 0 -> "0"
            abs >= PLAIN_BELOW || abs < PLAIN_FROM -> "0.##########E0"
            grouping -> "#,##0.##########"
            else -> "0.##########"
        }
        return DecimalFormat(pattern, symbols).apply { roundingMode = RoundingMode.HALF_UP }.format(v)
    }

    /**
     * [token] as a number. With both separators the last one is the decimal one. A lone separator that
     * isn't [decimal] groups thousands when it fits ("1.500" in Turkish), else it is the decimal one ("3.5").
     */
    private fun number(token: String, decimal: Char): BigDecimal {
        val last = token.lastOrNull { it == '.' || it == ',' } ?: return BigDecimal(token)
        val other = if (last == '.') ',' else '.'
        val single = token.count { it == last } == 1
        val isDecimal = single && (other in token || last == decimal || !grouped(token, last) || token.startsWith("0"))
        val whole = if (isDecimal) token.substringBefore(last) else token
        val fraction = if (isDecimal) token.substringAfter(last) else ""
        val group = if (isDecimal) other else last
        if (group in whole && !grouped(whole, group)) throw Invalid()
        val digits = whole.replace(group.toString(), "")
        if (digits.isEmpty() && fraction.isEmpty()) throw Invalid()
        return BigDecimal("0$digits.${fraction}0")
    }

    private fun grouped(s: String, separator: Char): Boolean {
        val parts = s.split(separator)
        return parts[0].length in 1..3 && parts.drop(1).all { it.length == 3 } && parts.all { p -> p.all { it in '0'..'9' } }
    }

    private class Parser(private val s: String, private val decimal: Char) {
        private var i = 0
        /** The last [term] was only a percentage ("10%"), so + and - take it of the left side. */
        private var percent = false

        private fun peek(): Char {
            while (i < s.length && s[i].isWhitespace()) i++
            return if (i < s.length) s[i] else '\u0000'
        }

        private fun take(chars: String): Boolean = (peek() in chars).also { if (it) i++ }

        fun parse(): BigDecimal {
            val v = sum()
            if (peek() != '\u0000') throw Invalid()
            return v
        }

        private fun sum(): BigDecimal {
            var v = term()
            while (true) {
                val minus = when {
                    take("+") -> false
                    take("-−–") -> true
                    else -> break
                }
                var right = term()
                if (percent) right = v.multiply(right, MC)
                v = if (minus) v.subtract(right, MC) else v.add(right, MC)
            }
            percent = false
            return v
        }

        private fun term(): BigDecimal {
            var v = factor()
            while (true) {
                v = when {
                    take("*×xX") -> v.multiply(factor(), MC)
                    take("/÷:") -> {
                        val d = factor()
                        if (d.signum() == 0) throw DivideByZero()
                        v.divide(d, MC)
                    }
                    // "2(3+4)", and "500 %20" (20% of 500)
                    peek() == '(' || (percent && isNumberStart(peek())) -> v.multiply(factor(), MC)
                    else -> return v
                }
                percent = false
            }
        }

        private fun factor(): BigDecimal {
            if (take("-−–")) return factor().negate()
            if (take("+")) return factor()
            if (take("%")) {
                val v = power().divide(HUNDRED, MC)
                percent = true
                return v
            }
            var v = power()
            percent = false
            while (take("%")) { v = v.divide(HUNDRED, MC); percent = true }
            return v
        }

        private fun power(): BigDecimal {
            val base = primary()
            if (!take("^")) return base
            val exponent = if (take("-−–")) power().negate() else power()
            if (exponent.abs() > BigDecimal(MAX_EXPONENT)) throw Invalid()
            if (base.signum() == 0 && exponent.signum() < 0) throw DivideByZero()
            return if (exponent.stripTrailingZeros().scale() <= 0) {
                val p = base.pow(exponent.abs().toInt(), MC)
                if (exponent.signum() < 0) BigDecimal.ONE.divide(p, MC) else p
            } else {
                BigDecimal(Math.pow(base.toDouble(), exponent.toDouble()), MathContext.DECIMAL64)
            }
        }

        private fun isNumberStart(c: Char) = c in '0'..'9' || c == '.' || c == ','

        private fun primary(): BigDecimal {
            if (take("(")) {
                val v = sum()
                // A bracket still open at the end is closed: "2*(3+4"
                if (!take(")") && peek() != '\u0000') throw Invalid()
                return v
            }
            if (!isNumberStart(peek())) throw Invalid()
            val start = i
            while (i < s.length && isNumberStart(s[i])) i++
            return number(s.substring(start, i), decimal)
        }
    }
}
