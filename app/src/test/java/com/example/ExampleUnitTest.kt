package com.example

import com.example.data.remote.MarsPayloadParser
import com.example.ui.screens.Formatters
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `serial date matches Excel epoch used by MARS Apps Script`() {
        // 1900-01-01 is serial 2 in Excel/Sheets 1899-12-30 epoch
        assertEquals(2, MarsPayloadParser.toSerialDate(1900, 1, 1))
        assertEquals(46355, MarsPayloadParser.toSerialDate(2026, 11, 29))
    }

    @Test
    fun `formatters output clean spaced numbers and compact rupiah`() {
        assertEquals("457 747", Formatters.spacedNumber(457747))
        assertEquals("15 688", Formatters.spacedNumber(15688))
        assertEquals("Rp1,50 M", Formatters.compactRupiah(1_500_000_000.0).replace(".", ","))
    }
}
