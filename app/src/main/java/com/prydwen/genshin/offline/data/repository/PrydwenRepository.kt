package com.prydwen.genshin.offline.data.repository

import android.content.Context
import com.prydwen.genshin.offline.data.local.CharacterDetailEntity
import com.prydwen.genshin.offline.data.local.PrydwenDao
import com.prydwen.genshin.offline.data.local.SyncMetaEntity
import com.prydwen.genshin.offline.data.local.TierListEntryEntity
import com.prydwen.genshin.offline.data.model.BuildData
import com.prydwen.genshin.offline.data.model.CharacterDetail
import com.prydwen.genshin.offline.data.model.ProfileData
import com.prydwen.genshin.offline.data.model.ReviewData
import com.prydwen.genshin.offline.data.model.SeedData
import com.prydwen.genshin.offline.data.model.StatEntry
import com.prydwen.genshin.offline.data.model.StatisticsData
import com.prydwen.genshin.offline.data.model.StygianBoss
import com.prydwen.genshin.offline.data.model.TeamsData
import com.prydwen.genshin.offline.data.model.TierEntry
import com.prydwen.genshin.offline.data.model.TierListMode
import com.prydwen.genshin.offline.data.remote.FetchResult
import com.prydwen.genshin.offline.data.remote.PrydwenHtmlParser
import com.prydwen.genshin.offline.data.remote.PrydwenNetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class SyncOutcome {
    data class Success(val message: String, val updatedCount: Int) : SyncOutcome()
    data class VerificationRequired(val url: String, val message: String) : SyncOutcome()
    data class Failure(val message: String) : SyncOutcome()
}

class PrydwenRepository(
    private val context: Context,
    private val dao: PrydwenDao,
    private val networkClient: PrydwenNetworkClient
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val seedMetaBySlug: Map<String, TierEntry> by lazy {
        val seedText = runCatching {
            context.assets.open("seed_data.json").bufferedReader().use { it.readText() }
        }.getOrNull() ?: return@lazy emptyMap()
        val seed = runCatching { json.decodeFromString<SeedData>(seedText) }.getOrNull()
            ?: return@lazy emptyMap()
        seed.tierEntries.associateBy { it.slug }
    }

    private fun TierEntry.enrichWithSeedMeta(): TierEntry {
        val fallback = seedMetaBySlug[slug] ?: return this
        return copy(
            element = if (element.equals("Unknown", ignoreCase = true) || element.isBlank()) {
                fallback.element
            } else {
                element
            },
            weapon = if (weapon.equals("Unknown", ignoreCase = true) || weapon.isBlank()) {
                fallback.weapon
            } else {
                weapon
            },
            rarity = if (fallback.rarity == 4 && rarity == 5 &&
                element.equals("Unknown", ignoreCase = true)
            ) {
                4
            } else {
                rarity
            }
        )
    }

    private fun formatShortDate(raw: String): String {
        val clean = raw.trim()
        val match = Regex("""^(\d{1,2})/([A-Za-z]+)/(\d{4})$""").find(clean) ?: return clean
        val day = match.groupValues[1]
        val mon = match.groupValues[2].take(3)
        val year = match.groupValues[3]
        return "$day $mon $year"
    }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (dao.countTierEntries() > 0) return@withContext
        val seedText = runCatching {
            context.assets.open("seed_data.json").bufferedReader().use { it.readText() }
        }.getOrNull() ?: return@withContext

        val seed = runCatching { json.decodeFromString<SeedData>(seedText) }.getOrNull()
            ?: return@withContext

        val now = System.currentTimeMillis()
        dao.insertTierEntries(seed.tierEntries.map { it.toEntity(now) })
        dao.upsertCharacters(seed.characters.map { it.toEntity() })
        dao.upsertSyncMeta(
            SyncMetaEntity(
                key = metaKey(TierListMode.OVERALL),
                lastUpdatedMillis = now,
                displayDate = "${formatShortDate(seed.lastUpdatedLabel)} (snapshot)",
                patchVersion = seed.patchVersion,
                isBundledSnapshot = true,
                lastError = null
            )
        )
        dao.upsertSyncMeta(
            SyncMetaEntity(
                key = metaKey(TierListMode.STYGIAN_ONSLAUGHT),
                lastUpdatedMillis = 0L,
                displayDate = "Not synced yet",
                patchVersion = seed.patchVersion,
                isBundledSnapshot = true,
                lastError = null
            )
        )
    }

    fun observeTierList(mode: TierListMode): Flow<List<TierEntry>> {
        return dao.observeTierList(mode.id).map { list ->
            list.map { it.toDomain().enrichWithSeedMeta() }
        }
    }

    fun observeTierListForBoss(mode: TierListMode, bossKey: String): Flow<List<TierEntry>> {
        val targetBoss = if (mode == TierListMode.STYGIAN_ONSLAUGHT) bossKey else ""
        return dao.observeTierListForBoss(mode.id, targetBoss).map { list ->
            list.map { it.toDomain().enrichWithSeedMeta() }
        }
    }

    fun observeStygianBosses(): Flow<List<StygianBoss>> {
        return dao.observeStygianBossSummaries().map { rows ->
            val byKey = rows.associateBy { it.bossKey }
            val result = mutableListOf<StygianBoss>()
            for ((key, display) in DEFAULT_STYGIAN_BOSSES) {
                val row = byKey[key]
                result += StygianBoss(
                    key = key,
                    name = row?.bossName?.ifBlank { display } ?: display,
                    entryCount = row?.entryCount ?: 0,
                    lastUpdatedText = if (row != null && row.updatedAt > 0L) formatTimestamp(row.updatedAt) else ""
                )
            }
            // Include any dynamically discovered bosses from future patch rotations.
            rows.filter { r -> DEFAULT_STYGIAN_BOSSES.none { it.first == r.bossKey } }.forEach { extra ->
                result += StygianBoss(
                    key = extra.bossKey,
                    name = extra.bossName.ifBlank { extra.bossKey },
                    entryCount = extra.entryCount,
                    lastUpdatedText = if (extra.updatedAt > 0L) formatTimestamp(extra.updatedAt) else ""
                )
            }
            result
        }
    }

    fun observeSyncMeta(mode: TierListMode): Flow<SyncMetaEntity?> {
        return dao.observeSyncMeta(metaKey(mode)).map { meta ->
            meta?.copy(displayDate = formatShortDate(meta.displayDate))
        }
    }

    fun observeCharacter(slug: String): Flow<CharacterDetail?> {
        return dao.observeCharacter(slug).map { it?.toDomain() }
    }

    suspend fun getCacheStats(): Pair<Int, Int> = withContext(Dispatchers.IO) {
        dao.countTierEntries() to dao.countCharacters()
    }

    suspend fun clearSyncedCharacterGuides() = withContext(Dispatchers.IO) {
        dao.clearSyncedCharacters()
    }

    private val pendingBrowserPayloads = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val _payloadVersion = kotlinx.coroutines.flow.MutableStateFlow(0L)
    val payloadVersion: Flow<Long> = _payloadVersion

    fun stashBrowserPayload(key: String, payload: String) {
        pendingBrowserPayloads[key] = payload
        _payloadVersion.value = _payloadVersion.value + 1L
    }

    fun consumeBrowserPayload(key: String): String? = pendingBrowserPayloads.remove(key)

    private suspend fun enrichCharacterWithRoomImages(detail: CharacterDetail): CharacterDetail {
        val lookupEntries = dao.getEntriesWithImages()
        val imgBySlug = lookupEntries.associate { it.slug to it.imageUrl }
        val elemBySlug = lookupEntries.associate { it.slug to it.element }
        fun enrichMember(m: com.prydwen.genshin.offline.data.model.TeamMember): com.prydwen.genshin.offline.data.model.TeamMember {
            val fallbackImg = imgBySlug[m.slug].orEmpty()
            val fallbackElem = elemBySlug[m.slug].orEmpty()
            return m.copy(
                imageUrl = m.imageUrl.ifBlank { fallbackImg },
                element = if (m.element.equals("Unknown", ignoreCase = true) && fallbackElem.isNotBlank()) {
                    fallbackElem
                } else {
                    m.element
                }
            )
        }
        val updatedTeams = detail.teams.teams.map { comp ->
            comp.copy(members = comp.members.map(::enrichMember))
        }
        val updatedGroups = detail.teams.rankingGroups.map { group ->
            group.copy(
                teams = group.teams.map { comp ->
                    comp.copy(members = comp.members.map(::enrichMember))
                }
            )
        }
        val updatedSynergies = detail.teams.synergies.map { s ->
            val fallbackImg = imgBySlug[s.slug].orEmpty()
            val fallbackElem = elemBySlug[s.slug].orEmpty()
            s.copy(
                imageUrl = s.imageUrl.ifBlank { fallbackImg },
                element = if (s.element.equals("Unknown", ignoreCase = true) && fallbackElem.isNotBlank()) {
                    fallbackElem
                } else {
                    s.element
                }
            )
        }
        return detail.copy(
            imageUrl = detail.imageUrl.ifBlank { imgBySlug[detail.slug].orEmpty() },
            teams = detail.teams.copy(
                rankingGroups = updatedGroups,
                teams = updatedTeams,
                synergies = updatedSynergies
            )
        )
    }

    suspend fun getOrCreateStubCharacter(slug: String): CharacterDetail = withContext(Dispatchers.IO) {
        val entries = dao.getTierEntriesForSlug(slug).map { it.toDomain().enrichWithSeedMeta() }
        val stygianBossTiers = entries
            .filter { it.mode == TierListMode.STYGIAN_ONSLAUGHT.id }
            .groupBy { it.bossKey }
            .mapNotNull { (key, list) ->
                val best = list.firstOrNull() ?: return@mapNotNull null
                val label = best.bossName.ifBlank {
                    DEFAULT_STYGIAN_BOSSES.firstOrNull { it.first == key }?.second ?: key.ifBlank { "Stygian" }
                }
                StatEntry(label = label, value = best.tier)
            }

        dao.getCharacter(slug)?.toDomain()?.let { cached ->
            val withTiers = if (stygianBossTiers.isNotEmpty()) {
                cached.copy(
                    statistics = cached.statistics.copy(
                        stygianBossTiers = stygianBossTiers,
                        stygianTier = stygianBossTiers.first().value
                    )
                )
            } else {
                cached
            }
            return@withContext enrichCharacterWithRoomImages(withTiers)
        }

        val first = entries.firstOrNull()
        val overallTier = entries.firstOrNull { it.mode == TierListMode.OVERALL.id }?.tier ?: "—"
        val stygianTier = stygianBossTiers.firstOrNull()?.value
            ?: entries.firstOrNull { it.mode == TierListMode.STYGIAN_ONSLAUGHT.id }?.tier
            ?: "—"
        val displayName = first?.name
            ?: slug.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

        CharacterDetail(
            slug = slug,
            name = displayName,
            element = first?.element ?: "Unknown",
            weapon = first?.weapon ?: "Unknown",
            rarity = first?.rarity ?: 5,
            imageUrl = first?.imageUrl.orEmpty(),
            profile = ProfileData(
                intro = "Detailed guide data for $displayName has not been synced yet. Tap the Sync button or open the page in Browser View to save all 5 tabs offline."
            ),
            statistics = StatisticsData(
                overallTier = overallTier,
                stygianTier = stygianTier,
                stygianBossTiers = stygianBossTiers,
                roleSummary = entries.joinToString(" • ") {
                    val scope = if (it.bossName.isNotBlank()) "${it.bossName} · " else ""
                    "$scope${it.role} (${it.tier})"
                }
            ),
            isBundledSnapshot = true
        )
    }

    suspend fun syncTierList(
        mode: TierListMode,
        preferredBossKey: String = "",
        preferredBossName: String = ""
    ): SyncOutcome = withContext(Dispatchers.IO) {
        when (val result = networkClient.fetchPage(PrydwenNetworkClient.TIER_LIST_URL)) {
            is FetchResult.VerificationRequired -> {
                saveError(mode, result.reason)
                SyncOutcome.VerificationRequired(result.url, result.reason)
            }
            is FetchResult.Error -> {
                saveError(mode, result.message)
                SyncOutcome.Failure(result.message)
            }
            is FetchResult.Success -> {
                importTierListHtml(result.html, mode, preferredBossKey, preferredBossName)
            }
        }
    }

    suspend fun importTierListHtml(
        html: String,
        targetMode: TierListMode,
        preferredBossKey: String = "",
        preferredBossName: String = ""
    ): SyncOutcome = withContext(Dispatchers.IO) {
        val parsed = PrydwenHtmlParser.parseTierListHtml(
            html = html,
            defaultMode = targetMode,
            preferredBossKey = preferredBossKey,
            preferredBossName = preferredBossName
        )
        if (parsed.entries.isEmpty()) {
            val msg = "No tier list entries detected in the page HTML. Make sure the tier list finished loading before saving."
            saveError(targetMode, msg)
            return@withContext SyncOutcome.Failure(msg)
        }

        val detectedMode = parsed.detectedMode
        val now = System.currentTimeMillis()
        var totalSaved = 0

        if (detectedMode == TierListMode.OVERALL) {
            val enriched = parsed.entries.map { it.copy(bossKey = "", bossName = "").enrichWithSeedMeta() }
            dao.clearMode(TierListMode.OVERALL.id)
            dao.insertTierEntries(enriched.map { it.toEntity(now) })
            totalSaved = enriched.size
        } else {
            parsed.bossLists.forEach { (bossKey, pair) ->
                val (_, list) = pair
                val enriched = list.map { it.enrichWithSeedMeta() }
                dao.clearModeAndBoss(TierListMode.STYGIAN_ONSLAUGHT.id, bossKey)
                dao.insertTierEntries(enriched.map { it.toEntity(now) })
                totalSaved += enriched.size
            }
        }

        val displayDate = formatShortDate(parsed.lastUpdatedLabel.ifBlank { formatTimestamp(now) })
        dao.upsertSyncMeta(
            SyncMetaEntity(
                key = metaKey(detectedMode),
                lastUpdatedMillis = now,
                displayDate = displayDate,
                patchVersion = parsed.patchVersion,
                isBundledSnapshot = false,
                lastError = null
            )
        )

        val message = if (detectedMode == TierListMode.STYGIAN_ONSLAUGHT) {
            if (parsed.bossLists.size == 1) {
                val bossDisplay = parsed.bossLists.values.first().first
                "Saved $totalSaved entries for $bossDisplay."
            } else {
                "Saved ${parsed.bossLists.size} Stygian bosses ($totalSaved entries)."
            }
        } else {
            "Saved $totalSaved Overall entries offline."
        }
        SyncOutcome.Success(message = message, updatedCount = totalSaved)
    }

    suspend fun syncCharacter(slug: String): SyncOutcome = withContext(Dispatchers.IO) {
        val url = PrydwenNetworkClient.characterUrl(slug)
        when (val result = networkClient.fetchPage(url)) {
            is FetchResult.VerificationRequired -> {
                SyncOutcome.VerificationRequired(result.url, result.reason)
            }
            is FetchResult.Error -> {
                SyncOutcome.Failure(result.message)
            }
            is FetchResult.Success -> {
                importCharacterHtml(slug, result.html)
            }
        }
    }

    suspend fun importCharacterHtml(slug: String, html: String): SyncOutcome =
        withContext(Dispatchers.IO) {
            val existing = dao.getCharacter(slug)?.toDomain()
            val parsed = PrydwenHtmlParser.parseCharacterHtml(slug, html, existing)
            val entries = dao.getTierEntriesForSlug(slug)
            val bossTiers = entries
                .filter { it.mode == TierListMode.STYGIAN_ONSLAUGHT.id }
                .groupBy { it.bossKey }
                .mapNotNull { (key, list) ->
                    val best = list.firstOrNull() ?: return@mapNotNull null
                    val label = best.bossName.ifBlank {
                        DEFAULT_STYGIAN_BOSSES.firstOrNull { it.first == key }?.second ?: key.ifBlank { "Stygian" }
                    }
                    StatEntry(label = label, value = best.tier)
                }
            val enriched = parsed.copy(
                statistics = parsed.statistics.copy(
                    overallTier = entries.firstOrNull { it.mode == TierListMode.OVERALL.id }?.tier
                        ?: parsed.statistics.overallTier,
                    stygianTier = bossTiers.firstOrNull()?.value
                        ?: entries.firstOrNull { it.mode == TierListMode.STYGIAN_ONSLAUGHT.id }?.tier
                        ?: parsed.statistics.stygianTier,
                    stygianBossTiers = bossTiers
                )
            )
            dao.upsertCharacter(enriched.toEntity())
            SyncOutcome.Success(
                message = "Cached ${enriched.name} offline.",
                updatedCount = 1
            )
        }

    private suspend fun saveError(mode: TierListMode, error: String) {
        val prev = dao.getSyncMeta(metaKey(mode))
        dao.upsertSyncMeta(
            SyncMetaEntity(
                key = metaKey(mode),
                lastUpdatedMillis = prev?.lastUpdatedMillis ?: 0L,
                displayDate = prev?.displayDate ?: "Not synced yet",
                patchVersion = prev?.patchVersion ?: "7.3",
                isBundledSnapshot = prev?.isBundledSnapshot ?: true,
                lastError = error
            )
        )
    }

    private fun metaKey(mode: TierListMode): String = "tier_list_${mode.id}"

    private fun TierEntry.toEntity(now: Long): TierListEntryEntity = TierListEntryEntity(
        mode = mode,
        tier = tier,
        role = role,
        slug = slug,
        name = name,
        element = element,
        rarity = rarity,
        weapon = weapon,
        constellation = constellation,
        tagsCsv = tags.joinToString(","),
        isNew = isNew,
        imageUrl = imageUrl,
        updatedAt = now,
        bossKey = bossKey,
        bossName = bossName
    )

    private fun TierListEntryEntity.toDomain(): TierEntry = TierEntry(
        mode = mode,
        tier = tier,
        role = role,
        slug = slug,
        name = name,
        element = element,
        rarity = rarity,
        weapon = weapon,
        constellation = constellation,
        tags = tagsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
        isNew = isNew,
        imageUrl = imageUrl,
        bossKey = bossKey,
        bossName = bossName
    )

    private fun CharacterDetail.toEntity(): CharacterDetailEntity = CharacterDetailEntity(
        slug = slug,
        name = name,
        title = title,
        element = element,
        weapon = weapon,
        rarity = rarity,
        constellationName = constellationName,
        birthday = birthday,
        organization = organization,
        releaseDate = releaseDate,
        lastUpdatedText = lastUpdatedText,
        imageUrl = imageUrl,
        profileJson = json.encodeToString(profile),
        reviewJson = json.encodeToString(review),
        buildJson = json.encodeToString(build),
        statisticsJson = json.encodeToString(statistics),
        teamsJson = json.encodeToString(teams),
        fetchedAt = fetchedAt,
        isBundledSnapshot = isBundledSnapshot
    )

    private fun CharacterDetailEntity.toDomain(): CharacterDetail = CharacterDetail(
        slug = slug,
        name = name,
        title = title,
        element = element,
        weapon = weapon,
        rarity = rarity,
        constellationName = constellationName,
        birthday = birthday,
        organization = organization,
        releaseDate = releaseDate,
        lastUpdatedText = lastUpdatedText,
        imageUrl = imageUrl,
        profile = runCatching { json.decodeFromString<ProfileData>(profileJson) }.getOrDefault(ProfileData()),
        review = runCatching { json.decodeFromString<ReviewData>(reviewJson) }.getOrDefault(ReviewData()),
        build = runCatching { json.decodeFromString<BuildData>(buildJson) }.getOrDefault(BuildData()),
        statistics = runCatching { json.decodeFromString<StatisticsData>(statisticsJson) }.getOrDefault(StatisticsData()),
        teams = runCatching { json.decodeFromString<TeamsData>(teamsJson) }.getOrDefault(TeamsData()),
        fetchedAt = fetchedAt,
        isBundledSnapshot = isBundledSnapshot
    )

    companion object {
        val DEFAULT_STYGIAN_BOSSES = listOf(
            "shellspinner" to "Shellspinner",
            "guardian-blade" to "Guardian Blade",
            "glacial-wolf" to "Glacial Wolf"
        )

        fun formatTimestamp(millis: Long): String {
            if (millis <= 0L) return "Never"
            val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
            return fmt.format(Date(millis))
        }
    }
}
