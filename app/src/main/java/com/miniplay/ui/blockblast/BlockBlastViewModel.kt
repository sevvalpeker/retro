package com.miniplay.ui.blockblast

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.miniplay.audio.Sfx
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class BlockPowerMode { NONE, DYNAMITE, ROW_BOMB, COL_BOMB }

data class BlockShape(val id: Int, val typeIndex: Int, val cells: List<Pair<Int, Int>>, val colorIndex: Int)

data class BlockBlastState(
    val grid: List<Int> = List(64) { 0 },
    val hand: List<BlockShape?> = listOf(null, null, null),
    val score: Int = 0,
    val bestScore: Int = 0,
    val isGameOver: Boolean = false,
    val combo: Int = 0,
    val totalClearedLines: Int = 0,
    val totalClearedCols: Int = 0,
    val maxComboReached: Int = 0,
    val lastClearedLines: List<Int> = emptyList(),
    val lastClearedCols: List<Int> = emptyList(),
    val isAnimating: Boolean = false,
    val dynamiteCount: Int = 5,
    val rowBombCount: Int = 5,
    val colBombCount: Int = 5,
    val activePower: BlockPowerMode = BlockPowerMode.NONE,
    val explodedCells: List<Int> = emptyList(),
    val coinsPaidForScore: Int = 0, // Skorun bu kadarlık kısmı için coin zaten verildi (tekrar verilmesin)
    val continuesUsed: Int = 0, // Bu oyunda coin ile kaç kez devam edildi (fiyat artar)
    val canUndo: Boolean = false, // son hamle geri alınabilir mi
    val undosUsed: Int = 0        // bu oyunda kaç kez geri alındı (fiyat artar)
)

/**
 * [daily] = "Günün Tahtası": o gün herkes aynı engellerle ve aynı blok sırasıyla başlar (tarih tohumu).
 * Ayrı bir kayıt dosyası kullanır, normal oyunu bozmaz.
 */
class BlockBlastViewModel @JvmOverloads constructor(application: Application, val daily: Boolean = false) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences(if (daily) com.miniplay.data.SaveFiles.BB_DAILY else "BlockBlastProXSave", Context.MODE_PRIVATE)
    private val today = java.time.LocalDate.now()
    private var rng: Random = if (daily) Random(today.toEpochDay() * 7919) else Random.Default
    private var undoSnapshot: BlockBlastState? = null

    private val BASE_SHAPES = listOf(
        listOf(0 to 0), listOf(0 to 0, 0 to 1), listOf(0 to 0, 0 to 1, 0 to 2), listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3),
        listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3, 0 to 4), listOf(0 to 0, 0 to 1, 1 to 0, 1 to 1),
        listOf(0 to 0, 0 to 1, 0 to 2, 1 to 0, 1 to 1, 1 to 2, 2 to 0, 2 to 1, 2 to 2),
        listOf(0 to 0, 0 to 1, 0 to 2, 1 to 0, 2 to 0), listOf(0 to 0, 1 to 0, 1 to 1),
        listOf(0 to 0, 0 to 1, 0 to 2, 1 to 1), listOf(0 to 0, 0 to 1, 1 to 1, 1 to 2), listOf(0 to 1, 0 to 2, 1 to 0, 1 to 1)
    )

    val ALL_SHAPES: List<List<Pair<Int, Int>>> = run {
        val set = mutableSetOf<List<Pair<Int, Int>>>()
        for (shape in BASE_SHAPES) {
            var current = shape
            for (i in 0..3) {
                val minR = current.minOf { it.first }; val minC = current.minOf { it.second }
                val norm = current.map { (r, c) -> (r - minR) to (c - minC) }.sortedBy { it.first * 10 + it.second }
                set.add(norm)
                val maxR = norm.maxOf { it.first }
                current = norm.map { (r, c) -> c to (maxR - r) }
            }
        }
        set.toList()
    }

    private val _state = MutableStateFlow(loadGame())
    val state = _state.asStateFlow()

    init {
        val stale = daily && prefs.getString("day", null) != today.toString()
        if (stale || (_state.value.grid.all { it == 0 } && !_state.value.isGameOver)) newGame()
    }

    /** Son yerleştirmeyi geri alır (coin'i ekran düşer). */
    fun undo(): Boolean {
        val snap = undoSnapshot ?: return false
        if (_state.value.isAnimating) return false
        val cur = _state.value
        _state.value = snap.copy(
            dynamiteCount = cur.dynamiteCount, rowBombCount = cur.rowBombCount, colBombCount = cur.colBombCount,
            coinsPaidForScore = cur.coinsPaidForScore, continuesUsed = cur.continuesUsed,
            bestScore = cur.bestScore, isGameOver = false, canUndo = false, undosUsed = cur.undosUsed + 1,
            activePower = BlockPowerMode.NONE, isAnimating = false,
            lastClearedLines = emptyList(), lastClearedCols = emptyList(), explodedCells = emptyList()
        )
        undoSnapshot = null
        saveGame()
        return true
    }

    fun setPowerMode(mode: BlockPowerMode) {
        val st = _state.value
        if (st.isGameOver || st.isAnimating) return
        val newMode = if (st.activePower == mode) BlockPowerMode.NONE else mode
        _state.value = st.copy(activePower = newMode)
    }

    fun usePowerOn(index: Int) {
        val st = _state.value
        if (st.activePower == BlockPowerMode.NONE || st.grid[index] == 0) return

        val r = index / 8; val c = index % 8
        var dynCount = st.dynamiteCount; var rowCount = st.rowBombCount; var colCount = st.colBombCount
        val rowsToClear = mutableListOf<Int>(); val colsToClear = mutableListOf<Int>(); val targets = mutableListOf<Int>()

        when (st.activePower) {
            BlockPowerMode.DYNAMITE -> {
                for (dr in -1..1) { for (dc in -1..1) { val tr = r + dr; val tc = c + dc; if (tr in 0..7 && tc in 0..7) { val targetIdx = tr * 8 + tc; if (st.grid[targetIdx] != 0) targets.add(targetIdx) } } }
                dynCount -= 1
            }
            BlockPowerMode.ROW_BOMB -> { rowsToClear.add(r); rowCount -= 1 }
            BlockPowerMode.COL_BOMB -> { colsToClear.add(c); colCount -= 1 }
            else -> return
        }
        Sfx.play(Sfx.Sound.EXPLOSION)

        undoSnapshot = null
        _state.value = st.copy(
            canUndo = false, activePower = BlockPowerMode.NONE, dynamiteCount = dynCount, rowBombCount = rowCount, colBombCount = colCount,
            lastClearedLines = rowsToClear, lastClearedCols = colsToClear, explodedCells = targets, isAnimating = true
        )

        viewModelScope.launch {
            delay(250)
            val currentGrid = _state.value.grid.toMutableList()
            targets.forEach { currentGrid[it] = 0 }
            rowsToClear.forEach { rr -> for(cc in 0..7) currentGrid[rr*8+cc] = 0 }
            colsToClear.forEach { cc -> for(rr in 0..7) currentGrid[rr*8+cc] = 0 }

            _state.value = _state.value.copy(grid = currentGrid, lastClearedLines = emptyList(), lastClearedCols = emptyList(), explodedCells = emptyList(), isAnimating = false, isGameOver = false)
            checkGameOver(); saveGame()
        }
    }

    private fun fillHand() {
        val emptyCells = _state.value.grid.count { it == 0 }
        val newHand = mutableListOf<BlockShape>()
        for (i in 0..2) {
            val typeIdx = if (emptyCells < 18 && i == 2) rng.nextInt(0, 3) else rng.nextInt(ALL_SHAPES.size)
            newHand.add(BlockShape(Random.nextInt(), typeIdx, ALL_SHAPES[typeIdx], rng.nextInt(1, 8)))
        }
        _state.value = _state.value.copy(hand = newHand)
        checkGameOver(); saveGame()
    }

    fun simulatePlacement(shape: BlockShape, startRow: Int, startCol: Int): Pair<List<Int>, List<Int>>? {
        val grid = _state.value.grid.toMutableList()
        val isValid = shape.cells.all { (r, c) -> val tr = startRow + r; val tc = startCol + c; tr in 0..7 && tc in 0..7 && grid[tr * 8 + tc] == 0 }
        if (!isValid) return null

        shape.cells.forEach { (r, c) -> grid[(startRow + r) * 8 + (startCol + c)] = shape.colorIndex }
        val rowsToClear = (0..7).filter { r -> (0..7).all { c -> grid[r * 8 + c] != 0 } }
        val colsToClear = (0..7).filter { c -> (0..7).all { r -> grid[r * 8 + c] != 0 } }
        return Pair(rowsToClear, colsToClear)
    }

    fun placeBlock(shapeId: Int, startRow: Int, startCol: Int): Boolean {
        if (_state.value.isAnimating || _state.value.activePower != BlockPowerMode.NONE) return false

        val shape = _state.value.hand.find { it?.id == shapeId } ?: return false
        val simulation = simulatePlacement(shape, startRow, startCol) ?: return false
        undoSnapshot = _state.value.copy(canUndo = false)

        val newGrid = _state.value.grid.toMutableList()
        shape.cells.forEach { (r, c) -> newGrid[(startRow + r) * 8 + (startCol + c)] = shape.colorIndex }

        val rowsToClear = simulation.first; val colsToClear = simulation.second
        val linesCleared = rowsToClear.size + colsToClear.size
        val newHand = _state.value.hand.map { if (it?.id == shapeId) null else it }
        Sfx.play(Sfx.Sound.PLACE)
        if (linesCleared > 0) Sfx.play(Sfx.Sound.CLEAR)

        if (linesCleared > 0) {
            _state.value = _state.value.copy(grid = newGrid, hand = newHand, lastClearedLines = rowsToClear, lastClearedCols = colsToClear, isAnimating = true, canUndo = true)

            viewModelScope.launch {
                delay(250)
                val finalGrid = _state.value.grid.toMutableList()
                rowsToClear.forEach { r -> for (c in 0..7) finalGrid[r * 8 + c] = 0 }
                colsToClear.forEach { c -> for (r in 0..7) finalGrid[r * 8 + c] = 0 }

                val newCombo = _state.value.combo + linesCleared
                val clearPoints = (linesCleared * 120) * newCombo
                val totalPoints = (shape.cells.size * 5) + clearPoints

                _state.value = _state.value.copy(
                    grid = finalGrid, score = _state.value.score + totalPoints, combo = newCombo,
                    maxComboReached = maxOf(_state.value.maxComboReached, newCombo), totalClearedLines = _state.value.totalClearedLines + rowsToClear.size,
                    totalClearedCols = _state.value.totalClearedCols + colsToClear.size, lastClearedLines = emptyList(), lastClearedCols = emptyList(), isAnimating = false
                )
                if (newHand.all { it == null }) fillHand() else { checkGameOver(); saveGame() }
            }
        } else {
            val totalPoints = shape.cells.size * 5
            _state.value = _state.value.copy(grid = newGrid, hand = newHand, score = _state.value.score + totalPoints, combo = 0, canUndo = true)
            if (newHand.all { it == null }) fillHand() else { checkGameOver(); saveGame() }
        }
        return true
    }

    private fun checkGameOver() {
        val grid = _state.value.grid
        val canPlaceAny = _state.value.hand.filterNotNull().any { shape ->
            (0..7).any { r -> (0..7).any { c ->
                shape.cells.all { (sr, sc) -> val tr = r + sr; val tc = c + sc; tr in 0..7 && tc in 0..7 && grid[tr * 8 + tc] == 0 }
            }}
        }
        if (!canPlaceAny) { if (!_state.value.isGameOver) Sfx.play(Sfx.Sound.GAME_OVER); _state.value = _state.value.copy(isGameOver = true, bestScore = maxOf(_state.value.score, _state.value.bestScore)); saveGame() }
    }

    fun newGame() {
        val emptyGrid = MutableList(64) { 0 }

        // HATA VEREN KISIM DÜZELTİLDİ
        // Günün tahtasında her gün aynı başlangıç (aynı tohum)
        if (daily) rng = Random(today.toEpochDay() * 7919)
        val targetObstacles = rng.nextInt(20, 30)

        var placed = 0; var attempts = 0
        while (placed < targetObstacles && attempts < 150) {
            attempts++
            val shape = ALL_SHAPES[rng.nextInt(ALL_SHAPES.size)]
            val startRow = rng.nextInt(0, 8); val startCol = rng.nextInt(0, 8)
            val isValid = shape.all { (r, c) -> val tr = startRow + r; val tc = startCol + c; tr in 0..7 && tc in 0..7 && emptyGrid[tr * 8 + tc] == 0 }
            if (isValid) { shape.forEach { (r, c) -> emptyGrid[(startRow + r) * 8 + (startCol + c)] = 8; placed++ } }
        }

        undoSnapshot = null
        _state.value = _state.value.copy(grid = emptyGrid, score = 0, combo = 0, isGameOver = false, coinsPaidForScore = 0, continuesUsed = 0, canUndo = false, undosUsed = 0)
        fillHand()
    }

    fun markCoinsPaid() {
        _state.value = _state.value.copy(coinsPaidForScore = _state.value.score)
        saveGame()
    }

    /** Coin ile devam: tahtadan rastgele 15 dolu hücreyi temizler. Coin'i ekran tarafı düşer. */
    fun continueGame() {
        val currentGrid = _state.value.grid.toMutableList()
        currentGrid.indices.filter { currentGrid[it] > 0 }.shuffled().take(15).forEach { currentGrid[it] = 0 }
        _state.value = _state.value.copy(grid = currentGrid, isGameOver = false, continuesUsed = _state.value.continuesUsed + 1)
        saveGame()
    }

    private fun saveGame() {
        if (_state.value.isAnimating) return
        val st = _state.value
        prefs.edit().apply {
            putString("grid", st.grid.joinToString(",")); putInt("score", st.score); putInt("best", st.bestScore)
            if (!daily) { putInt("dyn", st.dynamiteCount); putInt("rowB", st.rowBombCount); putInt("colB", st.colBombCount) }
            else getApplication<Application>().getSharedPreferences("BlockBlastProXSave", Context.MODE_PRIVATE).edit()
                .putInt("dyn", st.dynamiteCount).putInt("rowB", st.rowBombCount).putInt("colB", st.colBombCount).apply()
            putBoolean("over", st.isGameOver); putInt("coinsPaid", st.coinsPaidForScore); putInt("continues", st.continuesUsed)
            putInt("undos", st.undosUsed); putString("day", today.toString())
            val handStr = st.hand.joinToString(";") { it?.let { "${it.id}|${it.typeIndex}|${it.colorIndex}|" + it.cells.joinToString(":") { c -> "${c.first},${c.second}" } } ?: "null" }
            putString("hand", handStr); apply()
        }
    }

    private fun loadGame(): BlockBlastState {
        val savedGrid = prefs.getString("grid", null)
        val best = prefs.getInt("best", 0)
        val powers = getApplication<Application>().getSharedPreferences("BlockBlastProXSave", Context.MODE_PRIVATE)
        val dyn = powers.getInt("dyn", 5); val rowB = powers.getInt("rowB", 5); val colB = powers.getInt("colB", 5)
        if (savedGrid != null) {
            try {
                val grid = savedGrid.split(",").map { it.toInt() }
                val handStr = prefs.getString("hand", "") ?: ""
                val hand = handStr.split(";").map { str ->
                    if (str == "null" || str.isEmpty()) null else { val parts = str.split("|"); val cells = parts[3].split(":").map { val c = it.split(","); c[0].toInt() to c[1].toInt() }; BlockShape(parts[0].toInt(), parts[1].toInt(), cells, parts[2].toInt()) }
                }
                return BlockBlastState(grid = grid, hand = hand, score = prefs.getInt("score", 0), bestScore = best, isGameOver = prefs.getBoolean("over", false), coinsPaidForScore = prefs.getInt("coinsPaid", 0), continuesUsed = prefs.getInt("continues", 0), undosUsed = prefs.getInt("undos", 0), dynamiteCount = dyn, rowBombCount = rowB, colBombCount = colB)
            } catch (e: Exception) { }
        }
        return BlockBlastState(bestScore = best, dynamiteCount = dyn, rowBombCount = rowB, colBombCount = colB)
    }
}