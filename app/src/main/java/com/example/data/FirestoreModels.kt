package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val ENTRY_TYPE_CREDIT = "credit"
const val ENTRY_TYPE_PAYMENT = "payment"
const val PAYMENT_METHOD_CASH = "cash"
const val PAYMENT_METHOD_UPI = "upi"
const val DEFAULT_SHOP_NAME = "Shree Manjunath Provision Store"
const val DEFAULT_OWNER_NAME = "Yathesh Kumar BH"

@Keep
@IgnoreExtraProperties
data class ShopProfile(
    @DocumentId val id: String = "",
    val shopName: String = DEFAULT_SHOP_NAME,
    val upiId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class EntryItem(
    val name: String = "",
    val quantity: String = "",
    val price: Long = 0L,
)

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val name: String = "",
    val phone: String = "",
    val place: String = "",
    val creditLimit: Long = 0L,
    val openingDue: Long = 0L,
    val totalCredit: Long = 0L,
    val totalPaid: Long = 0L,
    val lastPaymentAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    val archived: Boolean = false,
) {
    /** Positive = money owed by customer. Zero = settled. Negative = advance paid. */
    val duePaise: Long
        get() = LedgerMath.computeDue(openingDue, totalCredit, totalPaid)

    /** Total taken from shop = old notebook due + active credit entries. */
    val totalTakenPaise: Long
        get() = openingDue + totalCredit

    /** Ratio of paid back vs total taken (0f..1f). */
    val paidBackRatio: Float
        get() {
            val taken = totalTakenPaise
            if (taken <= 0L) return if (totalPaid > 0L) 1f else 0f
            return (totalPaid.toDouble() / taken.toDouble()).coerceIn(0.0, 1.0).toFloat()
        }

    fun hasNoPaymentIn30Days(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (duePaise <= 0L) return false
        val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
        val referenceMs = lastPaymentAt?.toDate()?.time
            ?: createdAt?.toDate()?.time
            ?: return false
        return (nowMillis - referenceMs) >= thirtyDaysMs
    }
}

@Keep
@IgnoreExtraProperties
data class LedgerEntry(
    @DocumentId val id: String = "",
    val customerId: String = "",
    val type: String = ENTRY_TYPE_CREDIT,
    val amount: Long = 0L,
    val items: List<EntryItem> = emptyList(),
    val method: String = "",
    val note: String = "",
    val date: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    val cancelled: Boolean = false,
) {
    val isCredit: Boolean
        get() = type == ENTRY_TYPE_CREDIT

    val isPayment: Boolean
        get() = type == ENTRY_TYPE_PAYMENT

    val effectiveTimeMillis: Long
        get() = date?.toDate()?.time ?: createdAt?.toDate()?.time ?: 0L
}

data class LedgerSnapshot<T>(
    val items: List<T> = emptyList(),
    val hasPendingWrites: Boolean = false,
    val pendingIds: Set<String> = emptySet(),
)

data class TodayTotals(
    val creditPaise: Long = 0L,
    val receivedPaise: Long = 0L,
)

data class MonthlySummary(
    val label: String,
    val year: Int,
    val monthZeroBased: Int,
    val creditPaise: Long,
    val receivedPaise: Long,
)

data class RecentItemSuggestion(
    val name: String,
    val defaultQuantity: String,
    val lastPricePaise: Long,
)
