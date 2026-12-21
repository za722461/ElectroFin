package com.example.data.preferences

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BusinessDaySession(
    val dateKey: String,
    val openingCash: Double,
    val openedAt: Long,
    val isClosed: Boolean = false,
    val closingCash: Double = 0.0,
    val expectedCash: Double = 0.0,
    val cashSales: Double = 0.0,
    val installmentDownCash: Double = 0.0,
    val installmentPaymentsCash: Double = 0.0,
    val expensesCash: Double = 0.0,
    val supplierPaidCash: Double = 0.0,
    val totalSales: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val digitalReceived: Double = 0.0,
    val closedAt: Long = 0L
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("dateKey", dateKey)
        put("openingCash", openingCash)
        put("openedAt", openedAt)
        put("isClosed", isClosed)
        put("closingCash", closingCash)
        put("expectedCash", expectedCash)
        put("cashSales", cashSales)
        put("installmentDownCash", installmentDownCash)
        put("installmentPaymentsCash", installmentPaymentsCash)
        put("expensesCash", expensesCash)
        put("supplierPaidCash", supplierPaidCash)
        put("totalSales", totalSales)
        put("totalExpenses", totalExpenses)
        put("digitalReceived", digitalReceived)
        put("closedAt", closedAt)
    }

    companion object {
        fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        }

        fun formatDisplayDate(dateKey: String): String {
            return runCatching {
                val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
                if (parsed != null) SimpleDateFormat("dd MMM yyyy", Locale.US).format(parsed) else dateKey
            }.getOrDefault(dateKey)
        }

        fun fromJsonString(raw: String?): BusinessDaySession? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                fromJsonObject(JSONObject(raw))
            }.getOrNull()
        }

        fun fromJsonObject(obj: JSONObject): BusinessDaySession {
            return BusinessDaySession(
                dateKey = obj.optString("dateKey", todayDateKey()),
                openingCash = obj.optDouble("openingCash", 0.0),
                openedAt = obj.optLong("openedAt", 0L),
                isClosed = obj.optBoolean("isClosed", false),
                closingCash = obj.optDouble("closingCash", 0.0),
                expectedCash = obj.optDouble("expectedCash", 0.0),
                cashSales = obj.optDouble("cashSales", 0.0),
                installmentDownCash = obj.optDouble("installmentDownCash", 0.0),
                installmentPaymentsCash = obj.optDouble("installmentPaymentsCash", 0.0),
                expensesCash = obj.optDouble("expensesCash", 0.0),
                supplierPaidCash = obj.optDouble("supplierPaidCash", 0.0),
                totalSales = obj.optDouble("totalSales", 0.0),
                totalExpenses = obj.optDouble("totalExpenses", 0.0),
                digitalReceived = obj.optDouble("digitalReceived", 0.0),
                closedAt = obj.optLong("closedAt", 0L)
            )
        }

        fun historyFromJsonString(raw: String?): List<BusinessDaySession> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        add(fromJsonObject(arr.getJSONObject(i)))
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun historyToJsonString(list: List<BusinessDaySession>): String {
            val arr = JSONArray()
            list.take(365).forEach { arr.put(it.toJson()) }
            return arr.toString()
        }
    }
}
