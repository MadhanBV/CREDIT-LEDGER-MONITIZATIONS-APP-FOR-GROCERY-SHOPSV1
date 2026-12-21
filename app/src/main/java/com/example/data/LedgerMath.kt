package com.example.data

import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import com.google.firebase.Timestamp
import java.net.URLEncoder
import java.util.Calendar
import java.util.Date

object LedgerMath {
    /**
     * Exact formula from spec:
     * Due = openingDue + totalCredit - totalPaid.
     * Negative values represent an advance paid by the customer.
     */
    fun computeDue(openingDue: Long, totalCredit: Long, totalPaid: Long): Long =
        openingDue + totalCredit - totalPaid

    /**
     * Compute running balance after each entry for a single customer.
     * Entries are processed oldest-first; cancelled entries do not change the balance
     * and carry the balance unchanged.
     */
    fun computeBalanceAfterEntries(
        openingDue: Long,
        entries: List<LedgerEntry>,
    ): Map<String, Long> {
        val chronological = entries.sortedWith(
            compareBy<LedgerEntry>({ it.effectiveTimeMillis }, { it.createdAt?.toDate()?.time ?: 0L }, { it.id })
        )
        var running = openingDue
        val map = LinkedHashMap<String, Long>(chronological.size)
        for (entry in chronological) {
            if (!entry.cancelled) {
                running += if (entry.type == ENTRY_TYPE_CREDIT) entry.amount else -entry.amount
            }
            map[entry.id] = running
        }
        return map
    }

    /**
     * Recompute the latest active payment Timestamp for a customer,
     * optionally excluding a payment being cancelled and optionally including a new payment.
     */
    fun computeLatestPaymentTimestamp(
        customerEntries: List<LedgerEntry>,
        excludingEntryId: String? = null,
        replacementPaymentDate: Timestamp? = null,
    ): Timestamp? {
        var latest: Timestamp? = replacementPaymentDate
        for (entry in customerEntries) {
            if (entry.cancelled) continue
            if (entry.id == excludingEntryId) continue
            if (entry.type != ENTRY_TYPE_PAYMENT) continue
            val ts = entry.date ?: entry.createdAt ?: continue
            if (latest == null || ts.toDate().time > latest.toDate().time) {
                latest = ts
            }
        }
        return latest
    }

    /** Total credit given and payments received today (excluding cancelled entries). */
    fun computeTodayTotals(
        entries: List<LedgerEntry>,
        nowMillis: Long = System.currentTimeMillis(),
    ): TodayTotals {
        val start = DateFormatUtil.startOfDayMillis(nowMillis)
        val end = DateFormatUtil.endOfDayMillis(nowMillis)
        var credit = 0L
        var received = 0L
        for (entry in entries) {
            if (entry.cancelled) continue
            val ts = entry.effectiveTimeMillis
            if (ts in start..end) {
                if (entry.type == ENTRY_TYPE_CREDIT) credit += entry.amount
                else if (entry.type == ENTRY_TYPE_PAYMENT) received += entry.amount
            }
        }
        return TodayTotals(creditPaise = credit, receivedPaise = received)
    }

    /** Last 6 calendar months summary (oldest to newest), excluding cancelled entries. */
    fun computeLast6MonthsSummary(
        entries: List<LedgerEntry>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<MonthlySummary> {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, -5)
        }
        val buckets = ArrayList<MonthlySummary>(6)
        val keyToIndex = HashMap<Pair<Int, Int>, Int>(6)
        val credits = LongArray(6)
        val received = LongArray(6)
        val years = IntArray(6)
        val months = IntArray(6)
        for (i in 0 until 6) {
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH)
            years[i] = y
            months[i] = m
            keyToIndex[y to m] = i
            cal.add(Calendar.MONTH, 1)
        }
        val entryCal = Calendar.getInstance()
        for (entry in entries) {
            if (entry.cancelled) continue
            val ms = entry.effectiveTimeMillis
            if (ms <= 0L) continue
            entryCal.timeInMillis = ms
            val idx = keyToIndex[entryCal.get(Calendar.YEAR) to entryCal.get(Calendar.MONTH)] ?: continue
            if (entry.type == ENTRY_TYPE_CREDIT) credits[idx] += entry.amount
            else if (entry.type == ENTRY_TYPE_PAYMENT) received[idx] += entry.amount
        }
        for (i in 0 until 6) {
            buckets.add(
                MonthlySummary(
                    label = DateFormatUtil.formatMonthShort(years[i], months[i]),
                    year = years[i],
                    monthZeroBased = months[i],
                    creditPaise = credits[i],
                    receivedPaise = received[i],
                )
            )
        }
        return buckets
    }

    /** Extract most recently used grocery items as one-tap suggestion chips. */
    fun recentItemSuggestions(entries: List<LedgerEntry>, limit: Int = 8): List<RecentItemSuggestion> {
        val sorted = entries
            .filter { !it.cancelled && it.type == ENTRY_TYPE_CREDIT && it.items.isNotEmpty() }
            .sortedByDescending { it.effectiveTimeMillis }
        val seen = LinkedHashMap<String, RecentItemSuggestion>()
        for (entry in sorted) {
            for (item in entry.items) {
                val cleanName = item.name.trim()
                if (cleanName.isEmpty()) continue
                val key = cleanName.lowercase()
                if (!seen.containsKey(key)) {
                    seen[key] = RecentItemSuggestion(
                        name = cleanName,
                        defaultQuantity = item.quantity.trim(),
                        lastPricePaise = item.price,
                    )
                    if (seen.size >= limit) return seen.values.toList()
                }
            }
        }
        return seen.values.toList()
    }

    /** Normalize Indian phone number and build exact wa.me reminder URL. */
    fun buildWhatsAppUrl(
        phone: String,
        customerName: String,
        shopName: String,
        duePaise: Long,
        dateText: String,
        upiId: String,
    ): String {
        val digits = phone.filter { it.isDigit() }
        val normalized = when {
            digits.length == 10 -> "91$digits"
            digits.startsWith("91") && digits.length == 12 -> digits
            digits.startsWith("0") && digits.length == 11 -> "91${digits.drop(1)}"
            else -> digits
        }
        val formattedDue = MoneyFormat.formatRupees(duePaise.coerceAtLeast(0L), includeSymbol = false)
        val upiText = upiId.trim().ifEmpty { "-" }
        val message = "Namaste $customerName, your due at $shopName is ₹$formattedDue as of $dateText. UPI: $upiText. Thank you."
        val encoded = URLEncoder.encode(message, "UTF-8")
        return if (normalized.isNotEmpty()) {
            "https://wa.me/$normalized?text=$encoded"
        } else {
            "https://wa.me/?text=$encoded"
        }
    }

    /** Export customers and ledger entries as a single UTF-8 CSV backup file. */
    fun buildBackupCsv(customers: List<Customer>, entries: List<LedgerEntry>): String {
        val sb = StringBuilder()
        val customerById = customers.associateBy { it.id }

        sb.appendLine("CUSTOMERS")
        sb.appendLine("Name,Phone,Place,Opening Due (Rs),Total Credit (Rs),Total Paid (Rs),Current Due (Rs),Credit Limit (Rs),Hidden")
        for (c in customers.sortedByDescending { it.duePaise }) {
            sb.appendLine(
                listOf(
                    csvCell(c.name),
                    csvCell(c.phone),
                    csvCell(c.place),
                    MoneyFormat.paiseToInputString(c.openingDue).ifEmpty { "0" },
                    MoneyFormat.paiseToInputString(c.totalCredit).ifEmpty { "0" },
                    MoneyFormat.paiseToInputString(c.totalPaid).ifEmpty { "0" },
                    signedPaiseToCsv(c.duePaise),
                    MoneyFormat.paiseToInputString(c.creditLimit).ifEmpty { "0" },
                    if (c.archived) "Yes" else "No",
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("ENTRIES")
        sb.appendLine("Date,Customer,Type,Amount (Rs),Method,Items,Note,Status")
        for (e in entries.sortedByDescending { it.effectiveTimeMillis }) {
            val custName = customerById[e.customerId]?.name ?: e.customerId
            val itemsSummary = e.items.joinToString("; ") { item ->
                val qty = item.quantity.trim()
                val price = MoneyFormat.paiseToInputString(item.price).ifEmpty { "0" }
                if (qty.isNotEmpty()) "${item.name} ($qty) Rs $price" else "${item.name} Rs $price"
            }
            val dateText = DateFormatUtil.formatIsoDate(
                e.effectiveTimeMillis.takeIf { it > 0L } ?: Date().time
            )
            sb.appendLine(
                listOf(
                    csvCell(dateText),
                    csvCell(custName),
                    csvCell(if (e.isCredit) "Credit" else "Payment"),
                    MoneyFormat.paiseToInputString(e.amount).ifEmpty { "0" },
                    csvCell(e.method.uppercase()),
                    csvCell(itemsSummary),
                    csvCell(e.note),
                    csvCell(if (e.cancelled) "Cancelled" else "Active"),
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun signedPaiseToCsv(paise: Long): String {
        if (paise == 0L) return "0"
        val prefix = if (paise < 0L) "-" else ""
        return prefix + MoneyFormat.paiseToInputString(paise).ifEmpty { "0" }
    }

    private fun csvCell(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
