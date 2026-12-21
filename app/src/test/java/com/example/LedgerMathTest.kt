package com.example

import com.example.data.Customer
import com.example.data.ENTRY_TYPE_CREDIT
import com.example.data.ENTRY_TYPE_PAYMENT
import com.example.data.EntryItem
import com.example.data.LedgerEntry
import com.example.data.LedgerMath
import com.example.data.PAYMENT_METHOD_CASH
import com.example.util.MoneyFormat
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class LedgerMathTest {

    @Test
    fun verifyPromptScenario_opening500_credit200_receive300_cancelPayment() {
        // Customer with old due ₹500 (50,000 paise)
        val openingDue = 50_000L
        assertEquals(50_000L, LedgerMath.computeDue(openingDue, 0L, 0L))

        // Give ₹200 credit -> due must be ₹700
        val credit = LedgerEntry(
            id = "e1",
            customerId = "c1",
            type = ENTRY_TYPE_CREDIT,
            amount = 20_000L,
            date = Timestamp(Date(1_700_000_000_000L)),
            cancelled = false,
        )
        assertEquals(70_000L, LedgerMath.computeDue(openingDue, 20_000L, 0L))

        // Receive ₹300 payment -> due must be ₹400
        val payment = LedgerEntry(
            id = "e2",
            customerId = "c1",
            type = ENTRY_TYPE_PAYMENT,
            amount = 30_000L,
            method = PAYMENT_METHOD_CASH,
            date = Timestamp(Date(1_700_000_010_000L)),
            cancelled = false,
        )
        assertEquals(40_000L, LedgerMath.computeDue(openingDue, 20_000L, 30_000L))
        val balancesActive = LedgerMath.computeBalanceAfterEntries(openingDue, listOf(credit, payment))
        assertEquals(70_000L, balancesActive["e1"])
        assertEquals(40_000L, balancesActive["e2"])

        // Cancel the payment -> due must be ₹700 and lastPaymentAt becomes null
        val cancelledPayment = payment.copy(cancelled = true)
        assertEquals(70_000L, LedgerMath.computeDue(openingDue, 20_000L, 0L))
        val balancesAfterCancel = LedgerMath.computeBalanceAfterEntries(openingDue, listOf(credit, cancelledPayment))
        assertEquals(70_000L, balancesAfterCancel["e1"])
        assertEquals(70_000L, balancesAfterCancel["e2"])

        val latestPaymentAfterCancel = LedgerMath.computeLatestPaymentTimestamp(
            customerEntries = listOf(credit, payment),
            excludingEntryId = "e2",
        )
        assertNull(latestPaymentAfterCancel)
    }

    @Test
    fun indianCurrencyFormatting_andPaiseParsing() {
        assertEquals("₹0", MoneyFormat.formatRupees(0L))
        assertEquals("₹500", MoneyFormat.formatRupees(50_000L))
        assertEquals("₹1,25,000", MoneyFormat.formatRupees(12_500_000L))
        assertEquals("₹1,25,000.50", MoneyFormat.formatRupees(12_500_050L))
        assertEquals(12_550L, MoneyFormat.parseRupeesToPaise("125.5"))
        assertEquals(50_000L, MoneyFormat.parseRupeesToPaise("500"))
        assertEquals("125.5", MoneyFormat.appendKeypadKey("125.", "5"))
        assertEquals("125.50", MoneyFormat.appendKeypadKey("125.5", "0"))
        assertEquals("125.50", MoneyFormat.appendKeypadKey("125.50", "9"))
    }

    @Test
    fun advancePaymentProducesNegativeDue() {
        val cust = Customer(
            id = "c1",
            name = "Meena",
            openingDue = 0L,
            totalCredit = 20_000L,
            totalPaid = 35_000L,
        )
        assertEquals(-15_000L, cust.duePaise)
        assertEquals(1f, cust.paidBackRatio, 0.001f)
    }

    @Test
    fun whatsAppUrlUsesCountryCode91AndExactTemplate() {
        val url = LedgerMath.buildWhatsAppUrl(
            phone = "9876543210",
            customerName = "Ramesh",
            shopName = "Sri Murugan Store",
            duePaise = 40_000L,
            dateText = "21 Dec 2026",
            upiId = "murugan@upi",
        )
        assertTrue(url.startsWith("https://wa.me/919876543210?text="))
        assertTrue(url.contains("Namaste+Ramesh"))
        assertTrue(url.contains("murugan%40upi"))
    }

    @Test
    fun backupCsvContainsCustomersAndEntries() {
        val customers = listOf(
            Customer(id = "c1", name = "Suresh", phone = "9876500000", openingDue = 50_000L, totalCredit = 20_000L, totalPaid = 30_000L)
        )
        val entries = listOf(
            LedgerEntry(
                id = "e1",
                customerId = "c1",
                type = ENTRY_TYPE_CREDIT,
                amount = 20_000L,
                items = listOf(EntryItem("Rice", "2 kg", 12_000L)),
                date = Timestamp(Date(1_700_000_000_000L)),
            )
        )
        val csv = LedgerMath.buildBackupCsv(customers, entries)
        assertTrue(csv.contains("CUSTOMERS"))
        assertTrue(csv.contains("\"Suresh\""))
        assertTrue(csv.contains("ENTRIES"))
        assertTrue(csv.contains("Rice (2 kg)"))
    }
}
