package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.util.MoneyFormat
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.util.Date

class ShopKhataRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        createConfiguredFirestore(context.applicationContext)
    )

    private val _syncErrors = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val syncErrors: SharedFlow<String> = _syncErrors.asSharedFlow()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun customersCol(uid: String) = userDoc(uid).collection("customers")
    private fun entriesCol(uid: String) = userDoc(uid).collection("entries")

    fun observeShopProfile(userId: String): Flow<ShopProfile> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObject(
                        ShopProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ) ?: ShopProfile(id = userId, shopName = DEFAULT_SHOP_NAME, upiId = "")
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCustomers(userId: String): Flow<LedgerSnapshot<Customer>> = flow {
        val path = "users/$userId/customers"
        emitAll(
            customersCol(userId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val pendingIds = HashSet<String>()
                    val customers = snapshot.documents.mapNotNull { doc ->
                        if (doc.metadata.hasPendingWrites()) {
                            pendingIds.add(doc.id)
                        }
                        doc.toObject(
                            Customer::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }
                    LedgerSnapshot(
                        items = customers,
                        hasPendingWrites = snapshot.metadata.hasPendingWrites() || pendingIds.isNotEmpty(),
                        pendingIds = pendingIds,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeEntries(userId: String): Flow<LedgerSnapshot<LedgerEntry>> = flow {
        val path = "users/$userId/entries"
        emitAll(
            entriesCol(userId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val pendingIds = HashSet<String>()
                    val entries = snapshot.documents.mapNotNull { doc ->
                        if (doc.metadata.hasPendingWrites()) {
                            pendingIds.add(doc.id)
                        }
                        doc.toObject(
                            LedgerEntry::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }
                    LedgerSnapshot(
                        items = entries,
                        hasPendingWrites = snapshot.metadata.hasPendingWrites() || pendingIds.isNotEmpty(),
                        pendingIds = pendingIds,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Save shop settings immediately to local persistent cache.
     * Does not wait for server acknowledgement so it works smoothly offline.
     */
    fun saveShopSettings(
        shopName: String,
        upiId: String,
        profileExists: Boolean,
    ): Result<Unit> {
        val cleanName = shopName.trim()
        val cleanUpi = upiId.trim()
        if (cleanName.isEmpty() || cleanName.length > 80) {
            return Result.failure(IllegalArgumentException("Enter a shop name (1 to 80 characters)."))
        }
        if (cleanUpi.length > 100) {
            return Result.failure(IllegalArgumentException("UPI ID is too long."))
        }
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            val task = if (profileExists) {
                ref.update(
                    mapOf(
                        "shopName" to cleanName,
                        "upiId" to cleanUpi,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                ref.set(
                    mapOf(
                        "shopName" to cleanName,
                        "upiId" to cleanUpi,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            task.addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.WRITE, ref.path)
                _syncErrors.tryEmit("Could not save shop settings: ${e.localizedMessage ?: "error"}")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    /**
     * Add a customer immediately to persistent local cache. Returns the generated customer ID.
     */
    fun addCustomer(
        name: String,
        phone: String,
        place: String,
        openingDuePaise: Long,
        creditLimitPaise: Long,
    ): Result<String> {
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        val cleanPlace = place.trim()
        if (cleanName.isEmpty() || cleanName.length > 100) {
            return Result.failure(IllegalArgumentException("Enter a customer name."))
        }
        if (cleanPhone.length > 20) {
            return Result.failure(IllegalArgumentException("Phone number is too long."))
        }
        if (cleanPlace.length > 80) {
            return Result.failure(IllegalArgumentException("Place name is too long."))
        }
        if (openingDuePaise < 0L || openingDuePaise > MoneyFormat.MAX_AMOUNT_PAISE) {
            return Result.failure(IllegalArgumentException("Old due amount is out of range."))
        }
        if (creditLimitPaise < 0L || creditLimitPaise > MoneyFormat.MAX_AMOUNT_PAISE) {
            return Result.failure(IllegalArgumentException("Credit limit is out of range."))
        }
        return try {
            val uid = requireUserId()
            val ref = customersCol(uid).document()
            val payload = mapOf(
                "name" to cleanName,
                "phone" to cleanPhone,
                "place" to cleanPlace,
                "creditLimit" to creditLimitPaise,
                "openingDue" to openingDuePaise,
                "totalCredit" to 0L,
                "totalPaid" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "archived" to false,
            )
            ref.set(payload).addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.CREATE, ref.path)
                _syncErrors.tryEmit("Could not save customer: ${e.localizedMessage ?: "error"}")
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}/customers")
            Result.failure(e)
        }
    }

    fun updateCustomer(
        customerId: String,
        name: String,
        phone: String,
        place: String,
        openingDuePaise: Long,
        creditLimitPaise: Long,
    ): Result<Unit> {
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        val cleanPlace = place.trim()
        if (customerId.isBlank()) return Result.failure(IllegalArgumentException("Invalid customer."))
        if (cleanName.isEmpty() || cleanName.length > 100) {
            return Result.failure(IllegalArgumentException("Enter a customer name."))
        }
        if (cleanPhone.length > 20) {
            return Result.failure(IllegalArgumentException("Phone number is too long."))
        }
        if (cleanPlace.length > 80) {
            return Result.failure(IllegalArgumentException("Place name is too long."))
        }
        if (openingDuePaise < 0L || openingDuePaise > MoneyFormat.MAX_AMOUNT_PAISE) {
            return Result.failure(IllegalArgumentException("Old due amount is out of range."))
        }
        if (creditLimitPaise < 0L || creditLimitPaise > MoneyFormat.MAX_AMOUNT_PAISE) {
            return Result.failure(IllegalArgumentException("Credit limit is out of range."))
        }
        return try {
            val uid = requireUserId()
            val ref = customersCol(uid).document(customerId)
            ref.update(
                mapOf(
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "place" to cleanPlace,
                    "openingDue" to openingDuePaise,
                    "creditLimit" to creditLimitPaise,
                )
            ).addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.UPDATE, ref.path)
                _syncErrors.tryEmit("Could not update customer: ${e.localizedMessage ?: "error"}")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/customers/$customerId")
            Result.failure(e)
        }
    }

    fun setCustomerArchived(customer: Customer, archived: Boolean): Result<Unit> {
        if (archived && customer.duePaise != 0L) {
            return Result.failure(IllegalArgumentException("Customer can be hidden only when due is zero."))
        }
        return try {
            val uid = requireUserId()
            val ref = customersCol(uid).document(customer.id)
            ref.update(mapOf("archived" to archived)).addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.UPDATE, ref.path)
                _syncErrors.tryEmit("Could not update customer status: ${e.localizedMessage ?: "error"}")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/customers/${customer.id}")
            Result.failure(e)
        }
    }

    /**
     * Add a credit or payment entry AND update the customer totals in ONE writeBatch using increment().
     * Never uses transactions and never waits for the server before returning.
     */
    fun addEntryBatch(
        customer: Customer,
        existingCustomerEntries: List<LedgerEntry>,
        type: String,
        amountPaise: Long,
        items: List<EntryItem>,
        method: String,
        note: String,
        dateMillis: Long,
    ): Result<String> {
        val validationError = validateEntryInputs(type, amountPaise, items, method, note)
        if (validationError != null) return Result.failure(IllegalArgumentException(validationError))

        return try {
            val uid = requireUserId()
            val entryRef = entriesCol(uid).document()
            val customerRef = customersCol(uid).document(customer.id)
            val entryTs = Timestamp(Date(dateMillis))
            val sanitizedItems = serializeItems(items)

            val batch = db.batch()
            batch.set(
                entryRef,
                mapOf(
                    "customerId" to customer.id,
                    "type" to type,
                    "amount" to amountPaise,
                    "items" to sanitizedItems,
                    "method" to if (type == ENTRY_TYPE_PAYMENT) method else "",
                    "note" to note.trim(),
                    "date" to entryTs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "cancelled" to false,
                )
            )
            if (type == ENTRY_TYPE_CREDIT) {
                batch.update(customerRef, mapOf("totalCredit" to FieldValue.increment(amountPaise)))
            } else {
                val latestPayment = LedgerMath.computeLatestPaymentTimestamp(
                    customerEntries = existingCustomerEntries,
                    replacementPaymentDate = entryTs,
                )
                val updates = HashMap<String, Any>()
                updates["totalPaid"] = FieldValue.increment(amountPaise)
                if (latestPayment != null) {
                    updates["lastPaymentAt"] = latestPayment
                }
                batch.update(customerRef, updates)
            }
            batch.commit().addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.WRITE, entryRef.path)
                _syncErrors.tryEmit("Sync issue while saving entry: ${e.localizedMessage ?: "error"}")
            }
            Result.success(entryRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/entries")
            Result.failure(e)
        }
    }

    /**
     * Cancel an existing entry without deleting it, and correct customer totals + lastPaymentAt
     * in the same writeBatch using increment().
     */
    fun cancelEntryBatch(
        customer: Customer,
        customerEntries: List<LedgerEntry>,
        entry: LedgerEntry,
    ): Result<Unit> {
        if (entry.cancelled) {
            return Result.failure(IllegalArgumentException("This entry is already cancelled."))
        }
        return try {
            val uid = requireUserId()
            val entryRef = entriesCol(uid).document(entry.id)
            val customerRef = customersCol(uid).document(customer.id)

            val batch = db.batch()
            batch.update(entryRef, mapOf("cancelled" to true))
            if (entry.isCredit) {
                batch.update(customerRef, mapOf("totalCredit" to FieldValue.increment(-entry.amount)))
            } else {
                val latest = LedgerMath.computeLatestPaymentTimestamp(
                    customerEntries = customerEntries,
                    excludingEntryId = entry.id,
                )
                val updates = HashMap<String, Any>()
                updates["totalPaid"] = FieldValue.increment(-entry.amount)
                updates["lastPaymentAt"] = latest ?: FieldValue.delete()
                batch.update(customerRef, updates)
            }
            batch.commit().addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.WRITE, entryRef.path)
                _syncErrors.tryEmit("Sync issue while cancelling entry: ${e.localizedMessage ?: "error"}")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/entries/${entry.id}")
            Result.failure(e)
        }
    }

    /**
     * Edit an entry by cancelling the old entry AND creating the new entry + updating totals
     * and lastPaymentAt in ONE atomic writeBatch.
     */
    fun editEntryBatch(
        customer: Customer,
        customerEntries: List<LedgerEntry>,
        oldEntry: LedgerEntry,
        newType: String,
        newAmountPaise: Long,
        newItems: List<EntryItem>,
        newMethod: String,
        newNote: String,
        newDateMillis: Long,
    ): Result<String> {
        if (oldEntry.cancelled) {
            return Result.failure(IllegalArgumentException("Cancelled entries cannot be edited."))
        }
        val validationError = validateEntryInputs(newType, newAmountPaise, newItems, newMethod, newNote)
        if (validationError != null) return Result.failure(IllegalArgumentException(validationError))

        return try {
            val uid = requireUserId()
            val oldRef = entriesCol(uid).document(oldEntry.id)
            val newRef = entriesCol(uid).document()
            val customerRef = customersCol(uid).document(customer.id)
            val newTs = Timestamp(Date(newDateMillis))

            val creditDelta = (if (newType == ENTRY_TYPE_CREDIT) newAmountPaise else 0L) -
                (if (oldEntry.isCredit) oldEntry.amount else 0L)
            val paidDelta = (if (newType == ENTRY_TYPE_PAYMENT) newAmountPaise else 0L) -
                (if (oldEntry.isPayment) oldEntry.amount else 0L)

            val latestPayment = LedgerMath.computeLatestPaymentTimestamp(
                customerEntries = customerEntries,
                excludingEntryId = oldEntry.id,
                replacementPaymentDate = if (newType == ENTRY_TYPE_PAYMENT) newTs else null,
            )

            val batch = db.batch()
            batch.update(oldRef, mapOf("cancelled" to true))
            batch.set(
                newRef,
                mapOf(
                    "customerId" to customer.id,
                    "type" to newType,
                    "amount" to newAmountPaise,
                    "items" to serializeItems(newItems),
                    "method" to if (newType == ENTRY_TYPE_PAYMENT) newMethod else "",
                    "note" to newNote.trim(),
                    "date" to newTs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "cancelled" to false,
                )
            )
            val customerUpdates = HashMap<String, Any>()
            if (creditDelta != 0L) customerUpdates["totalCredit"] = FieldValue.increment(creditDelta)
            if (paidDelta != 0L) customerUpdates["totalPaid"] = FieldValue.increment(paidDelta)
            if (oldEntry.isPayment || newType == ENTRY_TYPE_PAYMENT) {
                customerUpdates["lastPaymentAt"] = latestPayment ?: FieldValue.delete()
            }
            if (customerUpdates.isNotEmpty()) {
                batch.update(customerRef, customerUpdates)
            }
            batch.commit().addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.WRITE, newRef.path)
                _syncErrors.tryEmit("Sync issue while editing entry: ${e.localizedMessage ?: "error"}")
            }
            Result.success(newRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/entries/${oldEntry.id}")
            Result.failure(e)
        }
    }

    private fun validateEntryInputs(
        type: String,
        amountPaise: Long,
        items: List<EntryItem>,
        method: String,
        note: String,
    ): String? {
        if (type != ENTRY_TYPE_CREDIT && type != ENTRY_TYPE_PAYMENT) return "Invalid entry type."
        if (amountPaise <= 0L) return "Enter an amount greater than ₹0."
        if (amountPaise > MoneyFormat.MAX_AMOUNT_PAISE) return "Amount is too large."
        if (type == ENTRY_TYPE_PAYMENT && method != PAYMENT_METHOD_CASH && method != PAYMENT_METHOD_UPI) {
            return "Choose Cash or UPI."
        }
        if (items.size > 50) return "Too many items in one entry (max 50)."
        for (item in items) {
            if (item.name.trim().isEmpty() || item.name.trim().length > 100) {
                return "Each item needs a name (1 to 100 characters)."
            }
            if (item.quantity.trim().length > 40) return "Item quantity is too long."
            if (item.price < 0L || item.price > MoneyFormat.MAX_AMOUNT_PAISE) {
                return "Item price is out of range."
            }
        }
        if (note.trim().length > 300) return "Note is too long (max 300 characters)."
        return null
    }

    private fun serializeItems(items: List<EntryItem>): List<Map<String, Any>> =
        items
            .filter { it.name.trim().isNotEmpty() }
            .take(50)
            .map { item ->
                mapOf(
                    "name" to item.name.trim(),
                    "quantity" to item.quantity.trim(),
                    "price" to item.price,
                )
            }

    companion object {
        @Volatile
        private var configuredDb: FirebaseFirestore? = null

        fun createConfiguredFirestore(context: Context): FirebaseFirestore {
            configuredDb?.let { return it }
            synchronized(this) {
                configuredDb?.let { return it }
                val databaseId = context.getString(R.string.firestore_database_id)
                val instance = FirebaseFirestore.getInstance(databaseId)
                try {
                    val settings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(
                            PersistentCacheSettings.newBuilder()
                                .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                                .build()
                        )
                        .build()
                    instance.firestoreSettings = settings
                } catch (e: IllegalStateException) {
                    Log.w("ShopKhataRepo", "Firestore settings already initialized: ${e.message}")
                }
                configuredDb = instance
                return instance
            }
        }
    }
}
