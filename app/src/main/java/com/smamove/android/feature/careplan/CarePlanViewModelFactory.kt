package com.smamove.android.feature.careplan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

/**
 * ViewModelProvider.Factory for instantiating [CarePlanViewModel] with its [CarePlanRepository].
 */
class CarePlanViewModelFactory(
    private val repository: CarePlanRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CarePlanViewModel::class.java)) {
            return CarePlanViewModel(repository = repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
