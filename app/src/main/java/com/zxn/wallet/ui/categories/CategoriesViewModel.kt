package com.zxn.wallet.ui.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.repository.WalletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class CategoriesViewModel @Inject constructor(repo: WalletRepository) : ViewModel() {
    val categories: StateFlow<List<CategoryEntity>> =
        repo.observeAllCategories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
