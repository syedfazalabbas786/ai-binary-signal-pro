package com.example.aibinarysignalpro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin

private val Bg = Color(0xFF0B1020)
private val Panel = Color(0xFF151E32)
private val Mint = Color(0xFF45D6A3)
private val Blue = Color(0xFF6AA8FF)
private val Coral = Color(0xFFFF8A8A)
private val Amber = Color(0xFFFFD18A)
private val Muted = Color(0xFF9AA8BD)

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
                    primary = Mint
                )
            ) {
                Dashboard()
            }
        }
    }
}

@Composable
fun Dashboard() {
    var pair by remember { mutableStateOf("EUR/USD") }
    var period by remember { mutableStateOf("1 min") }
    var refreshed by remember { mutableIntStateOf(0) }
    var tab by remember { mutableStateOf("Overview") }
    var clock by remember { mutableStateOf("--:--:--") }

    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    LaunchedEffect(Unit) {
        while (true) {
            clock = timeFormat.format(Date())
            delay(1000)
        }
    }

    val pairs = remember { listOf("EUR/USD", "GBP/USD", "USD/JPY", "AUD/USD") }
    val periods = remember { listOf("1 min", "5 min", "15 min", "1 hr") }
    val seed = refreshed + pair.length + periods.indexOf(period) * 3
    val trend = when (seed % 3) {
        0 -> "Sideways"
        1 -> "Upward"
        else -> "Downward"
    }
    val trendColor = when (trend) {
        "Upward" -> Mint
        "Downward" -> Coral
        else -> Blue
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "AI BINARY",
                    color = Mint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Text(
                    "SIGNAL PRO",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Text(clock, color = Muted, fontSize = 13.sp)
        }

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
                    Text(
                        "Market overview",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { refreshed++ }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Mint)
                    }
                }
                Text(
                    "Educational market dashboard · no trade execution",
                    color = Muted,
                    fontSize = 12.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pairs.forEach { item ->
                        FilterChip(
                            selected = pair == item,
                            onClick = { pair = item },
                            label = { Text(item, fontSize = 11.sp, maxLines = 1) }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    periods.forEach { item ->
                        FilterChip(
                            selected = period == item,
                            onClick = { period = item },
                            label = { Text(item, fontSize = 11.sp, maxLines = 1) }
                        )
                    }
                }
                MiniChart(seed = seed)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Metric("PAIR", pair, Blue)
                    Metric("TREND", trend, trendColor)
                    Metric("PERIOD", period, Color.White)
                }
            }
        }

        Text(
            "Technical indicators",
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IndicatorCard(Modifier.weight(1f), "RSI", "Learning view", "Momentum concept")
            IndicatorCard(Modifier.weight(1f), "MACD", "Learning view", "Trend momentum")
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IndicatorCard(Modifier.weight(1f), "EMA", "Learning view", "Moving average")
            IndicatorCard(Modifier.weight(1f), "Volatility", "Not connected", "Needs live data feed")
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Panel),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Data connection", color = Color.White, fontWeight = FontWeight.Bold)
                Text(
                    "This starter app uses sample chart movement. Connect a licensed market-data provider to display real-time prices.",
                    color = Muted,
                    fontSize = 13.sp
                )
                Text(
                    "Quotex and Pocket Option are not connected. No CALL/PUT instructions, accuracy claims, or automatic trades are generated.",
                    color = Amber,
                    fontSize = 12.sp
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Overview", "Learn", "History").forEach { item ->
                FilterChip(
                    selected = tab == item,
                    onClick = { tab = item },
                    label = { Text(item, maxLines = 1) }
                )
            }
        }

        when (tab) {
            "Learn" -> {
                InfoCard(
                    "RSI",
                    "Relative Strength Index is a momentum indicator. Learn how traders interpret it; it does not predict the next price move."
                )
                InfoCard(
                    "MACD",
                    "Moving Average Convergence Divergence compares moving averages to study momentum and possible trend changes."
                )
                InfoCard(
                    "EMA",
                    "Exponential Moving Average gives more weight to recent prices and can help visualize trend direction."
                )
                InfoCard(
                    "Risk management",
                    "Educational note: technical indicators can be wrong. Studying chart structure and risk limits helps avoid emotional decisions."
                )
            }
            "History" -> {
                InfoCard(
                    "Sample history",
                    "No live or historical provider is connected yet. Once a data source is configured, this section can display timestamped observations."
                )
            }
            else -> {
                InfoCard(
                    "Welcome",
                    "Choose a currency pair and timeframe to explore the sample chart. The displayed trend is illustrative only, not a trading recommendation."
                )
            }
        }

        Text(
            "For education only · Market data not connected",
            color = Muted,
            fontSize = 11.sp,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 4.dp, bottom = 10.dp)
        )
    }
}

@Composable
fun Metric(label: String, value: String, color: Color) {
    Column {
        Text(label, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(value, color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun MiniChart(seed: Int) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(145.dp)
            .background(Color(0xFF10182A), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        val gridColor = Color.White.copy(alpha = 0.08f)
        for (g in 1..3) {
            val gy = size.height * (g / 4f)
            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f, pathEffect = dash)
        }

        val points = 42
        val step = size.width / (points - 1)
        var previous = Offset(0f, size.height * 0.55f)
        for (i in 1 until points) {
            val x = i * step
            val wave = sin((i + seed) * 0.48).toFloat() * size.height * 0.14f
            val drift = ((i % 7) - 3) * size.height * 0.013f
            val y = (size.height * 0.52f - wave - drift).coerceIn(8f, size.height - 8f)
            val next = Offset(x, y)
            drawLine(
                color = if (y < previous.y) Mint else Coral,
                start = previous,
                end = next,
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
            previous = next
        }
    }
}

@Composable
fun IndicatorCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    detail: String
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, color = Mint, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(value, color = Color.White, fontSize = 12.sp)
            Text(detail, color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
fun InfoCard(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold)
            Text(body, color = Muted, fontSize = 13.sp)
        }
    }
}
