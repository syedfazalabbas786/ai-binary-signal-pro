package com.example.aibinarysignalpro

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val Bg = Color(0xFF090D16)
private val Panel = Color(0xFF121927)
private val PanelInner = Color(0xFF0C121D)
private val Neon = Color(0xFFD7FF3F)
private val Mint = Color(0xFF45D6A3)
private val Coral = Color(0xFFFF6B6B)
private val Blue = Color(0xFF6AA8FF)
private val Amber = Color(0xFFFFD18A)
private val Muted = Color(0xFF8E9BB0)
private val BorderCol = Color(0xFF232E42)

data class Candle(
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double
)

data class ChartPhotoSummary(
    val greenPercent: Int,
    val redPercent: Int,
    val detectedSamples: Int,
    val visibleSlope: String,
    val recentColor: String
)

data class AnalysisSnapshot(
    val time: String,
    val pair: String,
    val timeframe: String,
    val price: Double,
    val rsi: Double,
    val emaFast: Double,
    val emaSlow: Double,
    val macd: Double,
    val bias: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Bg,
                    surface = Panel,
                    primary = Neon
                )
            ) {
                LiveMarketApp()
            }
        }
    }
}

@Composable
fun LiveMarketApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("market_prefs", Context.MODE_PRIVATE) }

    var marketMode by remember { mutableStateOf("Crypto Live") } // "Crypto Live" | "Forex Key"
    val cryptoPairs = remember { listOf("BTC/USDT", "ETH/USDT", "SOL/USDT", "BNB/USDT") }
    val forexPairs = remember { listOf("EUR/USD", "GBP/USD", "USD/JPY", "AUD/USD") }
    val timeframes = remember { listOf("1m", "5m", "15m", "1h") }

    var selectedPair by remember { mutableStateOf("BTC/USDT") }
    var selectedTf by remember { mutableStateOf("1m") }
    var activeTab by remember { mutableStateOf("Live") } // "Live" | "Scanner" | "History"

    var candles by remember { mutableStateOf<List<Candle>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Connecting to live feed...") }
    var lastUpdated by remember { mutableStateOf("--:--:--") }
    var clock by remember { mutableStateOf("--:--:--") }

    var twelveKey by remember { mutableStateOf(prefs.getString("twelve_key", "") ?: "") }
    var showKeyDialog by remember { mutableStateOf(false) }
    var keyDraft by remember { mutableStateOf(twelveKey) }

    val history = remember { mutableStateListOf<AnalysisSnapshot>() }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    // Chart photo scanner state
    var pickedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var scanComplete by remember { mutableStateOf(false) }
    var photoSummary by remember { mutableStateOf<ChartPhotoSummary?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)?.let { raw ->
                                Pair(raw.asImageBitmap(), analyzeChartBitmap(raw))
                            }
                        }
                    }.getOrNull()
                }
                if (result != null) {
                    pickedBitmap = result.first
                    photoSummary = result.second
                    scanComplete = false
                    isScanning = true
                    delay(1900)
                    isScanning = false
                    scanComplete = true
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            clock = timeFmt.format(Date())
            delay(1000)
        }
    }

    fun loadMarketData() {
        scope.launch {
            isLoading = true
            statusText = "Fetching $selectedPair ($selectedTf)..."
            val result = withContext(Dispatchers.IO) {
                if (marketMode == "Crypto Live") {
                    fetchBinanceCandles(selectedPair.replace("/", ""), selectedTf)
                } else {
                    if (twelveKey.isBlank()) {
                        Result.failure(Exception("Add free Twelve Data API key for live Forex"))
                    } else {
                        fetchTwelveDataCandles(selectedPair, selectedTf, twelveKey.trim())
                    }
                }
            }
            result.onSuccess { list ->
                candles = list
                lastUpdated = timeFmt.format(Date())
                statusText = if (marketMode == "Crypto Live") "Live • Binance Public Feed" else "Live • Twelve Data"
                if (list.size >= 26) {
                    val closes = list.map { it.close }
                    val rsi = calculateRsi(closes, 14)
                    val ema9 = calculateEma(closes, 9)
                    val ema21 = calculateEma(closes, 21)
                    val macd = calculateEma(closes, 12) - calculateEma(closes, 26)
                    val bias = determineBias(rsi, ema9, ema21, macd)
                    history.add(
                        0,
                        AnalysisSnapshot(
                            time = lastUpdated,
                            pair = selectedPair,
                            timeframe = selectedTf,
                            price = closes.last(),
                            rsi = rsi,
                            emaFast = ema9,
                            emaSlow = ema21,
                            macd = macd,
                            bias = bias
                        )
                    )
                    if (history.size > 20) history.removeAt(history.lastIndex)
                }
            }.onFailure { err ->
                statusText = err.message ?: "Unable to fetch live data"
            }
            isLoading = false
        }
    }

    LaunchedEffect(selectedPair, selectedTf, marketMode, twelveKey) {
        loadMarketData()
    }

    // Derived live indicators
    val closes = remember(candles) { candles.map { it.close } }
    val lastPrice = closes.lastOrNull() ?: 0.0
    val rsi = remember(closes) { if (closes.size >= 15) calculateRsi(closes, 14) else 50.0 }
    val ema9 = remember(closes) { if (closes.size >= 9) calculateEma(closes, 9) else lastPrice }
    val ema21 = remember(closes) { if (closes.size >= 21) calculateEma(closes, 21) else lastPrice }
    val macd = remember(closes) { if (closes.size >= 26) calculateEma(closes, 12) - calculateEma(closes, 26) else 0.0 }
    val bias = remember(rsi, ema9, ema21, macd, closes) {
        if (closes.size >= 26) determineBias(rsi, ema9, ema21, macd) else "Waiting"
    }
    val biasColor = when {
        bias.contains("Bullish") -> Mint
        bias.contains("Bearish") -> Coral
        else -> Blue
    }

    if (showKeyDialog) {
        AlertDialog(
            onDismissRequest = { showKeyDialog = false },
            containerColor = Panel,
            title = { Text("Twelve Data API Key", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Forex live candles ke liye Twelve Data ki free API key yahan paste karein. Crypto pairs bina key ke chalte hain.",
                        color = Muted,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = { Text("API Key") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    twelveKey = keyDraft.trim()
                    prefs.edit().putString("twelve_key", twelveKey).apply()
                    showKeyDialog = false
                }) { Text("Save", color = Neon) }
            },
            dismissButton = {
                TextButton(onClick = { showKeyDialog = false }) { Text("Cancel", color = Muted) }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "AI BINARY",
                    color = Neon,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Text(
                    "LIVE ANALYSIS PRO",
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Text(clock, color = Muted, fontSize = 12.sp)
        }

        // Top Navigation Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Live", "Scanner", "History").forEach { tabName ->
                PillButton(
                    text = tabName,
                    selected = activeTab == tabName,
                    modifier = Modifier.weight(1f),
                    activeColor = Neon,
                    activeText = Color.Black
                ) { activeTab = tabName }
            }
        }

        when (activeTab) {
            "Live" -> {
                // Market Type Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PillButton(
                        text = "Crypto (No Key)",
                        selected = marketMode == "Crypto Live",
                        modifier = Modifier.weight(1f),
                        activeColor = Mint,
                        activeText = Color.Black
                    ) {
                        marketMode = "Crypto Live"
                        selectedPair = cryptoPairs.first()
                    }
                    PillButton(
                        text = "Forex (API Key)",
                        selected = marketMode == "Forex Key",
                        modifier = Modifier.weight(1f),
                        activeColor = Blue,
                        activeText = Color.Black
                    ) {
                        marketMode = "Forex Key"
                        selectedPair = forexPairs.first()
                        if (twelveKey.isBlank()) showKeyDialog = true
                    }
                }

                // Pair Selector — equal weights prevent clipping on 720px screen
                val activePairs = if (marketMode == "Crypto Live") cryptoPairs else forexPairs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activePairs.forEach { p ->
                        val shortLabel = if (p.endsWith("USDT")) p.removeSuffix("USDT").removeSuffix("/") else p
                        PillButton(
                            text = shortLabel,
                            selected = selectedPair == p,
                            modifier = Modifier.weight(1f),
                            activeColor = Color(0xFF26334B),
                            activeText = Color.White,
                            fontSize = 11.sp
                        ) { selectedPair = p }
                    }
                }

                // Timeframe Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    timeframes.forEach { tf ->
                        PillButton(
                            text = tf,
                            selected = selectedTf == tf,
                            modifier = Modifier.weight(1f),
                            activeColor = Color(0xFF26334B),
                            activeText = Neon,
                            fontSize = 11.sp
                        ) { selectedTf = tf }
                    }
                }

                // Main Live Chart Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(selectedPair, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(statusText, color = Muted, fontSize = 11.sp)
                            }
                            if (marketMode == "Forex Key") {
                                TextButton(onClick = { showKeyDialog = true }) {
                                    Text("API Key", color = Blue, fontSize = 11.sp)
                                }
                            }
                            IconButton(onClick = { loadMarketData() }) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        color = Neon,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Neon)
                                }
                            }
                        }

                        if (candles.isNotEmpty()) {
                            CandlestickChart(candles = candles.takeLast(32))
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(175.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(PanelInner),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    if (isLoading) "Loading live candles..." else statusText,
                                    color = Muted,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }

                        // Summary Metrics
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MetricBox("LIVE PRICE", formatPrice(lastPrice), Color.White)
                            MetricBox("TECH BIAS", bias, biasColor)
                            MetricBox("UPDATED", lastUpdated, Muted)
                        }

                        Button(
                            onClick = { loadMarketData() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Neon, contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("NEW LIVE ANALYSIS", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                    }
                }

                // Calculated Indicators Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IndicatorBox(
                        Modifier.weight(1f),
                        "RSI (14)",
                        String.format(Locale.US, "%.1f", rsi),
                        when {
                            rsi >= 70 -> "Overbought zone"
                            rsi <= 30 -> "Oversold zone"
                            else -> "Neutral momentum"
                        },
                        if (rsi >= 70) Coral else if (rsi <= 30) Mint else Blue
                    )
                    IndicatorBox(
                        Modifier.weight(1f),
                        "EMA (9 / 21)",
                        if (ema9 >= ema21) "9 > 21" else "9 < 21",
                        if (ema9 >= ema21) "Short-term bullish" else "Short-term bearish",
                        if (ema9 >= ema21) Mint else Coral
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IndicatorBox(
                        Modifier.weight(1f),
                        "MACD (12,26)",
                        String.format(Locale.US, "%+.4f", macd),
                        if (macd >= 0) "Positive spread" else "Negative spread",
                        if (macd >= 0) Mint else Coral
                    )
                    IndicatorBox(
                        Modifier.weight(1f),
                        "CANDLES",
                        "${candles.size}",
                        "Loaded live bars",
                        Blue
                    )
                }
            }

            "Scanner" -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Chart Photo Scanner", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Gallery se kisi bhi chart ka screenshot select karein — educational scan overlay aur review checklist ke liye.",
                            color = Muted,
                            fontSize = 12.sp
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(PanelInner)
                                .border(1.dp, BorderCol, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (pickedBitmap != null) {
                                Image(
                                    bitmap = pickedBitmap!!,
                                    contentDescription = "Selected chart",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                                if (isScanning) {
                                    ScanOverlay()
                                }
                            } else {
                                Text(
                                    "No chart photo selected",
                                    color = Muted,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { imagePicker.launch("image/*") },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Neon, contentColor = Color.Black),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("CHOOSE CHART PHOTO", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            if (pickedBitmap != null) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            scanComplete = false
                                            isScanning = true
                                            delay(2000)
                                            isScanning = false
                                            scanComplete = true
                                        }
                                    },
                                    modifier = Modifier.height(44.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("RE-SCAN", color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }

                        if (scanComplete && photoSummary != null) {
                            val s = photoSummary!!
                            Card(
                                colors = CardDefaults.cardColors(containerColor = PanelInner),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Visual Candle Analysis (Photo Only)", color = Neon, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    if (s.detectedSamples < 15) {
                                        Text(
                                            "Clear green/red candles kam detect hue. Dark background par saaf chart screenshot try karein.",
                                            color = Amber,
                                            fontSize = 12.sp
                                        )
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Green candles: ${s.greenPercent}%", color = Mint, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text("Red candles: ${s.redPercent}%", color = Coral, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                        // Visual ratio bar
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(BorderCol)
                                        ) {
                                            if (s.greenPercent > 0) {
                                                Box(
                                                    Modifier
                                                        .weight(s.greenPercent.toFloat())
                                                        .fillMaxSize()
                                                        .background(Mint)
                                                )
                                            }
                                            if (s.redPercent > 0) {
                                                Box(
                                                    Modifier
                                                        .weight(s.redPercent.toFloat())
                                                        .fillMaxSize()
                                                        .background(Coral)
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            MetricBox("VISIBLE SLOPE", s.visibleSlope, Blue)
                                            MetricBox("RIGHT-EDGE COLOR", s.recentColor, if (s.recentColor.contains("Green")) Mint else if (s.recentColor.contains("Red")) Coral else Muted)
                                        }
                                    }
                                    Text(
                                        "Educational visual summary of past candles only — NOT a future price prediction or BUY/SELL trading signal.",
                                        color = Amber,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            "History" -> {
                if (history.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("No analysis logged yet", color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text("Live tab par 'NEW LIVE ANALYSIS' dabayein to snapshots yahan save honge.", color = Muted, fontSize = 12.sp)
                        }
                    }
                } else {
                    history.forEach { item ->
                        val c = when {
                            item.bias.contains("Bullish") -> Mint
                            item.bias.contains("Bearish") -> Coral
                            else -> Blue
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Panel),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("${item.pair} · ${item.timeframe}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("${item.time}  |  RSI ${String.format(Locale.US, "%.1f", item.rsi)}", color = Muted, fontSize = 11.sp)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(formatPrice(item.price), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(item.bias, color = c, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        Text(
            "Educational market analysis only · No guaranteed signals or trade execution",
            color = Muted,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 10.dp)
        )
    }
}

@Composable
fun PillButton(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    activeColor: Color = Neon,
    activeText: Color = Color.Black,
    fontSize: androidx.compose.ui.unit.TextUnit = 12.sp,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) activeColor else Panel)
            .border(1.dp, if (selected) activeColor else BorderCol, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) activeText else Muted,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun MetricBox(label: String, value: String, color: Color) {
    Column {
        Text(label, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(value, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun IndicatorBox(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    subtitle: String,
    accent: Color
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(title, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(value, color = accent, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
fun CandlestickChart(candles: List<Candle>) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(175.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(PanelInner)
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        for (i in 1..3) {
            val gy = size.height * (i / 4f)
            drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, gy), Offset(size.width, gy), 1f, pathEffect = dash)
        }

        val maxH = candles.maxOf { it.high }
        val minL = candles.minOf { it.low }
        val range = (maxH - minL).takeIf { it > 0.0 } ?: 1.0
        val slotW = size.width / candles.size.coerceAtLeast(1)
        val bodyW = (slotW * 0.62f).coerceAtLeast(3f)

        candles.forEachIndexed { idx, c ->
            val cx = idx * slotW + slotW / 2f
            val yHigh = ((maxH - c.high) / range * size.height).toFloat()
            val yLow = ((maxH - c.low) / range * size.height).toFloat()
            val yOpen = ((maxH - c.open) / range * size.height).toFloat()
            val yClose = ((maxH - c.close) / range * size.height).toFloat()
            val col = if (c.close >= c.open) Mint else Coral

            drawLine(col, Offset(cx, yHigh), Offset(cx, yLow), strokeWidth = 2f)
            val top = minOf(yOpen, yClose)
            val h = abs(yClose - yOpen).coerceAtLeast(2.5f)
            drawRect(col, topLeft = Offset(cx - bodyW / 2f, top), size = Size(bodyW, h))
        }
    }
}

@Composable
fun ScanOverlay() {
    val transition = rememberInfiniteTransition(label = "scan")
    val yFrac by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scanY"
    )
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(Color.Black.copy(alpha = 0.25f))
        val y = size.height * yFrac
        drawLine(Neon, Offset(0f, y), Offset(size.width, y), strokeWidth = 4f)
        drawRect(Neon.copy(alpha = 0.14f), Offset(0f, (y - 26f).coerceAtLeast(0f)), Size(size.width, 26f))
    }
}

private fun formatPrice(p: Double): String {
    if (p == 0.0) return "--"
    return when {
        p >= 1000 -> String.format(Locale.US, "%.2f", p)
        p >= 10 -> String.format(Locale.US, "%.3f", p)
        else -> String.format(Locale.US, "%.5f", p)
    }
}

private fun determineBias(rsi: Double, ema9: Double, ema21: Double, macd: Double): String {
    var score = 0
    if (ema9 > ema21) score++ else score--
    if (macd > 0) score++ else score--
    if (rsi in 52.0..70.0) score++ else if (rsi in 30.0..48.0) score--
    return when {
        score >= 2 -> "Bullish Bias"
        score <= -2 -> "Bearish Bias"
        else -> "Neutral / Mixed"
    }
}

private fun calculateEma(values: List<Double>, period: Int): Double {
    val k = 2.0 / (period + 1.0)
    var ema = values.first()
    for (i in 1 until values.size) {
        ema = values[i] * k + ema * (1.0 - k)
    }
    return ema
}

private fun calculateRsi(values: List<Double>, period: Int): Double {
    var gains = 0.0
    var losses = 0.0
    val start = (values.size - period - 1).coerceAtLeast(0)
    for (i in start + 1 until values.size) {
        val diff = values[i] - values[i - 1]
        if (diff >= 0) gains += diff else losses -= diff
    }
    val avgGain = gains / period
    val avgLoss = losses / period
    if (avgLoss == 0.0) return 100.0
    val rs = avgGain / avgLoss
    return 100.0 - (100.0 / (1.0 + rs))
}

private fun fetchBinanceCandles(symbol: String, interval: String): Result<List<Candle>> = runCatching {
    val url = URL("https://api.binance.com/api/v3/klines?symbol=$symbol&interval=$interval&limit=45")
    val conn = (url.openConnection() as HttpURLConnection).apply {
        connectTimeout = 8000
        readTimeout = 8000
        requestMethod = "GET"
    }
    try {
        val body = conn.inputStream.bufferedReader().readText()
        val arr = JSONArray(body)
        val out = ArrayList<Candle>(arr.length())
        for (i in 0 until arr.length()) {
            val row = arr.getJSONArray(i)
            out.add(
                Candle(
                    open = row.getString(1).toDouble(),
                    high = row.getString(2).toDouble(),
                    low = row.getString(3).toDouble(),
                    close = row.getString(4).toDouble()
                )
            )
        }
        out
    } finally {
        conn.disconnect()
    }
}

private fun fetchTwelveDataCandles(symbol: String, interval: String, apiKey: String): Result<List<Candle>> = runCatching {
    val tdInterval = when (interval) {
        "1m" -> "1min"
        "5m" -> "5min"
        "15m" -> "15min"
        else -> "1h"
    }
    val url = URL("https://api.twelvedata.com/time_series?symbol=$symbol&interval=$tdInterval&outputsize=45&apikey=$apiKey")
    val conn = (url.openConnection() as HttpURLConnection).apply {
        connectTimeout = 8000
        readTimeout = 8000
        requestMethod = "GET"
    }
    try {
        val body = conn.inputStream.bufferedReader().readText()
        val obj = JSONObject(body)
        if (obj.has("message") && !obj.has("values")) {
            error(obj.getString("message"))
        }
        val values = obj.getJSONArray("values")
        val out = ArrayList<Candle>(values.length())
        for (i in values.length() - 1 downTo 0) {
            val row = values.getJSONObject(i)
            out.add(
                Candle(
                    open = row.getString("open").toDouble(),
                    high = row.getString("high").toDouble(),
                    low = row.getString("low").toDouble(),
                    close = row.getString("close").toDouble()
                )
            )
        }
        out
    } finally {
        conn.disconnect()
    }
}

private fun analyzeChartBitmap(bitmap: Bitmap): ChartPhotoSummary {
    val w = bitmap.width
    val h = bitmap.height
    val startX = (w * 0.08f).toInt()
    val endX = (w * 0.92f).toInt().coerceAtLeast(startX + 1)
    val startY = (h * 0.12f).toInt()
    val endY = (h * 0.88f).toInt().coerceAtLeast(startY + 1)
    val stepX = ((endX - startX) / 90).coerceAtLeast(1)
    val stepY = ((endY - startY) / 70).coerceAtLeast(1)

    var greenCount = 0
    var redCount = 0
    var recentGreen = 0
    var recentRed = 0
    var leftYSum = 0.0
    var leftYCount = 0
    var rightYSum = 0.0
    var rightYCount = 0

    val leftCutoff = startX + ((endX - startX) * 0.35f).toInt()
    val rightCutoff = startX + ((endX - startX) * 0.65f).toInt()

    var y = startY
    while (y < endY) {
        var x = startX
        while (x < endX) {
            val px = bitmap.getPixel(x, y)
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            val isGreen = g > 110 && g > r + 28 && g > b + 12
            val isRed = r > 120 && r > g + 30 && r > b + 20

            if (isGreen || isRed) {
                if (isGreen) greenCount++ else redCount++
                if (x <= leftCutoff) {
                    leftYSum += y
                    leftYCount++
                } else if (x >= rightCutoff) {
                    rightYSum += y
                    rightYCount++
                    if (isGreen) recentGreen++ else recentRed++
                }
            }
            x += stepX
        }
        y += stepY
    }

    val total = greenCount + redCount
    if (total == 0) {
        return ChartPhotoSummary(0, 0, 0, "Not clear", "Mixed")
    }
    val greenPct = ((greenCount * 100.0) / total).toInt().coerceIn(0, 100)
    val redPct = (100 - greenPct).coerceIn(0, 100)

    val visibleSlope = if (leftYCount >= 5 && rightYCount >= 5) {
        val leftAvgY = leftYSum / leftYCount
        val rightAvgY = rightYSum / rightYCount
        val delta = (leftAvgY - rightAvgY) / h.toFloat() // positive = moved upward on screen
        when {
            delta > 0.04f -> "Upward"
            delta < -0.04f -> "Downward"
            else -> "Sideways"
        }
    } else {
        "Unclear"
    }

    val recentColor = when {
        recentGreen > recentRed * 1.25 -> "Mostly Green"
        recentRed > recentGreen * 1.25 -> "Mostly Red"
        else -> "Mixed"
    }

    return ChartPhotoSummary(
        greenPercent = greenPct,
        redPercent = redPct,
        detectedSamples = total,
        visibleSlope = visibleSlope,
        recentColor = recentColor
    )
}
