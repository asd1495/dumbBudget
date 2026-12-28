package com.dumbbudget.core.ai

/**
 * Maps Level-1 ONNX classifier output indices (0..16) to the deterministic category UUIDs
 * defined in DefaultCategoriesSeed.
 */
object CategoryIndexMapping {

    val categoryIds: List<String> = listOf(
        "00000000-0000-4000-8000-000000000001", // 0: Alimentos
        "00000000-0000-4000-8000-000000000002", // 1: Transporte
        "00000000-0000-4000-8000-000000000003", // 2: Vivienda
        "00000000-0000-4000-8000-000000000004", // 3: Servicios
        "00000000-0000-4000-8000-000000000005", // 4: Salud
        "00000000-0000-4000-8000-000000000006", // 5: Entretenimiento
        "00000000-0000-4000-8000-000000000007", // 6: Compras
        "00000000-0000-4000-8000-000000000008", // 7: Educación
        "00000000-0000-4000-8000-000000000009", // 8: Suscripciones
        "00000000-0000-4000-8000-000000000010", // 9: Otros gastos
        "00000000-0000-4000-8000-000000000101", // 10: Salario
        "00000000-0000-4000-8000-000000000102", // 11: Freelance
        "00000000-0000-4000-8000-000000000103", // 12: Inversiones
        "00000000-0000-4000-8000-000000000104", // 13: Reembolsos
        "00000000-0000-4000-8000-000000000105", // 14: Otros ingresos
        "00000000-0000-4000-8000-000000000201", // 15: Pago de tarjeta
        "00000000-0000-4000-8000-000000000202", // 16: Transferencia
    )

    fun categoryIdForIndex(index: Int): String? = categoryIds.getOrNull(index)
}
