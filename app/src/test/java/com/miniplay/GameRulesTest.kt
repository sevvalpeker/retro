package com.miniplay

import com.miniplay.data.Cosmetics
import com.miniplay.data.GameIds
import com.miniplay.data.Profile
import com.miniplay.data.QuestKind
import com.miniplay.data.Quests
import com.miniplay.data.Themes
import com.miniplay.data.Upgrade
import com.miniplay.data.Weekly
import com.miniplay.data.WeeklyKind
import com.miniplay.ui.spacewarrior.LevelGen
import com.miniplay.ui.spacewarrior.SpaceStory
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.util.Base64

/** Oyun kurallarının birim testleri: değişikliklerde zorluk/ödül dengesinin bozulmadığını kontrol eder. */
class LevelGenTest {
    @Test fun `ilk uc seviye kolay ve boss yok sayilir`() {
        val l1 = LevelGen.config(1)
        assertNull(l1.boss)
        assertTrue(l1.enemySpeedMul < 1f)
        assertEquals(0, l1.eliteChance)
        assertEquals(0, l1.formationChance)
    }

    @Test fun `erken bosslar kolay, 5ten sonra zorlasir`() {
        val early = LevelGen.config(2); val lv5 = LevelGen.config(5)
        assertNotNull(early.boss); assertNotNull(lv5.boss)
        assertTrue("2. seviye boss ateşi yavaş olmalı", early.bossFireMul < 1f)
        assertTrue("5. seviye boss ateşi tam güç", lv5.bossFireMul >= 1f)
        assertTrue("etkin boss canı (pilot gücüne bölünmüş) 5'te daha yüksek",
            lv5.bossHp / lv5.pilotDamageMul > early.bossHp / early.pilotDamageMul)
    }

    @Test fun `zorluk seviyeyle artar ama siniri asmaz`() {
        var prevSpeed = 0f
        for (lv in listOf(4, 10, 50, 100, 500, 1000)) {
            val c = LevelGen.config(lv)
            assertTrue(c.enemySpeedMul <= 3f)
            assertTrue(c.maxOnScreen <= 30)
            assertTrue(c.eliteChance <= 85)
            // mutasyonlar hızı oynatabildiği için taban hızı karşılaştırıyoruz (SPEED mutasyonu hariç)
            if (c.mutation.name != "SPEED") { assertTrue(c.enemySpeedMul >= prevSpeed * 0.95f); prevSpeed = c.enemySpeedMul }
        }
    }

    @Test fun `her 5 seviyede boss ve 1000 final`() {
        for (lv in 5..1000 step 5) assertNotNull("seviye $lv boss olmalı", LevelGen.config(lv).boss)
        val final = LevelGen.config(SpaceStory.MAX_LEVEL)
        assertTrue(final.bossName.contains("Kraal"))
    }

    @Test fun `ayni seviye hep ayni kural`() {
        assertEquals(LevelGen.config(77).mutation, LevelGen.config(77).mutation)
    }
}

class EconomyTest {
    @Test fun `gunun gorevleri tarihe gore sabit ve 3 tane`() {
        val d = LocalDate.of(2026, 11, 18)
        val a = Quests.questsFor(d); val b = Quests.questsFor(d)
        assertEquals(3, a.size); assertEquals(a, b)
        assertEquals(QuestKind.PLAY, a[0].kind)
        assertTrue(a.all { it.reward > 0 && it.target > 0 })
    }

    @Test fun `farkli gunler farkli gorevler uretebilir`() {
        val days = (0L..30L).map { Quests.questsFor(LocalDate.of(2026, 1, 1).plusDays(it)) }
        assertTrue(days.toSet().size > 5)
    }

    @Test fun `hangar fiyatlari her seviyede artar`() {
        Upgrade.entries.forEach { u ->
            for (lv in 1 until u.maxLevel) assertTrue(u.cost(lv) > u.cost(lv - 1))
        }
    }

    @Test fun `haftalik etkinlik kademeleri artan ve odul temasi magazadan`() {
        WeeklyKind.entries.forEach { k -> assertTrue(k.tiers[0] < k.tiers[1] && k.tiers[1] < k.tiers[2]) }
        val t = Weekly.rewardTheme(LocalDate.of(2026, 11, 18))
        assertTrue(t.price > 0 && !t.exclusive)
    }

    @Test fun `bolum hedefleri artar`() {
        assertTrue(Cosmetics.blockTarget(2) > Cosmetics.blockTarget(1))
        assertEquals(256, Cosmetics.tileTarget(1))
        assertTrue(Cosmetics.tileTarget(3) > Cosmetics.tileTarget(2))
    }

    @Test fun `istenen ucretsiz renkler mevcut`() {
        val free = Themes.all.filter { it.price == 0 && !it.exclusive }.map { it.name }
        listOf("Bebek Pembesi", "Bebek Mavisi", "Koyu Yeşil", "Saks Mavisi", "Koyu Pembe").forEach { assertTrue(it, it in free) }
        Themes.all.forEach { assertEquals(9, it.palette.size); assertEquals(7, it.blocks.size) }
    }
}

class FriendCodeTest {
    private fun code(vararg parts: Any) = "MP-" + Base64.getUrlEncoder().withoutPadding().encodeToString(parts.joinToString("|").toByteArray())

    @Test fun `oyuncu kodu cozulur`() {
        val f = Profile.parse(code("Ayşe", "🦄", 12000, 3400, 8000, 12, 7, 450))!!
        assertEquals("Ayşe", f.name)
        assertEquals(3400, f.bests[GameIds.BLOCK])
        assertEquals(450, f.bests[GameIds.SNAKE])
        assertEquals(7, f.level)
    }

    @Test fun `eski kodlar (yilan skoru olmadan) da calisir`() {
        val f = Profile.parse(code("Can", "🐼", 1, 2, 3, 4, 5))!!
        assertEquals(0, f.bests[GameIds.SNAKE])
    }

    @Test fun `bozuk kod reddedilir`() {
        assertNull(Profile.parse("MP-bozuk!!"))
        assertNull(Profile.parse("selam"))
    }

    @Test fun `seviye deneyimle artar`() {
        assertEquals(1, Profile.level(0))
        assertTrue(Profile.level(5000) > Profile.level(500))
        assertTrue(Profile.xpForLevel(Profile.level(1234)) <= 1234)
    }
}
