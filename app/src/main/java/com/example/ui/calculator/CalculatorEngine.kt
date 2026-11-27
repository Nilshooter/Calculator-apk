package com.example.ui.calculator

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

enum class CalcOperator(val symbol: String) {
    ADD("+"),
    SUB("-"),
    MUL("×"),
    DIV("÷")
}

data class CalcState(
    val display: String = "0",
    val rawDigitBuffer: String = "",
    val previousValue: BigDecimal? = null,
    val operator: CalcOperator? = null,
    val waitingForOperand: Boolean = false,
    val justEvaluated: Boolean = false,
    val error: String? = null
)

data class CalcEvalResult(
    val nextState: CalcState,
    val historyExpression: String? = null,
    val historyResult: String? = null
)

object CalculatorEngine {
    private val MC = MathContext(15, RoundingMode.HALF_UP)

    fun inputDigit(state: CalcState, digit: String): CalcState {
        if (state.error != null) {
            return CalcState(
                display = digit,
                rawDigitBuffer = digit
            )
        }
        if (state.waitingForOperand || state.justEvaluated) {
            return state.copy(
                display = digit,
                rawDigitBuffer = digit,
                waitingForOperand = false,
                justEvaluated = false
            )
        }
        if (state.display.replace("-", "").replace(".", "").length >= 16) {
            return state
        }
        val newDisplay = if (state.display == "0") digit else state.display + digit
        val newRaw = if (!state.display.contains(".") && !state.display.startsWith("-")) {
            if (state.rawDigitBuffer == "0") digit else state.rawDigitBuffer + digit
        } else {
            ""
        }
        return state.copy(
            display = newDisplay,
            rawDigitBuffer = newRaw
        )
    }

    fun inputDecimal(state: CalcState): CalcState {
        if (state.error != null) {
            return CalcState(display = "0.", rawDigitBuffer = "")
        }
        if (state.waitingForOperand || state.justEvaluated) {
            return state.copy(
                display = "0.",
                rawDigitBuffer = "",
                waitingForOperand = false,
                justEvaluated = false
            )
        }
        if (state.display.contains(".")) return state.copy(rawDigitBuffer = "")
        return state.copy(
            display = state.display + ".",
            rawDigitBuffer = ""
        )
    }

    fun toggleSign(state: CalcState): CalcState {
        if (state.error != null || state.display == "0") return state
        val toggled = if (state.display.startsWith("-")) {
            state.display.removePrefix("-")
        } else {
            "-${state.display}"
        }
        return state.copy(display = toggled, rawDigitBuffer = "")
    }

    fun applyPercent(state: CalcState): CalcState {
        if (state.error != null) return state
        val current = state.display.toBigDecimalOrNull() ?: return state
        val pct = current.divide(BigDecimal(100), MC).stripTrailingZeros().toPlainString()
        return state.copy(display = pct, rawDigitBuffer = "", justEvaluated = true)
    }

    fun backspace(state: CalcState): CalcState {
        if (state.error != null || state.waitingForOperand || state.justEvaluated) {
            return CalcState()
        }
        val nextDisp = if (state.display.length <= 1 || (state.display.length == 2 && state.display.startsWith("-"))) {
            "0"
        } else {
            state.display.dropLast(1)
        }
        val nextRaw = if (state.rawDigitBuffer.isNotEmpty()) state.rawDigitBuffer.dropLast(1) else ""
        return state.copy(display = nextDisp, rawDigitBuffer = nextRaw)
    }

    fun chooseOperator(state: CalcState, op: CalcOperator): CalcState {
        if (state.error != null) return CalcState()
        val inputVal = state.display.toBigDecimalOrNull() ?: BigDecimal.ZERO
        if (state.previousValue == null) {
            return state.copy(
                previousValue = inputVal,
                operator = op,
                waitingForOperand = true,
                justEvaluated = false,
                rawDigitBuffer = ""
            )
        }
        if (state.waitingForOperand) {
            return state.copy(operator = op, rawDigitBuffer = "")
        }
        val eval = evaluate(state)
        if (eval.nextState.error != null) return eval.nextState
        val newPrev = eval.nextState.display.toBigDecimalOrNull() ?: BigDecimal.ZERO
        return eval.nextState.copy(
            previousValue = newPrev,
            operator = op,
            waitingForOperand = true,
            justEvaluated = false,
            rawDigitBuffer = ""
        )
    }

    fun evaluate(state: CalcState): CalcEvalResult {
        val op = state.operator ?: return CalcEvalResult(state.copy(justEvaluated = true))
        val prev = state.previousValue ?: return CalcEvalResult(state.copy(justEvaluated = true))
        val curr = state.display.toBigDecimalOrNull() ?: BigDecimal.ZERO

        if (op == CalcOperator.DIV && curr.compareTo(BigDecimal.ZERO) == 0) {
            return CalcEvalResult(
                CalcState(display = "Error", error = "শূন্য দিয়ে ভাগ করা যায় না")
            )
        }

        val result = when (op) {
            CalcOperator.ADD -> prev.add(curr, MC)
            CalcOperator.SUB -> prev.subtract(curr, MC)
            CalcOperator.MUL -> prev.multiply(curr, MC)
            CalcOperator.DIV -> prev.divide(curr, MC)
        }

        val cleanResult = if (result.compareTo(BigDecimal.ZERO) == 0) {
            "0"
        } else {
            result.stripTrailingZeros().toPlainString()
        }

        val expr = "${formatNumber(prev.stripTrailingZeros().toPlainString())} ${op.symbol} ${formatNumber(curr.stripTrailingZeros().toPlainString())}"
        val formattedRes = formatNumber(cleanResult)

        return CalcEvalResult(
            nextState = CalcState(
                display = cleanResult,
                rawDigitBuffer = "",
                previousValue = null,
                operator = null,
                waitingForOperand = false,
                justEvaluated = true,
                error = null
            ),
            historyExpression = expr,
            historyResult = formattedRes
        )
    }

    fun formatNumber(raw: String): String {
        if (raw == "Error" || raw.contains("E") || raw.contains("e")) return raw
        return try {
            val parts = raw.split(".")
            val intPart = parts[0]
            val sign = if (intPart.startsWith("-")) "-" else ""
            val digits = intPart.removePrefix("-")
            val num = digits.toLongOrNull() ?: return raw
            val symbols = DecimalFormatSymbols(Locale.US)
            val df = DecimalFormat("#,###", symbols)
            val formattedInt = sign + df.format(num)
            if (parts.size > 1) "$formattedInt.${parts[1]}" else formattedInt
        } catch (_: Exception) {
            raw
        }
    }
}
