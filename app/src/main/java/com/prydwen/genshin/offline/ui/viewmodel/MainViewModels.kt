package com.prydwen.genshin.offline.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.prydwen.genshin.offline.data.local.SyncMetaEntity
import com.prydwen.genshin.offline.data.model.CharacterDetail
import com.prydwen.genshin.offline.data.model.StygianBoss
import com.prydwen.genshin.offline.data.model.TierEntry
import com.prydwen.genshin.offline.data.model.TierListMode
import com.prydwen.genshin.offline.data.repository.PrydwenRepository
import com.prydwen.genshin.offline.data.repository.SyncOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TierListUiState(
    val selectedMode: TierListMode = TierListMode.OVERALL,
    val stygianBosses: List<StygianBoss> = emptyList(),
    val selectedBossKey: String = "shellspinner",
    val entries: List<TierEntry> = emptyList(),
    val filteredEntries: List<TierEntry> = emptyList(),
    val searchQuery: String = "",
    val selectedElement: String? = null,
    val selectedRarity: Int? = null,
    val syncMeta: SyncMetaEntity? = null,
    val isSyncing: Boolean = false,
    val statusBanner: String? = null,
    val verificationPromptUrl: String? = null,
    val verificationPromptMessage: String? = null
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TierListViewModel(
    private val repository: PrydwenRepository,
    initialMode: TierListMode = TierListMode.OVERALL
) : ViewModel() {

    private val _selectedMode = MutableStateFlow(initialMode)
    private val _selectedBossKey = MutableStateFlow(PrydwenRepository.DEFAULT_STYGIAN_BOSSES.first().first)
    private val _searchQuery = MutableStateFlow("")
    private val _selectedElement = MutableStateFlow<String?>(null)
    private val _selectedRarity = MutableStateFlow<Int?>(null)
    private val _isSyncing = MutableStateFlow(false)
    private val _statusBanner = MutableStateFlow<String?>(null)
    private val _verificationUrl = MutableStateFlow<String?>(null)
    private val _verificationMessage = MutableStateFlow<String?>(null)

    private val stygianBossesFlow = repository.observeStygianBosses()
    private val modeEntries = combine(_selectedMode, _selectedBossKey) { mode, bossKey -> mode to bossKey }
        .flatMapLatest { (mode, bossKey) -> repository.observeTierListForBoss(mode, bossKey) }
    private val modeMeta = _selectedMode.flatMapLatest { repository.observeSyncMeta(it) }

    val uiState: StateFlow<TierListUiState> = combine(
        combine(_selectedMode, _selectedBossKey, modeEntries, _searchQuery, _selectedElement) { mode, bossKey, entries, query, element ->
            Triple(Triple(mode, bossKey, entries), query, element)
        },
        combine(_selectedRarity, stygianBossesFlow, modeMeta, _isSyncing, _statusBanner) { rarity, bosses, meta, syncing, banner ->
            arrayOf(rarity, bosses, meta, syncing, banner)
        },
        combine(_verificationUrl, _verificationMessage) { vUrl, vMsg -> vUrl to vMsg }
    ) { part1, part2, vPair ->
        val (mode, bossKey, entries) = part1.first
        val query = part1.second
        val element = part1.third
        val rarity = part2[0] as Int?
        @Suppress("UNCHECKED_CAST")
        val bosses = part2[1] as List<StygianBoss>
        val meta = part2[2] as SyncMetaEntity?
        val syncing = part2[3] as Boolean
        val banner = part2[4] as String?

        val filtered = entries.filter { item ->
            val matchesQuery = query.isBlank() ||
                item.name.contains(query, ignoreCase = true) ||
                item.tags.any { it.contains(query, ignoreCase = true) }
            val matchesElement = element == null || item.element.equals(element, ignoreCase = true)
            val matchesRarity = rarity == null || item.rarity == rarity
            matchesQuery && matchesElement && matchesRarity
        }

        TierListUiState(
            selectedMode = mode,
            stygianBosses = bosses,
            selectedBossKey = bossKey,
            entries = entries,
            filteredEntries = filtered,
            searchQuery = query,
            selectedElement = element,
            selectedRarity = rarity,
            syncMeta = meta,
            isSyncing = syncing,
            statusBanner = banner,
            verificationPromptUrl = vPair.first,
            verificationPromptMessage = vPair.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TierListUiState()
    )

    init {
        viewModelScope.launch { repository.ensureSeeded() }
    }

    fun selectMode(mode: TierListMode) {
        _selectedMode.value = mode
        _statusBanner.value = null
    }

    fun selectBoss(bossKey: String) {
        _selectedBossKey.value = bossKey
        _statusBanner.value = null
    }

    fun updateSearch(query: String) {
        _searchQuery.value = query
    }

    fun toggleElement(element: String) {
        _selectedElement.value = if (_selectedElement.value == element) null else element
    }

    fun toggleRarity(rarity: Int) {
        _selectedRarity.value = if (_selectedRarity.value == rarity) null else rarity
    }

    fun resetFilters() {
        _searchQuery.value = ""
        _selectedElement.value = null
        _selectedRarity.value = null
    }

    fun syncCurrentMode() {
        if (_isSyncing.value) return
        val mode = _selectedMode.value
        val bossKey = if (mode == TierListMode.STYGIAN_ONSLAUGHT) _selectedBossKey.value else ""
        val bossName = uiState.value.stygianBosses.firstOrNull { it.key == bossKey }?.name.orEmpty()
        viewModelScope.launch {
            _isSyncing.value = true
            _statusBanner.value = null
            when (val outcome = repository.syncTierList(mode, bossKey, bossName)) {
                is SyncOutcome.Success -> _statusBanner.value = outcome.message
                is SyncOutcome.VerificationRequired -> {
                    _verificationUrl.value = outcome.url
                    _verificationMessage.value = outcome.message
                }
                is SyncOutcome.Failure -> _statusBanner.value = outcome.message
            }
            _isSyncing.value = false
        }
    }

    fun dismissVerificationPrompt() {
        _verificationUrl.value = null
        _verificationMessage.value = null
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun importHtmlFromBrowser(
        html: String,
        preferredBossKey: String = "",
        onResult: ((String) -> Unit)? = null
    ) {
        val mode = _selectedMode.value
        val bossKey = preferredBossKey.ifBlank {
            if (mode == TierListMode.STYGIAN_ONSLAUGHT) _selectedBossKey.value else ""
        }
        val bossName = uiState.value.stygianBosses.firstOrNull { it.key == bossKey }?.name.orEmpty()
        viewModelScope.launch {
            _isSyncing.value = true
            val msg = when (val outcome = repository.importTierListHtml(html, mode, bossKey, bossName)) {
                is SyncOutcome.Success -> outcome.message
                is SyncOutcome.Failure -> outcome.message
                is SyncOutcome.VerificationRequired -> outcome.message
            }
            _statusBanner.value = msg
            onResult?.invoke(msg)
            _isSyncing.value = false
        }
    }

    class Factory(
        private val repository: PrydwenRepository,
        private val initialMode: TierListMode = TierListMode.OVERALL
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TierListViewModel(repository, initialMode) as T
        }
    }
}

data class CharacterDetailUiState(
    val detail: CharacterDetail? = null,
    val isSyncing: Boolean = false,
    val statusBanner: String? = null,
    val verificationUrl: String? = null,
    val verificationMessage: String? = null
)

class CharacterDetailViewModel(
    private val slug: String,
    private val repository: PrydwenRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CharacterDetailUiState())
    val uiState: StateFlow<CharacterDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val stub = repository.getOrCreateStubCharacter(slug)
            _uiState.value = _uiState.value.copy(detail = stub)
            repository.observeCharacter(slug).collect { cached ->
                if (cached != null) {
                    val refreshed = repository.getOrCreateStubCharacter(slug)
                    _uiState.value = _uiState.value.copy(detail = refreshed)
                }
            }
        }
    }

    fun syncCharacter() {
        if (_uiState.value.isSyncing) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSyncing = true, statusBanner = null)
            when (val outcome = repository.syncCharacter(slug)) {
                is SyncOutcome.Success -> {
                    _uiState.value = _uiState.value.copy(isSyncing = false, statusBanner = outcome.message)
                }
                is SyncOutcome.VerificationRequired -> {
                    _uiState.value = _uiState.value.copy(
                        isSyncing = false,
                        verificationUrl = outcome.url,
                        verificationMessage = outcome.message
                    )
                }
                is SyncOutcome.Failure -> {
                    _uiState.value = _uiState.value.copy(isSyncing = false, statusBanner = outcome.message)
                }
            }
        }
    }

    fun dismissVerificationPrompt() {
        _uiState.value = _uiState.value.copy(verificationUrl = null, verificationMessage = null)
    }

    fun clearBanner() {
        _uiState.value = _uiState.value.copy(statusBanner = null)
    }

    fun importHtmlFromBrowser(html: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSyncing = true)
            when (val outcome = repository.importCharacterHtml(slug, html)) {
                is SyncOutcome.Success -> _uiState.value = _uiState.value.copy(isSyncing = false, statusBanner = outcome.message)
                is SyncOutcome.Failure -> _uiState.value = _uiState.value.copy(isSyncing = false, statusBanner = outcome.message)
                is SyncOutcome.VerificationRequired -> _uiState.value = _uiState.value.copy(isSyncing = false, statusBanner = outcome.message)
            }
        }
    }

    class Factory(
        private val slug: String,
        private val repository: PrydwenRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CharacterDetailViewModel(slug, repository) as T
        }
    }
}
