package com.example.core.util

import kotlin.math.roundToLong

/**
 * Pure Kotlin arithmetic expression evaluator for the embedded Rupiah calculator numpad.
 * Supports +, -, × (*), ÷ (/) with standard operator precedence and safe division-by-zero handling.
 */
object MoneyExpressionEvaluator {

    fun normalizeOperator(input: String): String = input
        .replace('×', '*')
        .replace('x', '*')
        .replace('X', '*')
        .replace('÷', '/')
        .replace(',', '.')
        .replace(" ", "")

    fun evaluate(rawExpression: String): Long? {
        val expr = normalizeOperator(rawExpression).trimEnd('+', '-', '*', '/')
        if (expr.isEmpty()) return 0L
        return try {
            val result = Parser(expr).parseExpression()
            if (result.isNaN() || result.isInfinite()) null else result.roundToLong().coerceAtLeast(0L)
        } catch (_: Exception) {
            null
        }
    }

    fun hasOperator(expression: String): Boolean =
        expression.any { it == '+' || it == '-' || it == '×' || it == '÷' || it == '*' || it == '/' }

    fun appendToken(current: String, token: String): String {
        val operators = setOf("+", "-", "×", "÷", "*", "/")
        if (token in operators) {
            if (current.isEmpty()) return ""
            val last = current.last().toString()
            return if (last in operators) {
                current.dropLast(1) + token
            } else {
                current + token
            }
        }
        // Prevent excessive leading zeros on fresh operand
        if (current == "0" && token != "000" && token != "0") {
            return token
        }
        if (token == "000" && (current.isEmpty() || current.last().toString() in operators)) {
            return current
        }
        return current + token
    }

    private class Parser(private val s: String) {
        private var pos = 0

        fun parseExpression(): Double {
            var value = parseTerm()
            while (pos < s.length) {
                when (s[pos]) {
                    '+' -> { pos++; value += parseTerm() }
                    '-' -> { pos++; value -= parseTerm() }
                    else -> break
                }
            }
            return value
        }

        private fun parseTerm(): Double {
            var value = parseFactor()
            while (pos < s.length) {
                when (s[pos]) {
                    '*' -> { pos++; value *= parseFactor() }
                    '/' -> {
                        pos++
                        val divisor = parseFactor()
                        if (divisor == 0.0) error("Division by zero")
                        value /= divisor
                    }
                    else -> break
                }
            }
            return value
        }

        private fun parseFactor(): Double {
            val start = pos
            if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) pos++
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            if (start == pos) error("Unexpected character")
            return s.substring(start, pos).toDouble()
        }
    }
}
