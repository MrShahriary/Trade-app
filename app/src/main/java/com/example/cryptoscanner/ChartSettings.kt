package com.example.cryptoscanner

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import org.json.JSONObject

data class ChartSettings(
    // کندل
    val candleType: String = "regular",
    val upBody: String = "#26A69A",
    val downBody: String = "#EF5350",
    val wickColor: String = "#9E9E9E",
    // رنکو
    val renkoUseAtr: Boolean = true,
    val renkoAtrLength: Int = 14,
    val renkoFixed: String = "0.001",
    val renkoWicks: Boolean = true,
    // RSI
    val rsiLength: Int = 3,
    val rsiSource: PriceSource = PriceSource.CLOSE,
    val rsiLevels: Boolean = false,
    val rsiUpper: Int = 80,
    val rsiLower: Int = 20,
    val rsiColor: String = "#7E57C2",
    val rsiWidth: Int = 2,
    // Stochastic
    val stochKLength: Int = 5,
    val stochKSmooth: Int = 3,
    val stochDSmooth: Int = 3,
    val stochShowD: Boolean = false,
    val stochLevels: Boolean = false,
    val stochUpper: Int = 80,
    val stochLower: Int = 20,
    val stochKColor: String = "#2962FF",
    val stochDColor: String = "#FF6D00",
    val stochWidth: Int = 2,
    // Momentum
    val momLength: Int = 3,
    val momSource: PriceSource = PriceSource.CLOSE,
    val momZero: Boolean = false,
    val momLevels: Boolean = false,
    val momUpper: Int = 80,
    val momLower: Int = 20,
    val momColor: String = "#E91E63",
    val momWidth: Int = 2,
    // MACD
    val macdFast: Int = 12,
    val macdSlow: Int = 26,
    val macdSignal: Int = 9,
    val macdSource: PriceSource = PriceSource.CLOSE,
    val macdOscMa: MaType = MaType.EMA,
    val macdSignalMa: MaType = MaType.EMA,
    val macdShowHist: Boolean = true,
    val macdColor: String = "#2962FF",
    val macdSignalColor: String = "#FF6D00",
    val histUpColor: String = "#26A69A",
    val histDownColor: String = "#EF5350",
    val macdWidth: Int = 2,
    // ارتفاع نمودارها (dp)
    val priceHeight: Int = 250,
    val rsiHeight: Int = 110,
    val stochHeight: Int = 110,
    val momHeight: Int = 110,
    val macdHeight: Int = 110
) {
    companion object {
        private const val PREFS = "chart_settings"
        private const val KEY = "json"

        fun load(context: Context): ChartSettings {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
                ?: return ChartSettings()
            return runCatching { fromJson(JSONObject(raw)) }.getOrDefault(ChartSettings())
        }

        fun save(context: Context, s: ChartSettings) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY, toJson(s).toString()).apply()
        }

        private fun toJson(s: ChartSettings): JSONObject = JSONObject().apply {
            put("candleType", s.candleType); put("upBody", s.upBody); put("downBody", s.downBody); put("wickColor", s.wickColor)
            put("renkoUseAtr", s.renkoUseAtr); put("renkoAtrLength", s.renkoAtrLength); put("renkoFixed", s.renkoFixed); put("renkoWicks", s.renkoWicks)
            put("rsiLength", s.rsiLength); put("rsiSource", s.rsiSource.name); put("rsiLevels", s.rsiLevels)
            put("rsiUpper", s.rsiUpper); put("rsiLower", s.rsiLower); put("rsiColor", s.rsiColor); put("rsiWidth", s.rsiWidth)
            put("stochKLength", s.stochKLength); put("stochKSmooth", s.stochKSmooth); put("stochDSmooth", s.stochDSmooth)
            put("stochShowD", s.stochShowD); put("stochLevels", s.stochLevels); put("stochUpper", s.stochUpper); put("stochLower", s.stochLower)
            put("stochKColor", s.stochKColor); put("stochDColor", s.stochDColor); put("stochWidth", s.stochWidth)
            put("momLength", s.momLength); put("momSource", s.momSource.name); put("momZero", s.momZero); put("momLevels", s.momLevels)
            put("momUpper", s.momUpper); put("momLower", s.momLower); put("momColor", s.momColor); put("momWidth", s.momWidth)
            put("macdFast", s.macdFast); put("macdSlow", s.macdSlow); put("macdSignal", s.macdSignal); put("macdSource", s.macdSource.name)
            put("macdOscMa", s.macdOscMa.name); put("macdSignalMa", s.macdSignalMa.name); put("macdShowHist", s.macdShowHist)
            put("macdColor", s.macdColor); put("macdSignalColor", s.macdSignalColor); put("histUpColor", s.histUpColor)
            put("histDownColor", s.histDownColor); put("macdWidth", s.macdWidth)
            put("priceHeight", s.priceHeight); put("rsiHeight", s.rsiHeight); put("stochHeight", s.stochHeight)
            put("momHeight", s.momHeight); put("macdHeight", s.macdHeight)
        }

        private fun fromJson(o: JSONObject): ChartSettings {
            val d = ChartSettings()
            return ChartSettings(
                candleType = o.optString("candleType", d.candleType),
                upBody = o.optString("upBody", d.upBody),
                downBody = o.optString("downBody", d.downBody),
                wickColor = o.optString("wickColor", d.wickColor),
                renkoUseAtr = o.optBoolean("renkoUseAtr", d.renkoUseAtr),
                renkoAtrLength = o.optInt("renkoAtrLength", d.renkoAtrLength),
                renkoFixed = o.optString("renkoFixed", d.renkoFixed),
                renkoWicks = o.optBoolean("renkoWicks", d.renkoWicks),
                rsiLength = o.optInt("rsiLength", d.rsiLength),
                rsiSource = source(o, "rsiSource", d.rsiSource),
                rsiLevels = o.optBoolean("rsiLevels", d.rsiLevels),
                rsiUpper = o.optInt("rsiUpper", d.rsiUpper),
                rsiLower = o.optInt("rsiLower", d.rsiLower),
                rsiColor = o.optString("rsiColor", d.rsiColor),
                rsiWidth = o.optInt("rsiWidth", d.rsiWidth),
                stochKLength = o.optInt("stochKLength", d.stochKLength),
                stochKSmooth = o.optInt("stochKSmooth", d.stochKSmooth),
                stochDSmooth = o.optInt("stochDSmooth", d.stochDSmooth),
                stochShowD = o.optBoolean("stochShowD", d.stochShowD),
                stochLevels = o.optBoolean("stochLevels", d.stochLevels),
                stochUpper = o.optInt("stochUpper", d.stochUpper),
                stochLower = o.optInt("stochLower", d.stochLower),
                stochKColor = o.optString("stochKColor", d.stochKColor),
                stochDColor = o.optString("stochDColor", d.stochDColor),
                stochWidth = o.optInt("stochWidth", d.stochWidth),
                momLength = o.optInt("momLength", d.momLength),
                momSource = source(o, "momSource", d.momSource),
                momZero = o.optBoolean("momZero", d.momZero),
                momLevels = o.optBoolean("momLevels", d.momLevels),
                momUpper = o.optInt("momUpper", d.momUpper),
                momLower = o.optInt("momLower", d.momLower),
                momColor = o.optString("momColor", d.momColor),
                momWidth = o.optInt("momWidth", d.momWidth),
                macdFast = o.optInt("macdFast", d.macdFast),
                macdSlow = o.optInt("macdSlow", d.macdSlow),
                macdSignal = o.optInt("macdSignal", d.macdSignal),
                macdSource = source(o, "macdSource", d.macdSource),
                macdOscMa = maType(o, "macdOscMa", d.macdOscMa),
                macdSignalMa = maType(o, "macdSignalMa", d.macdSignalMa),
                macdShowHist = o.optBoolean("macdShowHist", d.macdShowHist),
                macdColor = o.optString("macdColor", d.macdColor),
                macdSignalColor = o.optString("macdSignalColor", d.macdSignalColor),
                histUpColor = o.optString("histUpColor", d.histUpColor),
                histDownColor = o.optString("histDownColor", d.histDownColor),
                macdWidth = o.optInt("macdWidth", d.macdWidth),
                priceHeight = o.optInt("priceHeight", d.priceHeight),
                rsiHeight = o.optInt("rsiHeight", d.rsiHeight),
                stochHeight = o.optInt("stochHeight", d.stochHeight),
                momHeight = o.optInt("momHeight", d.momHeight),
                macdHeight = o.optInt("macdHeight", d.macdHeight)
            )
        }

        private fun source(o: JSONObject, key: String, def: PriceSource): PriceSource =
            runCatching { PriceSource.valueOf(o.getString(key)) }.getOrDefault(def)

        private fun maType(o: JSONObject, key: String, def: MaType): MaType =
            runCatching { MaType.valueOf(o.getString(key)) }.getOrDefault(def)
    }
}

/** تبدیل رنگ هگزا به عدد رنگ اندروید؛ اگر نامعتبر باشد مقدار پیش‌فرض برمی‌گردد. */
fun colorOr(hex: String, fallback: Int): Int =
    runCatching { android.graphics.Color.parseColor(hex) }.getOrDefault(fallback)

fun isValidColor(hex: String): Boolean = runCatching { android.graphics.Color.parseColor(hex) }.isSuccess

@Composable
fun ChartSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var s by remember { mutableStateOf(ChartSettings.load(context)) }
    fun change(new: ChartSettings) {
        s = new
        ChartSettings.save(context, new)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Text("Chart & indicator settings", fontWeight = FontWeight.Bold)
        }

        SettingsSection("Candles")
        ChoicePicker("Candle type", s.candleType, listOf("regular", "renko"), { if (it == "renko") "Renko" else "Regular" }) { change(s.copy(candleType = it)) }
        ColorField("Up body", s.upBody) { change(s.copy(upBody = it)) }
        ColorField("Down body", s.downBody) { change(s.copy(downBody = it)) }
        ColorField("Wick", s.wickColor) { change(s.copy(wickColor = it)) }

        SettingsSection("Renko")
        SwitchRow("Brick size from ATR", s.renkoUseAtr) { change(s.copy(renkoUseAtr = it)) }
        if (s.renkoUseAtr) {
            IntField("ATR length", s.renkoAtrLength) { change(s.copy(renkoAtrLength = it)) }
        } else {
            DecimalField("Fixed brick size", s.renkoFixed) { change(s.copy(renkoFixed = it)) }
        }
        SwitchRow("Wicks (shadows)", s.renkoWicks) { change(s.copy(renkoWicks = it)) }

        SettingsSection("RSI")
        IntField("Length", s.rsiLength) { change(s.copy(rsiLength = it)) }
        ChoicePicker("Source", s.rsiSource, PriceSource.values().toList(), { it.label }) { change(s.copy(rsiSource = it)) }
        SwitchRow("Show levels", s.rsiLevels) { change(s.copy(rsiLevels = it)) }
        IntField("Upper level", s.rsiUpper) { change(s.copy(rsiUpper = it)) }
        IntField("Lower level", s.rsiLower) { change(s.copy(rsiLower = it)) }
        ColorField("Line color", s.rsiColor) { change(s.copy(rsiColor = it)) }
        IntField("Line width", s.rsiWidth) { change(s.copy(rsiWidth = it)) }

        SettingsSection("Stochastic")
        IntField("%K length", s.stochKLength) { change(s.copy(stochKLength = it)) }
        IntField("%K smoothing", s.stochKSmooth) { change(s.copy(stochKSmooth = it)) }
        IntField("%D smoothing", s.stochDSmooth) { change(s.copy(stochDSmooth = it)) }
        SwitchRow("Show %D line", s.stochShowD) { change(s.copy(stochShowD = it)) }
        ColorField("%K color", s.stochKColor) { change(s.copy(stochKColor = it)) }
        ColorField("%D color", s.stochDColor) { change(s.copy(stochDColor = it)) }
        SwitchRow("Show levels", s.stochLevels) { change(s.copy(stochLevels = it)) }
        IntField("Upper level", s.stochUpper) { change(s.copy(stochUpper = it)) }
        IntField("Lower level", s.stochLower) { change(s.copy(stochLower = it)) }
        IntField("Line width", s.stochWidth) { change(s.copy(stochWidth = it)) }

        SettingsSection("Momentum")
        IntField("Length", s.momLength) { change(s.copy(momLength = it)) }
        ChoicePicker("Source", s.momSource, PriceSource.values().toList(), { it.label }) { change(s.copy(momSource = it)) }
        SwitchRow("Show zero line", s.momZero) { change(s.copy(momZero = it)) }
        SwitchRow("Show levels", s.momLevels) { change(s.copy(momLevels = it)) }
        IntField("Upper level", s.momUpper) { change(s.copy(momUpper = it)) }
        IntField("Lower level", s.momLower) { change(s.copy(momLower = it)) }
        ColorField("Line color", s.momColor) { change(s.copy(momColor = it)) }
        IntField("Line width", s.momWidth) { change(s.copy(momWidth = it)) }

        SettingsSection("MACD")
        IntField("Fast length", s.macdFast) { change(s.copy(macdFast = it)) }
        IntField("Slow length", s.macdSlow) { change(s.copy(macdSlow = it)) }
        IntField("Signal length", s.macdSignal) { change(s.copy(macdSignal = it)) }
        ChoicePicker("Source", s.macdSource, PriceSource.values().toList(), { it.label }) { change(s.copy(macdSource = it)) }
        ChoicePicker("Oscillator MA type", s.macdOscMa, MaType.values().toList(), { it.label }) { change(s.copy(macdOscMa = it)) }
        ChoicePicker("Signal MA type", s.macdSignalMa, MaType.values().toList(), { it.label }) { change(s.copy(macdSignalMa = it)) }
        SwitchRow("Show histogram", s.macdShowHist) { change(s.copy(macdShowHist = it)) }
        ColorField("MACD color", s.macdColor) { change(s.copy(macdColor = it)) }
        ColorField("Signal color", s.macdSignalColor) { change(s.copy(macdSignalColor = it)) }
        ColorField("Histogram up color", s.histUpColor) { change(s.copy(histUpColor = it)) }
        ColorField("Histogram down color", s.histDownColor) { change(s.copy(histDownColor = it)) }
        IntField("Line width", s.macdWidth) { change(s.copy(macdWidth = it)) }

        SettingsSection("Chart heights (dp)")
        IntField("Price chart", s.priceHeight) { change(s.copy(priceHeight = it)) }
        IntField("RSI chart", s.rsiHeight) { change(s.copy(rsiHeight = it)) }
        IntField("Stochastic chart", s.stochHeight) { change(s.copy(stochHeight = it)) }
        IntField("Momentum chart", s.momHeight) { change(s.copy(momHeight = it)) }
        IntField("MACD chart", s.macdHeight) { change(s.copy(macdHeight = it)) }
    }
}

@Composable
private fun SettingsSection(title: String) {
    Text(
        title,
        fontWeight = FontWeight.Bold,
        color = Color.Blue,
        modifier = Modifier.padding(top = 12.dp)
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun IntField(label: String, value: Int, onValue: (Int) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { t ->
            val digits = t.filter { it.isDigit() }.take(5)
            text = digits
            digits.toIntOrNull()?.let(onValue)
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun DecimalField(label: String, value: String, onValue: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    OutlinedTextField(
        value = text,
        onValueChange = { t ->
            val clean = t.filter { it.isDigit() || it == '.' }.take(12)
            text = clean
            if (clean.toDoubleOrNull() != null) onValue(clean)
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ColorField(label: String, value: String, onValue: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    var showPicker by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { t ->
                text = t
                if (isValidColor(t)) onValue(t)
            },
            label = { Text("$label (#RRGGBB)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Box(
            Modifier.padding(start = 8.dp).size(36.dp)
                .background(Color(colorOr(value, 0xFF000000.toInt())))
                .clickable { showPicker = true }
        )
    }
    if (showPicker) {
        ColorPickerDialog(
            initialHex = value,
            onDismiss = { showPicker = false },
            onConfirm = { hex ->
                text = hex
                onValue(hex)
                showPicker = false
            }
        )
    }
}
@Composable
private fun <T> ChoicePicker(
    label: String,
    current: T,
    options: List<T>,
    text: (T) -> String,
    onChange: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Box {
            OutlinedButton(onClick = { expanded = true }) { Text(text(current)) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(text(option)) },
                        onClick = {
                            onChange(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
