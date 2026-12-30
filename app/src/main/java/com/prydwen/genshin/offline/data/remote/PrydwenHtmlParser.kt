package com.prydwen.genshin.offline.data.remote

import com.prydwen.genshin.offline.data.model.ArtifactSetRec
import com.prydwen.genshin.offline.data.model.BuildData
import com.prydwen.genshin.offline.data.model.CharacterDetail
import com.prydwen.genshin.offline.data.model.ComboEntry
import com.prydwen.genshin.offline.data.model.ConstellationEntry
import com.prydwen.genshin.offline.data.model.ConstellationOwnership
import com.prydwen.genshin.offline.data.model.LevelStatSnapshot
import com.prydwen.genshin.offline.data.model.MainStatUsageGroup
import com.prydwen.genshin.offline.data.model.MaterialItem
import com.prydwen.genshin.offline.data.model.ProfileData
import com.prydwen.genshin.offline.data.model.ReviewData
import com.prydwen.genshin.offline.data.model.SkillEntry
import com.prydwen.genshin.offline.data.model.StatEntry
import com.prydwen.genshin.offline.data.model.StatTable
import com.prydwen.genshin.offline.data.model.StatisticsData
import com.prydwen.genshin.offline.data.model.SynergyItem
import com.prydwen.genshin.offline.data.model.TeamComp
import com.prydwen.genshin.offline.data.model.TeamMember
import com.prydwen.genshin.offline.data.model.TeamRankingGroup
import com.prydwen.genshin.offline.data.model.TeamsData
import com.prydwen.genshin.offline.data.model.TierEntry
import com.prydwen.genshin.offline.data.model.TierListMode
import com.prydwen.genshin.offline.data.model.UsageItem
import com.prydwen.genshin.offline.data.model.WeaponRanking
import com.prydwen.genshin.offline.data.model.toCharacterSlug
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

data class ParsedTierListResult(
    val detectedMode: TierListMode,
    val bossLists: Map<String, Pair<String, List<TierEntry>>>,
    val entries: List<TierEntry>,
    val patchVersion: String,
    val lastUpdatedLabel: String
)

object PrydwenHtmlParser {

    private val tierOrder = listOf("T0", "T0.5", "T1", "T1.5", "T2", "T3", "T4", "T5")
    private val knownElements = listOf("Pyro", "Hydro", "Anemo", "Electro", "Dendro", "Cryo", "Geo")
    private val knownWeapons = listOf("Sword", "Claymore", "Polearm", "Bow", "Catalyst")
    private val roleKeywords = listOf(
        "On-Field DPS",
        "Damage Support",
        "Pure Support / Sustain",
        "Support",
        "Sustain"
    )

    // Known Stygian Onslaught boss aliases (v7.3); dynamic detection also handles future rotations.
    private val knownBossAliases = listOf(
        Triple("shellspinner", "Shellspinner", listOf("chimeric shellspinner", "shellspinner")),
        Triple("guardian-blade", "Guardian Blade", listOf("guardian blade of drifting snow", "guardian blade")),
        Triple("glacial-wolf", "Glacial Wolf", listOf("battle-hardened glacial wolf", "glacial wolf"))
    )

    fun parseTierListHtml(
        html: String,
        defaultMode: TierListMode = TierListMode.OVERALL,
        preferredBossKey: String = "",
        preferredBossName: String = ""
    ): ParsedTierListResult {
        val doc = Jsoup.parse(html)
        val bodyText = doc.body().text()

        val patchVersion = Regex("""Tier List\s*\(([0-9]+(?:\.[0-9]+)?)\)""")
            .find(bodyText)?.groupValues?.getOrNull(1) ?: "7.3"

        val lastUpdated = Regex("""Last updated:\s*([A-Za-z0-9/,\s-]+?)(?:\s{2,}|Silver|Genshin|About|$)""")
            .find(bodyText)?.groupValues?.getOrNull(1)?.trim() ?: ""

        val detectedMode = when {
            bodyText.contains("Tier List (Stygian Onslaught", ignoreCase = true) ||
                bodyText.contains("viewing the Stygian Onslaught", ignoreCase = true) -> TierListMode.STYGIAN_ONSLAUGHT
            bodyText.contains("Tier List (Overall)", ignoreCase = true) ||
                bodyText.contains("viewing the Overall", ignoreCase = true) -> TierListMode.OVERALL
            else -> defaultMode
        }

        val fallbackBoss = if (detectedMode == TierListMode.STYGIAN_ONSLAUGHT) {
            if (preferredBossKey.isNotBlank()) {
                preferredBossKey to preferredBossName.ifBlank { formatBossDisplay(preferredBossKey) }
            } else {
                detectActiveBoss(doc, bodyText) ?: ("boss-1" to "Boss 1")
            }
        } else {
            "" to ""
        }

        val bossBuckets = linkedMapOf<String, Pair<String, MutableList<TierEntry>>>()
        val seenKeys = mutableSetOf<String>()

        var currentBossKey = fallbackBoss.first
        var currentBossName = fallbackBoss.second
        var currentTier = ""
        var currentRole = "On-Field DPS"
        val elements = doc.select("h1, h2, h3, h4, h5, div, span, a[href*='/genshin-impact/characters/']")

        for (el in elements) {
            if (el.tagName() != "a") {
                val ownText = el.ownText().trim()
                if (ownText.isBlank()) continue

                // In Stygian Onslaught, detect boss section headers to split multiple boss boards automatically.
                if (detectedMode == TierListMode.STYGIAN_ONSLAUGHT && el.tagName() in setOf("h2", "h3", "h4", "h5")) {
                    matchKnownBoss(ownText)?.let { (bKey, bName) ->
                        if (bKey != currentBossKey) {
                            currentBossKey = bKey
                            currentBossName = bName
                            currentTier = ""
                        }
                    }
                }

                val matchedTier = tierOrder.firstOrNull { ownText.equals(it, ignoreCase = true) }
                if (matchedTier != null) {
                    currentTier = matchedTier
                    continue
                }
                val matchedRole = roleKeywords.firstOrNull { ownText.equals(it, ignoreCase = true) }
                if (matchedRole != null) {
                    currentRole = when (matchedRole) {
                        "Support", "Sustain" -> "Pure Support / Sustain"
                        else -> matchedRole
                    }
                    continue
                }
            } else {
                val href = el.attr("href")
                val slugMatch = Regex("""/genshin-impact/characters/([a-z0-9-]+)""").find(href)
                    ?: continue
                val slug = slugMatch.groupValues[1]
                if (slug.isBlank() || currentTier.isBlank()) continue

                val dedupeKey = "${detectedMode.id}|$currentBossKey|$currentTier|$currentRole|$slug"
                if (!seenKeys.add(dedupeKey)) continue

                val cardText = el.text().trim()
                val parentHtml = el.parent()?.outerHtml().orEmpty()
                val combinedAttr = buildString {
                    append(el.outerHtml())
                    append(' ')
                    append(el.parent()?.attr("class").orEmpty())
                    append(' ')
                    append(el.parent()?.attr("data-element").orEmpty())
                    append(' ')
                    append(el.parent()?.attr("data-rarity").orEmpty())
                    el.select("img, svg, [aria-label], [title]").forEach { child ->
                        append(' ')
                        append(child.attr("alt"))
                        append(' ')
                        append(child.attr("title"))
                        append(' ')
                        append(child.attr("aria-label"))
                        append(' ')
                        append(child.attr("src"))
                        append(' ')
                        append(child.attr("class"))
                    }
                }
                val portraitImg = el.select("img").firstOrNull { img ->
                    val src = img.attr("src").lowercase()
                    val cls = img.attr("class").lowercase()
                    !src.contains("element") && !src.contains("icon_pyro") &&
                        !src.contains("icon_hydro") && !src.contains("icon_cryo") &&
                        !src.contains("icon_electro") && !src.contains("icon_anemo") &&
                        !src.contains("icon_dendro") && !src.contains("icon_geo") &&
                        !cls.contains("element")
                } ?: el.selectFirst("img")
                val imgUrl = resolveImageUrl(portraitImg?.attr("src").orEmpty())
                val rawName = extractCharacterName(el, slug)
                val constellation = Regex("""\bC([0-6])\b""").find(cardText)?.value ?: "C0"
                val element = knownElements.firstOrNull { elementName ->
                    Regex("""\b$elementName\b""", RegexOption.IGNORE_CASE).containsMatchIn(cardText) ||
                        Regex("""\b$elementName\b""", RegexOption.IGNORE_CASE).containsMatchIn(combinedAttr)
                } ?: "Unknown"
                val weapon = knownWeapons.firstOrNull { weaponName ->
                    Regex("""\b$weaponName\b""", RegexOption.IGNORE_CASE).containsMatchIn(cardText) ||
                        Regex("""\b$weaponName\b""", RegexOption.IGNORE_CASE).containsMatchIn(combinedAttr)
                } ?: "Unknown"
                val isNew = Regex("""\bNEW\b""").containsMatchIn(cardText)
                val tags = extractTags(cardText)
                val rarity = when {
                    Regex("""rarity[-_\s]?4|4[-_\s]?star|four[-_\s]?star""", RegexOption.IGNORE_CASE)
                        .containsMatchIn("$combinedAttr $parentHtml") -> 4
                    else -> 5
                }

                val entry = TierEntry(
                    mode = detectedMode.id,
                    tier = currentTier,
                    role = currentRole,
                    slug = slug,
                    name = rawName,
                    element = element,
                    rarity = rarity,
                    weapon = weapon,
                    constellation = constellation,
                    tags = tags,
                    isNew = isNew,
                    imageUrl = imgUrl,
                    bossKey = currentBossKey,
                    bossName = currentBossName
                )
                val bucket = bossBuckets.getOrPut(currentBossKey) {
                    currentBossName to mutableListOf()
                }
                bucket.second += entry
            }
        }

        val immutableBossLists = bossBuckets.mapValues { (_, pair) -> pair.first to pair.second.toList() }
        val flatEntries = immutableBossLists.values.flatMap { it.second }

        return ParsedTierListResult(
            detectedMode = detectedMode,
            bossLists = immutableBossLists,
            entries = flatEntries,
            patchVersion = patchVersion,
            lastUpdatedLabel = lastUpdated
        )
    }

    private fun detectActiveBoss(doc: Document, bodyText: String): Pair<String, String>? {
        // 1. Check active tab/button elements first (works across future patch rotations too).
        val activeSelectors = doc.select(
            "button[aria-selected=true], button[data-state=active], [role=tab][aria-selected=true], button.active, a.active"
        )
        for (el in activeSelectors) {
            val txt = el.text().trim()
            if (txt.isBlank()) continue
            matchKnownBoss(txt)?.let { return it }
        }

        // 2. Check heading text like "Tier List (Stygian Onslaught - Guardian Blade)".
        Regex("""Stygian Onslaught\s*[-–—:(]\s*([A-Za-z0-9 '\-]+)""")
            .find(bodyText)?.groupValues?.getOrNull(1)?.trim()?.let { candidate ->
                matchKnownBoss(candidate)?.let { return it }
                if (candidate.length in 3..40 &&
                    !candidate.equals("7.3", ignoreCase = true) &&
                    !Regex("""^\d+(\.\d+)?$""").matches(candidate)
                ) {
                    return candidate.toCharacterSlug() to candidate
                }
            }

        // 3. Check page headings directly.
        for (h in doc.select("h2, h3, h4")) {
            matchKnownBoss(h.text())?.let { return it }
        }

        return null
    }

    private fun matchKnownBoss(text: String): Pair<String, String>? {
        val lower = text.lowercase()
        for ((key, display, aliases) in knownBossAliases) {
            if (aliases.any { lower.contains(it) }) return key to display
        }
        return null
    }

    private fun formatBossDisplay(key: String): String =
        key.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

    fun parseCharacterHtml(
        slug: String,
        html: String,
        existing: CharacterDetail? = null
    ): CharacterDetail {
        var rawHtml = html
        var pageDataJson = ""
        val tabDocs = mutableMapOf<String, Document>()

        val trimmed = html.trimStart()
        if (trimmed.startsWith("{") && trimmed.contains("\"__prydwenBundle\"")) {
            runCatching {
                val bundle = JSONObject(trimmed)
                rawHtml = bundle.optString("html", "")
                pageDataJson = bundle.optString("pageDataJson", "")
                val tabsObj = bundle.optJSONObject("tabs")
                if (tabsObj != null) {
                    val keys = tabsObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val tabHtml = tabsObj.optString(k, "")
                        if (tabHtml.isNotBlank()) {
                            tabDocs[k.lowercase()] = Jsoup.parse(tabHtml)
                        }
                    }
                }
            }
        }

        val doc = Jsoup.parse(rawHtml.ifBlank { "<html><body></body></html>" })
        val profileDoc = tabDocs["profile"] ?: doc
        val reviewDoc = tabDocs["review"] ?: doc
        val buildDoc = tabDocs["build"] ?: doc
        val statsDoc = tabDocs["statistics"] ?: doc
        val teamsDoc = tabDocs["teams"] ?: doc

        val fullText = listOf(doc, profileDoc, reviewDoc, buildDoc, statsDoc, teamsDoc)
            .distinctBy { System.identityHashCode(it) }
            .joinToString(" \n ") { it.body().text() }
        val profileText = profileDoc.body().text()
        val statsText = statsDoc.body().text()

        val headingName = doc.selectFirst("h1")?.text()
            ?.replace(Regex("""\s*Build and Guide\s*""", RegexOption.IGNORE_CASE), "")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: existing?.name
            ?: slug.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

        val element = knownElements.firstOrNull {
            fullText.contains(Regex("""[45]-star\s+$it""", RegexOption.IGNORE_CASE))
        } ?: existing?.element ?: "Unknown"

        val weapon = knownWeapons.firstOrNull {
            fullText.contains(Regex("""[45]-star\s+\w+\s+$it""", RegexOption.IGNORE_CASE))
        } ?: existing?.weapon ?: "Unknown"

        val rarity = when {
            fullText.contains("4-star", ignoreCase = true) && !fullText.contains("5-star", ignoreCase = true) -> 4
            else -> existing?.rarity ?: 5
        }

        val lastUpdated = Regex("""Last updated:\s*([A-Za-z0-9,/\s]+?)(?:\s{2,}|Splash|Silver|Overview|$)""")
            .find(fullText)?.groupValues?.getOrNull(1)?.trim()
            ?: existing?.lastUpdatedText.orEmpty()

        val intro = findParagraphAfterHeading(profileDoc, "Introduction")
            ?: findParagraphAfterHeading(doc, "Introduction")
            ?: doc.select("meta[name=description]").attr("content")
                .takeIf { it.isNotBlank() }
            ?: existing?.profile?.intro.orEmpty()

        val title = extractLabelValue(fullText, "Title", listOf("Constellation", "Birthday", "Release"))
            ?: existing?.title.orEmpty()
        val constellationName = extractLabelValue(fullText, "Constellation", listOf("Birthday", "Organization", "Release"))
            ?: existing?.constellationName.orEmpty()
        val birthday = extractLabelValue(fullText, "Birthday", listOf("Organization", "Release", "Last updated"))
            ?: existing?.birthday.orEmpty()
        val organization = extractLabelValue(fullText, "Organization", listOf("Release", "Last updated"))
            ?: existing?.organization.orEmpty()
        val releaseDate = extractLabelValue(fullText, "Release", listOf("Last updated", "Splash"))
            ?: existing?.releaseDate.orEmpty()

        // Optional Gatsby page-data.json structured extraction
        val jsonLevelStats = if (pageDataJson.isNotBlank()) extractLevelStatsFromPageData(pageDataJson) else emptyList()
        val jsonAscensionSummary = if (pageDataJson.isNotBlank()) extractAscensionSummaryFromPageData(pageDataJson) else ""
        val jsonWeapons = if (pageDataJson.isNotBlank()) extractWeaponsFromPageData(pageDataJson) else emptyList()
        val jsonStats = if (pageDataJson.isNotBlank()) extractEnkaStatsFromPageData(pageDataJson) else null
        val jsonTeamGroups = if (pageDataJson.isNotBlank()) extractTeamGroupsFromPageData(pageDataJson, slug) else emptyList()
        val jsonAscMats = if (pageDataJson.isNotBlank()) extractMaterialsFromPageData(pageDataJson, isTalent = false) else emptyList()
        val jsonTalMats = if (pageDataJson.isNotBlank()) extractMaterialsFromPageData(pageDataJson, isTalent = true) else emptyList()

        val baseStats = extractBaseStats(profileText)
            .ifEmpty { extractBaseStats(fullText) }
            .ifEmpty { existing?.profile?.baseStats.orEmpty() }

        val levelStats = jsonLevelStats.ifEmpty {
            extractLevelStatsFromDom(profileDoc, profileText, baseStats)
        }.ifEmpty { existing?.profile?.levelStats.orEmpty() }

        val ascensionStatSummary = jsonAscensionSummary.ifBlank {
            Regex("""Ascension stat:\s*([^.]+(?:\.[0-9]+%[^.]*)?\.?)""", RegexOption.IGNORE_CASE)
                .find(profileText)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        }.ifBlank { existing?.profile?.ascensionStatSummary.orEmpty() }

        val talentNote = Regex("""(Upgrading one of [^.]+?\.)""", RegexOption.IGNORE_CASE)
            .find(profileText)?.groupValues?.getOrNull(1)?.trim()
            ?: existing?.profile?.talentNote.orEmpty()

        val ascensionMats = extractMaterials(profileDoc, "Ascension Materials")
            .ifEmpty { jsonAscMats }
            .ifEmpty { existing?.profile?.ascensionMaterials.orEmpty() }
        val talentMats = extractMaterials(profileDoc, "Talent Materials")
            .ifEmpty { jsonTalMats }
            .ifEmpty { existing?.profile?.talentMaterials.orEmpty() }

        val skills = extractSkills(profileDoc).ifEmpty { existing?.profile?.skills.orEmpty() }
        val passives = extractPassives(profileDoc).ifEmpty { existing?.profile?.passives.orEmpty() }
        val constellations = extractConstellations(profileDoc).ifEmpty { existing?.profile?.constellations.orEmpty() }

        val pros = extractBulletSection(reviewDoc, "Pros").ifEmpty { existing?.review?.pros.orEmpty() }
        val cons = extractBulletSection(reviewDoc, "Cons").ifEmpty { existing?.review?.cons.orEmpty() }
        val combos = extractCombos(reviewDoc).ifEmpty { existing?.review?.combos.orEmpty() }
        val gameplayLoop = extractGameplayLoop(reviewDoc).ifEmpty { existing?.review?.gameplayLoop.orEmpty() }

        val weapons = extractWeaponCards(buildDoc)
            .ifEmpty { extractWeapons(buildDoc) }
            .ifEmpty { jsonWeapons }
            .ifEmpty { existing?.build?.weapons.orEmpty() }
        val artifacts = extractArtifacts(buildDoc).ifEmpty { existing?.build?.artifacts.orEmpty() }
        val mainStats = extractMainStats(buildDoc, buildDoc.body().text()).ifEmpty { existing?.build?.mainStats.orEmpty() }
        val substats = extractPriorityList(buildDoc, "Substat").ifEmpty { existing?.build?.substats.orEmpty() }
        val talentPriority = extractPriorityList(buildDoc, "Talent Priority").ifEmpty { existing?.build?.talentPriority.orEmpty() }
        val buildNotes = extractBuildNotes(buildDoc).ifEmpty { existing?.build?.buildNotes.orEmpty() }

        val domObservedStats = extractObservedStatistics(statsDoc, statsText)
        val extraStatTables = extractStatTables(statsDoc).ifEmpty { existing?.statistics?.extraTables.orEmpty() }
        val statBars = extractStatBars(statsDoc, baseStats).ifEmpty { existing?.statistics?.statBars.orEmpty() }
        val benchmarkTargets = extractBenchmarks(statsDoc).ifEmpty { existing?.statistics?.benchmarkTargets.orEmpty() }
        val endgameNotes = extractSectionBullets(statsDoc, "Statistics").ifEmpty { existing?.statistics?.endgameNotes.orEmpty() }

        val rankingGroups = extractTeamRankingGroups(teamsDoc, slug)
            .ifEmpty { jsonTeamGroups }
            .ifEmpty { existing?.teams?.rankingGroups.orEmpty() }
        val flatTeams = rankingGroups.flatMap { it.teams }
            .ifEmpty { extractTeams(teamsDoc, slug) }
            .ifEmpty { existing?.teams?.teams.orEmpty() }
        val synergies = extractSynergies(teamsDoc, slug).ifEmpty { existing?.teams?.synergies.orEmpty() }

        val imageUrl = doc.select("img").firstOrNull {
            val alt = it.attr("alt").lowercase()
            alt.contains(headingName.lowercase()) || alt.contains("splash")
        }?.attr("src")?.let(::resolveImageUrl)
            ?.takeIf { it.isNotBlank() }
            ?: existing?.imageUrl.orEmpty()

        val kitSummary = findParagraphAfterHeading(reviewDoc, "Short Kit Explanation")
            ?: findParagraphAfterHeading(reviewDoc, "Review")
            ?: existing?.review?.kitSummary.orEmpty()

        val weaponSummary = findParagraphAfterHeading(buildDoc, "Weapons")
            ?: existing?.build?.weaponSummary.orEmpty()

        return CharacterDetail(
            slug = slug,
            name = headingName,
            title = title,
            element = element,
            weapon = weapon,
            rarity = rarity,
            constellationName = constellationName,
            birthday = birthday,
            organization = organization,
            releaseDate = releaseDate,
            lastUpdatedText = lastUpdated,
            imageUrl = imageUrl,
            profile = ProfileData(
                intro = intro,
                loreQuote = existing?.profile?.loreQuote.orEmpty(),
                baseStats = baseStats,
                levelStats = levelStats,
                ascensionStatSummary = ascensionStatSummary,
                talentNote = talentNote,
                ascensionMaterials = ascensionMats,
                talentMaterials = talentMats,
                skills = skills,
                passives = passives,
                constellations = constellations
            ),
            review = ReviewData(
                pros = pros,
                cons = cons,
                kitSummary = kitSummary,
                mechanicsNotes = existing?.review?.mechanicsNotes.orEmpty(),
                gameplayLoop = gameplayLoop,
                combos = combos
            ),
            build = BuildData(
                weaponSummary = weaponSummary,
                weapons = weapons,
                artifacts = artifacts,
                mainStats = mainStats,
                substats = substats,
                talentPriority = talentPriority,
                buildNotes = buildNotes
            ),
            statistics = StatisticsData(
                overallTier = existing?.statistics?.overallTier ?: "—",
                stygianTier = existing?.statistics?.stygianTier ?: "—",
                stygianBossTiers = existing?.statistics?.stygianBossTiers.orEmpty(),
                roleSummary = existing?.statistics?.roleSummary.orEmpty(),
                lastStatsUpdate = domObservedStats.lastStatsUpdate
                    .ifBlank { jsonStats?.lastStatsUpdate.orEmpty() }
                    .ifBlank { existing?.statistics?.lastStatsUpdate.orEmpty() },
                sampleSize = domObservedStats.sampleSize
                    .ifBlank { jsonStats?.sampleSize.orEmpty() }
                    .ifBlank { existing?.statistics?.sampleSize.orEmpty() },
                dataSourceNote = domObservedStats.dataSourceNote
                    .ifBlank { jsonStats?.dataSourceNote.orEmpty() }
                    .ifBlank { existing?.statistics?.dataSourceNote.orEmpty() },
                topWeapons = domObservedStats.topWeapons
                    .ifEmpty { jsonStats?.topWeapons.orEmpty() }
                    .ifEmpty { existing?.statistics?.topWeapons.orEmpty() },
                topArtifacts = domObservedStats.topArtifacts
                    .ifEmpty { jsonStats?.topArtifacts.orEmpty() }
                    .ifEmpty { existing?.statistics?.topArtifacts.orEmpty() },
                mainStatUsage = domObservedStats.mainStatUsage
                    .ifEmpty { jsonStats?.mainStatUsage.orEmpty() }
                    .ifEmpty { existing?.statistics?.mainStatUsage.orEmpty() },
                constellationOwnership = domObservedStats.constellationOwnership
                    .ifEmpty { jsonStats?.constellationOwnership.orEmpty() }
                    .ifEmpty { existing?.statistics?.constellationOwnership.orEmpty() },
                statBars = statBars,
                endgameNotes = endgameNotes,
                benchmarkTargets = benchmarkTargets,
                extraTables = extraStatTables
            ),
            teams = TeamsData(
                overview = findParagraphAfterHeading(teamsDoc, "Teams")
                    ?: existing?.teams?.overview.orEmpty(),
                rankingGroups = rankingGroups,
                teams = flatTeams,
                synergies = synergies
            ),
            fetchedAt = System.currentTimeMillis(),
            isBundledSnapshot = false
        )
    }

    private fun extractCharacterName(anchor: Element, slug: String): String {
        val text = anchor.select("span, div, p")
            .map { it.ownText().trim() }
            .firstOrNull { candidate ->
                candidate.length >= 2 &&
                    !Regex("""^C[0-6]$""").matches(candidate) &&
                    !candidate.equals("NEW", ignoreCase = true) &&
                    knownElements.none { it.equals(candidate, ignoreCase = true) }
            }
        return text ?: slug.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
    }

    private fun extractTags(text: String): List<String> {
        val candidates = listOf(
            "comfort", "flexible", "CC", "high app", "driver", "reaction",
            "expert (-1)", "expert (-2)"
        )
        val result = mutableListOf<String>()
        for (tag in candidates) {
            if (text.contains(tag, ignoreCase = true)) result += tag
        }
        Regex("""partner\s*\([^)]+\)""", RegexOption.IGNORE_CASE).findAll(text).forEach {
            result += it.value.lowercase()
        }
        return result.distinct()
    }

    private fun extractLabelValue(text: String, label: String, stopLabels: List<String>): String? {
        val stops = stopLabels.joinToString("|") { Regex.escape(it) }
        val pattern = Regex("""${Regex.escape(label)}\s*[:\-]?\s*(.+?)(?=(?:$stops|$))""")
        return pattern.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.length in 1..60 }
    }

    private fun extractBaseStats(text: String): List<StatEntry> {
        val stats = mutableListOf<StatEntry>()
        val patterns = listOf(
            "Base HP" to Regex("""Base HP\s*([0-9,]+)"""),
            "Base ATK" to Regex("""Base ATK\s*([0-9,]+)"""),
            "Base DEF" to Regex("""Base DEF\s*([0-9,]+)"""),
            "CRIT DMG" to Regex("""CRIT DMG\s*([0-9.]+%)"""),
            "CRIT Rate" to Regex("""CRIT Rate\s*([0-9.]+%)"""),
            "Energy Recharge" to Regex("""Energy Recharge\s*([0-9.]+%)"""),
            "Elemental Mastery" to Regex("""Elemental Mastery\s*([0-9,]+)"""),
            "HP%" to Regex("""HP\s*([0-9.]+%)"""),
            "ATK%" to Regex("""ATK\s*([0-9.]+%)"""),
            "DEF%" to Regex("""DEF\s*([0-9.]+%)""")
        )
        for ((label, regex) in patterns) {
            val value = regex.find(text)?.groupValues?.getOrNull(1) ?: continue
            val ratio = when (label) {
                "Base HP" -> (value.replace(",", "").toFloatOrNull() ?: 0f) / 16000f
                "Base ATK" -> (value.replace(",", "").toFloatOrNull() ?: 0f) / 400f
                "Base DEF" -> (value.replace(",", "").toFloatOrNull() ?: 0f) / 1000f
                else -> 0.72f
            }.coerceIn(0f, 1f)
            stats += StatEntry(label = label, value = value, ratio = ratio)
        }
        return stats.distinctBy { it.label }.take(5)
    }

    private fun extractMaterials(doc: Document, headingQuery: String): List<MaterialItem> {
        val heading = doc.select("h2, h3, h4, h5").firstOrNull {
            it.text().contains(headingQuery, ignoreCase = true)
        } ?: return emptyList()

        val results = mutableListOf<MaterialItem>()
        val seen = mutableSetOf<String>()
        var sib = heading.nextElementSibling()
        var steps = 0

        while (sib != null && steps < 10) {
            if (sib.tagName() in listOf("h2", "h3") && !sib.text().contains(headingQuery, ignoreCase = true)) {
                break
            }

            // Look for material cards/rows containing an image or quantity number.
            val candidates = sib.select("tr, li, div, a").filter { node ->
                val txt = node.text().trim()
                val hasImg = node.selectFirst("img") != null
                val hasAmount = Regex("""\b\d[\d,]*\b""").containsMatchIn(txt)
                txt.length in 3..90 && (hasImg || node.tagName() == "tr" || node.tagName() == "li") && hasAmount &&
                    node.children().size <= 5
            }

            for (node in candidates) {
                val img = node.selectFirst("img")
                val iconUrl = resolveImageUrl(img?.attr("src").orEmpty())
                val rawText = node.text().trim()
                val amountMatch = Regex("""(\d[\d,]*)\s*$""").find(rawText)
                    ?: Regex("""^(\d[\d,]*)\s+""").find(rawText)
                    ?: Regex("""\b(\d[\d,]+)\b""").find(rawText)
                    ?: continue
                val amount = amountMatch.groupValues[1]
                val name = rawText.replace(amountMatch.value, "")
                    .replace(Regex("""[×x]\s*$"""), "")
                    .trim()
                if (name.length < 3 || name.length > 56) continue
                if (name.contains("level", ignoreCase = true) && name.contains("to", ignoreCase = true)) continue
                val key = name.lowercase()
                if (seen.add(key)) {
                    results += MaterialItem(name = name, amount = amount, iconUrl = iconUrl)
                }
            }

            if (results.size >= 14) break
            sib = sib.nextElementSibling()
            steps++
        }

        return results.take(14)
    }

    private fun extractSkills(doc: Document): List<SkillEntry> {
        val categories = listOf("Normal Attack", "Elemental Skill", "Elemental Burst")
        val results = mutableListOf<SkillEntry>()

        for (cat in categories) {
            val heading = doc.select("h2, h3, h4, h5, span, div").firstOrNull {
                it.ownText().equals(cat, ignoreCase = true)
            } ?: continue

            val container = heading.parent()?.takeIf { it.text().length in 20..3500 } ?: heading.parent()?.parent()
            val iconUrl = resolveImageUrl(
                container?.selectFirst("img")?.attr("src")
                    ?: heading.nextElementSibling()?.selectFirst("img")?.attr("src").orEmpty()
            )

            var name = ""
            val descParts = mutableListOf<String>()
            val multipliers = mutableListOf<StatEntry>()

            var sib = heading.nextElementSibling()
            var steps = 0
            while (sib != null && steps < 14) {
                val txt = sib.text().trim()
                if (sib.tagName() in listOf("h2", "h3") ||
                    categories.any { !it.equals(cat, ignoreCase = true) && txt.equals(it, ignoreCase = true) } ||
                    txt.contains("Passive Talents", ignoreCase = true)
                ) break

                if (name.isBlank() && txt.length in 3..65 && !txt.contains("Full multiplier", ignoreCase = true)) {
                    name = txt
                } else if (sib.tagName() == "table") {
                    sib.select("tr").forEach { tr ->
                        val cols = tr.select("td, th").map { it.text().trim() }
                        if (cols.size >= 2 && cols[0].isNotBlank() && cols[1].isNotBlank() &&
                            !cols[0].equals("Stat", ignoreCase = true)
                        ) {
                            multipliers += StatEntry(label = cols[0].take(42), value = cols.last().take(24))
                        }
                    }
                } else if (txt.contains("multiplier table", ignoreCase = true)) {
                    sib.select("div, li, p").forEach { m ->
                        val line = m.text().trim()
                        val match = Regex("""^([A-Za-z0-9\-\s/()]+?)\s*[:\-]?\s*([0-9]+(?:\.[0-9]+)?%(?:×\d+)?|[0-9]+(?:\.[0-9]+)?s|\d+)$""")
                            .find(line)
                        if (match != null) {
                            multipliers += StatEntry(
                                label = match.groupValues[1].trim().take(42),
                                value = match.groupValues[2].trim()
                            )
                        }
                    }
                } else if (txt.length > 20 && descParts.size < 4 && !txt.contains("Full multiplier", ignoreCase = true)) {
                    descParts += txt
                }

                sib = sib.nextElementSibling()
                steps++
            }

            if (name.isNotBlank() || descParts.isNotEmpty() || multipliers.isNotEmpty()) {
                results += SkillEntry(
                    category = cat,
                    name = name.ifBlank { cat },
                    description = descParts.joinToString("\n\n").take(900),
                    multipliers = multipliers.distinctBy { it.label }.take(14),
                    iconUrl = iconUrl
                )
            }
        }
        return results
    }

    private fun extractPassives(doc: Document): List<SkillEntry> {
        val heading = doc.select("h2, h3, h4").firstOrNull {
            it.text().contains("Passive Talents", ignoreCase = true)
        } ?: return emptyList()

        val results = mutableListOf<SkillEntry>()
        var sib = heading.nextElementSibling()
        var steps = 0
        while (sib != null && steps < 10) {
            if (sib.tagName() in listOf("h2", "h3") && sib.text().contains("Constellation", ignoreCase = true)) break
            val blocks = sib.select("div, article").filter { el ->
                val h = el.selectFirst("h4, h5, strong")
                val p = el.selectFirst("p")
                h != null && p != null && el.text().length in 25..700
            }
            if (blocks.isNotEmpty()) {
                blocks.forEach { block ->
                    val name = block.selectFirst("h4, h5, strong")?.text()?.trim().orEmpty()
                    val desc = block.select("p").joinToString(" ") { it.text().trim() }
                    val iconUrl = resolveImageUrl(block.selectFirst("img")?.attr("src").orEmpty())
                    if (name.isNotBlank() && desc.isNotBlank() && results.none { it.name.equals(name, ignoreCase = true) }) {
                        results += SkillEntry(
                            category = "Passive",
                            name = name,
                            description = desc.take(600),
                            iconUrl = iconUrl
                        )
                    }
                }
            }
            sib = sib.nextElementSibling()
            steps++
        }
        return results.take(6)
    }

    private fun extractConstellations(doc: Document): List<ConstellationEntry> {
        val results = mutableListOf<ConstellationEntry>()
        for (level in listOf("C1", "C2", "C3", "C4", "C5", "C6")) {
            val node = doc.select("h3, h4, h5, span, div").firstOrNull {
                it.ownText().trim().equals(level, ignoreCase = true)
            } ?: continue
            val container = node.parent()?.takeIf { it.text().length in 15..1200 } ?: continue
            val iconUrl = resolveImageUrl(container.selectFirst("img")?.attr("src").orEmpty())
            val titleEl = container.selectFirst("h3, h4, h5, strong")?.text()?.trim()
                ?.takeIf { !it.equals(level, ignoreCase = true) && it.length in 2..64 }
            val full = container.text().trim().removePrefix(level).trim()
            val desc = if (titleEl != null) full.removePrefix(titleEl).trim() else full
            if (desc.length > 6) {
                results += ConstellationEntry(
                    level = level,
                    name = titleEl ?: level,
                    description = desc.take(700),
                    iconUrl = iconUrl
                )
            }
        }
        return results
    }

    private fun findParagraphAfterHeading(doc: Document, headingQuery: String): String? {
        val heading = doc.select("h2, h3, h4").firstOrNull {
            it.text().contains(headingQuery, ignoreCase = true)
        } ?: return null
        var sib = heading.nextElementSibling()
        var steps = 0
        while (sib != null && steps < 5) {
            val t = sib.text().trim()
            if (sib.tagName() == "p" && t.length > 25) return t
            val nestedP = sib.selectFirst("p")?.text()?.trim()
            if (!nestedP.isNullOrBlank() && nestedP.length > 25) return nestedP
            sib = sib.nextElementSibling()
            steps++
        }
        return null
    }

    private fun extractBulletSection(doc: Document, headingQuery: String): List<String> {
        val heading = doc.select("h2, h3, h4, strong, div").firstOrNull {
            it.ownText().equals(headingQuery, ignoreCase = true)
        } ?: return emptyList()
        val list = heading.nextElementSibling()
            ?: heading.parent()?.selectFirst("ul, ol")
            ?: return emptyList()
        return list.select("li").map { it.text().trim() }.filter { it.isNotBlank() }.take(10)
    }

    private fun extractSectionBullets(doc: Document, headingQuery: String): List<String> {
        val heading = doc.select("h2, h3").firstOrNull {
            it.text().contains(headingQuery, ignoreCase = true)
        } ?: return emptyList()
        val out = mutableListOf<String>()
        var sib = heading.nextElementSibling()
        var steps = 0
        while (sib != null && steps < 8 && sib.tagName() != "h2") {
            sib.select("li").forEach { li ->
                val t = li.text().trim()
                if (t.length in 10..260) out += t
            }
            if (sib.tagName() == "p" && sib.text().trim().length in 20..260) {
                out += sib.text().trim()
            }
            sib = sib.nextElementSibling()
            steps++
        }
        return out.distinct().take(8)
    }

    private fun extractGameplayLoop(doc: Document): List<String> {
        val heading = doc.select("h2, h3, h4").firstOrNull {
            it.text().contains("Gameplay Loop", ignoreCase = true) ||
                it.text().contains("How to Play", ignoreCase = true)
        } ?: return emptyList()
        val items = mutableListOf<String>()
        var sib = heading.nextElementSibling()
        var steps = 0
        while (sib != null && steps < 6 && sib.tagName() != "h2") {
            sib.select("li").forEach { li ->
                val t = li.text().trim()
                if (t.length in 10..220) items += t
            }
            if (items.size >= 8) break
            sib = sib.nextElementSibling()
            steps++
        }
        return items.take(8)
    }

    private fun extractCombos(doc: Document): List<ComboEntry> {
        val heading = doc.select("h2, h3, h4").firstOrNull {
            it.text().contains("Combo", ignoreCase = true)
        } ?: return emptyList()
        val results = mutableListOf<ComboEntry>()
        var sib = heading.nextElementSibling()
        var steps = 0
        while (sib != null && steps < 10 && sib.tagName() != "h2") {
            val txt = sib.text().trim()
            val notationMatch = Regex("""\b(Q\s+[A-Za-z0-9()\[\] \->]+)\b""").find(txt)
            if (notationMatch != null && notationMatch.value.length in 5..64) {
                val notes = txt.replace(notationMatch.value, "").trim().take(240)
                val title = sib.selectFirst("h4, h5, strong")?.text()?.trim().orEmpty()
                    .ifBlank { "Combo ${results.size + 1}" }
                results += ComboEntry(
                    title = title,
                    notation = notationMatch.value.trim(),
                    notes = notes
                )
            }
            if (results.size >= 8) break
            sib = sib.nextElementSibling()
            steps++
        }
        return results
    }

    private fun extractWeapons(doc: Document): List<WeaponRanking> {
        val tables = doc.select("table")
        val rankings = mutableListOf<WeaponRanking>()
        for (table in tables) {
            val headers = table.select("thead th, tr:first-child th").map { it.text().trim() }
            val headerJoined = headers.joinToString(" ").lowercase()
            val contextHint = when {
                headerJoined.contains("melt") -> "Melt"
                headerJoined.contains("overload") -> "Overload"
                headerJoined.contains("vaporize") || headerJoined.contains("vape") -> "Vaporize"
                headerJoined.contains("freeze") -> "Freeze"
                headerJoined.contains("bloom") -> "Bloom"
                headerJoined.contains("aggravate") -> "Aggravate"
                headerJoined.contains("spread") -> "Spread"
                else -> table.previousElementSibling()?.text()?.take(24).orEmpty()
            }

            val rows = table.select("tbody tr").ifEmpty { table.select("tr") }
            for (row in rows) {
                val tdElements = row.select("td")
                if (tdElements.size < 2) continue
                val rawName = tdElements[0].text().trim()
                if (rawName.isBlank() || rawName.equals("Weapon", ignoreCase = true)) continue
                val pct1 = tdElements.getOrNull(1)?.text()?.trim().orEmpty()
                val pct2 = tdElements.getOrNull(2)?.text()?.trim().orEmpty()
                if (!pct1.contains("%") && !pct2.contains("%")) continue

                val img = tdElements[0].selectFirst("img") ?: row.selectFirst("img")
                val iconUrl = resolveImageUrl(img?.attr("src").orEmpty())
                val ref = Regex("""R[1-5]""").find(rawName)?.value ?: "R1"
                val cleanName = rawName.replace(Regex("""\s*R[1-5]\s*$"""), "").trim()
                val notes = tdElements.drop(3).joinToString(" · ") { it.text().trim() }
                    .replace(Regex("""^—$"""), "")

                rankings += WeaponRanking(
                    name = cleanName,
                    refinement = ref,
                    teamPercent = pct1.take(18),
                    soloPercent = if (pct2.contains("%")) pct2.take(18) else "",
                    context = contextHint.replace(Regex("""Weapon|Notes""", RegexOption.IGNORE_CASE), "").trim().take(20),
                    notes = notes.take(140),
                    iconUrl = iconUrl
                )
            }
        }
        return rankings.distinctBy { "${it.name}|${it.refinement}|${it.context}|${it.teamPercent}" }.take(24)
    }

    private fun extractArtifacts(doc: Document): List<ArtifactSetRec> {
        val results = mutableListOf<ArtifactSetRec>()
        val heading = doc.select("h2, h3, h4").firstOrNull {
            it.text().contains("Artifact", ignoreCase = true)
        } ?: return emptyList()
        var sib = heading.nextElementSibling()
        var count = 0
        while (sib != null && count < 10 && sib.tagName() !in listOf("h2")) {
            val cards = sib.select("div, tr, li").filter { el ->
                val txt = el.text().trim()
                el.selectFirst("img") != null && txt.length in 6..260 && el.children().size <= 5
            }
            if (cards.isNotEmpty()) {
                for (card in cards) {
                    val text = card.text().trim()
                    val iconUrl = resolveImageUrl(card.selectFirst("img")?.attr("src").orEmpty())
                    val pieces = if (text.contains("2pc", ignoreCase = true)) "2pc+2pc" else "4pc"
                    val title = card.selectFirst("strong, h4, h5, span")?.text()?.trim()
                        ?.takeIf { it.length in 4..70 } ?: text.take(65)
                    val notes = text.removePrefix(title).trim().take(220)
                    if (results.none { it.name.equals(title, ignoreCase = true) }) {
                        results += ArtifactSetRec(name = title, pieces = pieces, notes = notes, iconUrl = iconUrl)
                    }
                }
            } else {
                val text = sib.text().trim()
                if (text.length in 6..220) {
                    results += ArtifactSetRec(
                        name = text.take(72),
                        pieces = if (text.contains("2pc", ignoreCase = true)) "2pc+2pc" else "4pc",
                        notes = if (text.length > 72) text else "",
                        iconUrl = resolveImageUrl(sib.selectFirst("img")?.attr("src").orEmpty())
                    )
                }
            }
            sib = sib.nextElementSibling()
            count++
        }
        return results.take(8)
    }

    private fun extractMainStats(doc: Document, text: String): List<StatEntry> {
        val result = mutableListOf<StatEntry>()
        for (slot in listOf("Sands", "Goblet", "Circlet")) {
            val match = Regex("""$slot\s*[:\-]?\s*([A-Za-z0-9 %/]+)""").find(text)?.groupValues?.getOrNull(1)
            if (!match.isNullOrBlank()) {
                result += StatEntry(label = slot, value = match.trim().take(48))
            }
        }
        // Fallback: inspect table rows labeled Sands/Goblet/Circlet
        if (result.isEmpty()) {
            doc.select("tr").forEach { tr ->
                val cols = tr.select("td, th").map { it.text().trim() }
                if (cols.size >= 2 && cols[0] in listOf("Sands", "Goblet", "Circlet")) {
                    result += StatEntry(label = cols[0], value = cols[1].take(48))
                }
            }
        }
        return result.distinctBy { it.label }
    }

    private fun extractPriorityList(doc: Document, query: String): List<String> {
        val heading = doc.select("h3, h4, h5, strong, div").firstOrNull {
            it.ownText().contains(query, ignoreCase = true)
        } ?: return emptyList()
        val text = heading.nextElementSibling()?.text()?.trim()
            ?: heading.parent()?.text()?.trim().orEmpty()
        val cleaned = text.replace(Regex(""".*?$query\s*[:\-]?\s*""", RegexOption.IGNORE_CASE), "")
        return cleaned.split(Regex("""\s*(?:>|→|/|•|,)\s*"""))
            .map { it.trim() }
            .filter { it.length in 2..36 }
            .distinct()
            .take(6)
    }

    private fun extractBuildNotes(doc: Document): List<String> {
        val heading = doc.select("h2, h3").firstOrNull {
            it.text().contains("Build", ignoreCase = true)
        } ?: return emptyList()
        val notes = mutableListOf<String>()
        var sib = heading.nextElementSibling()
        var steps = 0
        while (sib != null && steps < 10 && sib.tagName() != "h2") {
            if (sib.tagName() == "p") {
                val t = sib.text().trim()
                if (t.length in 30..280) notes += t
            }
            sib = sib.nextElementSibling()
            steps++
        }
        return notes.distinct().take(6)
    }

    private fun extractStatBars(doc: Document, baseStats: List<StatEntry>): List<StatEntry> {
        val result = mutableListOf<StatEntry>()
        result.addAll(baseStats)
        val heading = doc.select("h2, h3").firstOrNull {
            it.text().contains("Statistics", ignoreCase = true)
        }
        if (heading != null) {
            var sib = heading.nextElementSibling()
            var steps = 0
            while (sib != null && steps < 8 && sib.tagName() != "h2") {
                sib.select("tr").forEach { tr ->
                    val cols = tr.select("td").map { it.text().trim() }
                    if (cols.size >= 2 && cols[1].contains("%")) {
                        val pct = Regex("""([0-9.]+)%""").find(cols[1])?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 50f
                        result += StatEntry(
                            label = cols[0].take(38),
                            value = cols[1].take(20),
                            ratio = (pct / 100f).coerceIn(0.05f, 1f)
                        )
                    }
                }
                sib = sib.nextElementSibling()
                steps++
            }
        }
        return result.distinctBy { it.label }.take(10)
    }

    private fun extractBenchmarks(doc: Document): List<StatEntry> {
        val out = mutableListOf<StatEntry>()
        val regexes = listOf(
            "Energy Recharge" to Regex("""(?:ER|Energy Recharge)\s*[:\-]?\s*([0-9]{2,3}\s*[-–]\s*[0-9]{2,3}%|[0-9]{2,3}%[+]?)"""),
            "CRIT Rate" to Regex("""CRIT Rate\s*[:\-]?\s*([0-9]{2,3}\s*[-–]\s*[0-9]{2,3}%|[0-9]{2,3}%[+]?)"""),
            "CRIT DMG" to Regex("""CRIT DMG\s*[:\-]?\s*([0-9]{2,3}\s*[-–]\s*[0-9]{2,3}%|[0-9]{2,3}%[+]?)"""),
            "Elemental Mastery" to Regex("""(?:EM|Elemental Mastery)\s*[:\-]?\s*([0-9]{2,4}\s*[-–]\s*[0-9]{2,4}|[0-9]{2,4}[+]?)""")
        )
        val body = doc.body().text()
        for ((label, rx) in regexes) {
            val match = rx.find(body)?.groupValues?.getOrNull(1) ?: continue
            out += StatEntry(label = label, value = match.trim(), ratio = 0.8f)
        }
        return out
    }

    private fun extractStatTables(doc: Document): List<StatTable> {
        val heading = doc.select("h2, h3").firstOrNull {
            it.text().contains("Statistics", ignoreCase = true)
        } ?: return emptyList()
        val tables = mutableListOf<StatTable>()
        var sib = heading.nextElementSibling()
        var steps = 0
        var lastTitle = "Statistics"
        while (sib != null && steps < 14 && sib.tagName() != "h2") {
            if (sib.tagName() in listOf("h3", "h4")) {
                lastTitle = sib.text().trim()
            }
            val foundTables = if (sib.tagName() == "table") listOf(sib) else sib.select("table")
            for (t in foundTables) {
                val rows = t.select("tr").mapNotNull { tr ->
                    val cols = tr.select("td").map { it.text().trim() }
                    if (cols.size >= 2 && cols[0].isNotBlank() && cols[1].isNotBlank()) {
                        StatEntry(label = cols[0].take(40), value = cols.drop(1).joinToString(" · ").take(36))
                    } else null
                }
                if (rows.isNotEmpty()) {
                    tables += StatTable(title = lastTitle, rows = rows.take(12))
                }
            }
            sib = sib.nextElementSibling()
            steps++
        }
        return tables.take(6)
    }

    private fun extractTeams(doc: Document, selfSlug: String): List<TeamComp> {
        val sectionHeading = doc.select("h2, h3").firstOrNull {
            val t = it.text()
            t.contains("Team", ignoreCase = true)
        } ?: return emptyList()

        val comps = mutableListOf<TeamComp>()
        val seenSignatures = mutableSetOf<String>()
        var sib = sectionHeading.nextElementSibling()
        var steps = 0
        var lastHeading = ""

        while (sib != null && steps < 30) {
            if (sib.tagName() == "h2" && !sib.text().contains("Team", ignoreCase = true) &&
                !sib.text().contains("Synerg", ignoreCase = true)
            ) break

            if (sib.tagName() in listOf("h3", "h4", "h5")) {
                lastHeading = sib.text().trim()
            }

            // Look for card/row containers holding 2..5 character links representing an actual team composition.
            val candidateBoxes = sib.select("div, article, section").filter { box ->
                val links = box.select("a[href*='/genshin-impact/characters/']")
                    .mapNotNull { Regex("""/genshin-impact/characters/([a-z0-9-]+)""").find(it.attr("href"))?.groupValues?.getOrNull(1) }
                    .distinct()
                val nestedHasSame = box.children().any { child ->
                    child.select("a[href*='/genshin-impact/characters/']")
                        .mapNotNull { Regex("""/genshin-impact/characters/([a-z0-9-]+)""").find(it.attr("href"))?.groupValues?.getOrNull(1) }
                        .distinct().size == links.size && links.size in 2..4
                }
                links.size in 2..4 && !nestedHasSame
            }

            for (box in candidateBoxes) {
                val links = box.select("a[href*='/genshin-impact/characters/']")
                val members = links.mapNotNull { link ->
                    val mSlug = Regex("""/genshin-impact/characters/([a-z0-9-]+)""").find(link.attr("href"))
                        ?.groupValues?.getOrNull(1) ?: return@mapNotNull null
                    val img = link.selectFirst("img")
                    val imgUrl = resolveImageUrl(img?.attr("src").orEmpty())
                    val name = link.text().trim()
                        .replace(Regex("""\bC[0-6]\b"""), "").trim()
                        .ifBlank {
                            mSlug.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
                        }
                    val element = knownElements.firstOrNull {
                        link.outerHtml().contains(it, ignoreCase = true) ||
                            img?.attr("alt").orEmpty().contains(it, ignoreCase = true)
                    } ?: "Unknown"
                    TeamMember(name = name, slug = mSlug, element = element, imageUrl = imgUrl)
                }.distinctBy { it.slug }.take(4)

                if (members.size < 2) continue
                val sig = members.map { it.slug }.sorted().joinToString("|")
                if (!seenSignatures.add(sig)) continue

                val title = box.selectFirst("h3, h4, h5, strong")?.text()?.trim()
                    ?.takeIf { it.length in 3..55 && members.none { m -> it.equals(m.name, ignoreCase = true) } }
                    ?: lastHeading.takeIf { it.length in 3..55 }
                    ?: "Team ${comps.size + 1}"

                val desc = box.select("p").firstOrNull { it.text().trim().length > 20 }?.text()?.trim().orEmpty()
                val archetype = listOf("Melt", "Vaporize", "Overload", "Freeze", "Bloom", "Hyperbloom", "Aggravate", "Spread", "Quicken", "Swirl", "Geo", "Mono")
                    .firstOrNull { "$title $desc".contains(it, ignoreCase = true) }.orEmpty()

                comps += TeamComp(
                    title = title,
                    archetype = archetype,
                    description = desc.take(260),
                    members = members
                )
            }

            sib = sib.nextElementSibling()
            steps++
        }

        // Fallback if team boxes couldn't be isolated: group unique linked characters into 1 card with images.
        if (comps.isEmpty()) {
            val fallbackMembers = doc.select("a[href*='/genshin-impact/characters/']")
                .mapNotNull { link ->
                    val mSlug = Regex("""/genshin-impact/characters/([a-z0-9-]+)""").find(link.attr("href"))
                        ?.groupValues?.getOrNull(1) ?: return@mapNotNull null
                    if (mSlug == selfSlug) return@mapNotNull null
                    val imgUrl = resolveImageUrl(link.selectFirst("img")?.attr("src").orEmpty())
                    val mName = link.text().trim().ifBlank {
                        mSlug.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
                    }
                    if (mName.length > 32) return@mapNotNull null
                    TeamMember(name = mName, slug = mSlug, imageUrl = imgUrl)
                }
                .distinctBy { it.slug }
                .take(8)
            if (fallbackMembers.isNotEmpty()) {
                comps += TeamComp(
                    title = "Recommended Teammates",
                    archetype = "",
                    description = "Tap any character to open their full build guide.",
                    members = fallbackMembers
                )
            }
        }

        return comps.take(16)
    }

    private fun extractSynergies(doc: Document, selfSlug: String): List<SynergyItem> {
        val synergyHeading = doc.select("h2, h3, h4").firstOrNull {
            it.text().contains("Synerg", ignoreCase = true)
        }
        val scope = synergyHeading?.parent()?.takeIf { it.select("a[href*='/genshin-impact/characters/']").isNotEmpty() }
            ?: doc

        return scope.select("a[href*='/genshin-impact/characters/']")
            .mapNotNull { link ->
                val href = link.attr("href")
                val mSlug = Regex("""/genshin-impact/characters/([a-z0-9-]+)""").find(href)
                    ?.groupValues?.getOrNull(1) ?: return@mapNotNull null
                if (mSlug == selfSlug) return@mapNotNull null
                val img = link.selectFirst("img")
                val imageUrl = resolveImageUrl(img?.attr("src").orEmpty())
                val name = link.text().trim().ifBlank {
                    mSlug.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
                }
                if (name.length > 32) return@mapNotNull null
                val element = knownElements.firstOrNull {
                    link.outerHtml().contains(it, ignoreCase = true) ||
                        img?.attr("alt").orEmpty().contains(it, ignoreCase = true)
                } ?: "Unknown"
                val note = link.parent()?.selectFirst("p")?.text()?.trim()?.take(180).orEmpty()
                SynergyItem(
                    name = name,
                    slug = mSlug.ifBlank { name.toCharacterSlug() },
                    element = element,
                    note = note,
                    imageUrl = imageUrl
                )
            }
            .distinctBy { it.slug }
            .take(16)
    }

    private fun extractLevelStatsFromDom(
        doc: Document,
        profileText: String,
        fallbackBaseStats: List<StatEntry>
    ): List<LevelStatSnapshot> {
        val levelLabel = Regex("""LEVEL\s+(\d+/\d+|\d+\+?)""", RegexOption.IGNORE_CASE)
            .find(profileText)?.groupValues?.getOrNull(1) ?: "90/90"
        val hp = fallbackBaseStats.firstOrNull { it.label.contains("HP", ignoreCase = true) }?.value
            ?: Regex("""BASE\s+HP\s*([0-9,]+)""", RegexOption.IGNORE_CASE).find(profileText)?.groupValues?.getOrNull(1).orEmpty()
        val atk = fallbackBaseStats.firstOrNull { it.label.contains("ATK", ignoreCase = true) }?.value
            ?: Regex("""BASE\s+ATK\s*([0-9,]+)""", RegexOption.IGNORE_CASE).find(profileText)?.groupValues?.getOrNull(1).orEmpty()
        val def = fallbackBaseStats.firstOrNull { it.label.contains("DEF", ignoreCase = true) }?.value
            ?: Regex("""BASE\s+DEF\s*([0-9,]+)""", RegexOption.IGNORE_CASE).find(profileText)?.groupValues?.getOrNull(1).orEmpty()
        val asc = fallbackBaseStats.firstOrNull {
            !it.label.contains("Base HP", ignoreCase = true) &&
                !it.label.contains("Base ATK", ignoreCase = true) &&
                !it.label.contains("Base DEF", ignoreCase = true)
        }
        return if (hp.isNotBlank() || atk.isNotBlank() || def.isNotBlank()) {
            listOf(
                LevelStatSnapshot(
                    level = levelLabel,
                    hp = hp,
                    atk = atk,
                    def = def,
                    ascensionStatLabel = asc?.label.orEmpty(),
                    ascensionStatValue = asc?.value.orEmpty()
                )
            )
        } else {
            emptyList()
        }
    }

    /**
     * Parses Prydwen's stacked card-style Weapon Ranking blocks (icon + name + R1-R5 + Team % + Solo % + notes)
     * plus detects Team View tabs/headers.
     */
    private fun extractWeaponCards(doc: Document): List<WeaponRanking> {
        val results = mutableListOf<WeaponRanking>()
        val seen = mutableSetOf<String>()

        // Walk containers holding weapon % metrics (e.g., "112.51% ... TEAM ... 128.32% ... SOLO")
        val candidates = doc.select("div, article, section").filter { el ->
            val txt = el.text().trim()
            val hasPct = Regex("""\d{2,3}\.\d{1,2}%""").containsMatchIn(txt)
            val hasRef = Regex("""\bR[1-5]\b""").containsMatchIn(txt)
            val hasImg = el.selectFirst("img") != null
            hasPct && hasRef && hasImg && txt.length in 18..550 &&
                el.children().size in 2..8
        }

        for (card in candidates) {
            // Skip wrapper divs that contain multiple inner weapon cards
            val innerMatches = card.select("div").count { child ->
                child !== card && Regex("""\bR[1-5]\b""").containsMatchIn(child.ownText())
            }
            if (innerMatches > 2) continue

            val text = card.text().trim()
            val headerEl = card.select("div, span, h3, h4, h5, strong").firstOrNull { node ->
                val t = node.text().trim()
                t.length in 4..64 && Regex("""\bR[1-5]\b$""").containsMatchIn(t)
            } ?: continue
            val rawTitle = headerEl.text().trim()
            val ref = Regex("""\b(R[1-5])\b""").find(rawTitle)?.groupValues?.getOrNull(1) ?: "R1"
            val name = rawTitle.replace(Regex("""\s*\bR[1-5]\b\s*$"""), "").trim()
            if (name.length < 3 || name.length > 52) continue

            val pcts = Regex("""(\d{2,3}(?:\.\d{1,2})?%)""").findAll(text).map { it.value }.toList()
            if (pcts.isEmpty()) continue
            val teamPct = pcts.first()
            val soloPct = pcts.getOrNull(1).orEmpty()

            // Try to detect context labels right under each %
            val teamLabel = Regex("""([A-Za-z0-9 (),\-]+-\s*TEAM)""", RegexOption.IGNORE_CASE)
                .find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val soloLabel = Regex("""([A-Za-z0-9 (),\-]+-\s*SOLO)""", RegexOption.IGNORE_CASE)
                .find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val context = teamLabel.replace(Regex("""\s*-\s*TEAM$""", RegexOption.IGNORE_CASE), "").trim()
                .ifBlank {
                    card.parent()?.previousElementSibling()?.text()?.trim()?.take(28).orEmpty()
                }

            val img = card.selectFirst("img")
            val iconUrl = resolveImageUrl(img?.attr("src").orEmpty())
            val clsHtml = card.outerHtml().lowercase()
            val rarity = when {
                clsHtml.contains("rarity-4") || clsHtml.contains("four-star") || clsHtml.contains("purple") -> 4
                clsHtml.contains("rarity-3") -> 3
                else -> 5
            }
            val notes = card.select("p").firstOrNull { it.text().trim().length in 10..260 }
                ?.text()?.trim().orEmpty()

            val dedupeKey = "${name.lowercase()}|$ref|$context|$teamPct"
            if (seen.add(dedupeKey)) {
                results += WeaponRanking(
                    name = name,
                    refinement = ref,
                    rarity = rarity,
                    teamPercent = teamPct,
                    teamLabel = teamLabel,
                    soloPercent = soloPct,
                    soloLabel = soloLabel,
                    context = context,
                    notes = notes,
                    iconUrl = iconUrl
                )
            }
        }
        return results.take(36)
    }

    private data class ObservedStatsBundle(
        val lastStatsUpdate: String = "",
        val sampleSize: String = "",
        val dataSourceNote: String = "",
        val topWeapons: List<UsageItem> = emptyList(),
        val topArtifacts: List<UsageItem> = emptyList(),
        val mainStatUsage: List<MainStatUsageGroup> = emptyList(),
        val constellationOwnership: List<ConstellationOwnership> = emptyList()
    )

    /**
     * Parses Prydwen's "Observed <Name> Profile Data" statistics tab matching Enka usage cards.
     */
    private fun extractObservedStatistics(doc: Document, statsText: String): ObservedStatsBundle {
        val lastUpdate = Regex("""Last statistics update:\s*([A-Za-z0-9/,\s-]+?)(?:\s{2,}|Based|SAMPLE|$)""", RegexOption.IGNORE_CASE)
            .find(statsText)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val sample = Regex("""SAMPLE:\s*([0-9,]+)""", RegexOption.IGNORE_CASE)
            .find(statsText)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val sourceNote = Regex("""(Based on Enka-connected profiles[^.]*\.(?:[^.]*\.)?)""", RegexOption.IGNORE_CASE)
            .find(statsText)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        fun parseUsageSection(headingMatch: Regex): List<UsageItem> {
            val heading = doc.select("h2, h3, h4, h5, div, span").firstOrNull {
                headingMatch.containsMatchIn(it.ownText().trim())
            } ?: return emptyList()
            val container = heading.parent()?.parent()?.takeIf { it.text().length in 20..2500 }
                ?: heading.parent() ?: return emptyList()
            val out = mutableListOf<UsageItem>()
            val seen = mutableSetOf<String>()
            container.select("div, li, tr").forEach { row ->
                if (row.children().size > 4) return@forEach
                val txt = row.text().trim()
                val pctMatch = Regex("""(\d{1,3}(?:\.\d+)?%)\s*$""").find(txt) ?: return@forEach
                val name = txt.removeSuffix(pctMatch.value).trim()
                if (name.length !in 2..58 || name.contains("Top Weapons", true) || name.contains("Most Used", true)) return@forEach
                val iconUrl = resolveImageUrl(row.selectFirst("img")?.attr("src").orEmpty())
                if (seen.add(name.lowercase())) {
                    out += UsageItem(name = name, percent = pctMatch.groupValues[1], iconUrl = iconUrl)
                }
            }
            return out.take(10)
        }

        val topWeapons = parseUsageSection(Regex("""^Top Weapons$""", RegexOption.IGNORE_CASE))
        val topArtifacts = parseUsageSection(Regex("""Most Used Artifact Sets""", RegexOption.IGNORE_CASE))

        val mainStatGroups = mutableListOf<MainStatUsageGroup>()
        for (slot in listOf("SANDS", "GOBLET", "CIRCLET")) {
            val slotEl = doc.select("h3, h4, h5, div, span").firstOrNull {
                it.ownText().trim().equals(slot, ignoreCase = true)
            } ?: continue
            val card = slotEl.parent()?.parent()?.takeIf { it.text().length in 15..800 }
                ?: slotEl.parent() ?: continue
            val rows = mutableListOf<StatEntry>()
            val seen = mutableSetOf<String>()
            card.select("div, li, tr").forEach { row ->
                if (row.children().size > 4) return@forEach
                val txt = row.text().trim()
                val pctMatch = Regex("""(\d{1,3}(?:\.\d+)?%)\s*$""").find(txt) ?: return@forEach
                val label = txt.removeSuffix(pctMatch.value).trim()
                if (label.length !in 2..36 || label.contains("Main Stat", true)) return@forEach
                val pctVal = pctMatch.groupValues[1].removeSuffix("%").toFloatOrNull() ?: 0f
                if (seen.add(label.lowercase())) {
                    rows += StatEntry(label = label, value = pctMatch.groupValues[1], ratio = (pctVal / 100f).coerceIn(0.02f, 1f))
                }
            }
            if (rows.isNotEmpty()) {
                mainStatGroups += MainStatUsageGroup(
                    slot = slot.lowercase().replaceFirstChar(Char::uppercase),
                    stats = rows.take(5)
                )
            }
        }

        val ownership = mutableListOf<ConstellationOwnership>()
        for (lvl in listOf("C0", "C1", "C2", "C3", "C4", "C5", "C6")) {
            val node = doc.select("div, span").firstOrNull { it.ownText().trim().equals(lvl, ignoreCase = true) } ?: continue
            val card = node.parent()?.takeIf { it.text().length in 4..80 } ?: continue
            val pct = Regex("""(\d{1,3}(?:\.\d+)?%)""").find(card.text())?.groupValues?.getOrNull(1) ?: continue
            val iconUrl = resolveImageUrl(card.selectFirst("img")?.attr("src").orEmpty())
            ownership += ConstellationOwnership(level = lvl, percent = pct, iconUrl = iconUrl)
        }

        return ObservedStatsBundle(
            lastStatsUpdate = lastUpdate,
            sampleSize = sample,
            dataSourceNote = sourceNote,
            topWeapons = topWeapons,
            topArtifacts = topArtifacts,
            mainStatUsage = mainStatGroups,
            constellationOwnership = ownership
        )
    }

    /**
     * Parses Prydwen's ranked Team Groups (e.g. MAIN DPS ANASTASYA TEAMS) where each card has
     * 4 character tiles (C0-C6 + ER req), tag pill, title, description, relative DPS %, and rotation time.
     */
    private fun extractTeamRankingGroups(doc: Document, selfSlug: String): List<TeamRankingGroup> {
        val groups = mutableListOf<TeamRankingGroup>()
        val groupHeadings = doc.select("h2, h3, h4, div").filter { el ->
            val t = el.ownText().trim()
            t.length in 6..64 && Regex("""TEAMS$""", RegexOption.IGNORE_CASE).containsMatchIn(t) &&
                !t.equals("TEAMS & SYNERGIES", ignoreCase = true) && !t.equals("TEAMS", ignoreCase = true)
        }

        val scopes = if (groupHeadings.isNotEmpty()) {
            groupHeadings.mapNotNull { h ->
                val container = h.parent()?.parent()?.takeIf { it.select("a[href*='/genshin-impact/characters/']").size >= 2 }
                    ?: h.parent()
                container?.let { h.ownText().trim() to it }
            }.distinctBy { it.first.lowercase() }
        } else {
            emptyList()
        }

        for ((groupTitle, scope) in scopes) {
            val overview = scope.select("p").firstOrNull { it.text().trim().length > 40 }?.text()?.trim().orEmpty()
            val note = if (scope.text().contains("COMPARED SOLELY WITHIN", ignoreCase = true)) {
                "TEAM DPS COMPARED SOLELY WITHIN THIS TEAM GROUP"
            } else {
                ""
            }
            val parsedTeams = extractRankedTeamCards(scope, groupTitle, selfSlug)
            if (parsedTeams.isNotEmpty()) {
                groups += TeamRankingGroup(
                    title = groupTitle,
                    note = note,
                    overview = overview,
                    teams = parsedTeams
                )
            }
        }

        // Single fallback group if no explicit "<TYPE> TEAMS" headers matched
        if (groups.isEmpty()) {
            val fallbackTeams = extractRankedTeamCards(doc, "Recommended Teams", selfSlug)
            if (fallbackTeams.isNotEmpty()) {
                groups += TeamRankingGroup(
                    title = "Team Rankings",
                    note = "",
                    overview = "",
                    teams = fallbackTeams
                )
            }
        }

        return groups.take(6)
    }

    private fun extractRankedTeamCards(scope: Element, groupName: String, selfSlug: String): List<TeamComp> {
        val comps = mutableListOf<TeamComp>()
        val seen = mutableSetOf<String>()

        val candidateCards = scope.select("div, article, section").filter { box ->
            val links = box.select("a[href*='/genshin-impact/characters/']")
                .mapNotNull { Regex("""/genshin-impact/characters/([a-z0-9-]+)""").find(it.attr("href"))?.groupValues?.getOrNull(1) }
                .distinct()
            val hasDpsPct = Regex("""\b\d{1,3}(?:\.\d)?%""").containsMatchIn(box.text())
            val hasInnerSame = box.children().any { child ->
                child.select("a[href*='/genshin-impact/characters/']")
                    .mapNotNull { Regex("""/genshin-impact/characters/([a-z0-9-]+)""").find(it.attr("href"))?.groupValues?.getOrNull(1) }
                    .distinct().size == links.size && links.size in 2..4
            }
            links.size in 2..4 && !hasInnerSame && (hasDpsPct || box.text().contains("Rotation", true))
        }

        for (box in candidateCards) {
            val members = box.select("a[href*='/genshin-impact/characters/']").mapNotNull { link ->
                val mSlug = Regex("""/genshin-impact/characters/([a-z0-9-]+)""").find(link.attr("href"))
                    ?.groupValues?.getOrNull(1) ?: return@mapNotNull null
                val tileText = link.parent()?.takeIf { it.text().length <= 60 }?.text() ?: link.text()
                val con = Regex("""\b(C[0-6])\b""").find(tileText)?.groupValues?.getOrNull(1) ?: "C0"
                val er = Regex("""(\d{2,3}\s*ER)""", RegexOption.IGNORE_CASE).find(tileText)?.groupValues?.getOrNull(1)?.uppercase().orEmpty()
                val img = link.selectFirst("img")
                val imgUrl = resolveImageUrl(img?.attr("src").orEmpty())
                val rawName = link.text().trim()
                    .replace(Regex("""\bC[0-6]\b"""), "")
                    .replace(Regex("""\d{2,3}\s*ER""", RegexOption.IGNORE_CASE), "")
                    .trim()
                val elem = knownElements.firstOrNull {
                    rawName.contains(it, ignoreCase = true) ||
                        link.outerHtml().contains(it, ignoreCase = true) ||
                        tileText.contains(it, ignoreCase = true)
                } ?: "Unknown"
                val cleanName = rawName.replace(Regex("""\b(Pyro|Hydro|Anemo|Electro|Dendro|Cryo|Geo)\b""", RegexOption.IGNORE_CASE), "")
                    .trim()
                    .ifBlank { mSlug.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) } }
                TeamMember(
                    name = cleanName,
                    slug = mSlug,
                    element = elem,
                    constellation = con,
                    erRequirement = er,
                    imageUrl = imgUrl
                )
            }.distinctBy { it.slug }.take(4)

            if (members.size < 2) continue
            val boxText = box.text()
            val title = box.selectFirst("h3, h4, h5, strong")?.text()?.trim()
                ?.takeIf { it.length in 3..64 && members.none { m -> it.equals(m.name, true) } }
                ?: "Team ${comps.size + 1}"
            val sig = "${title.lowercase()}|${members.map { it.slug }.sorted().joinToString(",")}"
            if (!seen.add(sig)) continue

            val relDps = Regex("""\b(100(?:\.0)?%|\d{1,2}(?:\.\d{1,2})?%)""").find(boxText)?.groupValues?.getOrNull(1).orEmpty()
            val rotDuration = Regex("""(\d{1,2}(?:\.\d{1,2})?s(?:\s*\([^)]+\))?)""").find(boxText)?.groupValues?.getOrNull(1).orEmpty()
            val desc = box.select("p").firstOrNull { it.text().trim().length > 20 }?.text()?.trim().orEmpty()
            val tagLabel = Regex("""\(([^)]{2,24})\)""").find(title)?.groupValues?.getOrNull(1)?.uppercase().orEmpty()

            comps += TeamComp(
                title = title,
                tagLabel = tagLabel,
                description = desc.take(500),
                relativeDpsPercent = relDps,
                rotationDuration = rotDuration,
                groupName = groupName,
                members = members
            )
        }
        return comps.take(20)
    }

    // --- Optional Gatsby page-data.json structured helpers (gracefully return empty on schema changes) ---

    private fun extractPageDataUnitNode(pageDataJson: String): JSONObject? = runCatching {
        val root = JSONObject(pageDataJson)
        val data = root.optJSONObject("result")?.optJSONObject("data") ?: return@runCatching null
        val keys = data.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val obj = data.optJSONObject(k) ?: continue
            val nodes = obj.optJSONArray("nodes")
            if (nodes != null && nodes.length() > 0) return@runCatching nodes.optJSONObject(0)
            if (obj.has("name") || obj.has("slug")) return@runCatching obj
        }
        null
    }.getOrNull()

    private fun extractLevelStatsFromPageData(pageDataJson: String): List<LevelStatSnapshot> = runCatching {
        val node = extractPageDataUnitNode(pageDataJson) ?: return@runCatching emptyList()
        val arr = node.optJSONArray("stats") ?: node.optJSONArray("levelStats") ?: return@runCatching emptyList()
        val out = mutableListOf<LevelStatSnapshot>()
        for (i in 0 until arr.length()) {
            val s = arr.optJSONObject(i) ?: continue
            val lvl = s.optString("level", s.optString("lvl", ""))
            val hp = s.optString("hp", s.optString("baseHp", ""))
            val atk = s.optString("atk", s.optString("baseAtk", ""))
            val def = s.optString("def", s.optString("baseDef", ""))
            if (lvl.isNotBlank() && (hp.isNotBlank() || atk.isNotBlank())) {
                out += LevelStatSnapshot(
                    level = lvl,
                    hp = hp,
                    atk = atk,
                    def = def,
                    ascensionStatLabel = s.optString("ascensionStat", ""),
                    ascensionStatValue = s.optString("ascensionValue", "")
                )
            }
        }
        out
    }.getOrDefault(emptyList())

    private fun extractAscensionSummaryFromPageData(pageDataJson: String): String = runCatching {
        val node = extractPageDataUnitNode(pageDataJson) ?: return@runCatching ""
        node.optString("ascensionStatSummary", node.optString("ascensionStat", ""))
    }.getOrDefault("")

    private fun extractMaterialsFromPageData(pageDataJson: String, isTalent: Boolean): List<MaterialItem> = runCatching {
        val node = extractPageDataUnitNode(pageDataJson) ?: return@runCatching emptyList()
        val key = if (isTalent) "talentMaterials" else "ascensionMaterials"
        val arr = node.optJSONArray(key) ?: return@runCatching emptyList()
        val out = mutableListOf<MaterialItem>()
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            val name = m.optString("name", "")
            val amount = m.optString("amount", m.optString("count", ""))
            if (name.isNotBlank()) {
                out += MaterialItem(
                    name = name,
                    amount = amount,
                    note = m.optString("source", m.optString("note", "")),
                    iconUrl = resolveImageUrl(m.optString("icon", m.optString("imageUrl", "")))
                )
            }
        }
        out
    }.getOrDefault(emptyList())

    private fun extractWeaponsFromPageData(pageDataJson: String): List<WeaponRanking> = runCatching {
        val node = extractPageDataUnitNode(pageDataJson) ?: return@runCatching emptyList()
        val arr = node.optJSONArray("weapons") ?: node.optJSONArray("weaponRankings") ?: return@runCatching emptyList()
        val out = mutableListOf<WeaponRanking>()
        for (i in 0 until arr.length()) {
            val w = arr.optJSONObject(i) ?: continue
            val name = w.optString("name", "")
            if (name.isBlank()) continue
            out += WeaponRanking(
                name = name,
                refinement = w.optString("refinement", "R1"),
                rarity = w.optInt("rarity", 5),
                teamPercent = w.optString("teamPercent", w.optString("percent", "")),
                soloPercent = w.optString("soloPercent", ""),
                context = w.optString("context", ""),
                notes = w.optString("notes", ""),
                iconUrl = resolveImageUrl(w.optString("icon", ""))
            )
        }
        out
    }.getOrDefault(emptyList())

    private fun extractEnkaStatsFromPageData(pageDataJson: String): ObservedStatsBundle? = runCatching {
        val node = extractPageDataUnitNode(pageDataJson) ?: return@runCatching null
        val statsObj = node.optJSONObject("statistics") ?: node.optJSONObject("enkaStats") ?: return@runCatching null
        val sample = statsObj.optString("sampleSize", statsObj.optString("sample", ""))
        val date = statsObj.optString("lastUpdated", "")
        if (sample.isBlank() && date.isBlank()) return@runCatching null
        ObservedStatsBundle(lastStatsUpdate = date, sampleSize = sample)
    }.getOrNull()

    private fun extractTeamGroupsFromPageData(pageDataJson: String, selfSlug: String): List<TeamRankingGroup> = runCatching {
        val node = extractPageDataUnitNode(pageDataJson) ?: return@runCatching emptyList()
        val arr = node.optJSONArray("teamGroups") ?: node.optJSONArray("teamRankings") ?: return@runCatching emptyList()
        val out = mutableListOf<TeamRankingGroup>()
        for (i in 0 until arr.length()) {
            val g = arr.optJSONObject(i) ?: continue
            val title = g.optString("title", "").ifBlank { "Teams" }
            val teamsArr = g.optJSONArray("teams") ?: JSONArray()
            val comps = mutableListOf<TeamComp>()
            for (j in 0 until teamsArr.length()) {
                val t = teamsArr.optJSONObject(j) ?: continue
                val membersArr = t.optJSONArray("members") ?: JSONArray()
                val members = mutableListOf<TeamMember>()
                for (k in 0 until membersArr.length()) {
                    val m = membersArr.optJSONObject(k) ?: continue
                    val mName = m.optString("name", "")
                    val mSlug = m.optString("slug", mName.toCharacterSlug()).ifBlank { selfSlug }
                    if (mName.isNotBlank()) {
                        members += TeamMember(
                            name = mName,
                            slug = mSlug,
                            element = m.optString("element", "Unknown"),
                            constellation = m.optString("constellation", "C0"),
                            erRequirement = m.optString("er", ""),
                            imageUrl = resolveImageUrl(m.optString("icon", ""))
                        )
                    }
                }
                if (members.isNotEmpty()) {
                    comps += TeamComp(
                        title = t.optString("title", "Team ${j + 1}"),
                        tagLabel = t.optString("tag", ""),
                        description = t.optString("description", ""),
                        relativeDpsPercent = t.optString("dpsPercent", ""),
                        rotationDuration = t.optString("rotation", ""),
                        gearRotationDetails = t.optString("details", ""),
                        groupName = title,
                        members = members
                    )
                }
            }
            if (comps.isNotEmpty()) {
                out += TeamRankingGroup(
                    title = title,
                    note = g.optString("note", ""),
                    overview = g.optString("overview", ""),
                    teams = comps
                )
            }
        }
        out
    }.getOrDefault(emptyList())

    private fun resolveImageUrl(src: String): String {
        if (src.isBlank()) return ""
        return when {
            src.startsWith("http://") || src.startsWith("https://") -> src
            src.startsWith("//") -> "https:$src"
            src.startsWith("/") -> "https://www.prydwen.gg$src"
            else -> "https://www.prydwen.gg/$src"
        }
    }
}
