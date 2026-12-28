package com.dumbbudget.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExpenseTextTokenizerAndModelTest {

    @Test
    fun `normalize strips Spanish accents and punctuation`() {
        val tokens = ExpenseTextTokenizer.normalize("¡Café y Nómina en Súper!")
        assertEquals(listOf("cafe", "y", "nomina", "en", "super"), tokens)
    }

    @Test
    fun `vectorize activates exact vocabulary positions for known terms`() {
        val vector = ExpenseTextTokenizer.vectorize("Tacos y café en la esquina")
        assertEquals(ExpenseTextTokenizer.vocabularySize, vector.size)
        assertTrue(ExpenseTextTokenizer.hasKnownTokens(vector))
        assertEquals(2f, vector.sum(), 0.0001f)

        val unknown = ExpenseTextTokenizer.vectorize("xyzqwerty123")
        assertFalse(ExpenseTextTokenizer.hasKnownTokens(unknown))
    }

    @Test
    fun `category suggestion requires strictly above 70 percent confidence`() {
        val borderline = CategorySuggestion(categoryIndex = 0, confidence = 0.70f)
        val high = CategorySuggestion(categoryIndex = 0, confidence = 0.85f)

        assertFalse(borderline.isHighConfidence)
        assertTrue(high.isHighConfidence)
        assertNotNull(high.categoryId)
        assertEquals(17, CategoryIndexMapping.categoryIds.size)
    }

    @Test
    fun `bundled Level-1 ONNX model asset exists and contains expected opset graph nodes`() {
        val modelFile = listOf(
            File("src/main/assets/models/expense_classifier.onnx"),
            File("core/ai/src/main/assets/models/expense_classifier.onnx"),
        ).firstOrNull { it.exists() }

        assertNotNull("Bundled expense_classifier.onnx asset must exist", modelFile)
        val bytes = modelFile!!.readBytes()
        assertTrue("ONNX model must be non-empty", bytes.size > 4_000)

        val latin1 = bytes.toString(Charsets.ISO_8859_1)
        assertTrue(latin1.contains("dumbbudget_expense_classifier"))
        assertTrue(latin1.contains("MatMul"))
        assertTrue(latin1.contains("Add"))
        assertTrue(latin1.contains("Softmax"))
    }
}
