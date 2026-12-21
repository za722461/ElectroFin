package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.admin.ShopAccountEntity
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

enum class ShopDataCollection(val firestoreName: String, val label: String) {
    CUSTOMERS("customers", "Customers"),
    PRODUCTS("products", "Products"),
    SALES("sales", "Sales"),
    INSTALLMENT_CONTRACTS("installment_contracts", "Installments"),
    INSTALLMENT_PAYMENTS("installment_payments", "EMI Payments"),
    SUPPLIERS("suppliers", "Suppliers"),
    PURCHASES("purchases", "Purchases"),
    SUPPLIER_PAYMENTS("supplier_payments", "Supplier Pay"),
    EXPENSES("expenses", "Expenses"),
    CASHBOOK_ENTRIES("cashbook_entries", "Cashbook"),
    RETURNS_WARRANTY("returns_warranty", "Returns")
}

data class ShopDbRecordItem(
    val uuid: String,
    val title: String,
    val subtitle: String
)

@Composable
fun ResetShopPasswordDialog(
    shop: ShopAccountEntity,
    onDismiss: () -> Unit,
    onConfirm: (newPassword: String, onError: (String) -> Unit) -> Unit
) {
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.LockReset,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Change Password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Set a new password for ${shop.shopName} (${shop.loginEmail}). Old password will stop working on all devices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; errorMsg = null },
                    label = { Text("New Password *") },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_shop_password_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; errorMsg = null },
                    label = { Text("Confirm New Password *") },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_shop_password_confirm_input")
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        newPassword.trim().length < 6 -> errorMsg = "Password must be at least 6 characters."
                        newPassword.trim() != confirmPassword.trim() -> errorMsg = "Passwords do not match."
                        else -> onConfirm(newPassword.trim()) { err -> errorMsg = err }
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("reset_shop_password_save_btn")
            ) {
                Text("Update Password")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ShopDataManagerDialog(
    shop: ShopAccountEntity,
    onDismiss: () -> Unit,
    onLoadCollection: suspend (ShopAccountEntity, ShopDataCollection) -> List<ShopDbRecordItem>,
    onDeleteRecord: suspend (ShopAccountEntity, ShopDataCollection, String) -> Unit,
    onClearCollection: suspend (ShopAccountEntity, ShopDataCollection) -> Int
) {
    val scope = rememberCoroutineScope()
    var selectedCollection by remember { mutableStateOf(ShopDataCollection.CUSTOMERS) }
    var searchQuery by remember { mutableStateOf("") }
    var records by remember { mutableStateOf<List<ShopDbRecordItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<ShopDbRecordItem?>(null) }
    var confirmClearCollection by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(shop.shopId, selectedCollection, refreshTrigger) {
        isLoading = true
        statusMessage = null
        try {
            records = onLoadCollection(shop, selectedCollection)
        } catch (e: Exception) {
            records = emptyList()
            statusMessage = e.localizedMessage ?: "Failed to load records."
        } finally {
            isLoading = false
        }
    }

    val filteredRecords = remember(records, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) records
        else records.filter {
            it.title.lowercase().contains(q) ||
                it.subtitle.lowercase().contains(q) ||
                it.uuid.lowercase().contains(q)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.9f),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Manage DB — ${shop.shopName}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "DB: ${shop.dbName}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("shop_db_close_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close DB manager")
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(ShopDataCollection.entries, key = { it.name }) { col ->
                        FilterChip(
                            selected = selectedCollection == col,
                            onClick = {
                                selectedCollection = col
                                searchQuery = ""
                            },
                            label = { Text(col.label) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("shop_db_tab_${col.firestoreName}")
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search ${selectedCollection.label}...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shop_db_search_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filteredRecords.size} / ${records.size} records",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = { refreshTrigger++ },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Refresh")
                        }
                        if (records.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { confirmClearCollection = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("shop_db_clear_collection_btn")
                            ) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Clear All")
                            }
                        }
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                HorizontalDivider()

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        isLoading -> {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        }
                        filteredRecords.isEmpty() -> {
                            Text(
                                text = "No ${selectedCollection.label.lowercase()} found in this shop DB.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        else -> {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filteredRecords, key = { it.uuid }) { item ->
                                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (item.subtitle.isNotBlank()) {
                                                    Text(
                                                        text = item.subtitle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = { pendingDeleteItem = item },
                                                modifier = Modifier.testTag("shop_db_delete_${item.uuid}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = "Delete ${item.title}",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteItem?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Record?") },
            text = {
                Text("Delete \"${item.title}\" from ${shop.shopName} (${selectedCollection.label})? This deletes it from local SQLite and Cloud Firestore.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteItem = null
                        val target = item
                        scope.launch {
                            isLoading = true
                            statusMessage = null
                            try {
                                onDeleteRecord(shop, selectedCollection, target.uuid)
                                records = records.filterNot { it.uuid == target.uuid }
                                statusMessage = "Deleted \"${target.title}\"."
                            } catch (e: Exception) {
                                statusMessage = e.localizedMessage ?: "Delete failed."
                            } finally {
                                isLoading = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("shop_db_confirm_delete_btn")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteItem = null },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) { Text("Cancel") }
            }
        )
    }

    if (confirmClearCollection) {
        AlertDialog(
            onDismissRequest = { confirmClearCollection = false },
            icon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Clear All ${selectedCollection.label}?") },
            text = {
                Text("Delete ALL ${records.size} ${selectedCollection.label.lowercase()} from ${shop.shopName}? This clears both local SQLite and Cloud Firestore.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearCollection = false
                        val col = selectedCollection
                        scope.launch {
                            isLoading = true
                            statusMessage = null
                            try {
                                val removed = onClearCollection(shop, col)
                                records = emptyList()
                                statusMessage = "Cleared $removed record(s) from ${col.label}."
                            } catch (e: Exception) {
                                statusMessage = e.localizedMessage ?: "Clear failed."
                            } finally {
                                isLoading = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("shop_db_confirm_clear_btn")
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmClearCollection = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) { Text("Cancel") }
            }
        )
    }
}
