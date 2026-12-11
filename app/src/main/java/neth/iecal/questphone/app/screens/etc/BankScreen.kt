package neth.iecal.questphone.app.screens.etc

import androidx.compose.foundation.BorderStroke

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import neth.iecal.questphone.backed.repositories.UserRepository
import nethical.questphone.data.StockHolding
import nethical.questphone.data.TradeTransaction
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.roundToInt

// ══════════════════════════════════════════════════════════════════════════════
//  Virtual Stock Data
// ══════════════════════════════════════════════════════════════════════════════

data class VirtualStock(
    val symbol: String,
    val name: String,
    val sector: String,
    val basePrice: Float,
    val volatility: Float,   // per-tick std-dev as fraction of price
    val beta: Float = 1f     // sensitivity to market temperature
)

data class VirtualQuote(
    val stock: VirtualStock,
    val price: Float,
    val openPrice: Float     // price when session started (for % change)
) {
    val symbol     get() = stock.symbol
    val name       get() = stock.name
    val change     get() = price - openPrice
    val changePct  get() = if (openPrice > 0f) (change / openPrice) * 100f else 0f
    val circuitHalted get() = abs(changePct) >= 20f
}

// ══════════════════════════════════════════════════════════════════════════════
//  Stock Generator — 100 procedural stocks, seeded so names are stable
// ══════════════════════════════════════════════════════════════════════════════

object StockGenerator {
    private val prefixes = listOf(
        "Quest","Nexus","Forge","Arc","Nova","Titan","Apex","Vex","Lux","Orb",
        "Flux","Zeta","Kron","Mira","Pyro","Cryo","Echo","Void","Prism","Dusk",
        "Solr","Aeon","Byte","Core","Drift","Edge","Fuse","Grid","Helix","Ion"
    )
    private val suffixes = listOf(
        "Corp","Inc","AI","Tech","Capital","Energy","Systems","Labs","Dynamics","Works"
    )
    private val sectors = listOf(
        "Technology","Finance","Crypto","Gaming","Energy",
        "Auto","Healthcare","Retail","Defense","Media"
    )

    val stocks: List<VirtualStock> by lazy {
        val rng = java.util.Random(0xDEADBEEFL)
        (0 until 100).map { i ->
            val prefix  = prefixes[i % prefixes.size]
            val suffix  = suffixes[i % suffixes.size]
            val sector  = sectors[i % sectors.size]
            // Unique 4-5 char symbol: first 3 of prefix + index char
            val sym = (prefix.take(3) + (if (i < 10) "$i" else "${('A' + i % 26)}")).uppercase()
            VirtualStock(
                symbol    = sym,
                name      = "$prefix $suffix",
                sector    = sector,
                basePrice = 10f + rng.nextFloat() * 4990f,
                volatility= 0.003f + rng.nextFloat() * 0.022f,
                beta      = 0.3f + rng.nextFloat() * 1.7f
            )
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
//  Temperature-Based Simulation
//  · temperature (0..1): shared market mood — same value seen by every stock
//  · Each stock has its OWN Random seeded by symbol hash — uncorrelated noise
//  · Simulation only advances when the screen is open (no time-based drift)
// ══════════════════════════════════════════════════════════════════════════════

data class SimState(
    val temperature: Float = 0.5f,                 // 0=bear … 1=bull
    val prices:  Map<String, Float> = emptyMap(),  // current price per symbol
    val history: Map<String, List<Float>> = emptyMap(), // in-session chart history
    val openPrices: Map<String, Float> = emptyMap()
)

val Float.marketLabel get() = when {
    this >= 0.75f -> "Bull Run"
    this >= 0.55f -> "Bullish"
    this >= 0.45f -> "Neutral"
    this >= 0.25f -> "Bearish"
    else          -> "Bear Crash"
}
val Float.tempColor get() = when {
    this >= 0.65f -> Color(0xFF2E7D32)
    this >= 0.45f -> Color(0xFFF9A825)
    else          -> Color(0xFFC62828)
}

// Per-stock seeded Random — deterministic seed per symbol, independent randomness
private val stockRngs = mutableMapOf<String, java.util.Random>()
private fun rngFor(symbol: String) =
    stockRngs.getOrPut(symbol) { java.util.Random(symbol.hashCode().toLong()) }

// Shared temperature Random — same sequence for all, changes every tick
private val tempRng = java.util.Random(0xCAFEBABEL)

fun nextTemperature(current: Float): Float {
    val delta = (tempRng.nextGaussian() * 0.03).toFloat()
    return (current + delta).coerceIn(0f, 1f)
}

fun nextPrice(stock: VirtualStock, currentPrice: Float, temp: Float): Float {
    val rng = rngFor(stock.symbol)
    // Market return driven by temperature (shared across all stocks)
    val marketReturn = (temp - 0.5f) * 0.004f * stock.beta
    // Individual stock noise (independent per stock)
    val idioReturn = rng.nextGaussian().toFloat() * stock.volatility
    return (currentPrice * (1f + marketReturn + idioReturn))
        .coerceAtLeast(stock.basePrice * 0.01f)
}

// ══════════════════════════════════════════════════════════════════════════════
//  ViewModel
// ══════════════════════════════════════════════════════════════════════════════

const val BROKERAGE_PCT  = 0.001f
const val MIN_TRADE_GC   = 1
const val CIRCUIT_LIMIT  = 20f
const val TICK_MS        = 3_000L    // price update every 3 seconds
const val MAX_HISTORY    = 150       // points kept per stock for chart

fun brokerageFee(gc: Int) = (gc * BROKERAGE_PCT).roundToInt().coerceAtLeast(1)

sealed class BuySellResult {
    data class Success(val qty: Float, val fee: Int) : BuySellResult()
    data class Error(val message: String) : BuySellResult()
}

@HiltViewModel
class BankViewModel @Inject constructor(val userRepository: UserRepository) : ViewModel() {

    val coinsState = userRepository.coinsState.asStateFlow()

    private val _sim = MutableStateFlow(SimState())
    val sim = _sim.asStateFlow()

    private val _selected = MutableStateFlow<VirtualQuote?>(null)
    val selected = _selected.asStateFlow()

    private val _portfolioValue = MutableStateFlow(0f)
    val portfolioValue = _portfolioValue.asStateFlow()

    private var tickJob: Job? = null

    // Initialise prices — restore persisted prices so P&L survives app restarts
    init {
        val prefs = userRepository.context.getSharedPreferences("bank_sim", android.content.Context.MODE_PRIVATE)
        val today = java.time.LocalDate.now().toString()
        val savedDay = prefs.getString("session_date", "") ?: ""
        val isNewDay = savedDay != today

        val restoredPrices = StockGenerator.stocks.associate { s ->
            val saved = prefs.getFloat("price_${s.symbol}", -1f)
            s.symbol to if (saved > 0f && !isNewDay) saved else s.basePrice
        }

        // Generate pre-populated history (20 warmup ticks) so chart shows immediately
        val rng = java.util.Random()
        val warmupHistory = mutableMapOf<String, MutableList<Float>>()
        var warmupPrices = restoredPrices.toMutableMap()
        var warmupTemp = 0.5f
        StockGenerator.stocks.forEach { s -> warmupHistory[s.symbol] = mutableListOf(warmupPrices[s.symbol]!!) }
        repeat(20) {
            warmupTemp = nextTemperature(warmupTemp)
            for (stock in StockGenerator.stocks) {
                val np = nextPrice(stock, warmupPrices[stock.symbol]!!, warmupTemp)
                warmupPrices[stock.symbol] = np
                warmupHistory[stock.symbol]!!.add(np)
            }
        }

        // Use today's open as open price (reset daily)
        val openPrices = if (isNewDay) restoredPrices else
            StockGenerator.stocks.associate { s ->
                s.symbol to (prefs.getFloat("open_${s.symbol}", s.basePrice))
            }

        if (isNewDay) {
            prefs.edit().putString("session_date", today).apply()
            restoredPrices.forEach { (sym, price) ->
                prefs.edit().putFloat("open_$sym", price).apply()
            }
        }

        _sim.value = SimState(
            temperature = warmupTemp,
            prices      = warmupPrices,
            openPrices  = openPrices,
            history     = warmupHistory.mapValues { it.value.toList() }
        )
    }

    private fun saveprices(prices: Map<String, Float>) {
        val prefs = userRepository.context.getSharedPreferences("bank_sim", android.content.Context.MODE_PRIVATE)
        val edit = prefs.edit()
        prices.forEach { (sym, price) -> edit.putFloat("price_$sym", price) }
        edit.apply()
    }

    // ── Simulation control ─────────────────────────────────────────────────

    fun startSim() {
        if (tickJob?.isActive == true) return
        tickJob = viewModelScope.launch {
            while (true) {
                delay(TICK_MS)
                tick()
            }
        }
    }

    fun stopSim() { tickJob?.cancel(); tickJob = null }

    private fun tick() {
        val old  = _sim.value
        val temp = nextTemperature(old.temperature)

        val newPrices  = mutableMapOf<String, Float>()
        val newHistory = mutableMapOf<String, List<Float>>()

        for (stock in StockGenerator.stocks) {
            val sym      = stock.symbol
            val oldPrice = old.prices[sym] ?: stock.basePrice
            val np       = nextPrice(stock, oldPrice, temp)
            newPrices[sym] = np
            val hist = (old.history[sym] ?: listOf(oldPrice)) + np
            newHistory[sym] = if (hist.size > MAX_HISTORY) hist.takeLast(MAX_HISTORY) else hist
        }

        _sim.value = old.copy(temperature = temp, prices = newPrices, history = newHistory)
        saveprices(newPrices)

        // Keep selected quote live
        _selected.value?.let { sel ->
            _selected.value = sel.copy(price = newPrices[sel.symbol] ?: sel.price)
        }
        recalcPortfolio(newPrices)
    }

    fun selectStock(symbol: String) {
        val stock = StockGenerator.stocks.firstOrNull { it.symbol == symbol } ?: return
        val price = _sim.value.prices[symbol] ?: stock.basePrice
        val open  = _sim.value.openPrices[symbol] ?: price
        _selected.value = VirtualQuote(stock, price, open)
    }

    fun clearSelection() { _selected.value = null }

    private fun recalcPortfolio(prices: Map<String, Float>) {
        _portfolioValue.value = userRepository.getStockHoldings().entries.sumOf { (sym, h) ->
            ((prices[sym] ?: h.avgBuyPrice) * h.quantity).toDouble()
        }.toFloat()
    }

    // ── Trading ────────────────────────────────────────────────────────────

    fun buyStock(symbol: String, gcAmount: Int): BuySellResult {
        val q = _selected.value?.takeIf { it.symbol == symbol }
            ?: return BuySellResult.Error("Stock not found")
        if (q.circuitHalted) return BuySellResult.Error("Circuit breaker — trading halted")
        if (gcAmount < MIN_TRADE_GC) return BuySellResult.Error("Minimum ◈$MIN_TRADE_GC")
        val fee   = brokerageFee(gcAmount)
        val total = gcAmount + fee
        if (total > (userRepository.coinsState.value ?: 0))
            return BuySellResult.Error("Need ◈$total (incl. ◈$fee brokerage)")
        val qty = gcAmount.toFloat() / q.price
        return if (userRepository.buyStock(symbol, q.name, qty, q.price)) {
            recalcPortfolio(_sim.value.prices); BuySellResult.Success(qty, fee)
        } else BuySellResult.Error("Transaction failed")
    }

    fun sellStock(symbol: String, qty: Float): BuySellResult {
        val q = _selected.value?.takeIf { it.symbol == symbol }
            ?: return BuySellResult.Error("Stock not found")
        if (q.circuitHalted) return BuySellResult.Error("Circuit breaker — trading halted")
        val proceeds = (qty * q.price).roundToInt()
        val fee = brokerageFee(proceeds)
        return if (userRepository.sellStock(symbol, qty, q.price)) {
            recalcPortfolio(_sim.value.prices); BuySellResult.Success(qty, fee)
        } else BuySellResult.Error("Not enough shares")
    }

    fun getHoldings(): Map<String, StockHolding>         = userRepository.getStockHoldings()
    fun getTransactions(): List<TradeTransaction>         = userRepository.getTradingTransactions()
    fun takeLoan(amount: Int)                             = userRepository.takeLoan(amount)
    fun repayLoan(amount: Int)                            = userRepository.repayLoan(amount)
    fun hasActiveLoan()                                   = userRepository.hasActiveLoan()
    fun getLoanRemaining()                                = userRepository.getLoanRemaining()
    fun getLoanAmount()                                   = userRepository.getLoanAmount()
    fun getLoanRepaidAmount()                             = userRepository.getLoanRepaidAmount()
    fun getLoanDueDate()                                  = userRepository.getLoanDueDate()
    fun getLoanPenaltyDays()                              = userRepository.getLoanPenaltyDays()
    fun isLoanStoreLocked()                               = userRepository.isLoanStoreLocked()
    fun getLoanXpPenaltyTotal()                           = userRepository.userInfo.loanXpPenaltyTotal
}

// ══════════════════════════════════════════════════════════════════════════════
//  Main BankScreen — Remastered Material 3 UI
// ══════════════════════════════════════════════════════════════════════════════

private val GainGreen = Color(0xFF2E7D32)
private val LossRed = Color(0xFFC62828)

@Composable
fun BankScreen(modifier: Modifier = Modifier, vm: BankViewModel = hiltViewModel()) {
    val cs = MaterialTheme.colorScheme
    val coins by vm.coinsState.collectAsState()
    val sim by vm.sim.collectAsState()
    val selected by vm.selected.collectAsState()
    val portfolioValue by vm.portfolioValue.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) { vm.startSim(); onDispose { vm.stopSim() } }
    BackHandler(enabled = selected != null) { vm.clearSelection() }

    if (selected != null) {
        StockDetailSheet(
            quote = selected!!,
            coins = coins ?: 0,
            history = sim.history[selected!!.symbol] ?: emptyList(),
            holding = vm.getHoldings()[selected!!.symbol],
            onBuy = { gc -> vm.buyStock(selected!!.symbol, gc) },
            onSell = { qty -> vm.sellStock(selected!!.symbol, qty) },
            onDismiss = { vm.clearSelection() }
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        // Hero balance & market temperature card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = RoundedCornerShape(18.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "AVAILABLE BALANCE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = cs.onSurfaceVariant
                    )
                    Text(
                        text = "${coins ?: 0} GC",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = cs.primary
                    )
                    if (portfolioValue > 0f) {
                        Text(
                            text = "+ %.0f GC invested".format(portfolioValue),
                            fontSize = 11.sp,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
                TemperatureGauge(temp = sim.temperature)
            }
        }

        // Segmented tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Market", "Portfolio", "Loans").forEachIndexed { i, label ->
                val active = selectedTab == i
                Surface(
                    onClick = { selectedTab = i },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) cs.primary else cs.surfaceContainerLow,
                    border = if (active) null else BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f))
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) cs.onPrimary else cs.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        AnimatedContent(targetState = selectedTab, label = "bank_tab") { tab ->
            when (tab) {
                0 -> MarketTab(sim = sim, onSelect = { vm.selectStock(it) })
                1 -> PortfolioTab(vm = vm, sim = sim)
                2 -> LoanTab(vm = vm, coins = coins ?: 0)
            }
        }
    }
}

@Composable
fun TemperatureGauge(temp: Float) {
    val cs = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SettingsBadge(text = temp.marketLabel.trim(), color = temp.tempColor)
        Box(
            modifier = Modifier
                .width(88.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(cs.surfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(temp.coerceIn(0.05f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(temp.tempColor)
            )
        }
        Text(
            text = "Market %.0f%%".format(temp * 100),
            fontSize = 10.sp,
            color = cs.onSurfaceVariant
        )
    }
}

@Composable
fun MarketTab(sim: SimState, onSelect: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var sectorFilter by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }

    val sectors = remember { listOf("All") + StockGenerator.stocks.map { it.sector }.distinct().sorted() }

    val visible = remember(sim.prices, sectorFilter, searchQuery) {
        StockGenerator.stocks
            .filter { s ->
                (sectorFilter == "All" || s.sector == sectorFilter) &&
                    (searchQuery.isBlank() ||
                        s.symbol.contains(searchQuery, ignoreCase = true) ||
                        s.name.contains(searchQuery, ignoreCase = true))
            }
            .sortedByDescending { s ->
                val p = sim.prices[s.symbol] ?: s.basePrice
                val o = sim.openPrices[s.symbol] ?: p
                abs(if (o > 0) (p - o) / o else 0f)
            }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search ${StockGenerator.stocks.size} stocks...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, null, Modifier.size(18.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, "Clear", Modifier.size(16.dp))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
        }

        item {
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(sectors) { sec ->
                    val sel = sectorFilter == sec
                    Surface(
                        onClick = { sectorFilter = sec },
                        shape = RoundedCornerShape(20.dp),
                        color = if (sel) cs.primary else cs.surfaceContainerLow,
                        border = if (sel) null else BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = sec,
                            fontSize = 12.sp,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (sel) cs.onPrimary else cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "${visible.size} stocks · live updates every ${TICK_MS / 1000}s",
                fontSize = 11.sp,
                color = cs.onSurfaceVariant
            )
        }

        items(visible, key = { it.symbol }) { stock ->
            val price = sim.prices[stock.symbol] ?: stock.basePrice
            val open = sim.openPrices[stock.symbol] ?: price
            val chgPct = if (open > 0f) (price - open) / open * 100f else 0f
            val up = chgPct >= 0
            val halted = abs(chgPct) >= CIRCUIT_LIMIT
            val color = if (halted) cs.error else if (up) GainGreen else LossRed
            val spark = sim.history[stock.symbol]?.takeLast(20) ?: emptyList()

            Surface(
                onClick = { onSelect(stock.symbol) },
                shape = RoundedCornerShape(16.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(color.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stock.symbol.take(2),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = color
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stock.symbol,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = cs.onSurface
                        )
                        Text(
                            text = stock.name,
                            fontSize = 11.sp,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stock.sector,
                            fontSize = 10.sp,
                            color = cs.primary
                        )
                    }

                    if (spark.size >= 2) {
                        MiniSparkline(
                            prices = spark,
                            color = color,
                            modifier = Modifier
                                .width(52.dp)
                                .height(26.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "%.2f".format(price),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = cs.onSurface
                        )
                        if (halted) {
                            Text("HALT", fontSize = 10.sp, color = cs.error, fontWeight = FontWeight.Bold)
                        } else {
                            Text(
                                text = "%s%.2f%%".format(if (up) "+" else "-", abs(chgPct)),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = color
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
fun MiniSparkline(prices: List<Float>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (prices.size < 2) return@Canvas
        val mn = prices.min()
        val mx = prices.max()
        val rng = (mx - mn).coerceAtLeast(0.01f)
        val w = size.width
        val h = size.height
        fun x(i: Int) = i.toFloat() / (prices.size - 1) * w
        fun y(p: Float) = h - (p - mn) / rng * h
        for (i in 1 until prices.size) {
            drawLine(
                color = color,
                start = Offset(x(i - 1), y(prices[i - 1])),
                end = Offset(x(i), y(prices[i])),
                strokeWidth = 2f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun StockDetailSheet(
    quote: VirtualQuote,
    coins: Int,
    history: List<Float>,
    holding: StockHolding?,
    onBuy: (Int) -> BuySellResult,
    onSell: (Float) -> BuySellResult,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var showBuy by remember { mutableStateOf(false) }
    var showSell by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var periods by remember { mutableIntStateOf(80) }

    val up = quote.changePct >= 0
    val color = if (quote.circuitHalted) cs.error else if (up) GainGreen else LossRed
    val chartPrices = history.takeLast(periods).takeIf { it.size >= 2 } ?: history

    if (showBuy) {
        BuyDialog(
            quote = quote,
            coins = coins,
            onBuy = { gc -> val r = onBuy(gc); showBuy = false; message = r.toMsg() },
            onDismiss = { showBuy = false }
        )
    }
    if (showSell && holding != null) {
        SellDialog(
            holding = holding,
            currentPrice = quote.price,
            onSell = { qty -> val r = onSell(qty); showSell = false; message = r.toMsg() },
            onDismiss = { showSell = false }
        )
    }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            SettingsTopBar(
                title = quote.symbol,
                subtitle = quote.name,
                onBack = onDismiss,
                actions = {
                    SettingsBadge(text = quote.stock.sector, color = cs.primary)
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SettingsSectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "%.2f GC".format(quote.price),
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black,
                                color = cs.onSurface
                            )
                            Text(
                                text = "%s%.2f (%.2f%%)".format(if (up) "+" else "-", abs(quote.change), abs(quote.changePct)),
                                fontSize = 13.sp,
                                color = color,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        if (quote.circuitHalted) {
                            SettingsBadge(
                                text = "Circuit Breaker · >${CIRCUIT_LIMIT.toInt()}% move · Trading halted",
                                color = cs.error
                            )
                        }
                    }
                }
            }

            item {
                SettingsSectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("20 pts" to 20, "50 pts" to 50, "All" to MAX_HISTORY).forEach { (lbl, p) ->
                                val sel = periods == p
                                Surface(
                                    onClick = { periods = p },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sel) cs.primary else cs.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = lbl,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (sel) cs.onPrimary else cs.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        if (chartPrices.size < 2) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Waiting for market ticks...", fontSize = 12.sp, color = cs.onSurfaceVariant)
                            }
                        } else {
                            PriceChart(
                                prices = chartPrices,
                                lineColor = color,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(168.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Low %.2f".format(chartPrices.min()), fontSize = 11.sp, color = LossRed)
                                Text(
                                    text = "${chartPrices.size} pts · live ${TICK_MS / 1000}s",
                                    fontSize = 11.sp,
                                    color = cs.onSurfaceVariant
                                )
                                Text("High %.2f".format(chartPrices.max()), fontSize = 11.sp, color = GainGreen)
                            }
                        }
                    }
                }
            }

            item {
                SettingsSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatCell("Session Open", "%.2f".format(quote.openPrice))
                        VerticalDivider(Modifier.height(34.dp), color = cs.outlineVariant.copy(alpha = 0.5f))
                        StatCell("Beta", "%.2f".format(quote.stock.beta))
                        VerticalDivider(Modifier.height(34.dp), color = cs.outlineVariant.copy(alpha = 0.5f))
                        StatCell("Volatility", "%.1f%%".format(quote.stock.volatility * 100))
                    }
                }
            }

            if (holding != null) {
                item {
                    val curVal = holding.quantity * quote.price
                    val pnl = curVal - holding.totalInvested
                    val pnlClr = if (pnl >= 0) GainGreen else LossRed
                    SettingsSectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("YOUR POSITION", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant)
                                Text("%.4f shares".format(holding.quantity), fontWeight = FontWeight.Bold, color = cs.onSurface)
                                Text(
                                    text = "Avg %.2f · Invested %.0f GC".format(holding.avgBuyPrice, holding.totalInvested),
                                    fontSize = 11.sp,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("%.0f GC".format(curVal), fontWeight = FontWeight.Black, fontSize = 16.sp, color = cs.onSurface)
                                Text(
                                    text = "%s%.0f GC".format(if (pnl >= 0) "+" else "", pnl),
                                    fontSize = 12.sp,
                                    color = pnlClr,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (message != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cs.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(message!!, fontSize = 12.sp, color = cs.onPrimaryContainer, modifier = Modifier.weight(1f))
                            IconButton(onClick = { message = null }, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Default.Close, "Dismiss", tint = cs.onPrimaryContainer, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Virtual exchange · 0.1% brokerage · Circuit >${CIRCUIT_LIMIT.toInt()}% halts · Session-only prices",
                        fontSize = 11.sp,
                        color = cs.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { showBuy = true },
                            enabled = !quote.circuitHalted,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GainGreen,
                                contentColor = Color.White
                            )
                        ) {
                            Text("Buy", fontWeight = FontWeight.Bold)
                        }
                        if (holding != null && holding.quantity > 0f) {
                            OutlinedButton(
                                onClick = { showSell = true },
                                enabled = !quote.circuitHalted,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.5.dp, LossRed)
                            ) {
                                Text("Sell", fontWeight = FontWeight.Bold, color = LossRed)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(60.dp)) }
        }
    }
}

private fun BuySellResult.toMsg() = when (this) {
    is BuySellResult.Success -> "Order filled · %.4f shares · $fee GC brokerage".format(qty)
    is BuySellResult.Error -> message
}

@Composable
fun PriceChart(prices: List<Float>, lineColor: Color, modifier: Modifier = Modifier) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val dotColor = MaterialTheme.colorScheme.onSurface
    val mn = remember(prices) { prices.min() }
    val mx = remember(prices) { prices.max() }
    val rng = (mx - mn).coerceAtLeast(0.01f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pad = 4.dp.toPx()
        fun xi(i: Int) = pad + i.toFloat() / (prices.size - 1).coerceAtLeast(1) * (w - 2 * pad)
        fun yp(p: Float) = pad + (1f - (p - mn) / rng) * (h - 2 * pad)

        val path = Path().apply {
            moveTo(xi(0), h)
            prices.forEachIndexed { i, p -> lineTo(xi(i), yp(p)) }
            lineTo(xi(prices.size - 1), h)
            close()
        }
        drawPath(
            path,
            Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0f)), 0f, h)
        )

        repeat(3) { k ->
            drawLine(gridColor, Offset(0f, h * (k + 1) / 4f), Offset(w, h * (k + 1) / 4f), 1f)
        }

        for (i in 1 until prices.size) {
            drawLine(
                lineColor,
                Offset(xi(i - 1), yp(prices[i - 1])),
                Offset(xi(i), yp(prices[i])),
                2.5f,
                cap = StrokeCap.Round
            )
        }

        drawCircle(lineColor, 5f, Offset(xi(prices.size - 1), yp(prices.last())))
        drawCircle(dotColor, 2.5f, Offset(xi(prices.size - 1), yp(prices.last())))
    }
}

@Composable
fun StatCell(label: String, value: String) {
    val cs = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 10.sp, color = cs.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = cs.onSurface)
    }
}

@Composable
fun TradeRow(label: String, value: String, valueColor: Color? = null) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(label, fontSize = 12.sp, color = cs.onSurfaceVariant)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = valueColor ?: cs.onSurface)
    }
}

@Composable
fun BuyDialog(quote: VirtualQuote, coins: Int, onBuy: (Int) -> Unit, onDismiss: () -> Unit) {
    var input by remember { mutableStateOf("") }
    val gc = input.toIntOrNull() ?: 0
    val fee = if (gc > 0) brokerageFee(gc) else 0
    val total = gc + fee
    val qty = if (gc > 0 && quote.price > 0f) gc / quote.price else 0f
    val ok = gc > 0 && total <= coins

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Buy ${quote.symbol}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Price: %.2f GC · Balance: $coins GC".format(quote.price), fontSize = 12.sp)
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.filter(Char::isDigit) },
                    label = { Text("Amount (GC)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(25, 50, 100, 250).forEach { amt ->
                        if (amt <= coins) {
                            AssistChip(onClick = { input = "$amt" }, label = { Text("$amt", fontSize = 11.sp) })
                        }
                    }
                }
                if (gc > 0) {
                    SettingsSectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TradeRow("Shares", "%.4f".format(qty))
                            TradeRow("Brokerage (0.1%)", "$fee GC", LossRed)
                            TradeRow("Total Cost", "$total GC", if (ok) GainGreen else LossRed)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onBuy(gc) },
                enabled = ok,
                colors = ButtonDefaults.buttonColors(containerColor = GainGreen, contentColor = Color.White)
            ) { Text("Buy") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SellDialog(holding: StockHolding, currentPrice: Float, onSell: (Float) -> Unit, onDismiss: () -> Unit) {
    var input by remember { mutableStateOf("%.4f".format(holding.quantity)) }
    val qty = input.toFloatOrNull() ?: 0f
    val gross = (qty * currentPrice).roundToInt()
    val fee = if (gross > 0) brokerageFee(gross) else 0
    val net = (gross - fee).coerceAtLeast(0)
    val ok = qty > 0f && qty <= holding.quantity + 0.0001f

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Sell ${holding.symbol}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Owned: %.4f shares @ %.2f GC".format(holding.quantity, currentPrice), fontSize = 12.sp)
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Shares to sell") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("25%" to 0.25f, "50%" to 0.5f, "100%" to 1f).forEach { (lbl, frac) ->
                        AssistChip(
                            onClick = { input = "%.4f".format(holding.quantity * frac) },
                            label = { Text(lbl, fontSize = 11.sp) }
                        )
                    }
                }
                if (qty > 0f) {
                    SettingsSectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TradeRow("Gross", "$gross GC")
                            TradeRow("Brokerage (0.1%)", "$fee GC", LossRed)
                            TradeRow("Net Receive", "$net GC", GainGreen)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSell(qty) },
                enabled = ok,
                colors = ButtonDefaults.buttonColors(containerColor = LossRed, contentColor = Color.White)
            ) { Text("Sell") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun PortfolioTab(vm: BankViewModel, sim: SimState) {
    val cs = MaterialTheme.colorScheme
    val holdings = vm.getHoldings()

    if (holdings.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            SettingsEmptyState(
                title = "No holdings yet",
                subtitle = "Buy stocks in the Market tab to start building your virtual portfolio."
            )
        }
        return
    }

    val txns = remember { vm.getTransactions().take(15) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            val inv = holdings.values.sumOf { it.totalInvested.toDouble() }.toFloat()
            val cur = holdings.values.sumOf { h -> ((sim.prices[h.symbol] ?: h.avgBuyPrice) * h.quantity).toDouble() }.toFloat()
            val pnl = cur - inv
            val pct = if (inv > 0) pnl / inv * 100f else 0f
            val clr = if (pnl >= 0) GainGreen else LossRed
            SettingsSectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatCell("Invested", "%.0f GC".format(inv))
                    StatCell("Current", "%.0f GC".format(cur))
                    Column(horizontalAlignment = Alignment.End) {
                        Text("P&L", fontSize = 10.sp, color = cs.onSurfaceVariant)
                        val pnlAbs = if (kotlin.math.abs(pnl) < 0.5f) 0f else pnl
                        Text(
                            text = "%s%.0f (%.1f%%)".format(if (pnlAbs >= 0) "+" else "", pnlAbs, pct),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = clr
                        )
                    }
                }
            }
        }

        item { SettingsSectionHeader("Holdings (${holdings.size})") }

        items(holdings.values.toList(), key = { it.symbol }) { h ->
            val price = sim.prices[h.symbol] ?: h.avgBuyPrice
            val curVal = price * h.quantity
            val pnlRaw = curVal - h.totalInvested
            val pnl = if (kotlin.math.abs(pnlRaw) < 0.5f) 0f else pnlRaw
            val clr = if (pnl >= 0) GainGreen else LossRed

            Surface(
                onClick = { vm.selectStock(h.symbol) },
                shape = RoundedCornerShape(16.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(h.symbol, fontWeight = FontWeight.Bold, color = cs.onSurface)
                            Text(
                                text = h.companyName,
                                fontSize = 11.sp,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("%.2f GC".format(price), fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                            Text("%s%.0f GC".format(if (pnl >= 0) "+" else "", pnl), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = clr)
                        }
                    }
                    Text(
                        text = "%.4f shares · Avg %.2f GC".format(h.quantity, h.avgBuyPrice),
                        fontSize = 11.sp,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }

        if (txns.isNotEmpty()) {
            item { SettingsSectionHeader("Recent Transactions") }
            item {
                SettingsSectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        txns.forEachIndexed { idx, tx ->
                            val buy = tx.type == "BUY"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SettingsBadge(
                                        text = tx.type,
                                        color = if (buy) GainGreen else LossRed
                                    )
                                    Column {
                                        Text(tx.symbol, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                        Text("${tx.date} · %.4f sh".format(tx.quantity), fontSize = 10.sp, color = cs.onSurfaceVariant)
                                    }
                                }
                                Text(
                                    text = "%s%.0f GC".format(if (buy) "-" else "+", tx.totalGC),
                                    fontSize = 13.sp,
                                    color = if (buy) LossRed else GainGreen,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (idx < txns.lastIndex) {
                                HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
fun LoanTab(vm: BankViewModel, coins: Int) {
    val cs = MaterialTheme.colorScheme
    var showRepay by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }
    var selectedLoanAmount by remember { mutableIntStateOf(0) }
    val hasLoan = vm.hasActiveLoan()

    if (showRepay) {
        AlertDialog(
            onDismissRequest = { showRepay = false },
            shape = RoundedCornerShape(22.dp),
            title = { Text("Repay Loan", fontWeight = FontWeight.Bold) },
            text = {
                val rem = vm.getLoanRemaining()
                val canRepay = coins >= rem
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TradeRow("Remaining", "$rem GC")
                    TradeRow("Your Balance", "$coins GC", if (canRepay) GainGreen else LossRed)
                }
            },
            confirmButton = {
                Button(
                    onClick = { vm.repayLoan(vm.getLoanRemaining()); showRepay = false },
                    enabled = coins >= vm.getLoanRemaining()
                ) { Text("Repay") }
            },
            dismissButton = { TextButton(onClick = { showRepay = false }) { Text("Cancel") } }
        )
    }

    if (showConfirm && selectedLoanAmount > 0) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            shape = RoundedCornerShape(22.dp),
            title = { Text("Confirm Loan", fontWeight = FontWeight.Bold) },
            text = { Text("Borrow $selectedLoanAmount GC? Repay within 7 days to avoid daily XP penalties.") },
            confirmButton = {
                Button(onClick = { vm.takeLoan(selectedLoanAmount); showConfirm = false }) { Text("Borrow") }
            },
            dismissButton = { TextButton(onClick = { showConfirm = false }) { Text("Cancel") } }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (hasLoan) {
            item {
                val rem = vm.getLoanRemaining()
                val amt = vm.getLoanAmount()
                val rep = vm.getLoanRepaidAmount()
                val due = vm.getLoanDueDate()
                val pen = vm.getLoanPenaltyDays()
                val xp = vm.getLoanXpPenaltyTotal()
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cs.errorContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, cs.error.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text("Active Loan", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = cs.error)
                            SettingsBadge(text = if (pen > 0) "$pen days overdue" else "Due $due", color = cs.error)
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                            StatCell("Borrowed", "$amt GC")
                            StatCell("Repaid", "$rep GC")
                            StatCell("Remaining", "$rem GC")
                        }
                        LinearProgressIndicator(
                            progress = { if (amt > 0) rep.toFloat() / amt else 0f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = cs.error,
                            trackColor = cs.surfaceContainerHighest
                        )
                        if (pen > 0) {
                            Text("XP penalty accrued: -$xp XP", fontSize = 12.sp, color = cs.error)
                        }
                        Button(
                            onClick = { showRepay = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError)
                        ) {
                            Text("Repay Loan", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            item {
                SettingsSectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Emergency GC Loan", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = cs.onSurface)
                        Text(
                            text = "Borrow GC instantly and repay within 7 days. Overdue loans trigger daily XP penalties.",
                            fontSize = 12.sp,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
            item { SettingsSectionHeader("Available Tiers") }
            items(listOf(50, 100, 200, 500, 1000)) { amount ->
                Surface(
                    onClick = { selectedLoanAmount = amount; showConfirm = true },
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("$amount GC", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = cs.primary)
                            Text("Repay $amount GC within 7 days", fontSize = 11.sp, color = cs.onSurfaceVariant)
                        }
                        SettingsBadge(text = "Borrow", color = cs.primary)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}
