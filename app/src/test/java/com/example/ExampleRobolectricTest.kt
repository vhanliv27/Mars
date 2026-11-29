package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.MarsPayloadParser
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("MARS Sync", appName)
    }

    @Test
    fun `parse real mars core and ty payload aggregates regions and totals`() {
        val serialToday = MarsPayloadParser.toSerialDate(2026, 11, 29)
        val core = JSONObject().apply {
            put("at", "2026-11-29T08:00:00Z")
            put("stores", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "T01")
                    put("name", "Toko Pusat")
                    put("wil", "Wilayah Utara")
                    put("ty", "Flagship")
                })
                put(JSONObject().apply {
                    put("id", "T02")
                    put("name", "Toko Selatan")
                    put("wil", "Wilayah Selatan")
                    put("ty", "Reguler")
                })
            })
        }
        val ty = JSONObject().apply {
            put("src", "hash123")
            put("store", JSONArray().apply {
                put(JSONArray(listOf(serialToday, 0, 50_000_000.0, 45_000_000.0, 400, 350, 120, 100)))
                put(JSONArray(listOf(serialToday, 1, 20_000_000.0, 30_000_000.0, 200, 250, 50, 80)))
            })
        }

        val parsed = MarsPayloadParser.parseServerResponses(core, ty, null, "mtd")
        assertEquals(2, parsed.stores.size)
        assertEquals(70_000_000.0, parsed.summary.totalSales, 0.01)
        assertEquals(75_000_000.0, parsed.summary.totalTarget, 0.01)
        assertEquals("Wilayah Utara", parsed.summary.topWilayah)
        assertTrue(parsed.regions.any { it.wilayah == "Wilayah Selatan" && it.underTargetCount == 1 })
    }
}
