package com.example.ui.calculator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.security.CalcHistoryItem
import com.example.security.VaultCryptoManager
import com.example.security.VaultSecurityConfig
import com.example.ui.theme.CrispAlabaster
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianKeyFunction
import com.example.ui.theme.ObsidianKeySurface
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.OnAmberDark
import com.example.ui.theme.VaultEmeraldBright
import com.example.ui.theme.VaultEmeraldContainer
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmAmberBright
import com.example.ui.theme.WarmAmberContainer
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorVaultScreen(
    securityConfig: VaultSecurityConfig,
    history: List<CalcHistoryItem>,
    onAddHistory: (expression: String, result: String) -> Unit,
    onClearHistory: () -> Unit,
    onPinSetAndUnlock: (pin: String) -> Unit,
    onUnlock: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var calcState by remember { mutableStateOf(CalcState()) }
    var pendingFirstPin by remember { mutableStateOf<String?>(null) }
    var showHistorySheet by remember { mutableStateOf(false) }

    val hasPin = securityConfig.hasPinConfigured

    // Live back-to-back digit pattern check (supports typing 4/6-digit code twice without pressing '=')
    LaunchedEffect(calcState.rawDigitBuffer, hasPin, pendingFirstPin, securityConfig.pinHash, securityConfig.pinSalt, securityConfig.pinLength) {
        val raw = calcState.rawDigitBuffer
        if (raw.isEmpty()) return@LaunchedEffect

        if (!hasPin) {
            if (pendingFirstPin != null && raw == pendingFirstPin) {
                delay(240)
                val confirmed = pendingFirstPin ?: return@LaunchedEffect
                pendingFirstPin = null
                calcState = CalcState()
                onPinSetAndUnlock(confirmed)
                return@LaunchedEffect
            }
            if (raw.length == 12 && raw.substring(0, 6) == raw.substring(6, 12)) {
                delay(200)
                val pin6 = raw.substring(0, 6)
                pendingFirstPin = null
                calcState = CalcState()
                onPinSetAndUnlock(pin6)
                return@LaunchedEffect
            }
            if (raw.length == 8 && raw.substring(0, 4) == raw.substring(4, 8)) {
                delay(500)
                val pin4 = raw.substring(0, 4)
                pendingFirstPin = null
                calcState = CalcState()
                onPinSetAndUnlock(pin4)
                return@LaunchedEffect
            }
        } else {
            val len = securityConfig.pinLength
            if ((len == 4 || len == 6) &&
                raw.length == len * 2 &&
                raw.substring(0, len) == raw.substring(len) &&
                VaultCryptoManager.verifyPin(raw.substring(0, len), securityConfig.pinHash, securityConfig.pinSalt)
            ) {
                delay(180)
                calcState = CalcState()
                onUnlock()
            }
        }
    }

    fun handleDigit(d: String) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        calcState = CalculatorEngine.inputDigit(calcState, d)
    }

    fun handleDecimal() {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        pendingFirstPin = null
        calcState = CalculatorEngine.inputDecimal(calcState)
    }

    fun handleOperator(op: CalcOperator) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        pendingFirstPin = null
        calcState = CalculatorEngine.chooseOperator(calcState, op)
    }

    fun handleClear() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        pendingFirstPin = null
        calcState = CalcState()
    }

    fun handleBackspace() {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        calcState = CalculatorEngine.backspace(calcState)
    }

    fun handleToggleSign() {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        pendingFirstPin = null
        calcState = CalculatorEngine.toggleSign(calcState)
    }

    fun handlePercent() {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        pendingFirstPin = null
        calcState = CalculatorEngine.applyPercent(calcState)
    }

    fun handleEquals() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        val isPureDigits = calcState.operator == null &&
            calcState.previousValue == null &&
            calcState.rawDigitBuffer.isNotEmpty() &&
            calcState.error == null

        if (isPureDigits) {
            val raw = calcState.rawDigitBuffer
            if (!hasPin) {
                val first = pendingFirstPin
                if (first == null) {
                    if (raw.length == 8 && raw.substring(0, 4) == raw.substring(4, 8)) {
                        calcState = CalcState()
                        onPinSetAndUnlock(raw.substring(0, 4))
                        return
                    }
                    if (raw.length == 12 && raw.substring(0, 6) == raw.substring(6, 12)) {
                        calcState = CalcState()
                        onPinSetAndUnlock(raw.substring(0, 6))
                        return
                    }
                    if (raw.length == 4 || raw.length == 6) {
                        pendingFirstPin = raw
                        calcState = calcState.copy(justEvaluated = true)
                        return
                    }
                } else {
                    if (raw == first) {
                        pendingFirstPin = null
                        calcState = CalcState()
                        onPinSetAndUnlock(first)
                        return
                    }
                    if (raw.length == 4 || raw.length == 6) {
                        pendingFirstPin = raw
                        calcState = calcState.copy(justEvaluated = true)
                        return
                    }
                    pendingFirstPin = null
                }
            } else {
                if (VaultCryptoManager.verifyPin(raw, securityConfig.pinHash, securityConfig.pinSalt)) {
                    calcState = CalcState()
                    onUnlock()
                    return
                }
                val len = securityConfig.pinLength
                if ((len == 4 || len == 6) &&
                    raw.length == len * 2 &&
                    raw.substring(0, len) == raw.substring(len) &&
                    VaultCryptoManager.verifyPin(raw.substring(0, len), securityConfig.pinHash, securityConfig.pinSalt)
                ) {
                    calcState = CalcState()
                    onUnlock()
                    return
                }
            }
        }

        val eval = CalculatorEngine.evaluate(calcState)
        calcState = eval.nextState
        if (eval.historyExpression != null && eval.historyResult != null) {
            onAddHistory(eval.historyExpression, eval.historyResult)
        }
    }

    val formattedDisplay = CalculatorEngine.formatNumber(calcState.display)
    val displaySize = when {
        formattedDisplay.length > 14 -> 32.sp
        formattedDisplay.length > 10 -> 42.sp
        formattedDisplay.length > 7 -> 50.sp
        else -> 58.sp
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Minimal Calculator Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.5f)),
                modifier = Modifier.clickable { showHistorySheet = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = "হিসাবের ইতিহাস",
                        tint = MutedSlateText,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "ইতিহাস",
                        style = MaterialTheme.typography.labelLarge,
                        color = CrispAlabaster
                    )
                }
            }

            Text(
                text = "Calculator",
                style = MaterialTheme.typography.titleMedium,
                color = MutedSlateText
            )
        }

        // First-time setup guide — disappears permanently once PIN is configured!
        if (!hasPin) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VaultEmeraldContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, VaultEmeraldBright.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        text = if (pendingFirstPin == null) {
                            "প্রথমবার পিন সেটআপ: নিজের পছন্দমতো ৪ বা ৬ সংখ্যার কোড পরপর দুইবার দিন (প্রতিবার = চেপে অথবা সরাসরি পরপর দুইবার লিখে)।"
                        } else {
                            "নিশ্চিত করতে একই ${pendingFirstPin?.length ?: 4} সংখ্যার কোডটি আবার দিন (অথবা = চাপুন)।"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrispAlabaster
                    )
                }
            }
        }

        // Display Panel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 8.dp, vertical = 12.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Bottom,
                modifier = Modifier.fillMaxWidth()
            ) {
                val subLine = if (calcState.previousValue != null && calcState.operator != null) {
                    "${CalculatorEngine.formatNumber(calcState.previousValue!!.stripTrailingZeros().toPlainString())} ${calcState.operator!!.symbol}"
                } else {
                    ""
                }
                if (subLine.isNotEmpty()) {
                    Text(
                        text = subLine,
                        style = MaterialTheme.typography.titleLarge,
                        color = WarmAmberBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Text(
                    text = formattedDisplay,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = displaySize,
                    lineHeight = displaySize * 1.15f,
                    color = if (calcState.error != null) MaterialTheme.colorScheme.error else CrispAlabaster,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Keypad Grid (5 rows x 4 columns)
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // Row 1: AC, ±, %, ÷
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                CalcKey(
                    label = if (calcState.display != "0" || calcState.previousValue != null) "C" else "AC",
                    bg = ObsidianKeyFunction,
                    fg = WarmAmberBright,
                    modifier = Modifier.weight(1f),
                    onClick = ::handleClear
                )
                CalcKey(
                    label = "±",
                    bg = ObsidianKeyFunction,
                    fg = CrispAlabaster,
                    modifier = Modifier.weight(1f),
                    onClick = ::handleToggleSign
                )
                CalcKey(
                    label = "%",
                    bg = ObsidianKeyFunction,
                    fg = CrispAlabaster,
                    modifier = Modifier.weight(1f),
                    onClick = ::handlePercent
                )
                CalcOperatorKey(
                    op = CalcOperator.DIV,
                    isActive = calcState.operator == CalcOperator.DIV && calcState.waitingForOperand,
                    modifier = Modifier.weight(1f),
                    onClick = { handleOperator(CalcOperator.DIV) }
                )
            }

            // Row 2: 7, 8, 9, ×
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("7", "8", "9").forEach { d ->
                    CalcKey(
                        label = d,
                        bg = ObsidianKeySurface,
                        fg = CrispAlabaster,
                        modifier = Modifier.weight(1f),
                        onClick = { handleDigit(d) }
                    )
                }
                CalcOperatorKey(
                    op = CalcOperator.MUL,
                    isActive = calcState.operator == CalcOperator.MUL && calcState.waitingForOperand,
                    modifier = Modifier.weight(1f),
                    onClick = { handleOperator(CalcOperator.MUL) }
                )
            }

            // Row 3: 4, 5, 6, -
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("4", "5", "6").forEach { d ->
                    CalcKey(
                        label = d,
                        bg = ObsidianKeySurface,
                        fg = CrispAlabaster,
                        modifier = Modifier.weight(1f),
                        onClick = { handleDigit(d) }
                    )
                }
                CalcOperatorKey(
                    op = CalcOperator.SUB,
                    isActive = calcState.operator == CalcOperator.SUB && calcState.waitingForOperand,
                    modifier = Modifier.weight(1f),
                    onClick = { handleOperator(CalcOperator.SUB) }
                )
            }

            // Row 4: 1, 2, 3, +
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("1", "2", "3").forEach { d ->
                    CalcKey(
                        label = d,
                        bg = ObsidianKeySurface,
                        fg = CrispAlabaster,
                        modifier = Modifier.weight(1f),
                        onClick = { handleDigit(d) }
                    )
                }
                CalcOperatorKey(
                    op = CalcOperator.ADD,
                    isActive = calcState.operator == CalcOperator.ADD && calcState.waitingForOperand,
                    modifier = Modifier.weight(1f),
                    onClick = { handleOperator(CalcOperator.ADD) }
                )
            }

            // Row 5: 0, ., Backspace, =
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                CalcKey(
                    label = "0",
                    bg = ObsidianKeySurface,
                    fg = CrispAlabaster,
                    modifier = Modifier.weight(1f),
                    onClick = { handleDigit("0") }
                )
                CalcKey(
                    label = ".",
                    bg = ObsidianKeySurface,
                    fg = CrispAlabaster,
                    modifier = Modifier.weight(1f),
                    onClick = ::handleDecimal
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ObsidianKeySurface,
                    border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(66.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = ::handleBackspace)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Backspace,
                            contentDescription = "মুছুন",
                            tint = CrispAlabaster,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                CalcKey(
                    label = "=",
                    bg = WarmAmber,
                    fg = OnAmberDark,
                    modifier = Modifier.weight(1f),
                    onClick = ::handleEquals
                )
            }
        }
    }

    if (showHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = sheetState,
            containerColor = ObsidianSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "হিসাবের ইতিহাস",
                        style = MaterialTheme.typography.titleLarge,
                        color = CrispAlabaster
                    )
                    if (history.isNotEmpty()) {
                        TextButton(onClick = onClearHistory) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("সব মুছুন")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (history.isEmpty()) {
                    Text(
                        text = "এখনো কোনো হিসাব সংরক্ষিত নেই।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlateText,
                        modifier = Modifier.padding(vertical = 28.dp)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(320.dp)
                    ) {
                        items(history, key = { it.id }) { item ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianSurfaceElevated,
                                border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val clean = item.result.replace(",", "")
                                        calcState = CalcState(display = clean, rawDigitBuffer = clean.filter { it.isDigit() })
                                        showHistorySheet = false
                                    }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Text(
                                        text = item.expression,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedSlateText
                                    )
                                    Text(
                                        text = "= ${item.result}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = WarmAmberBright
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcKey(
    label: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.45f)),
        modifier = modifier
            .height(66.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = label,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 24.sp,
                color = fg
            )
        }
    }
}

@Composable
private fun CalcOperatorKey(
    op: CalcOperator,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (isActive) WarmAmber else WarmAmberContainer
    val fg = if (isActive) OnAmberDark else WarmAmberBright
    CalcKey(
        label = op.symbol,
        bg = bg,
        fg = fg,
        modifier = modifier,
        onClick = onClick
    )
}
