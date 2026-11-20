package com.example.hardware

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.local.InstallmentContractEntity
import com.example.data.local.InstallmentPaymentEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.data.preferences.BusinessSettings
import com.example.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

data class PairedPrinterDevice(
    val name: String,
    val address: String
)

object ThermalPrinterManager {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B343F")

    fun hasBluetoothPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedPrinters(context: Context): List<PairedPrinterDevice> {
        if (!hasBluetoothPermission(context)) return emptyList()
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return emptyList()
        val adapter: BluetoothAdapter = manager.adapter ?: return emptyList()
        return adapter.bondedDevices.orEmpty().map { device: BluetoothDevice ->
            PairedPrinterDevice(
                name = device.name ?: "Bluetooth Printer",
                address = device.address
            )
        }
    }

    fun formatCashReceiptText(
        settings: BusinessSettings,
        sale: SaleEntity,
        items: List<SaleItemEntity>
    ): String {
        val cols = if (settings.printerPaperWidthMm >= 80) 48 else 32
        val divider = "-".repeat(cols)
        val sb = StringBuilder()
        sb.appendLine(center(settings.businessName, cols))
        sb.appendLine(center(settings.businessPhone, cols))
        sb.appendLine(center(settings.businessAddress, cols))
        sb.appendLine(divider)
        sb.appendLine("INV: ${sale.invoiceNumber}")
        sb.appendLine("DATE: ${FormatUtils.formatDateTime(sale.saleDate)}")
        sb.appendLine("CUST: ${sale.customerName}")
        if (sale.customerPhone.isNotBlank()) sb.appendLine("PH: ${sale.customerPhone}")
        sb.appendLine(divider)
        items.forEach { item ->
            sb.appendLine(item.productName.take(cols))
            if (item.modelOrImei.isNotBlank()) sb.appendLine(" SN/IMEI: ${item.modelOrImei.take(cols - 10)}")
            val left = "${item.quantity} x ${FormatUtils.formatCurrency(item.unitPrice, settings.currencySymbol)}"
            val right = FormatUtils.formatCurrency(item.lineTotal, settings.currencySymbol)
            sb.appendLine(padColumns(left, right, cols))
        }
        sb.appendLine(divider)
        sb.appendLine(padColumns("Subtotal:", FormatUtils.formatCurrency(sale.subtotal, settings.currencySymbol), cols))
        if (sale.discountAmount > 0) {
            sb.appendLine(padColumns("Discount:", FormatUtils.formatCurrency(sale.discountAmount, settings.currencySymbol), cols))
        }
        sb.appendLine(padColumns("TOTAL:", FormatUtils.formatCurrency(sale.grandTotal, settings.currencySymbol), cols))
        sb.appendLine(padColumns("Paid (${sale.paymentMethod.label}):", FormatUtils.formatCurrency(sale.paidAmount, settings.currencySymbol), cols))
        sb.appendLine(padColumns("Balance:", FormatUtils.formatCurrency(sale.remainingAmount, settings.currencySymbol), cols))
        sb.appendLine(divider)
        sb.appendLine(center("Cashier: ${sale.cashierName}", cols))
        sb.appendLine(center("Thank You! Visit Again", cols))
        sb.appendLine("\n\n")
        return sb.toString()
    }

    fun formatInstallmentReceiptText(
        settings: BusinessSettings,
        contract: InstallmentContractEntity,
        payment: InstallmentPaymentEntity
    ): String {
        val cols = if (settings.printerPaperWidthMm >= 80) 48 else 32
        val divider = "-".repeat(cols)
        val remainingAfter = (contract.remainingAmount - contract.totalPaidTowardInstallments).coerceAtLeast(0.0)
        return buildString {
            appendLine(center(settings.businessName, cols))
            appendLine(center("INSTALLMENT RECEIPT", cols))
            appendLine(divider)
            appendLine("RCP: ${payment.receiptNumber}")
            appendLine("CONTRACT: ${contract.invoiceNumber}")
            appendLine("DATE: ${FormatUtils.formatDateTime(payment.paymentDate)}")
            appendLine("CUST: ${contract.customerName}")
            appendLine("ITEM: ${contract.productName.take(cols - 6)}")
            appendLine(divider)
            appendLine(padColumns("Installment:", FormatUtils.formatCurrency(payment.amountPaid, settings.currencySymbol), cols))
            if (payment.lateFeePaid > 0) {
                appendLine(padColumns("Late Fee:", FormatUtils.formatCurrency(payment.lateFeePaid, settings.currencySymbol), cols))
            }
            appendLine(padColumns("Remaining:", FormatUtils.formatCurrency(remainingAfter, settings.currencySymbol), cols))
            appendLine(divider)
            appendLine(center("Collector: ${payment.collectedBy}", cols))
            appendLine("\n\n")
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun printEscPosText(
        context: Context,
        macAddress: String,
        receiptText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(hasBluetoothPermission(context)) { "Bluetooth Connect permission required." }
            require(macAddress.isNotBlank()) { "No thermal printer selected in Settings." }
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                ?: error("Bluetooth unavailable on this device.")
            val adapter = manager.adapter ?: error("Bluetooth adapter not found.")
            val device = adapter.getRemoteDevice(macAddress)
            adapter.cancelDiscovery()
            device.createRfcommSocketToServiceRecord(SPP_UUID).use { socket ->
                socket.connect()
                val out = socket.outputStream
                // ESC @ initialize + text + partial feed/cut
                out.write(byteArrayOf(0x1B, 0x40))
                out.write(receiptText.toByteArray(Charsets.UTF_8))
                out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
                out.flush()
            }
        }
    }

    private fun center(text: String, cols: Int): String {
        val trimmed = text.take(cols)
        val pad = ((cols - trimmed.length) / 2).coerceAtLeast(0)
        return " ".repeat(pad) + trimmed
    }

    private fun padColumns(left: String, right: String, cols: Int): String {
        val space = (cols - left.length - right.length).coerceAtLeast(1)
        return left + " ".repeat(space) + right
    }
}
