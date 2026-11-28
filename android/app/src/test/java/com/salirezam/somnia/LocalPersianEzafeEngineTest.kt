package com.salirezam.somnia

import com.salirezam.somnia.local.AlbertUnigramTokenizer
import com.salirezam.somnia.local.LocalPersianEzafeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LocalPersianEzafeEngineTest {

    @Test
    fun appendSmartEzafe_handlesConsonantsSilentHehAndVowelsProperly() {
        assertEquals("کتابِ", LocalPersianEzafeEngine.appendSmartEzafe("کتاب"))
        assertEquals("خانه\u0654", LocalPersianEzafeEngine.appendSmartEzafe("خانه"))
        assertEquals("ستاره‌یِ", LocalPersianEzafeEngine.appendSmartEzafe("ستاره‌ی"))
        assertEquals("ماهِ", LocalPersianEzafeEngine.appendSmartEzafe("ماه"))
        assertEquals("کوهِ", LocalPersianEzafeEngine.appendSmartEzafe("کوه"))
        assertEquals("صدایِ", LocalPersianEzafeEngine.appendSmartEzafe("صدای"))
        // Idempotent: never double-stack kasra or hamza
        assertEquals("کتابِ", LocalPersianEzafeEngine.appendSmartEzafe("کتابِ"))
        assertEquals("خانه\u0654", LocalPersianEzafeEngine.appendSmartEzafe("خانه\u0654"))
    }

    @Test
    fun albertUnigramTokenizer_segmentsWordsAndZwnjViaViterbi() {
        val tempFile = File.createTempFile("albert_tok_test", ".json")
        try {
            tempFile.writeText(
                """
                {
                  "model": {
                    "type": "Unigram",
                    "unk_id": 1,
                    "vocab": [
                      ["<pad>", 0.0],
                      ["<unk>", 0.0],
                      ["[CLS]", 0.0],
                      ["[SEP]", 0.0],
                      ["[MASK]", 0.0],
                      ["[PAD]", 0.0],
                      ["[UNK]", 0.0],
                      ["[NL]", 0.0],
                      ["[HS]", 0.0],
                      ["[SOS]", 0.0],
                      ["[EOS]", 0.0],
                      ["[ZWNJ]", 0.0],
                      ["\u2581می", -2.0],
                      ["\u2581کتاب", -1.5],
                      ["کرد", -2.5],
                      ["خانه", -3.0]
                    ]
                  }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
            val tok = AlbertUnigramTokenizer.fromJsonFile(tempFile)
            assertEquals(2, tok.clsId)
            assertEquals(3, tok.sepId)
            assertEquals(11, tok.zwnjId)

            // Word with ZWNJ: می‌ + کرد -> [12, 11, 14]
            val zwnjIds = tok.encodeWord("می\u200Cکرد")
            assertEquals(listOf(12, 11, 14), zwnjIds)

            // Compound without ZWNJ: کتابخانه -> [13, 15]
            val compoundIds = tok.encodeWord("کتابخانه")
            assertEquals(listOf(13, 15), compoundIds)

            // Strips existing diacritics before tokenizing
            val diacriticIds = tok.encodeWord("کِتابِ")
            assertEquals(listOf(13), diacriticIds)
        } finally {
            tempFile.delete()
        }
    }
}
