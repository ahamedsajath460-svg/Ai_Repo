package com.example.calcvault

import java.math.BigDecimal
import java.math.MathContext

/** Evaluates + - × ÷ with normal precedence. Returns "Error" for bad input. */
fun evaluate(expr: String): String = try {
    val tokens = Regex("\\d*\\.?\\d+|\\d+\\.|[+\\-×÷]").findAll(expr).map { it.value }.toList()
    var i = 0
    fun number(): BigDecimal =
        if (tokens[i] == "-") { i++; number().negate() } else BigDecimal(tokens[i++])
    fun term(): BigDecimal {
        var v = number()
        while (i < tokens.size && (tokens[i] == "×" || tokens[i] == "÷")) {
            val op = tokens[i++]
            val n = number()
            v = if (op == "×") v.multiply(n) else v.divide(n, MathContext.DECIMAL64)
        }
        return v
    }
    var result = term()
    while (i < tokens.size) {
        val op = tokens[i++]
        val n = term()
        result = if (op == "+") result.add(n) else result.subtract(n)
    }
    if (result.signum() == 0) "0" else result.stripTrailingZeros().toPlainString()
} catch (e: Exception) {
    "Error"
}
