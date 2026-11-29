package com.example.data.remote

import com.example.data.local.DashboardSummaryEntity
import com.example.data.local.RegionBreakdownEntity
import com.example.data.local.SegmentBreakdownEntity
import com.example.data.local.StoreEntity
import com.example.data.local.SyncState
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max

data class ParsedMarsSnapshot(
    val stores: List<StoreEntity>,
    val regions: List<RegionBreakdownEntity>,
    val segments: List<SegmentBreakdownEntity>,
    val summary: DashboardSummaryEntity
)

object MarsPayloadParser {

    /**
     * Converts year/month(1-12)/day into Excel serial day matching Apps Script SER(y,m,d).
     */
    fun toSerialDate(year: Int, month1Based: Int, day: Int): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month1Based - 1, day, 0, 0, 0)
        }
        val base = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(1899, Calendar.DECEMBER, 30, 0, 0, 0)
        }
        val diffMs = cal.timeInMillis - base.timeInMillis
        return (diffMs / 86_400_000L).toInt()
    }

    private fun computePeriodRange(
        period: String,
        latestSerial: Int
    ): Pair<Int, Int> {
        val base = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(1899, Calendar.DECEMBER, 30, 0, 0, 0)
            add(Calendar.DAY_OF_YEAR, latestSerial)
        }
        val y = base.get(Calendar.YEAR)
        val m = base.get(Calendar.MONTH) + 1
        return when (period) {
            "day" -> latestSerial to latestSerial
            "7" -> (latestSerial - 6) to latestSerial
            "lm" -> {
                val prevMonthStart = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                    clear()
                    set(y, m - 2, 1)
                }
                val prevMonthEnd = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                    clear()
                    set(y, m - 1, 0)
                }
                val a = toSerialDate(
                    prevMonthStart.get(Calendar.YEAR),
                    prevMonthStart.get(Calendar.MONTH) + 1,
                    prevMonthStart.get(Calendar.DAY_OF_MONTH)
                )
                val b = toSerialDate(
                    prevMonthEnd.get(Calendar.YEAR),
                    prevMonthEnd.get(Calendar.MONTH) + 1,
                    prevMonthEnd.get(Calendar.DAY_OF_MONTH)
                )
                a to b
            }
            "ytd" -> toSerialDate(y, 1, 1) to latestSerial
            else -> toSerialDate(y, m, 1) to latestSerial // "mtd"
        }
    }

    fun parseServerResponses(
        coreJson: JSONObject,
        tyJson: JSONObject?,
        sidJson: JSONObject?,
        period: String
    ): ParsedMarsSnapshot {
        val rawStores = coreJson.optJSONArray("stores") ?: JSONArray()
        val storeCount = rawStores.length()

        val idList = ArrayList<String>(storeCount)
        val nameList = ArrayList<String>(storeCount)
        val wilList = ArrayList<String>(storeCount)
        val typeList = ArrayList<String>(storeCount)
        val locList = ArrayList<String>(storeCount)

        for (i in 0 until storeCount) {
            val s = rawStores.optJSONObject(i) ?: continue
            idList.add(s.optString("id", "S$i"))
            nameList.add(s.optString("name", "Toko $i"))
            wilList.add(s.optString("wil", "Area 6").ifBlank { "Area 6" })
            typeList.add(s.optString("ty", "-").ifBlank { "-" })
            locList.add(s.optString("loc", ""))
        }

        // Apply extra stores or patches from tyJson if present
        val patchObj = tyJson?.optJSONObject("patch")
        if (patchObj != null) {
            for (i in idList.indices) {
                val p = patchObj.optJSONObject(idList[i]) ?: continue
                val pTy = p.optString("ty", "")
                if (pTy.isNotBlank() && typeList[i] == "-") typeList[i] = pTy
                val pLoc = p.optString("loc", "")
                if (pLoc.isNotBlank() && locList[i].isBlank()) locList[i] = pLoc
            }
        }

        val tyStoreRows = tyJson?.optJSONArray("store") ?: JSONArray()
        var maxSerial = 0
        for (i in 0 until tyStoreRows.length()) {
            val row = tyStoreRows.optJSONArray(i) ?: continue
            val serial = row.optInt(0, 0)
            if (serial > maxSerial) maxSerial = serial
        }
        if (maxSerial == 0) {
            val now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"))
            maxSerial = toSerialDate(
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH) + 1,
                now.get(Calendar.DAY_OF_MONTH)
            )
        }

        val (startSerial, endSerial) = computePeriodRange(period, maxSerial)

        val sl = DoubleArray(idList.size)
        val tg = DoubleArray(idList.size)
        val tf = IntArray(idList.size)
        val tt = IntArray(idList.size)
        val tx = IntArray(idList.size)
        val xt = IntArray(idList.size)

        for (i in 0 until tyStoreRows.length()) {
            val row = tyStoreRows.optJSONArray(i) ?: continue
            val d = row.optInt(0, 0)
            val idx = row.optInt(1, -1)
            if (d < startSerial || d > endSerial || idx !in idList.indices) continue
            sl[idx] += row.optDouble(2, 0.0)
            tg[idx] += row.optDouble(3, 0.0)
            tf[idx] += row.optInt(4, 0)
            tt[idx] += row.optInt(5, 0)
            tx[idx] += row.optInt(6, 0)
            xt[idx] += row.optInt(7, 0)
        }

        // Parse SID channel & strategy data
        val chOffline = DoubleArray(idList.size)
        val chOnline = DoubleArray(idList.size)
        val chProject = DoubleArray(idList.size)
        val strategyTotals = DoubleArray(5)

        val tySidObj = sidJson?.optJSONObject("ty")
        val sidChRows = tySidObj?.optJSONArray("ch") ?: JSONArray()
        for (i in 0 until sidChRows.length()) {
            val row = sidChRows.optJSONArray(i) ?: continue
            val d = row.optInt(0, 0)
            val idx = row.optInt(1, -1)
            val chIdx = row.optInt(2, -1)
            val amt = row.optDouble(3, 0.0)
            if (d in startSerial..endSerial && idx in idList.indices) {
                when (chIdx) {
                    0 -> chOffline[idx] += amt
                    1 -> chOnline[idx] += amt
                    2 -> chProject[idx] += amt
                }
            }
        }

        val sidSgRows = tySidObj?.optJSONArray("sg") ?: JSONArray()
        for (i in 0 until sidSgRows.length()) {
            val row = sidSgRows.optJSONArray(i) ?: continue
            val d = row.optInt(0, 0)
            val idx = row.optInt(1, -1)
            val sgIdx = row.optInt(2, -1)
            val amt = row.optDouble(3, 0.0)
            if (d in startSerial..endSerial && idx in idList.indices && sgIdx in 0..4) {
                strategyTotals[sgIdx] += amt
            }
        }

        // Last year sales from core/ly if present
        val lySales = DoubleArray(idList.size)
        val lySidObj = sidJson?.optJSONObject("ly")
        val lyChRows = lySidObj?.optJSONArray("ch") ?: JSONArray()
        val lyA = startSerial - 365
        val lyB = endSerial - 365
        for (i in 0 until lyChRows.length()) {
            val row = lyChRows.optJSONArray(i) ?: continue
            val d = row.optInt(0, 0)
            val idx = row.optInt(1, -1)
            if (d in lyA..lyB && idx in idList.indices) {
                lySales[idx] += row.optDouble(3, 0.0)
            }
        }

        val nowMs = System.currentTimeMillis()
        val stores = idList.indices.map { i ->
            val sidSum = chOffline[i] + chOnline[i] + chProject[i]
            StoreEntity(
                id = idList[i],
                name = nameList[i],
                wilayah = wilList[i],
                storeType = typeList[i],
                location = locList[i],
                salesActual = sl[i],
                salesTarget = tg[i],
                salesLy = lySales[i],
                traffic = tf[i],
                trafficTarget = tt[i],
                transactions = tx[i],
                transactionsTarget = xt[i],
                salesIdAmount = sidSum,
                offlineSales = chOffline[i],
                onlineSales = chOnline[i],
                projectSales = chProject[i],
                syncStatus = SyncState.SYNCED,
                updatedAt = nowMs
            )
        }

        // Aggregate Region Breakdown
        val regionGroups = stores.groupBy { it.wilayah }
        val regions = regionGroups.map { (wil, list) ->
            val sumSl = list.sumOf { it.salesActual }
            val sumTg = list.sumOf { it.salesTarget }
            val ach = if (sumTg > 0.0) (sumSl / sumTg) * 100.0 else 0.0
            val under = list.count { it.salesTarget > 0.0 && it.achievementPct < 90.0 }
            RegionBreakdownEntity(
                wilayah = wil,
                totalSales = sumSl,
                totalTarget = sumTg,
                storeCount = list.size,
                achievementPct = ach,
                underTargetCount = under,
                updatedAt = nowMs
            )
        }.sortedByDescending { it.totalSales }

        // Aggregate Segments (Channels & Store Types for Donut chart)
        val totalOff = stores.sumOf { it.offlineSales }
        val totalOnl = stores.sumOf { it.onlineSales }
        val totalPrj = stores.sumOf { it.projectSales }
        val channelTotal = max(totalOff + totalOnl + totalPrj, 0.0)

        val segments = mutableListOf<SegmentBreakdownEntity>()
        if (channelTotal > 0.0) {
            segments += SegmentBreakdownEntity(
                segmentKey = "CH_OFFLINE",
                categoryGroup = "CHANNEL",
                label = "Offline Store",
                amount = totalOff,
                percentage = ((totalOff / channelTotal) * 100.0).toFloat(),
                colorToken = "CORAL",
                updatedAt = nowMs
            )
            segments += SegmentBreakdownEntity(
                segmentKey = "CH_ONLINE",
                categoryGroup = "CHANNEL",
                label = "Online / Omni",
                amount = totalOnl,
                percentage = ((totalOnl / channelTotal) * 100.0).toFloat(),
                colorToken = "AMBER",
                updatedAt = nowMs
            )
            segments += SegmentBreakdownEntity(
                segmentKey = "CH_PROJECT",
                categoryGroup = "CHANNEL",
                label = "Project (≥10jt)",
                amount = totalPrj,
                percentage = ((totalPrj / channelTotal) * 100.0).toFloat(),
                colorToken = "VIOLET",
                updatedAt = nowMs
            )
        }

        val strategyNames = listOf(
            "New Product",
            "Item Fokus Store",
            "Thematic Program",
            "PWP / Tebus Hemat",
            "Proteksi"
        )
        val strategyColors = listOf("CORAL", "AMBER", "EMERALD", "INDIGO", "VIOLET")
        val strategySum = strategyTotals.sum()
        if (strategySum > 0.0) {
            strategyTotals.forEachIndexed { idx, amt ->
                segments += SegmentBreakdownEntity(
                    segmentKey = "SG_$idx",
                    categoryGroup = "STRATEGY",
                    label = strategyNames[idx],
                    amount = amt,
                    percentage = ((amt / strategySum) * 100.0).toFloat(),
                    colorToken = strategyColors[idx],
                    updatedAt = nowMs
                )
            }
        }

        // Also store-type donut fallback if channel data isn't loaded yet
        if (channelTotal == 0.0 && stores.isNotEmpty()) {
            val byType = stores.groupBy { it.storeType.ifBlank { "Reguler" } }
            val totalTypeCount = stores.size.toDouble()
            val palette = listOf("CORAL", "AMBER", "EMERALD", "INDIGO", "VIOLET")
            byType.entries.sortedByDescending { it.value.size }.take(5).forEachIndexed { idx, entry ->
                segments += SegmentBreakdownEntity(
                    segmentKey = "TYPE_${entry.key}",
                    categoryGroup = "STORE_TYPE",
                    label = entry.key,
                    amount = entry.value.size.toDouble(),
                    percentage = ((entry.value.size / totalTypeCount) * 100.0).toFloat(),
                    colorToken = palette[idx % palette.size],
                    updatedAt = nowMs
                )
            }
        }

        val empCount = sidJson?.optJSONArray("emp")?.length() ?: 0
        val proCount = sidJson?.optJSONObject("pro")?.length() ?: 0
        val warnArr = coreJson.optJSONArray("warn") ?: JSONArray()
        val warns = buildList {
            for (i in 0 until warnArr.length()) add(warnArr.optString(i))
        }.joinToString(" | ")

        val summary = DashboardSummaryEntity(
            id = 1,
            lastServerAt = coreJson.optString("at", ""),
            lastSyncAt = nowMs,
            tyHash = tyJson?.optString("src", "") ?: "",
            sidHash = sidJson?.optString("src", "") ?: "",
            deptHash = "",
            totalSales = stores.sumOf { it.salesActual },
            totalTarget = stores.sumOf { it.salesTarget },
            totalTraffic = stores.sumOf { it.traffic },
            totalTransactions = stores.sumOf { it.transactions },
            totalSalesIdAmount = stores.sumOf { it.salesIdAmount },
            activeStoresCount = stores.size,
            employeesCount = empCount,
            activeProjectsCount = proCount,
            topWilayah = regions.maxByOrNull { it.achievementPct }?.wilayah ?: "-",
            serverWarnings = warns
        )

        return ParsedMarsSnapshot(
            stores = stores,
            regions = regions,
            segments = segments,
            summary = summary
        )
    }

    /**
     * Parses a custom REST JSON Apps Script endpoint (if user configures a ContentService JSON URL).
     */
    fun parseCustomRestJson(jsonStr: String): ParsedMarsSnapshot? {
        val root = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return null
        if (root.has("stores")) {
            return parseServerResponses(root, root.optJSONObject("ty"), root.optJSONObject("sid"), "mtd")
        }
        val arr = root.optJSONArray("data") ?: root.optJSONArray("records") ?: return null
        val nowMs = System.currentTimeMillis()
        val stores = mutableListOf<StoreEntity>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            stores += StoreEntity(
                id = item.optString("id", "REC_$i"),
                name = item.optString("name", item.optString("title", "Item $i")),
                wilayah = item.optString("wilayah", item.optString("region", item.optString("category", "Umum"))),
                storeType = item.optString("type", "API"),
                salesActual = item.optDouble("sales", item.optDouble("value", 0.0)),
                salesTarget = item.optDouble("target", 0.0),
                notes = item.optString("notes", ""),
                syncStatus = SyncState.SYNCED,
                updatedAt = nowMs
            )
        }
        val regions = stores.groupBy { it.wilayah }.map { (w, list) ->
            val sl = list.sumOf { it.salesActual }
            val tg = list.sumOf { it.salesTarget }
            RegionBreakdownEntity(
                wilayah = w,
                totalSales = sl,
                totalTarget = tg,
                storeCount = list.size,
                achievementPct = if (tg > 0) (sl / tg) * 100.0 else 0.0,
                underTargetCount = list.count { it.salesTarget > 0 && it.achievementPct < 90.0 },
                updatedAt = nowMs
            )
        }.sortedByDescending { it.totalSales }

        val summary = DashboardSummaryEntity(
            id = 1,
            lastServerAt = root.optString("updatedAt", ""),
            lastSyncAt = nowMs,
            totalSales = stores.sumOf { it.salesActual },
            totalTarget = stores.sumOf { it.salesTarget },
            activeStoresCount = stores.size,
            topWilayah = regions.firstOrNull()?.wilayah ?: "-"
        )
        return ParsedMarsSnapshot(stores, regions, emptyList(), summary)
    }
}
