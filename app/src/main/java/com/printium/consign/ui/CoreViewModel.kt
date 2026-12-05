package com.printium.consign.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.printium.consign.data.CoreRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

sealed interface CoreState {
    data object Loading : CoreState
    data object Error : CoreState
    data class Ready(val settlements: Int, val dueCents: Long) : CoreState
}
class CoreViewModel(private val repo: CoreRepository) : ViewModel() {
    private val mutable = MutableStateFlow<CoreState>(CoreState.Loading)
    val state = mutable.asStateFlow()
    private var job: Job? = null
    init { retry() }
    fun retry() {
        job?.cancel()
        job = viewModelScope.launch {
            mutable.value = CoreState.Loading
            try {
                repo.initialize()
                repo.summaries().collect { mutable.value=CoreState.Ready(it.settlements,it.dueCents) }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { mutable.value=CoreState.Error }
        }
    }
}
