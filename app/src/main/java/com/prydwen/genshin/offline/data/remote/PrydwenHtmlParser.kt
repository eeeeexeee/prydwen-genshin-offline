package com.prydwen.genshin.offline.data.remote

import com.prydwen.genshin.offline.data.model.ArtifactSetRec
import com.prydwen.genshin.offline.data.model.BuildData
import com.prydwen.genshin.offline.data.model.CharacterDetail
import com.prydwen.genshin.offline.data.model.ComboEntry
import com.prydwen.genshin.offline.data.model.ConstellationEntry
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
import com.prydwen.genshin.offline.data.model.TeamsData
import com.prydwen.genshin.offline.data.model.TierEntry
import com.prydwen.genshin.offline.data.model.TierListMode
import com.prydwen.genshin.offline.data.model.WeaponRanking
import com.prydwen.genshin.offline.data.model.toCharacterSlug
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
        val doc = Jsoup.parse(html)
        val fullText = doc.body().text()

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

        val lastUpdated = Regex("""Last updated:\s*([A-Za-z0-9,\s]+?)(?:\s{2,}|Splash|Silver|Overview|$)""")
            .find(fullText)?.groupValues?.getOrNull(1)?.trim()
            ?: existing?.lastUpdatedText.orEmpty()

        val intro = findParagraphAfterHeading(doc, "Introduction")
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

        val baseStats = extractBaseStats(fullText).ifEmpty { existing?.profile?.baseStats.orEmpty() }
        val ascensionMats = extractMaterials(doc, "Ascension Materials")
            .ifEmpty { existing?.profile?.ascensionMaterials.orEmpty() }
        val talentMats = extractMaterials(doc, "Talent Materials")
            .ifEmpty { existing?.profile?.talentMaterials.orEmpty() }
        val skills = extractSkills(doc).ifEmpty { existing?.profile?.skills.orEmpty() }
        val passives = extractPassives(doc).ifEmpty { existing?.profile?.passives.orEmpty() }
        val constellations = extractConstellations(doc).ifEmpty { existing?.profile?.constellations.orEmpty() }

        val pros = extractBulletSection(doc, "Pros").ifEmpty { existing?.review?.pros.orEmpty() }
        val cons = extractBulletSection(doc, "Cons").ifEmpty { existing?.review?.cons.orEmpty() }
        val combos = extractCombos(doc).ifEmpty { existing?.review?.combos.orEmpty() }
        val gameplayLoop = extractGameplayLoop(doc).ifEmpty { existing?.review?.gameplayLoop.orEmpty() }

        val weapons = extractWeapons(doc).ifEmpty { existing?.build?.weapons.orEmpty() }
        val artifacts = extractArtifacts(doc).ifEmpty { existing?.build?.artifacts.orEmpty() }
        val mainStats = extractMainStats(doc, fullText).ifEmpty { existing?.build?.mainStats.orEmpty() }
        val substats = extractPriorityList(doc, "Substat").ifEmpty { existing?.build?.substats.orEmpty() }
        val talentPriority = extractPriorityList(doc, "Talent Priority").ifEmpty { existing?.build?.talentPriority.orEmpty() }
        val buildNotes = extractBuildNotes(doc).ifEmpty { existing?.build?.buildNotes.orEmpty() }

        val extraStatTables = extractStatTables(doc).ifEmpty { existing?.statistics?.extraTables.orEmpty() }
        val statBars = extractStatBars(doc, baseStats).ifEmpty { existing?.statistics?.statBars.orEmpty() }
        val benchmarkTargets = extractBenchmarks(doc).ifEmpty { existing?.statistics?.benchmarkTargets.orEmpty() }
        val endgameNotes = extractSectionBullets(doc, "Statistics").ifEmpty { existing?.statistics?.endgameNotes.orEmpty() }

        val teams = extractTeams(doc, slug).ifEmpty { existing?.teams?.teams.orEmpty() }
        val synergies = extractSynergies(doc, slug).ifEmpty { existing?.teams?.synergies.orEmpty() }

        val imageUrl = doc.select("img").firstOrNull {
            val alt = it.attr("alt").lowercase()
            alt.contains(headingName.lowercase()) || alt.contains("splash")
        }?.attr("src")?.let(::resolveImageUrl)
            ?.takeIf { it.isNotBlank() }
            ?: existing?.imageUrl.orEmpty()

        val kitSummary = findParagraphAfterHeading(doc, "Short Kit Explanation")
            ?: findParagraphAfterHeading(doc, "Review")
            ?: existing?.review?.kitSummary.orEmpty()

        val weaponSummary = findParagraphAfterHeading(doc, "Weapons")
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
                statBars = statBars,
                endgameNotes = endgameNotes,
                benchmarkTargets = benchmarkTargets,
                extraTables = extraStatTables
            ),
            teams = TeamsData(
                overview = findParagraphAfterHeading(doc, "Teams")
                    ?: existing?.teams?.overview.orEmpty(),
                teams = teams,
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
