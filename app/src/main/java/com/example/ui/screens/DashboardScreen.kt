package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SegmentBreakdownEntity
import com.example.ui.components.Bento3DCard
import com.example.ui.components.Donut3DChart
import com.example.ui.components.DonutSegment
import com.example.ui.components.EnvelopeSpotlightCanvas
import com.example.ui.components.Horizontal3DBarChart
import com.example.ui.components.HorizontalBarItem
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.LocalBentoColors
import com.example.ui.theme.RoseAccent
import com.example.ui.theme.VioletAccent
import com.example.ui.viewmodel.MarsUiState

@Composable
fun DashboardScreen(
    state: MarsUiState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSelectPeriod: (String) -> Unit,
    onFilterWilayah: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenStores: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenSyncCenter: () -> Unit,
    onOpenSettingsAuth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bento = LocalBentoColors.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWide = maxWidth >= 700.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isWide) 960.dp else 640.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Centered Header matching reference layout + status pill, theme toggle & 3D emblem
            item {
                DashboardHeader(
                    state = state,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme,
                    onRefresh = onRefresh,
                    onOpenSyncCenter = onOpenSyncCenter,
                    onOpenSettingsAuth = onOpenSettingsAuth
                )
            }

            // 2. Period Selector & Active Wilayah Filter Chips
            item {
                PeriodAndFilterRow(
                    selectedPeriod = state.settings.selectedPeriod,
                    selectedWilayah = state.selectedWilayahFilter,
                    onSelectPeriod = onSelectPeriod,
                    onClearWilayah = { onFilterWilayah("") }
                )
            }

            // 3. Server Connection / Auth Banner if not authenticated and no cached stores yet
            item {
                AnimatedVisibility(
                    visible = !state.isAuthenticated || state.pendingQueueCount > 0,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    ConnectionStatusBanner(
                        state = state,
                        onOpenSettingsAuth = onOpenSettingsAuth,
                        onOpenStores = onOpenStores,
                        onOpenSyncCenter = onOpenSyncCenter
                    )
                }
            }

            // 4. TOP BENTO ANALYTICS ROW (Horizontal Bar Chart + Donut Chart, side-by-side)
            item {
                TopAnalyticsBentoRow(
                    state = state,
                    onBarClick = { wil ->
                        onFilterWilayah(wil)
                    },
                    onOpenAnalytics = onOpenAnalytics
                )
            }

            // 5. MIDDLE ASYMMETRIC BENTO MENU GRID (Matching partner/menu tiles in reference image)
            item {
                MiddleBentoMenuGrid(
                    state = state,
                    onOpenStores = onOpenStores,
                    onOpenAnalytics = onOpenAnalytics,
                    onOpenSyncCenter = onOpenSyncCenter,
                    onOpenSettingsAuth = onOpenSettingsAuth
                )
            }

            // 6. ROW 4: THREE PASTEL 3D METRIC CARDS (Amber, Mint, Aqua)
            item {
                PastelMetricsRowOne(
                    state = state,
                    onOpenAnalytics = onOpenAnalytics,
                    onOpenStores = onOpenStores
                )
            }

            // 7. ROW 5: THREE PASTEL 3D METRIC CARDS (Lavender, Ice Cyan, Soft Cream)
            item {
                PastelMetricsRowTwo(
                    state = state,
                    onOpenAnalytics = onOpenAnalytics,
                    onOpenStores = onOpenStores,
                    onOpenSyncCenter = onOpenSyncCenter
                )
            }

            // 8. ROW 6: FULL-WIDTH ENVELOPE SPOTLIGHT 3D CARD (Matching bottom banner of reference image)
            item {
                EnvelopeSpotlightHeroCard(
                    state = state,
                    onClick = onOpenAnalytics
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun DashboardHeader(
    state: MarsUiState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSyncCenter: () -> Unit,
    onOpenSettingsAuth: () -> Unit
) {
    val bento = LocalBentoColors.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Live Online / Offline Status Pill
            Surface(
                onClick = onOpenSyncCenter,
                shape = CircleShape,
                color = if (state.effectivelyOnline) {
                    bento.positive.copy(alpha = 0.14f)
                } else {
                    bento.warning.copy(alpha = 0.18f)
                },
                modifier = Modifier.testTag("status_pill_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = if (state.effectivelyOnline) Icons.Rounded.CloudDone else Icons.Outlined.CloudOff,
                            contentDescription = "Status koneksi",
                            tint = if (state.effectivelyOnline) bento.positive else bento.warning,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            state.isSyncing -> "Sinkron…"
                            state.effectivelyOnline -> "Live Sync"
                            else -> "Offline"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (state.effectivelyOnline) bento.positive else bento.warning
                    )
                }
            }

            // Centered Brand Title (Matching reference image centered title)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            ) {
                Text(
                    text = "MARS Area 6",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (state.summary.lastSyncAt > 0L) {
                        "Update: ${Formatters.timeAgoOrClock(state.summary.lastSyncAt)}"
                    } else {
                        "Apps Script Real-Time"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Top-right theme toggle, sync, notifications + 3D emblem
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("theme_toggle_button")
                ) {
                    AnimatedContent(
                        targetState = isDarkTheme,
                        transitionSpec = {
                            (fadeIn(tween(220)) + scaleIn(initialScale = 0.8f))
                                .togetherWith(fadeOut(tween(160)) + scaleOut(targetScale = 0.8f))
                        },
                        label = "theme_icon_switch"
                    ) { dark ->
                        Icon(
                            imageVector = if (dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = if (dark) "Aktifkan mode terang" else "Aktifkan mode gelap",
                            tint = if (dark) AmberGold else MaterialTheme.colorScheme.primary
                        )
                    }
                }

                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Sinkronkan data",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = onOpenSyncCenter,
                    modifier = Modifier.testTag("notifications_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (state.unreadNotificationsCount > 0) {
                                Badge {
                                    Text(
                                        text = state.unreadNotificationsCount.coerceAtMost(99).toString()
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "Notifikasi server",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                // Signature Top-Right 3D Brand Emblem (Matching the reference image's top-right badge)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(IndigoBright, Color(0xFF1E3A8A))
                            )
                        )
                        .clickable(onClick = onOpenSettingsAuth)
                        .testTag("settings_emblem_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                        contentDescription = "Pengaturan akun & server",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodAndFilterRow(
    selectedPeriod: String,
    selectedWilayah: String,
    onSelectPeriod: (String) -> Unit,
    onClearWilayah: () -> Unit
) {
    val periods = listOf(
        "day" to "H-1",
        "7" to "7 Hari",
        "mtd" to "MTD",
        "lm" to "Bulan Lalu",
        "ytd" to "YTD"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        periods.forEach { (key, label) ->
            val selected = selectedPeriod == key
            FilterChip(
                selected = selected,
                onClick = { onSelectPeriod(key) },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("period_chip_$key")
            )
        }
        if (selectedWilayah.isNotBlank()) {
            FilterChip(
                selected = true,
                onClick = onClearWilayah,
                label = { Text("Wilayah: $selectedWilayah ✕") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = VioletAccent,
                    selectedLabelColor = Color.White
                )
            )
        }
    }
}

@Composable
private fun ConnectionStatusBanner(
    state: MarsUiState,
    onOpenSettingsAuth: () -> Unit,
    onOpenStores: () -> Unit,
    onOpenSyncCenter: () -> Unit
) {
    Bento3DCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        cornerRadius = 18.dp,
        elevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (!state.isAuthenticated) {
                        "Hubungkan Akun MARS Area 6"
                    } else {
                        "${state.pendingQueueCount} Perubahan Menunggu Sinkronisasi"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (!state.isAuthenticated) {
                        "Masuk untuk menarik data real-time Google Apps Script, atau kelola catatan lokal secara offline-first."
                    } else {
                        "Antrean offline di Room akan dikirim otomatis begitu koneksi tersedia."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
            }
            Spacer(Modifier.width(10.dp))
            if (!state.isAuthenticated) {
                Button(
                    onClick = onOpenSettingsAuth,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("banner_login_button")
                ) {
                    Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Login", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                OutlinedButton(
                    onClick = onOpenSyncCenter,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("Antrean (${state.pendingQueueCount})", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun TopAnalyticsBentoRow(
    state: MarsUiState,
    onBarClick: (String) -> Unit,
    onOpenAnalytics: () -> Unit
) {
    // Golden-amber progressive shades matching the reference horizontal bar chart
    val barPalette = listOf(
        Color(0xFFF3C63F),
        Color(0xFFF5CF58),
        Color(0xFFF6D773),
        Color(0xFFF7DF8E),
        Color(0xFFF8E6A6),
        Color(0xFFFAEBB9)
    )
    val maxSales = state.regions.maxOfOrNull { it.totalSales }?.coerceAtLeast(1.0) ?: 1.0

    val barItems = state.regions.take(8).mapIndexed { index, reg ->
        HorizontalBarItem(
            id = reg.wilayah,
            label = reg.wilayah,
            value = reg.totalSales,
            maxValue = maxSales,
            formattedValue = Formatters.compactRupiah(reg.totalSales),
            accentColor = if (state.selectedWilayahFilter.isBlank() || state.selectedWilayahFilter == reg.wilayah) {
                barPalette[index % barPalette.size]
            } else {
                barPalette[index % barPalette.size].copy(alpha = 0.35f)
            }
        )
    }

    val channelSegments = state.segments.filter { it.categoryGroup == "CHANNEL" }
        .ifEmpty { state.segments.filter { it.categoryGroup == "STORE_TYPE" } }
        .ifEmpty { state.segments }

    val donutSegments = channelSegments.take(5).map { seg ->
        DonutSegment(
            id = seg.segmentKey,
            label = seg.label,
            value = seg.amount,
            percentage = seg.percentage,
            color = mapSegmentColor(seg.colorToken)
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // LEFT CARD: Horizontal Bar Breakdown (Reference image ~56% width)
        Bento3DCard(
            modifier = Modifier
                .weight(1.22f)
                .height(310.dp)
                .testTag("card_region_breakdown"),
            onClick = onOpenAnalytics
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Performa Wilayah",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Outlined.WorkOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.height(10.dp))

                if (barItems.isEmpty()) {
                    EmptyChartHint(
                        icon = Icons.Outlined.Assessment,
                        message = "Belum ada data wilayah.\nLogin atau tambah toko offline."
                    )
                } else {
                    Horizontal3DBarChart(
                        items = barItems,
                        onBarClick = { onBarClick(it.id) },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            Formatters.compactRupiah(maxSales * 0.5),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            Formatters.compactRupiah(maxSales),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // RIGHT CARD: Donut Breakdown + Legend (Reference image ~44% width)
        Bento3DCard(
            modifier = Modifier
                .weight(0.95f)
                .height(310.dp)
                .testTag("card_business_types"),
            onClick = onOpenAnalytics
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Channel & Tipe",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Outlined.PieChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.height(8.dp))

                if (donutSegments.isEmpty()) {
                    EmptyChartHint(
                        icon = Icons.Outlined.PieChart,
                        message = "Segmen channel tampil setelah sinkronisasi."
                    )
                } else {
                    val ach = if (state.summary.totalTarget > 0.0) {
                        "${((state.summary.totalSales / state.summary.totalTarget) * 100.0).toInt()}%"
                    } else {
                        "${state.stores.size}"
                    }
                    val centerLbl = if (state.summary.totalTarget > 0.0) "ACV" else "Toko"
                    Donut3DChart(
                        segments = donutSegments,
                        centerValue = ach,
                        centerLabel = centerLbl
                    )
                }
            }
        }
    }
}

@Composable
private fun MiddleBentoMenuGrid(
    state: MarsUiState,
    onOpenStores: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenSyncCenter: () -> Unit,
    onOpenSettingsAuth: () -> Unit
) {
    val bento = LocalBentoColors.current
    val underTargetCount = state.stores.count { it.salesTarget > 0.0 && it.achievementPct < 90.0 }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Row A: 1f : 1f : 1.55f (Matching reference image row 2)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BentoMenuTile(
                title = "Data Toko",
                subtitle = "${state.stores.size} item",
                icon = Icons.Outlined.Storefront,
                accentColor = IndigoBright,
                onClick = onOpenStores,
                modifier = Modifier
                    .weight(1f)
                    .height(82.dp)
                    .testTag("menu_tile_stores")
            )
            BentoMenuTile(
                title = "Tambah",
                subtitle = "Offline CRUD",
                icon = Icons.Rounded.Add,
                accentColor = EmeraldOk,
                onClick = onOpenStores,
                modifier = Modifier
                    .weight(1f)
                    .height(82.dp)
                    .testTag("menu_tile_add_data")
            )
            BentoMenuTile(
                title = "Analisa Masalah",
                subtitle = if (underTargetCount > 0) "$underTargetCount toko <90%" else "Diagnosa Wilayah",
                icon = Icons.Rounded.WarningAmber,
                accentColor = if (underTargetCount > 0) CoralAccent else IndigoBright,
                onClick = onOpenAnalytics,
                modifier = Modifier
                    .weight(1.55f)
                    .height(82.dp)
                    .testTag("menu_tile_diagnostics")
            )
        }

        // Row B: 1.45f : 1f : 1f (Matching reference image row 3)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BentoMenuTile(
                title = "Sync & Antrean",
                subtitle = if (state.pendingQueueCount > 0) {
                    "${state.pendingQueueCount} menunggu upload"
                } else {
                    "Room Offline-First"
                },
                icon = Icons.Rounded.Sync,
                accentColor = CyanAccent,
                onClick = onOpenSyncCenter,
                modifier = Modifier
                    .weight(1.45f)
                    .height(82.dp)
                    .testTag("menu_tile_sync")
            )
            BentoMenuTile(
                title = "Push Alert",
                subtitle = "${state.unreadNotificationsCount} baru",
                icon = Icons.Rounded.NotificationsActive,
                accentColor = VioletAccent,
                onClick = onOpenSyncCenter,
                modifier = Modifier
                    .weight(1f)
                    .height(82.dp)
                    .testTag("menu_tile_push")
            )
            BentoMenuTile(
                title = "Apps Script",
                subtitle = if (state.isAuthenticated) "Terhubung" else "Akun & URL",
                icon = Icons.Rounded.Hub,
                accentColor = if (state.isAuthenticated) bento.positive else AmberGold,
                onClick = onOpenSettingsAuth,
                modifier = Modifier
                    .weight(1f)
                    .height(82.dp)
                    .testTag("menu_tile_server")
            )
        }
    }
}

@Composable
private fun BentoMenuTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Bento3DCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        elevation = 8.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(11.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PastelMetricsRowOne(
    state: MarsUiState,
    onOpenAnalytics: () -> Unit,
    onOpenStores: () -> Unit
) {
    val bento = LocalBentoColors.current
    val acvPct = if (state.summary.totalTarget > 0.0) {
        (state.summary.totalSales / state.summary.totalTarget) * 100.0
    } else 0.0

    val filteredStores = if (state.selectedWilayahFilter.isBlank()) {
        state.stores
    } else {
        state.stores.filter { it.wilayah == state.selectedWilayahFilter }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PastelMetricCard(
            value = if (state.summary.totalTarget > 0.0) Formatters.percent(acvPct) else "-",
            caption = "Pencapaian Target",
            containerColor = bento.amberCard,
            watermarkIcon = Icons.Outlined.AccessTime,
            watermarkColor = Color(0xFFD97706),
            onClick = onOpenAnalytics,
            modifier = Modifier
                .weight(1f)
                .height(118.dp)
                .testTag("pastel_card_acv")
        )

        PastelMetricCard(
            value = state.summary.topWilayah.ifBlank { "-" },
            caption = "Wilayah Terbaik",
            containerColor = bento.mintCard,
            watermarkIcon = null,
            watermarkColor = bento.positive,
            badgeColors = listOf(IndigoBright, EmeraldOk),
            onClick = onOpenAnalytics,
            modifier = Modifier
                .weight(1f)
                .height(118.dp)
                .testTag("pastel_card_top_region")
        )

        PastelMetricCard(
            value = "${filteredStores.size} toko",
            caption = "Toko Terpantau",
            containerColor = bento.aquaCard,
            watermarkIcon = Icons.Outlined.Storefront,
            watermarkColor = CyanAccent,
            onClick = onOpenStores,
            modifier = Modifier
                .weight(1f)
                .height(118.dp)
                .testTag("pastel_card_active_stores")
        )
    }
}

@Composable
private fun PastelMetricsRowTwo(
    state: MarsUiState,
    onOpenAnalytics: () -> Unit,
    onOpenStores: () -> Unit,
    onOpenSyncCenter: () -> Unit
) {
    val bento = LocalBentoColors.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PastelMetricCard(
            value = Formatters.spacedNumber(state.summary.totalTransactions.toLong()),
            caption = "Total Transaksi",
            containerColor = bento.lavenderCard,
            watermarkIcon = Icons.Outlined.Groups,
            watermarkColor = VioletAccent,
            onClick = onOpenAnalytics,
            modifier = Modifier
                .weight(1.35f)
                .height(118.dp)
                .testTag("pastel_card_transactions")
        )

        PastelMetricCard(
            value = Formatters.compactRupiah(state.summary.totalSalesIdAmount),
            caption = "Sales ID Personal",
            containerColor = bento.cyanCard,
            watermarkIcon = Icons.Outlined.Assessment,
            watermarkColor = CyanAccent,
            onClick = onOpenAnalytics,
            modifier = Modifier
                .weight(1f)
                .height(118.dp)
                .testTag("pastel_card_sales_id")
        )

        PastelMetricCard(
            value = "${state.pendingQueueCount + state.stores.count { it.priorityLevel > 0 }}",
            caption = "Antrean & Prioritas",
            containerColor = bento.creamCard,
            watermarkIcon = Icons.Outlined.Verified,
            watermarkColor = Color(0xFFB45309),
            onClick = onOpenSyncCenter,
            modifier = Modifier
                .weight(0.9f)
                .height(118.dp)
                .testTag("pastel_card_priority")
        )
    }
}

@Composable
private fun PastelMetricCard(
    value: String,
    caption: String,
    containerColor: Color,
    watermarkIcon: ImageVector?,
    watermarkColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeColors: List<Color> = emptyList()
) {
    Bento3DCard(
        modifier = modifier,
        containerColor = containerColor,
        cornerRadius = 18.dp,
        elevation = 6.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (badgeColors.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            badgeColors.forEach { col ->
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                )
                            }
                        }
                    }
                }
                if (watermarkIcon != null) {
                    Icon(
                        imageVector = watermarkIcon,
                        contentDescription = null,
                        tint = watermarkColor.copy(alpha = 0.65f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EnvelopeSpotlightHeroCard(
    state: MarsUiState,
    onClick: () -> Unit
) {
    val bento = LocalBentoColors.current

    val animatedAlpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(500),
        label = "spotlight_fade"
    )

    Bento3DCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(154.dp)
            .testTag("hero_spotlight_card"),
        containerColor = bento.roseCard,
        cornerRadius = 20.dp,
        elevation = 8.dp,
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            EnvelopeSpotlightCanvas(
                lineColor = RoseAccent.copy(alpha = 0.18f),
                sealColor = RoseAccent.copy(alpha = 0.22f),
                modifier = Modifier.fillMaxSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = Formatters.compactRupiah(state.summary.totalSales),
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = animatedAlpha)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Total Penjualan Area 6 · ${Formatters.spacedNumber(state.summary.totalTraffic.toLong())} Traffic",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )
                }

                Text(
                    text = "*Sinkronisasi real-time Google Apps Script · Offline-First Room Cache",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun EmptyChartHint(
    icon: ImageVector,
    message: String
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(34.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

private fun mapSegmentColor(token: String): Color = when (token) {
    "CORAL" -> CoralAccent
    "AMBER" -> AmberGold
    "EMERALD" -> EmeraldOk
    "INDIGO" -> IndigoBright
    "VIOLET" -> VioletAccent
    else -> CyanAccent
}
