package com.dumbbudget

import android.app.Application
import com.dumbbudget.core.common.di.ApplicationScope
import com.dumbbudget.core.database.repository.CategoryRepository
import com.dumbbudget.core.database.repository.RecurringPaymentRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class DumbBudgetApplication : Application() {

    @Inject
    lateinit var categoryRepository: CategoryRepository

    @Inject
    lateinit var recurringPaymentRepository: RecurringPaymentRepository

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            categoryRepository.seedDefaultCategoriesIfEmpty()
            recurringPaymentRepository.processDuePaymentsForMonth()
        }
    }
}
