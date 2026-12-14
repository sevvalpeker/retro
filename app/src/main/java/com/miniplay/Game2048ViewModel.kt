package com.miniplay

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

enum class PowerMode { NONE, HAMMER, DYNAMITE }

/** Birleşmede yutulan taş: yerine kayıp kaybolur (sadece animasyon için). */
data class GhostTile(val id: Int, val index: Int, val value: Int)

data class Game2048State(
    val size: Int = 4,                 // tahta boyutu: 4x4, 5x5 veya 6x6
    val grid: List<Int> = List(16) { 0 },
    // Her hücredeki taşın kimliği (0 = boş). Taş kaydıkça kimliği de onunla gider → ekranda kayma animasyonu.
    val ids: List<Int> = List(16) { 0 },
    val score: Int = 0,
    val bestScore: Int = 0,
    val isGameOver: Boolean = false,
    val hammerCount: Int = 10,
    val dynamiteCount: Int = 3,
    val activePower: PowerMode = PowerMode.NONE,
    val explodedCells: List<Int> = emptyList(),
    val rewardTrigger: Int = 0, // 2048 yapılınca ödül animasyonu tetikleyicisi
    val continuesUsed: Int = 0, // Bu oyunda coin ile kaç kez devam edildi (fiyat artar)
    val coinsPaidForScore: Int = 0, // Skorun bu kadarlık kısmı için coin zaten verildi
    val canUndo: Boolean = false,      // son hamle geri alınabilir mi
    val undosUsed: Int = 0,            // bu oyunda kaç kez geri alındı (fiyat artar)
    // --- Animasyon bilgileri ---
    val moveCount: Int = 0,            // her hamlede artar
    val mergedIds: Set<Int> = emptySet(), // bu hamlede birleşerek büyüyen taşlar (zıplar)
    val ghosts: List<GhostTile> = emptyList()
)

class Game2048ViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("Game2048ProSave", Context.MODE_PRIVATE)
    private var nextId = 1
    private val _state = MutableStateFlow(loadGame())
    val state = _state.asStateFlow()

    private var lastMoveTime = 0L
    private val MOVE_DELAY = 130L

    // Son hamleden önceki tahta (geri al için). Sadece bir adım geri gidilebilir.
    private var undoSnapshot: Game2048State? = null

    /** Son hamleyi geri alır; taşlar eski yerlerine kayarak döner. Coin'i ekran tarafı düşer. */
    fun undo(): Boolean {
        val snap = undoSnapshot ?: return false
        val cur = _state.value
        if (!cur.canUndo || cur.isGameOver) return false
        _state.value = snap.copy(
            bestScore = cur.bestScore,                 // rekor geri gitmez
            continuesUsed = cur.continuesUsed, coinsPaidForScore = cur.coinsPaidForScore,
            canUndo = false, undosUsed = cur.undosUsed + 1,
            moveCount = cur.moveCount + 1, mergedIds = emptySet(), ghosts = emptyList(),
            activePower = PowerMode.NONE, explodedCells = emptyList(), rewardTrigger = cur.rewardTrigger
        )
        undoSnapshot = null
        saveGame()
        return true
    }

    private fun clearUndo() { undoSnapshot = null; if (_state.value.canUndo) _state.value = _state.value.copy(canUndo = false) }

    init {
        if (_state.value.grid.all { it == 0 }) { spawnTile(); spawnTile(); saveGame() }
    }

    private fun newId() = nextId++

    fun toggleHammer() {
        if (_state.value.hammerCount > 0 && !_state.value.isGameOver) {
            val newMode = if (_state.value.activePower == PowerMode.HAMMER) PowerMode.NONE else PowerMode.HAMMER
            _state.value = _state.value.copy(activePower = newMode)
        }
    }

    fun toggleDynamite() {
        if (_state.value.dynamiteCount > 0 && !_state.value.isGameOver) {
            val newMode = if (_state.value.activePower == PowerMode.DYNAMITE) PowerMode.NONE else PowerMode.DYNAMITE
            _state.value = _state.value.copy(activePower = newMode)
        }
    }

    fun usePowerOn(index: Int) {
        val st = _state.value
        if (st.activePower == PowerMode.NONE || st.grid[index] == 0) return

        val grid = st.grid.toMutableList(); val ids = st.ids.toMutableList()
        val targets = mutableListOf<Int>()
        var hCount = st.hammerCount; var dCount = st.dynamiteCount

        Sfx.play(if (st.activePower == PowerMode.HAMMER) Sfx.Sound.HAMMER else Sfx.Sound.EXPLOSION)
        if (st.activePower == PowerMode.HAMMER) {
            targets.add(index); hCount -= 1
        } else if (st.activePower == PowerMode.DYNAMITE) {
            val n = st.size
            val r = index / n; val c = index % n
            listOf(r to c, r - 1 to c, r + 1 to c, r to c - 1, r to c + 1).forEach { (tr, tc) ->
                if (tr in 0 until n && tc in 0 until n && grid[tr * n + tc] != 0) targets.add(tr * n + tc)
            }
            dCount -= 1
        }
        targets.forEach { grid[it] = 0; ids[it] = 0 }

        undoSnapshot = null // güç kullanıldıktan sonra önceki hamle geri alınamaz
        _state.value = st.copy(grid = grid, ids = ids, hammerCount = hCount, dynamiteCount = dCount, activePower = PowerMode.NONE, explodedCells = targets, isGameOver = false, ghosts = emptyList(), mergedIds = emptySet(), canUndo = false)
        saveGame()
        viewModelScope.launch { delay(300); _state.value = _state.value.copy(explodedCells = emptyList()) }
    }

    /** Coin ile devam: en küçük 4 taşı temizler. Coin'i ekran tarafı düşer. */
    fun continueGame() {
        val st = _state.value
        val grid = st.grid.toMutableList(); val ids = st.ids.toMutableList()
        grid.indices.filter { grid[it] > 0 }.sortedBy { grid[it] }.take(4).forEach { grid[it] = 0; ids[it] = 0 }
        undoSnapshot = null
        _state.value = st.copy(grid = grid, ids = ids, isGameOver = false, continuesUsed = st.continuesUsed + 1, canUndo = false)
        saveGame()
    }

    fun markCoinsPaid() {
        _state.value = _state.value.copy(coinsPaidForScore = _state.value.score)
        saveGame()
    }

    fun move(dx: Int, dy: Int) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastMoveTime < MOVE_DELAY) return

        val st = _state.value
        if (st.isGameOver || st.activePower != PowerMode.NONE) return
        lastMoveTime = currentTime

        val grid = st.grid.toMutableList(); val ids = st.ids.toMutableList()
        val n = st.size
        val mergedHere = BooleanArray(n * n) // bir hamlede bir taş en fazla bir kez birleşebilir
        val mergedIds = mutableSetOf<Int>()
        val ghosts = mutableListOf<GhostTile>()
        var moved = false; var scoreAdd = 0
        var got2048Reward = false

        val traverseR = if (dy > 0) (n - 1) downTo 0 else 0 until n
        val traverseC = if (dx > 0) (n - 1) downTo 0 else 0 until n

        for (r in traverseR) {
            for (c in traverseC) {
                if (grid[r * n + c] == 0) continue
                var currR = r; var currC = c

                while (true) {
                    val nextR = currR + dy; val nextC = currC + dx
                    if (nextR !in 0 until n || nextC !in 0 until n) break
                    val currIdx = currR * n + currC; val nextIdx = nextR * n + nextC

                    if (grid[nextIdx] == 0) {
                        grid[nextIdx] = grid[currIdx]; ids[nextIdx] = ids[currIdx]
                        grid[currIdx] = 0; ids[currIdx] = 0
                        currR = nextR; currC = nextC; moved = true
                    } else if (grid[nextIdx] == grid[currIdx] && !mergedHere[nextIdx]) {
                        // Kayan taş hedefe doğru kayıp kaybolur (hayalet), hedef taş büyür
                        ghosts.add(GhostTile(ids[currIdx], nextIdx, grid[currIdx]))
                        grid[nextIdx] *= 2; mergedHere[nextIdx] = true; mergedIds.add(ids[nextIdx])
                        grid[currIdx] = 0; ids[currIdx] = 0
                        scoreAdd += grid[nextIdx]; moved = true
                        if (grid[nextIdx] == 2048) got2048Reward = true
                        break
                    } else break
                }
            }
        }

        if (moved) {
            val newScore = st.score + scoreAdd
            var newH = st.hammerCount; var newD = st.dynamiteCount; var newTrigger = st.rewardTrigger
            if (got2048Reward) { newH++; newD++; newTrigger++ }

            Sfx.play(when { got2048Reward -> Sfx.Sound.POWER_UP; scoreAdd > 0 -> Sfx.Sound.MERGE; else -> Sfx.Sound.MOVE })

            val moveNo = st.moveCount + 1
            // Geri al için hamle öncesini sakla. 2048 yapılan hamle geri alınamaz (ödül tekrar tekrar kazanılmasın).
            undoSnapshot = if (got2048Reward) null else st.copy(ghosts = emptyList(), mergedIds = emptySet(), canUndo = false)
            _state.value = st.copy(
                grid = grid, ids = ids, score = newScore, bestScore = maxOf(newScore, st.bestScore),
                hammerCount = newH, dynamiteCount = newD, rewardTrigger = newTrigger,
                moveCount = moveNo, mergedIds = mergedIds, ghosts = ghosts, canUndo = !got2048Reward
            )
            spawnTile(); checkGameOver(); saveGame()

            // Hayaletler kayma animasyonu bitince silinir
            viewModelScope.launch {
                delay(140)
                if (_state.value.moveCount == moveNo) _state.value = _state.value.copy(ghosts = emptyList())
            }
        }
    }

    private fun spawnTile() {
        val st = _state.value
        val empty = st.grid.indices.filter { st.grid[it] == 0 }
        if (empty.isEmpty()) return
        val idx = empty.random()
        _state.value = st.copy(
            grid = st.grid.toMutableList().also { it[idx] = if (Random.nextFloat() < 0.9f) 2 else 4 },
            ids = st.ids.toMutableList().also { it[idx] = newId() }
        )
    }

    private fun checkGameOver() {
        val grid = _state.value.grid
        if (grid.any { it == 0 }) return
        val n = _state.value.size
        for (r in 0 until n) {
            for (c in 0 until n) {
                val value = grid[r * n + c]
                if (r < n - 1 && value == grid[(r + 1) * n + c]) return
                if (c < n - 1 && value == grid[r * n + c + 1]) return
            }
        }
        if (!_state.value.isGameOver) Sfx.play(Sfx.Sound.GAME_OVER)
        _state.value = _state.value.copy(isGameOver = true); saveGame()
    }

    /** Yeni oyun. [size] verilirse tahta boyutu değişir (her boyutun rekoru ayrı tutulur). */
    fun newGame(size: Int = _state.value.size) {
        val st = _state.value
        val n = size.coerceIn(4, 6)
        val best = if (n == st.size) st.bestScore else prefs.getInt(bestKey(n), 0)
        undoSnapshot = null
        _state.value = Game2048State(size = n, grid = List(n * n) { 0 }, ids = List(n * n) { 0 }, bestScore = best,
            hammerCount = st.hammerCount, dynamiteCount = st.dynamiteCount, moveCount = st.moveCount + 1)
        spawnTile(); spawnTile(); saveGame()
    }

    private fun bestKey(n: Int) = if (n == 4) "best" else "best_$n"

    private fun saveGame() {
        val st = _state.value
        prefs.edit().apply {
            putString("grid", st.grid.joinToString(",")); putInt("score", st.score); putInt(bestKey(st.size), st.bestScore); putInt("size", st.size)
            putInt("hammer", st.hammerCount); putInt("dynamite", st.dynamiteCount); putBoolean("over", st.isGameOver)
            putInt("continues", st.continuesUsed); putInt("coinsPaid", st.coinsPaidForScore); putInt("undos", st.undosUsed)
            apply()
        }
    }

    private fun loadGame(): Game2048State {
        val gridStr = prefs.getString("grid", null)
        val size = prefs.getInt("size", 4).coerceIn(4, 6)
        val best = prefs.getInt(if (size == 4) "best" else "best_$size", 0); val hCount = prefs.getInt("hammer", 10); val dCount = prefs.getInt("dynamite", 3)
        if (gridStr != null) {
            try {
                val grid = gridStr.split(",").map { it.toInt() }
                require(grid.size == size * size)
                val ids = grid.map { if (it != 0) newId() else 0 }
                return Game2048State(
                    size = size, grid = grid, ids = ids, score = prefs.getInt("score", 0), bestScore = best, hammerCount = hCount, dynamiteCount = dCount,
                    isGameOver = prefs.getBoolean("over", false), continuesUsed = prefs.getInt("continues", 0), coinsPaidForScore = prefs.getInt("coinsPaid", 0),
                    undosUsed = prefs.getInt("undos", 0)
                )
            } catch (e: Exception) { }
        }
        return Game2048State(size = size, grid = List(size * size) { 0 }, ids = List(size * size) { 0 }, bestScore = best, hammerCount = hCount, dynamiteCount = dCount)
    }
}
