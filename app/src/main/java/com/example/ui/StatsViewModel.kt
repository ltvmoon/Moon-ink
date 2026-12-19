package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ActivePetEntity
import com.example.data.BookRepository
import com.example.data.MaturedPetEntity
import com.example.data.ReadingDayEntity
import com.example.reader.MonthlyReadingStats
import com.example.stats.PetLifecycleEngine
import com.example.stats.PetSpecies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

enum class StatsChartMode {
    COLUMN,
    DOT
}

data class StatsUiState(
    val activePet: ActivePetEntity? = null,
    val species: PetSpecies = PetSpecies.INK_DRAGON,
    val isResting: Boolean = false,
    val remainingCooldownMs: Long = 0L,
    val maturedPets: List<MaturedPetEntity> = emptyList(),
    val monthlyStats: MonthlyReadingStats? = null,
    val chartMode: StatsChartMode = StatsChartMode.COLUMN,
    val showAdoptDialog: Boolean = false
)

class StatsViewModel(
    private val repository: BookRepository
) : ViewModel() {

    private val initialCal = Calendar.getInstance(Locale.US)
    private val selectedYear = MutableStateFlow(initialCal.get(Calendar.YEAR))
    private val selectedMonth = MutableStateFlow(initialCal.get(Calendar.MONTH))
    private val chartMode = MutableStateFlow(StatsChartMode.COLUMN)
    private val showAdoptDialog = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val dayKey = MonthlyReadingStats.dateKeyFor(now)
            val existing = repository.getActivePetOnce()
            if (existing == null) {
                repository.upsertActivePet(
                    PetLifecycleEngine.createNewPet(PetSpecies.INK_DRAGON, now, dayKey)
                )
            } else {
                val decayed = PetLifecycleEngine.evaluateDecay(existing, now, dayKey)
                if (decayed != existing) {
                    repository.upsertActivePet(decayed)
                }
            }
        }
    }

    val uiState: StateFlow<StatsUiState> = combine(
        repository.activePetFlow,
        repository.maturedPetsFlow,
        repository.readingDaysFlow,
        selectedYear,
        selectedMonth,
        chartMode,
        showAdoptDialog
    ) { values ->
        val pet = values[0] as ActivePetEntity?
        @Suppress("UNCHECKED_CAST")
        val matured = values[1] as List<MaturedPetEntity>
        @Suppress("UNCHECKED_CAST")
        val days = values[2] as List<ReadingDayEntity>
        val year = values[3] as Int
        val month = values[4] as Int
        val mode = values[5] as StatsChartMode
        val dialogOpen = values[6] as Boolean

        val now = System.currentTimeMillis()
        val species = pet?.let { PetSpecies.fromId(it.speciesId) } ?: PetSpecies.INK_DRAGON
        val resting = pet?.let { PetLifecycleEngine.isResting(it, now) } ?: false
        val cooldownMs = pet?.let { PetLifecycleEngine.remainingCooldownMs(it, now) } ?: 0L
        val stats = MonthlyReadingStats.compute(days, year, month)

        StatsUiState(
            activePet = pet,
            species = species,
            isResting = resting,
            remainingCooldownMs = cooldownMs,
            maturedPets = matured,
            monthlyStats = stats,
            chartMode = mode,
            showAdoptDialog = dialogOpen
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StatsUiState()
    )

    fun previousMonth() {
        val cal = Calendar.getInstance(Locale.US).apply {
            clear()
            set(Calendar.YEAR, selectedYear.value)
            set(Calendar.MONTH, selectedMonth.value)
            add(Calendar.MONTH, -1)
        }
        selectedYear.value = cal.get(Calendar.YEAR)
        selectedMonth.value = cal.get(Calendar.MONTH)
    }

    fun nextMonth() {
        val cal = Calendar.getInstance(Locale.US).apply {
            clear()
            set(Calendar.YEAR, selectedYear.value)
            set(Calendar.MONTH, selectedMonth.value)
            add(Calendar.MONTH, 1)
        }
        selectedYear.value = cal.get(Calendar.YEAR)
        selectedMonth.value = cal.get(Calendar.MONTH)
    }

    fun toggleChartMode() {
        chartMode.value = if (chartMode.value == StatsChartMode.COLUMN) {
            StatsChartMode.DOT
        } else {
            StatsChartMode.COLUMN
        }
    }

    fun setAdoptDialogVisible(visible: Boolean) {
        showAdoptDialog.value = visible
    }

    fun adoptSpecies(species: PetSpecies) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val fresh = PetLifecycleEngine.createNewPet(species, now)
            repository.upsertActivePet(fresh)
            showAdoptDialog.value = false
        }
    }

    companion object {
        fun factory(repository: BookRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return StatsViewModel(repository) as T
                }
            }
    }
}
