package com.dumbbudget.core.database.seed

import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType

/**
 * Deterministic offline default categories seeded once on first launch.
 * Stable UUIDs ensure local ONNX classifier mappings remain consistent across updates.
 */
object DefaultCategoriesSeed {

    val categories: List<Category> = listOf(
        // Expense categories
        Category(
            id = "00000000-0000-4000-8000-000000000001",
            name = "Alimentos",
            type = CategoryType.EXPENSE,
            iconName = "restaurant",
            isDefault = true,
        ),
        Category(
            id = "00000000-0000-4000-8000-000000000002",
            name = "Transporte",
            type = CategoryType.EXPENSE,
            iconName = "directions_car",
            isDefault = true,
        ),
        Category(
            id = "00000000-0000-4000-8000-000000000003",
            name = "Vivienda",
            type = CategoryType.EXPENSE,
            iconName = "home",
            isDefault = true,
        ),
        Category(
            id = "00000000-0000-4000-8000-000000000004",
            name = "Servicios",
            type = CategoryType.EXPENSE,
            iconName = "bolt",
            isDefault = true,
        ),
        Category(
            id = "00000000-0000-4000-8000-000000000005",
            name = "Salud",
            type = CategoryType.EXPENSE,
            iconName = "medical_services",
            isDefault = true,
        ),
        Category(
            id = "00000000-0000-4000-8000-000000000006",
            name = "Entretenimiento",
            type = CategoryType.EXPENSE,
            iconName = "movie",
            isDefault = true,
        ),
        Category(
            id = "00000000-0000-4000-8000-000000000007",
            name = "Compras",
            type = CategoryType.EXPENSE,
            iconName = "shopping_bag",
            isDefault = true,
        ),
        Category(
            id = "00000000-0000-4000-8000-000000000008",
            name = "Educación",
            type = CategoryType.EXPENSE,
            iconName = "school",
            isDefault = true,
        ),
        Category(
            id = "00000000-0000-4000-8000-000000000009",
            name = "Suscripciones",
            type = CategoryType.EXPENSE,
            iconName = "subscriptions",
            isDefault = true,
        ),
        Category(
            id = "00000000-0000-4000-8000-000000000010",
            name = "Otros gastos",
            type = CategoryType.EXPENSE,
            iconName = "category",
            isDefault = true,
        ),
        // Income categories
        Category(
            id = "00000000-0000-4000-8000-000000000101",
            name = "Salario",
            type = CategoryType.INCOME,
            iconName = "payments",
            isDefault = true,
        ),
        Category(
            id = "00000000-0000-4000-8000-000000000102",
            name = "Freelance",
            type = CategoryType.INCOME,
            iconName = "work",
            isDefault = true,
        ),
        Category(
            id = "00000000-0000-4000-8000-000000000103",
            name = "Inversiones",
            type = CategoryType.INCOME,
            iconName = "trending_up",
            isDefault = true,
        ),
        Category(
            id = "00000000-0000-4000-8000-000000000104",
            name = "Reembolsos",
            type = CategoryType.INCOME,
            iconName = "undo",
            isDefault = true,
        ),
        Category(
            id = "00000000-0000-4000-8000-000000000105",
            name = "Otros ingresos",
            type = CategoryType.INCOME,
            iconName = "attach_money",
            isDefault = true,
        ),
        // Transfer categories
        Category(
            id = "00000000-0000-4000-8000-000000000201",
            name = "Pago de tarjeta",
            type = CategoryType.TRANSFER,
            iconName = "credit_card",
            isDefault = true,
        ),
        Category(
            id = "00000000-0000-4000-8000-000000000202",
            name = "Transferencia",
            type = CategoryType.TRANSFER,
            iconName = "swap_horiz",
            isDefault = true,
        ),
    )
}
