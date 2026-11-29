package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.StoreEntity
import com.example.data.local.SyncState
import com.example.ui.components.Bento3DCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.LocalBentoColors
import com.example.ui.viewmodel.MarsUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreManagementScreen(
    state: MarsUiState,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onWilayahSelect: (String) -> Unit,
    onSaveStore: (
        existingId: String?,
        name: String,
        wilayah: String,
        storeType: String,
        salesActual: Double,
        salesTarget: Double,
        priorityLevel: Int,
        notes: String
    ) -> Unit,
    onDeleteStore: (String) -> Unit
) {
    var editingStore by remember { mutableStateOf<StoreEntity?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf("SALES") } // SALES, ACV, PRIORITY

    val wilayahList = remember(state.stores) {
        state.stores.map { it.wilayah }.distinct().sorted()
    }

    val filteredStores = remember(state.stores, state.searchQuery, state.selectedWilayahFilter, sortMode) {
        state.stores
            .filter { s ->
                (state.selectedWilayahFilter.isBlank() || s.wilayah == state.selectedWilayahFilter) &&
                    (state.searchQuery.isBlank() ||
                        s.name.contains(state.searchQuery, ignoreCase = true) ||
                        s.wilayah.contains(state.searchQuery, ignoreCase = true) ||
                        s.notes.contains(state.searchQuery, ignoreCase = true))
            }
            .let { list ->
                when (sortMode) {
                    "ACV" -> list.sortedBy { it.achievementPct }
                    "PRIORITY" -> list.sortedByDescending { it.priorityLevel }
                    else -> list.sortedByDescending { it.salesActual }
                }
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Manajemen Data & Toko", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (state.effectivelyOnline) "Online · Auto-Sync Aktif" else "Mode Offline · Tersimpan di Room",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("stores_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingStore = null
                    showEditorDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("fab_add_store")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Tambah record toko")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Cari toko, wilayah, atau catatan…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("store_search_input")
            )

            Spacer(Modifier.height(10.dp))

            // Sort + Wilayah filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("SALES" to "Terbesar", "ACV" to "ACV Terendah", "PRIORITY" to "Prioritas").forEach { (k, lbl) ->
                    FilterChip(
                        selected = sortMode == k,
                        onClick = { sortMode = k },
                        label = { Text(lbl) }
                    )
                }
                wilayahList.forEach { w ->
                    FilterChip(
                        selected = state.selectedWilayahFilter == w,
                        onClick = { onWilayahSelect(w) },
                        label = { Text(w) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (filteredStores.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.Storefront,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Belum ada data toko",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tekan tombol + untuk menambah data secara offline-first, atau login untuk sinkronisasi MARS Area 6.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filteredStores, key = { it.id }) { store ->
                        StoreItem3DCard(
                            store = store,
                            onEdit = {
                                editingStore = store
                                showEditorDialog = true
                            },
                            onDelete = { onDeleteStore(store.id) }
                        )
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        StoreEditorDialog(
            initial = editingStore,
            onDismiss = { showEditorDialog = false },
            onSave = { name, wil, type, sl, tg, prio, notes ->
                onSaveStore(editingStore?.id, name, wil, type, sl, tg, prio, notes)
                showEditorDialog = false
            }
        )
    }
}

@Composable
private fun StoreItem3DCard(
    store: StoreEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val bento = LocalBentoColors.current
    val isPending = store.syncStatus != SyncState.SYNCED
    val acv = store.achievementPct
    val acvColor = when {
        store.salesTarget <= 0.0 -> IndigoBright
        acv >= 100.0 -> bento.positive
        acv >= 90.0 -> bento.warning
        else -> bento.negative
    }

    Bento3DCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("store_card_${store.id}"),
        cornerRadius = 18.dp,
        elevation = 6.dp,
        onClick = onEdit
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = store.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (store.priorityLevel > 0) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = CircleShape,
                                color = if (store.priorityLevel == 2) CoralAccent.copy(alpha = 0.16f) else AmberGold.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = if (store.priorityLevel == 2) "Kritis" else "Prioritas",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (store.priorityLevel == 2) CoralAccent else Color(0xFFB45309),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${store.wilayah} · Tipe: ${store.storeType}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Sync status pill
                Surface(
                    shape = CircleShape,
                    color = if (isPending) AmberGold.copy(alpha = 0.2f) else EmeraldOk.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isPending) Icons.Rounded.CloudQueue else Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = if (isPending) Color(0xFFB45309) else EmeraldOk,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isPending) "Antrean" else "Synced",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isPending) Color(0xFFB45309) else EmeraldOk
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = Formatters.compactRupiah(store.salesActual),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Target: ${Formatters.compactRupiah(store.salesTarget)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (store.salesTarget > 0.0) {
                        Text(
                            text = Formatters.percent(acv),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = acvColor
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit toko", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Hapus toko",
                            tint = CoralAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (store.salesTarget > 0.0) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (acv / 100.0).toFloat().coerceIn(0f, 1f) },
                    color = acvColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                )
            }

            if (store.notes.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Catatan: ${store.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StoreEditorDialog(
    initial: StoreEntity?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        wilayah: String,
        storeType: String,
        salesActual: Double,
        salesTarget: Double,
        priorityLevel: Int,
        notes: String
    ) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var wilayah by remember { mutableStateOf(initial?.wilayah ?: "Area 6") }
    var storeType by remember { mutableStateOf(initial?.storeType ?: "Reguler") }
    var salesText by remember { mutableStateOf(initial?.salesActual?.toLong()?.toString() ?: "") }
    var targetText by remember { mutableStateOf(initial?.salesTarget?.toLong()?.toString() ?: "") }
    var priority by remember { mutableIntStateOf(initial?.priorityLevel ?: 0) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "Tambah Record Offline-First" else "Edit Data Toko",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Toko / Item") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = wilayah,
                        onValueChange = { wilayah = it },
                        label = { Text("Wilayah") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = storeType,
                        onValueChange = { storeType = it },
                        label = { Text("Tipe") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = salesText,
                        onValueChange = { salesText = it.filter { c -> c.isDigit() } },
                        label = { Text("Sales (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it.filter { c -> c.isDigit() } },
                        label = { Text("Target (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Prioritas Manajemen", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Normal", 1 to "Prioritas", 2 to "Kritis").forEach { (lvl, lbl) ->
                        FilterChip(
                            selected = priority == lvl,
                            onClick = { priority = lvl },
                            label = { Text(lbl) }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan / Tindak Lanjut") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            name,
                            wilayah,
                            storeType,
                            salesText.toDoubleOrNull() ?: 0.0,
                            targetText.toDoubleOrNull() ?: 0.0,
                            priority,
                            notes
                        )
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("editor_save_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
