package com.prydwen.genshin.offline.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class TierListMode(val id: String, val label: String) {
    OVERALL("overall", "Overall"),
    STYGIAN_ONSLAUGHT("stygian_onslaught", "Stygian Onslaught")
}

@Serializable
enum class TierListLayout(val id: String, val label: String) {
    EDITORIAL("editorial", "Editorial Grid"),
    PRYDWEN_CLASSIC("prydwen_classic", "Prydwen Classic")
}

@Serializable
data class TierEntry(
    val mode: String,
    val tier: String,
    val role: String,
    val slug: String,
    val name: String,
    val element: String = "Unknown",
    val rarity: Int = 5,
    val weapon: String = "Unknown",
    val constellation: String = "C0",
    val tags: List<String> = emptyList(),
    val isNew: Boolean = false,
    val trend: String = "", // "up", "down", "watch", or ""
    val imageUrl: String = "",
    val bossKey: String = "",
    val bossName: String = ""
)

@Serializable
data class StygianBoss(
    val key: String,
    val name: String,
    val entryCount: Int = 0,
    val lastUpdatedText: String = ""
)

@Serializable
data class StatEntry(
    val label: String,
    val value: String,
    val ratio: Float = 0f
)

@Serializable
data class StatTable(
    val title: String,
    val rows: List<StatEntry> = emptyList()
)

@Serializable
data class LevelStatSnapshot(
    val level: String,
    val hp: String,
    val atk: String,
    val def: String,
    val ascensionStatLabel: String = "",
    val ascensionStatValue: String = ""
)

@Serializable
data class MaterialItem(
    val name: String,
    val amount: String,
    val note: String = "",
    val iconUrl: String = ""
)

@Serializable
data class SkillEntry(
    val category: String,
    val name: String,
    val description: String,
    val multipliers: List<StatEntry> = emptyList(),
    val iconUrl: String = ""
)

@Serializable
data class ConstellationEntry(
    val level: String,
    val name: String,
    val description: String,
    val iconUrl: String = ""
)

@Serializable
data class ProfileData(
    val intro: String = "",
    val loreQuote: String = "",
    val baseStats: List<StatEntry> = emptyList(),
    val levelStats: List<LevelStatSnapshot> = emptyList(),
    val ascensionStatSummary: String = "",
    val talentNote: String = "",
    val ascensionMaterials: List<MaterialItem> = emptyList(),
    val talentMaterials: List<MaterialItem> = emptyList(),
    val skills: List<SkillEntry> = emptyList(),
    val passives: List<SkillEntry> = emptyList(),
    val constellations: List<ConstellationEntry> = emptyList()
)

@Serializable
data class ComboEntry(
    val title: String,
    val notation: String,
    val notes: String
)

@Serializable
data class ReviewData(
    val pros: List<String> = emptyList(),
    val cons: List<String> = emptyList(),
    val kitSummary: String = "",
    val mechanicsNotes: List<String> = emptyList(),
    val gameplayLoop: List<String> = emptyList(),
    val combos: List<ComboEntry> = emptyList()
)

@Serializable
data class WeaponRanking(
    val name: String,
    val refinement: String = "R1",
    val rarity: Int = 5,
    val teamPercent: String = "",
    val teamLabel: String = "",
    val soloPercent: String = "",
    val soloLabel: String = "",
    val context: String = "",
    val notes: String = "",
    val iconUrl: String = ""
)

@Serializable
data class ArtifactSetRec(
    val name: String,
    val pieces: String = "4pc",
    val notes: String = "",
    val iconUrl: String = ""
)

@Serializable
data class BuildData(
    val weaponSummary: String = "",
    val weapons: List<WeaponRanking> = emptyList(),
    val artifacts: List<ArtifactSetRec> = emptyList(),
    val mainStats: List<StatEntry> = emptyList(),
    val substats: List<String> = emptyList(),
    val talentPriority: List<String> = emptyList(),
    val buildNotes: List<String> = emptyList()
)

@Serializable
data class UsageItem(
    val name: String,
    val percent: String,
    val iconUrl: String = ""
)

@Serializable
data class MainStatUsageGroup(
    val slot: String,
    val stats: List<StatEntry> = emptyList()
)

@Serializable
data class ConstellationOwnership(
    val level: String,
    val percent: String,
    val iconUrl: String = ""
)

@Serializable
data class StatisticsData(
    val overallTier: String = "—",
    val stygianTier: String = "—",
    val stygianBossTiers: List<StatEntry> = emptyList(),
    val roleSummary: String = "",
    val lastStatsUpdate: String = "",
    val sampleSize: String = "",
    val dataSourceNote: String = "",
    val topWeapons: List<UsageItem> = emptyList(),
    val topArtifacts: List<UsageItem> = emptyList(),
    val mainStatUsage: List<MainStatUsageGroup> = emptyList(),
    val constellationOwnership: List<ConstellationOwnership> = emptyList(),
    val statBars: List<StatEntry> = emptyList(),
    val endgameNotes: List<String> = emptyList(),
    val benchmarkTargets: List<StatEntry> = emptyList(),
    val extraTables: List<StatTable> = emptyList()
)

@Serializable
data class TeamMember(
    val name: String,
    val slug: String,
    val element: String = "Unknown",
    val role: String = "",
    val constellation: String = "C0",
    val erRequirement: String = "",
    val isSubstitute: Boolean = false,
    val imageUrl: String = ""
)

@Serializable
data class TeamComp(
    val title: String,
    val tagLabel: String = "",
    val archetype: String = "",
    val description: String = "",
    val relativeDpsPercent: String = "",
    val rotationDuration: String = "",
    val gearRotationDetails: String = "",
    val groupName: String = "",
    val members: List<TeamMember> = emptyList()
)

@Serializable
data class TeamRankingGroup(
    val title: String,
    val note: String = "",
    val overview: String = "",
    val teams: List<TeamComp> = emptyList()
)

@Serializable
data class SynergyItem(
    val name: String,
    val slug: String,
    val element: String = "Unknown",
    val note: String = "",
    val imageUrl: String = ""
)

@Serializable
data class TeamsData(
    val overview: String = "",
    val rankingGroups: List<TeamRankingGroup> = emptyList(),
    val teams: List<TeamComp> = emptyList(),
    val synergies: List<SynergyItem> = emptyList()
)

@Serializable
data class CharacterDetail(
    val slug: String,
    val name: String,
    val title: String = "",
    val element: String = "Unknown",
    val weapon: String = "Unknown",
    val rarity: Int = 5,
    val constellationName: String = "",
    val birthday: String = "",
    val organization: String = "",
    val releaseDate: String = "",
    val lastUpdatedText: String = "",
    val imageUrl: String = "",
    val profile: ProfileData = ProfileData(),
    val review: ReviewData = ReviewData(),
    val build: BuildData = BuildData(),
    val statistics: StatisticsData = StatisticsData(),
    val teams: TeamsData = TeamsData(),
    val fetchedAt: Long = 0L,
    val isBundledSnapshot: Boolean = false
)

@Serializable
data class SeedData(
    val patchVersion: String = "7.3",
    val lastUpdatedLabel: String = "26 Dec 2026",
    val tierEntries: List<TierEntry> = emptyList(),
    val characters: List<CharacterDetail> = emptyList()
)

fun String.toCharacterSlug(): String =
    trim()
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
