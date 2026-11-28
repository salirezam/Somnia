package com.salirezam.somnia

import com.salirezam.somnia.local.LocalPersianG2pDiacritizer
import com.salirezam.somnia.network.PersianVocalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalPersianG2pDiacritizerTest {

    @Test
    fun alignRepr1WordToPersian_disambiguatesHomographsAccurately() {
        // گل: gol vs gel
        assertEquals("گُل", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("گل", "gol"))
        assertEquals("گِل", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("گل", "gel"))

        // مرد: mard vs mord
        assertEquals("مَرد", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("مرد", "mard"))
        assertEquals("مُرد", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("مرد", "mord"))

        // پر: por vs par
        assertEquals("پُر", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("پر", "por"))
        assertEquals("پَر", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("پر", "par"))

        // کرم: karam vs kerem
        assertEquals("کَرَم", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("کرم", "karam"))
        assertEquals("کِرِم", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("کرم", "kerem"))
    }

    @Test
    fun alignRepr1WordToPersian_handlesGeminationEzafeZwnjAndSilentLetters() {
        // Gemination (Shadda ّ) + silent final ه
        assertEquals("تَپّه", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("تپه", "tappe"))
        assertEquals("قِصّه", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("قصه", "qesse"))

        // Ezafe (-e / -ye)
        assertEquals("کِتابِ", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("کتاب", "ketAb-e"))
        assertEquals("خانه\u0654", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("خانه", "xAne-ye"))
        assertEquals("خَرگوشِ", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("خرگوش", "xarguS-e"))

        // ZWNJ verb: می‌ must NEVER get kasra (مِی)
        val mikard = LocalPersianG2pDiacritizer.alignRepr1WordToPersian("می\u200Cکرد", "mikard")
        assertEquals("می\u200Cکَرد", mikard)
        assertFalse(mikard.contains("مِی"))

        // Assimilation n -> m before ب (پنبه = pambe, گنبد = gombad)
        assertEquals("پَنبه", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("پنبه", "pambe"))
        assertEquals("گُنبَد", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("گنبد", "gombad"))

        // Silent و after خ (خواب = xAb)
        assertEquals("خواب", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("خواب", "xAb"))

        // Word-initial ا with short vowels
        assertEquals("اَبر", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("ابر", "?abr"))
        assertEquals("اِسم", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("اسم", "?esm"))
        assertEquals("اُتاق", LocalPersianG2pDiacritizer.alignRepr1WordToPersian("اتاق", "?otAq"))

        // Base skeleton is ALWAYS preserved 100%
        val raw = "خرگوش"
        val out = LocalPersianG2pDiacritizer.alignRepr1WordToPersian(raw, "xarguS-e")
        assertTrue(PersianVocalizer.matchesBaseSkeleton(raw, out))
    }
}
