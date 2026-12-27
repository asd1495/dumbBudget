package com.dumbbudget.core.model

enum class CategoryType {
    INCOME,
    EXPENSE,
    TRANSFER,
}

data class Category(
    val id: String,
    val name: String,
    val type: CategoryType,
    val iconName: String,
    val isDefault: Boolean = false,
)
