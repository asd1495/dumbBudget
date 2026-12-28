package com.dumbbudget.core.ai

import java.text.Normalizer

/**
 * Deterministic Spanish/English text normalizer and bag-of-words vectorizer
 * matching the exact input vocabulary tensor of `assets/models/expense_classifier.onnx`.
 */
object ExpenseTextTokenizer {

    /**
     * Ordered vocabulary list aligned 1:1 with the weight matrix rows of `expense_classifier.onnx`.
     */
    val vocabulary: List<String> = listOf(
        // 0: Alimentos (0..13)
        "comida", "tacos", "cafe", "cafeteria", "desayuno", "cena", "restaurante",
        "pizza", "hamburguesa", "super", "supermercado", "oxxo", "groceries", "starbucks",
        // 1: Transporte (14..24)
        "uber", "didi", "taxi", "gasolina", "gas", "metro", "camion", "autobus",
        "estacionamiento", "caseta", "vuelo",
        // 2: Vivienda (25..31)
        "renta", "alquiler", "hipoteca", "departamento", "depto", "mantenimiento", "rent",
        // 3: Servicios (32..39)
        "luz", "cfe", "agua", "internet", "telmex", "izzi", "telefono", "recibo",
        // 4: Salud (40..47)
        "farmacia", "medicina", "doctor", "medico", "hospital", "dentista", "clinica", "gym",
        // 5: Entretenimiento (48..55)
        "cine", "cinepolis", "concierto", "bar", "fiesta", "juego", "steam", "boletos",
        // 6: Compras (56..63)
        "amazon", "mercadolibre", "ropa", "zapatos", "tenis", "tienda", "regalo", "shopping",
        // 7: Educación (64..70)
        "curso", "libro", "libros", "universidad", "escuela", "colegiatura", "udemy",
        // 8: Suscripciones (71..79)
        "netflix", "spotify", "youtube", "icloud", "prime", "disney", "hbo", "chatgpt", "suscripcion",
        // 9: Otros gastos (80..82)
        "comision", "propina", "varios",
        // 10: Salario (83..88)
        "nomina", "salario", "sueldo", "quincena", "aguinaldo", "payroll",
        // 11: Freelance (89..93)
        "freelance", "cliente", "factura", "proyecto", "consultoria",
        // 12: Inversiones (94..99)
        "cetes", "dividendo", "dividendos", "acciones", "inversion", "rendimiento",
        // 13: Reembolsos (100..104)
        "reembolso", "devolucion", "refund", "cashback", "bonificacion",
        // 14: Otros ingresos (105..107)
        "venta", "regalia", "premio",
        // 15: Pago de tarjeta (108..112)
        "tdc", "tarjeta", "banamex", "bbva", "nu",
        // 16: Transferencia (113..117)
        "transferencia", "spei", "traspaso", "deposito", "transfer",
    )

    private val tokenIndexMap: Map<String, Int> = vocabulary
        .withIndex()
        .associate { (index, token) -> token to index }

    private val combiningMarksRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val nonWordRegex = Regex("[^a-z0-9]+")

    val vocabularySize: Int
        get() = vocabulary.size

    fun normalize(rawText: String): List<String> {
        if (rawText.isBlank()) return emptyList()
        val decomposed = Normalizer.normalize(rawText.lowercase(), Normalizer.Form.NFD)
        val ascii = combiningMarksRegex.replace(decomposed, "")
        return nonWordRegex.split(ascii).filter { it.isNotBlank() }
    }

    fun vectorize(rawText: String): FloatArray {
        val vector = FloatArray(vocabulary.size)
        val tokens = normalize(rawText)
        for (token in tokens) {
            val idx = tokenIndexMap[token]
            if (idx != null) {
                vector[idx] += 1f
            }
        }
        return vector
    }

    fun hasKnownTokens(vector: FloatArray): Boolean = vector.any { it > 0f }
}
