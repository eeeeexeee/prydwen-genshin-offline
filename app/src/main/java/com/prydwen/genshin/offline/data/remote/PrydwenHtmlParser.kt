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
        val pros = extractBulletSection(doc, "Pros").ifEmpty { existing?.review?.pros.orEmpty() }
        val cons = extractBulletSection(doc, "Cons").ifEmpty { existing?.review?.cons.orEmpty() }
        val skills = extractSkills(doc).ifEmpty { existing?.profile?.skills.orEmpty() }
        val constellations = extractConstellations(doc).ifEmpty { existing?.profile?.constellations.orEmpty() }
        val weapons = extractWeapons(doc).ifEmpty { existing?.build?.weapons.orEmpty() }
        val artifacts = extractArtifacts(doc).ifEmpty { existing?.build?.artifacts.orEmpty() }
        val mainStats = extractMainStats(fullText).ifEmpty { existing?.build?.mainStats.orEmpty() }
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
                ascensionMaterials = existing?.profile?.ascensionMaterials.orEmpty(),
                talentMaterials = existing?.profile?.talentMaterials.orEmpty(),
                skills = skills,
                passives = existing?.profile?.passives.orEmpty(),
                constellations = constellations
            ),
            review = ReviewData(
                pros = pros,
                cons = cons,
                kitSummary = kitSummary,
                mechanicsNotes = existing?.review?.mechanicsNotes.orEmpty(),
                gameplayLoop = existing?.review?.gameplayLoop.orEmpty(),
                combos = existing?.review?.combos.orEmpty()
            ),
            build = BuildData(
                weaponSummary = weaponSummary,
                weapons = weapons,
                artifacts = artifacts,
                mainStats = mainStats,
                substats = existing?.build?.substats.orEmpty(),
                talentPriority = existing?.build?.talentPriority.orEmpty()
            ),
            statistics = existing?.statistics ?: StatisticsData(),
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
            "Elemental Mastery" to Regex("""Elemental Mastery\s*([0-9,]+)""")
        )
        for ((label, regex) in patterns) {
            val value = regex.find(text)?.groupValues?.getOrNull(1) ?: continue
            val ratio = when (label) {
                "Base HP" -> (value.replace(",", "").toFloatOrNull() ?: 0f) / 16000f
                "Base ATK" -> (value.replace(",", "").toFloatOrNull() ?: 0f) / 400f
                "Base DEF" -> (value.replace(",", "").toFloatOrNull() ?: 0f) / 1000f
                else -> 0.7f
            }.coerceIn(0f, 1f)
            stats += StatEntry(label = label, value = value, ratio = ratio)
        }
        return stats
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
        return list.select("li").map { it.text().trim() }.filter { it.isNotBlank() }.take(8)
    }

    private fun extractSkills(doc: Document): List<SkillEntry> {
        val categories = listOf("Normal Attack", "Elemental Skill", "Elemental Burst")
        val results = mutableListOf<SkillEntry>()
        for (cat in categories) {
            val heading = doc.select("h3, h4, h5").firstOrNull {
                it.text().equals(cat, ignoreCase = true)
            } ?: continue
            val nameEl = heading.nextElementSibling()
            val descEl = nameEl?.nextElementSibling()
            val name = nameEl?.text()?.trim().orEmpty()
            val desc = descEl?.text()?.trim().orEmpty()
            if (name.isNotBlank() || desc.isNotBlank()) {
                results += SkillEntry(
                    category = cat,
                    name = name.ifBlank { cat },
                    description = desc.take(600)
                )
            }
        }
        return results
    }

    private fun extractConstellations(doc: Document): List<ConstellationEntry> {
        val results = mutableListOf<ConstellationEntry>()
        for (level in listOf("C1", "C2", "C3", "C4", "C5", "C6")) {
            val node = doc.select("h3, h4, h5, span, div").firstOrNull {
                it.ownText().trim().equals(level, ignoreCase = true)
            } ?: continue
            val parentText = node.parent()?.text()?.trim().orEmpty()
            if (parentText.length > 6) {
                results += ConstellationEntry(
                    level = level,
                    name = level,
                    description = parentText.removePrefix(level).trim().take(500)
                )
            }
        }
        return results
    }

    private fun extractWeapons(doc: Document): List<WeaponRanking> {
        val rows = doc.select("table tr")
        val rankings = mutableListOf<WeaponRanking>()
        for (row in rows) {
            val cells = row.select("td").map { it.text().trim() }
            if (cells.size >= 3 && cells[1].contains("%")) {
                val rawName = cells[0]
                val ref = Regex("""R[1-5]""").find(rawName)?.value ?: "R1"
                rankings += WeaponRanking(
                    name = rawName.replace(Regex("""R[1-5]$"""), "").trim(),
                    refinement = ref,
                    teamPercent = cells[1].take(16),
                    soloPercent = cells.getOrNull(2)?.take(16).orEmpty(),
                    notes = cells.getOrNull(3).orEmpty()
                )
            }
        }
        return rankings.distinctBy { "${it.name}|${it.refinement}|${it.teamPercent}" }.take(12)
    }

    private fun extractArtifacts(doc: Document): List<ArtifactSetRec> {
        val results = mutableListOf<ArtifactSetRec>()
        val heading = doc.select("h2, h3, h4").firstOrNull {
            it.text().contains("Artifact", ignoreCase = true)
        } ?: return emptyList()
        var sib = heading.nextElementSibling()
        var count = 0
        while (sib != null && count < 6 && sib.tagName() !in listOf("h2", "h3")) {
            val text = sib.text().trim()
            if (text.length in 6..200) {
                results += ArtifactSetRec(
                    name = text.take(80),
                    pieces = if (text.contains("2pc", ignoreCase = true)) "2pc+2pc" else "4pc",
                    notes = if (text.length > 80) text else ""
                )
            }
            sib = sib.nextElementSibling()
            count++
        }
        return results.take(5)
    }

    private fun extractMainStats(text: String): List<StatEntry> {
        val result = mutableListOf<StatEntry>()
        for (slot in listOf("Sands", "Goblet", "Circlet")) {
            val match = Regex("""$slot\s*[:\-]\s*([A-Za-z0-9 %/]+)""").find(text)?.groupValues?.getOrNull(1)
            if (!match.isNullOrBlank()) {
                result += StatEntry(label = slot, value = match.trim().take(48))
            }
        }
        return result
    }

    private fun extractTeams(doc: Document, selfSlug: String): List<TeamComp> {
        val teamsSection = doc.select("section, div").firstOrNull { el ->
            val h = el.selectFirst("h2, h3")?.text().orEmpty()
            h.contains("Team", ignoreCase = true) && h.contains("Synerg", ignoreCase = true)
        } ?: return emptyList()

        val links = teamsSection.select("a[href*='/genshin-impact/characters/']")
        if (links.isEmpty()) return emptyList()

        val members = links.mapNotNull { link ->
            val href = link.attr("href")
            val mSlug = Regex("""/genshin-impact/characters/([a-z0-9-]+)""").find(href)
                ?.groupValues?.getOrNull(1) ?: return@mapNotNull null
            if (mSlug == selfSlug) return@mapNotNull null
            val mName = link.text().trim().ifBlank {
                mSlug.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
            }
            TeamMember(name = mName, slug = mSlug)
        }.distinctBy { it.slug }.take(8)

        if (members.isEmpty()) return emptyList()

        return listOf(
            TeamComp(
                title = "Recommended Teammates",
                archetype = "Synced from Prydwen",
                description = "Tap any character to open their full build guide.",
                members = members
            )
        )
    }

    private fun extractSynergies(doc: Document, selfSlug: String): List<SynergyItem> {
        return doc.select("a[href*='/genshin-impact/characters/']")
            .mapNotNull { link ->
                val href = link.attr("href")
                val mSlug = Regex("""/genshin-impact/characters/([a-z0-9-]+)""").find(href)
                    ?.groupValues?.getOrNull(1) ?: return@mapNotNull null
                if (mSlug == selfSlug) return@mapNotNull null
                val name = link.text().trim().ifBlank {
                    mSlug.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
                }
                if (name.length > 32) return@mapNotNull null
                SynergyItem(name = name, slug = mSlug.ifBlank { name.toCharacterSlug() })
            }
            .distinctBy { it.slug }
            .take(10)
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
