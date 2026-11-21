package com.example.ui.dialogs

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.InstallmentContractEntity
import com.example.data.local.InstallmentPaymentEntity
import com.example.data.local.InstallmentScheduleEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.data.preferences.BusinessSettings
import com.example.export.PdfAndCsvExporter
import com.example.hardware.ThermalPrinterManager
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.MonoFontFamily
import com.example.util.FormatUtils
import kotlinx.coroutines.launch

@Composable
fun CashReceiptDialog(
    settings: BusinessSettings,
    sale: SaleEntity,
    items: List<SaleItemEntity>,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showThermalPreview by remember { mutableStateOf(false) }
    val thermalText = remember(sale, items, settings) {
        ThermalPrinterManager.formatCashReceiptText(settings, sale, items)
    }

    val btPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                ThermalPrinterManager.printEscPosText(context, settings.printerMacAddress, thermalText)
                    .onSuccess { onNotify("Sent receipt to ${settings.printerName}") }
                    .onFailure { onNotify(it.message ?: "Thermal print failed") }
            }
        } else {
            onNotify("Bluetooth permission denied. Use PDF Print instead.")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(s.cashSaleReceipt, style = MaterialTheme.typography.titleLarge)
                Text(sale.invoiceNumber, style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily))
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(settings.businessName, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showThermalPreview = !showThermalPreview }) {
                        Text(if (showThermalPreview) s.standardView else "${settings.printerPaperWidthMm}mm")
                    }
                }
                if (showThermalPreview) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = thermalText,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)
                        )
                    }
                } else {
                    Text("${sale.customerName} (${sale.customerPhone.ifBlank { s.walkIn }})", style = MaterialTheme.typography.bodyMedium)
                    Text(FormatUtils.formatDateTime(sale.saleDate), style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    items.forEach { item ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("${item.productName} x${item.quantity}", fontWeight = FontWeight.Medium)
                                if (item.modelOrImei.isNotBlank()) {
                                    Text("IMEI/Model: ${item.modelOrImei}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Text(
                                FormatUtils.formatCurrency(item.lineTotal, settings.currencySymbol),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily)
                            )
                        }
                    }
                    HorizontalDivider()
                    ReceiptLine(s.subtotal, FormatUtils.formatCurrency(sale.subtotal, settings.currencySymbol))
                    ReceiptLine(s.discount, FormatUtils.formatCurrency(sale.discountAmount, settings.currencySymbol))
                    ReceiptLine(s.grandTotal, FormatUtils.formatCurrency(sale.grandTotal, settings.currencySymbol), bold = true)
                    ReceiptLine(s.paymentMethodLabel(sale.paymentMethod), FormatUtils.formatCurrency(sale.paidAmount, settings.currencySymbol))
                    ReceiptLine(s.remainingBalance, FormatUtils.formatCurrency(sale.remainingAmount, settings.currencySymbol))
                }
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !ThermalPrinterManager.hasBluetoothPermission(context)) {
                                btPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            } else {
                                scope.launch {
                                    ThermalPrinterManager.printEscPosText(context, settings.printerMacAddress, thermalText)
                                        .onSuccess { onNotify("Sent to ${settings.printerName}") }
                                        .onFailure { onNotify(it.message ?: "Configure Bluetooth printer in Settings") }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${settings.printerPaperWidthMm}mm")
                    }
                    FilledTonalButton(
                        onClick = {
                            val pdf = PdfAndCsvExporter.generateCashReceiptPdf(context, settings, sale, items)
                            PdfAndCsvExporter.printPdf(context, pdf, "Receipt_${sale.invoiceNumber}")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.printPdf)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val pdf = PdfAndCsvExporter.generateCashReceiptPdf(context, settings, sale, items)
                            PdfAndCsvExporter.shareFile(context, pdf, "application/pdf", preferWhatsApp = true)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.whatsAppPdf)
                    }
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text(s.done)
                    }
                }
            }
        }
    )
}

@Composable
fun InstallmentAgreementDialog(
    settings: BusinessSettings,
    contract: InstallmentContractEntity,
    schedules: List<InstallmentScheduleEntity>,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(s.installmentAgreement, style = MaterialTheme.typography.titleLarge)
                Text(contract.invoiceNumber, style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily))
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(settings.businessName, fontWeight = FontWeight.Bold)
                Text("Buyer: ${contract.customerName} (S/O ${contract.customerFatherName.ifBlank { "-" }})", style = MaterialTheme.typography.bodyMedium)
                Text("CNIC: ${contract.customerCnic.ifBlank { "-" }} • Mobile: ${contract.customerPhone}", style = MaterialTheme.typography.bodySmall)
                if (contract.guarantorName.isNotBlank() || contract.guarantorPhone.isNotBlank()) {
                    Text(
                        "Guarantor: ${contract.guarantorName.ifBlank { "-" }} (${contract.guarantorPhone.ifBlank { "-" }})",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                HorizontalDivider()
                Text("Product: ${contract.productBrand} ${contract.productName} (${contract.productModel})", fontWeight = FontWeight.SemiBold)
                Text("Serial/IMEI: ${contract.productSerialOrImei.ifBlank { "N/A" }}", style = MaterialTheme.typography.bodySmall)
                ReceiptLine(s.installmentWord, FormatUtils.formatCurrency(contract.installmentSalePrice, settings.currencySymbol))
                ReceiptLine(s.downPlusAdvance, FormatUtils.formatCurrency(contract.downPayment + contract.advancePayment, settings.currencySymbol))
                ReceiptLine(s.remainingFinanced, FormatUtils.formatCurrency(contract.remainingAmount, settings.currencySymbol), bold = true)
                ReceiptLine(s.plan, "${contract.numberOfInstallments} x ${FormatUtils.formatCurrency(contract.installmentAmount, settings.currencySymbol)} (${s.frequencyLabel(contract.frequency)})")
                HorizontalDivider()
                Text("${s.schedule} (${schedules.size})", fontWeight = FontWeight.SemiBold)
                schedules.take(6).forEach { item ->
                    ReceiptLine("#${item.installmentNumber} • ${FormatUtils.formatDate(item.dueDate)}", FormatUtils.formatCurrency(item.dueAmount, settings.currencySymbol))
                }
                if (schedules.size > 6) {
                    Text("... +${schedules.size - 6}", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = {
                            val pdf = PdfAndCsvExporter.generateInstallmentAgreementPdf(context, settings, contract, schedules)
                            PdfAndCsvExporter.printPdf(context, pdf, "Agreement_${contract.invoiceNumber}")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.printPdf)
                    }
                    Button(
                        onClick = {
                            val pdf = PdfAndCsvExporter.generateInstallmentAgreementPdf(context, settings, contract, schedules)
                            PdfAndCsvExporter.shareFile(context, pdf, "application/pdf", preferWhatsApp = true)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.whatsAppPdf)
                    }
                }
                OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(s.close)
                }
            }
        }
    )
}

@Composable
fun InstallmentPaymentReceiptDialog(
    settings: BusinessSettings,
    contract: InstallmentContractEntity,
    payment: InstallmentPaymentEntity,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val thermalText = remember(contract, payment, settings) {
        ThermalPrinterManager.formatInstallmentReceiptText(settings, contract, payment)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${payment.receiptNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(contract.customerName, fontWeight = FontWeight.SemiBold)
                Text(contract.invoiceNumber, style = MaterialTheme.typography.bodySmall)
                ReceiptLine(s.amountPaid, FormatUtils.formatCurrency(payment.amountPaid, settings.currencySymbol), bold = true)
                ReceiptLine(s.lateFeePaid, FormatUtils.formatCurrency(payment.lateFeePaid, settings.currencySymbol))
                ReceiptLine(s.remainingBalance, FormatUtils.formatCurrency(contract.currentOutstanding, settings.currencySymbol), bold = true)
                ReceiptLine(s.method, s.paymentMethodLabel(payment.paymentMethod))
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                ThermalPrinterManager.printEscPosText(context, settings.printerMacAddress, thermalText)
                                    .onSuccess { onNotify("Sent to ${settings.printerName}") }
                                    .onFailure { onNotify(it.message ?: "Printer not connected") }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.thermalPrint)
                    }
                    Button(
                        onClick = {
                            val pdf = PdfAndCsvExporter.generateInstallmentPaymentReceiptPdf(context, settings, contract, payment)
                            PdfAndCsvExporter.shareFile(context, pdf, "application/pdf", preferWhatsApp = true)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.whatsAppPdf)
                    }
                }
                OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(s.done)
                }
            }
        }
    )
}

@Composable
private fun ReceiptLine(label: String, value: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            value,
            style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
                .copy(fontFamily = MonoFontFamily),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
    }
}
