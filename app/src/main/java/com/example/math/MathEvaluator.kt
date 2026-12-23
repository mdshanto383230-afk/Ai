package com.example.math

import android.util.Log

data class MathResult(
    val isMath: Boolean,
    val expression: String,
    val result: Double,
    val formattedResult: String,
    val explanation: String
)

object MathEvaluator {
    private const val TAG = "MathEvaluator"

    /**
     * Converts Bengali digits to English digits
     */
    fun convertBengaliDigitsToEnglish(input: String): String {
        val bengaliDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        val englishDigits = charArrayOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9')
        var result = input
        for (i in bengaliDigits.indices) {
            result = result.replace(bengaliDigits[i], englishDigits[i])
        }
        return result
    }

    /**
     * Converts English digits to Bengali digits
     */
    fun convertEnglishDigitsToBengali(input: String): String {
        val bengaliDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        val englishDigits = charArrayOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9')
        var result = input
        for (i in englishDigits.indices) {
            result = result.replace(englishDigits[i], bengaliDigits[i])
        }
        return result
    }

    /**
     * Detects simple arithmetic expressions like "500 + 350", "250 এর 15%", "12 * 8"
     */
    fun tryEvaluate(rawInput: String): MathResult? {
        val input = convertBengaliDigitsToEnglish(rawInput.trim().lowercase())

        // Percentage check: "250 এর 15%" or "15% of 250"
        val percentRegex = Regex("([0-9.]+)\\s*(?:এর|of|\\*)\\s*([0-9.]+)\\s*%", RegexOption.IGNORE_CASE)
        val percentMatch = percentRegex.find(input)
        if (percentMatch != null) {
            val base = percentMatch.groupValues[1].toDoubleOrNull() ?: return null
            val pct = percentMatch.groupValues[2].toDoubleOrNull() ?: return null
            val res = (base * pct) / 100.0
            val formatted = formatNumber(res)
            return MathResult(
                isMath = true,
                expression = "$base এর $pct%",
                result = res,
                formattedResult = convertEnglishDigitsToBengali(formatted),
                explanation = "$base এর $pct% = ($base × $pct) / ১০০ = $formatted"
            )
        }

        // Percentage alternative: "15% of 500"
        val pctFirstRegex = Regex("([0-9.]+)\\s*%\\s*(?:of|এর|\\*)\\s*([0-9.]+)", RegexOption.IGNORE_CASE)
        val pctFirstMatch = pctFirstRegex.find(input)
        if (pctFirstMatch != null) {
            val pct = pctFirstMatch.groupValues[1].toDoubleOrNull() ?: return null
            val base = pctFirstMatch.groupValues[2].toDoubleOrNull() ?: return null
            val res = (base * pct) / 100.0
            val formatted = formatNumber(res)
            return MathResult(
                isMath = true,
                expression = "$base এর $pct%",
                result = res,
                formattedResult = convertEnglishDigitsToBengali(formatted),
                explanation = "$pct% × $base = ($pct × $base) / ১০০ = $formatted"
            )
        }

        // Simple arithmetic expressions: e.g. "1250 + 450", "500 * 12", "100 / 4", "50 - 20"
        val cleanExpr = input.replace(Regex("(যোগ|প্লাস|plus|add)", RegexOption.IGNORE_CASE), "+")
            .replace(Regex("(বিয়োগ|মাইনাস|minus|sub)", RegexOption.IGNORE_CASE), "-")
            .replace(Regex("(গুণ|গুন|into|times|multiply|multiplied by)", RegexOption.IGNORE_CASE), "*")
            .replace(Regex("(ভাগ|ডিভাইডেড|divided by|div)", RegexOption.IGNORE_CASE), "/")
            .replace(Regex("[^0-9.+\\-*/()]"), "")

        if (cleanExpr.length >= 3 && cleanExpr.any { it in "+-*/" }) {
            try {
                val evalResult = evaluateSimpleExpression(cleanExpr)
                if (evalResult != null && !evalResult.isNaN() && !evalResult.isInfinite()) {
                    val formatted = formatNumber(evalResult)
                    return MathResult(
                        isMath = true,
                        expression = cleanExpr,
                        result = evalResult,
                        formattedResult = convertEnglishDigitsToBengali(formatted),
                        explanation = "$cleanExpr = $formatted"
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Math eval error for $cleanExpr", e)
            }
        }

        return null
    }

    private fun formatNumber(num: Double): String {
        return if (num % 1.0 == 0.0) {
            num.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", num).trimEnd('0').trimEnd('.')
        }
    }

    private fun evaluateSimpleExpression(expression: String): Double? {
        val parser = SimpleParser(expression)
        return parser.parse()
    }

    private class SimpleParser(private val expression: String) {
        private var pos = -1
        private var ch = 0

        private fun nextChar() {
            ch = if (++pos < expression.length) expression[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double? {
            nextChar()
            val x = parseExpression()
            while (ch == ' '.code) nextChar()
            return if (pos >= expression.length) x else null
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                when {
                    eat('+'.code) -> x += parseTerm()
                    eat('-'.code) -> x -= parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                when {
                    eat('*'.code) -> x *= parseFactor()
                    eat('/'.code) -> {
                        val divisor = parseFactor()
                        if (divisor == 0.0) return Double.NaN
                        x /= divisor
                    }
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()

            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = parseExpression()
                eat(')'.code)
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = expression.substring(startPos, pos).toDouble()
            } else {
                return Double.NaN
            }

            return x
        }
    }
}
