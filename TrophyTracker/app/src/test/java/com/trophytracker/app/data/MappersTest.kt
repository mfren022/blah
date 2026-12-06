package com.trophytracker.app.data

import com.trophytracker.app.data.psn.PlayedGamesResponse
import com.trophytracker.app.data.psn.PresenceResponse
import com.trophytracker.app.data.psn.ProfileDto
import com.trophytracker.app.data.psn.PsnJson
import com.trophytracker.app.data.psn.TrophySummaryDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MappersTest {
    @Test fun summary_acceptsLevelAsStringOrNumber() {
        val a = Mappers.summary(PsnJson.decodeFromString(TrophySummaryDto.serializer(), Fixtures.SUMMARY))
        assertEquals(432, a.level)
        assertEquals(5, a.tier)
        assertEquals(39, a.earned.platinum)
        assertEquals(2054 + 585 + 186 + 39, a.earned.total)
        val b = Mappers.summary(PsnJson.decodeFromString(TrophySummaryDto.serializer(), Fixtures.SUMMARY_NUMERIC_LEVEL))
        assertEquals(12, b.level)
    }

    @Test fun points_useStandardWeights() {
        val c = com.trophytracker.app.data.model.Counts(platinum = 1, gold = 2, silver = 3, bronze = 4)
        assertEquals(300 + 180 + 90 + 60, c.points)
    }

    @Test fun profile_picksLargestAvatar() {
        val p = Mappers.profile("1", PsnJson.decodeFromString(ProfileDto.serializer(), Fixtures.PROFILE))
        assertEquals("TestPlayer", p.onlineId)
        assertEquals("https://img/xl.png", p.avatarUrl)
        assertTrue(p.isPlus)
        assertNull(p.aboutMe)
    }

    @Test fun playedGames_parseDurationsAndRelatedIds() {
        val g = Mappers.played(PsnJson.decodeFromString(PlayedGamesResponse.serializer(), Fixtures.PLAYED).titles.single())
        assertEquals(12 * 60L + 34, g.playMinutes)
        assertEquals(12, g.playCount)
        assertEquals(listOf("PPSA01326_00"), g.relatedTitleIds)
        assertEquals(Mappers.parseInstant("2026-12-05T22:00:00.000Z"), g.lastPlayed)
    }

    @Test fun durations() {
        assertEquals(13736L, Mappers.parseDurationMinutes("PT228H56M33S"))
        assertEquals(1500L, Mappers.parseDurationMinutes("P1DT1H"))
        assertEquals(0L, Mappers.parseDurationMinutes("garbage"))
        assertEquals(0L, Mappers.parseDurationMinutes(null))
    }

    @Test fun presence_whenPlaying() {
        val p = Mappers.presence(PsnJson.decodeFromString(PresenceResponse.serializer(), Fixtures.PRESENCE_PLAYING).basicPresence)!!
        assertTrue(p.online)
        assertEquals("PS5", p.platform)
        assertEquals("PPSA01325_00", p.gameTitleId)
        assertEquals("https://img/c.png", p.gameIconUrl)
    }

    @Test fun presence_offlineWithoutGame() {
        val json = """{"basicPresence":{"availability":"unavailable","primaryPlatformInfo":{"onlineStatus":"offline","platform":"ps4","lastOnlineDate":"2026-01-01T00:00:00Z"}}}"""
        val p = Mappers.presence(PsnJson.decodeFromString(PresenceResponse.serializer(), json).basicPresence)!!
        assertEquals(false, p.online)
        assertEquals("PS4", p.platform)
        assertNull(p.gameTitleId)
    }

    @Test fun nameKey_ignoresMarksAndEditions() {
        assertEquals(Mappers.nameKey("Harbor Tales™"), Mappers.nameKey("Harbor Tales (PS4)"))
        assertEquals(Mappers.nameKey("Sky Garden: Remastered"), Mappers.nameKey("SKY GARDEN"))
    }
}
