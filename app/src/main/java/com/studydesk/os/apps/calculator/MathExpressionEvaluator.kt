package com.studydesk.os.apps.calculator

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.E
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object MathExpressionEvaluator {

    fun evaluate(rawExpr: String, useDegrees: Boolean, lastAns: Double): Result<Double> {
        return runCatching {
            val normalized = rawExpr
                .replace("×", "*")
                .replace("÷", "/")
                .replace("−", "-")
                .replace("π", "pi")
                .replace("√", "sqrt")
                .replace("Ans", "(${lastAns})")
                .replace("\\s+".toRegex(), "")
            if (normalized.isEmpty()) return Result.success(0.0)
            val parser = Parser(normalized, useDegrees)
            val value = parser.parseExpression()
            if (!parser.isAtEnd()) throw IllegalArgumentException("Cú pháp không hợp lệ")
            if (value.isNaN() || value.isInfinite()) throw ArithmeticException("Lỗi phép tính")
            value
        }
    }

    fun formatResult(value: Double): String {
        if (value == 0.0) return "0"
        val asLong = value.toLong()
        return if (abs(value - asLong) < 1e-10 && abs(value) < 1e14) {
            asLong.toString()
        } else {
            String.format(java.util.Locale.US, "%.8f", value)
                .trimEnd('0')
                .trimEnd('.')
        }
    }

    private class Parser(private val s: String, private val useDegrees: Boolean) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= s.length

        private fun peek(): Char = if (pos < s.length) s[pos] else '\u0000'

        private fun eat(ch: Char): Boolean {
            if (peek() == ch) {
                pos++
                return true
            }
            return false
        }

        fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+') -> x + parseTerm()
                    eat('-') -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*') -> x * parseFactor()
                    eat('/') -> x / parseFactor()
                    // Implicit multiplication: e.g. 2(3+4) or 2pi or 2sin(30)
                    peek() == '(' || peek().isLetter() -> x * parseFactor()
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+')) return parseFactor()
            if (eat('-')) return -parseFactor()

            var x = parsePrimary()

            // Postfix factorial
            while (eat('!')) {
                x = factorial(x)
            }

            // Right-associative power
            if (eat('^')) {
                x = x.pow(parseFactor())
            }
            return x
        }

        private fun parsePrimary(): Double {
            val start = pos
            if (eat('(')) {
                val x = parseExpression()
                if (!eat(')')) throw IllegalArgumentException("Thiếu dấu ngoặc đóng")
                return x
            }

            if (peek().isDigit() || peek() == '.') {
                while (peek().isDigit() || peek() == '.') pos++
                return s.substring(start, pos).toDouble()
            }

            if (peek().isLetter()) {
                while (peek().isLetter()) pos++
                val name = s.substring(start, pos).lowercase()
                return when (name) {
                    "pi" -> PI
                    "e" -> E
                    else -> {
                        val arg = parseFactor()
                        applyFunction(name, arg)
                    }
                }
            }

            throw IllegalArgumentException("Ký tự không hợp lệ tại vị trí $pos")
        }

        private fun applyFunction(name: String, arg: Double): Double {
            val rad = if (useDegrees) Math.toRadians(arg) else arg
            return when (name) {
                "sin" -> sin(rad)
                "cos" -> cos(rad)
                "tan" -> tan(rad)
                "asin" -> if (useDegrees) Math.toDegrees(asin(arg)) else asin(arg)
                "acos" -> if (useDegrees) Math.toDegrees(acos(arg)) else acos(arg)
                "atan" -> if (useDegrees) Math.toDegrees(atan(arg)) else atan(arg)
                "sqrt" -> sqrt(arg)
                "log" -> log10(arg)
                "ln" -> ln(arg)
                "abs" -> abs(arg)
                else -> throw IllegalArgumentException("Không hỗ trợ hàm $name")
            }
        }

        private fun factorial(n: Double): Double {
            if (n < 0 || n > 170 || n != n.toInt().toDouble()) {
                throw ArithmeticException("Giai thừa không hợp lệ")
            }
            var res = 1.0
            for (i in 2..n.toInt()) res *= i
            return res
        }
    }
}
