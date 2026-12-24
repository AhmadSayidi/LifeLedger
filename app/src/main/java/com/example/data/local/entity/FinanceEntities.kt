package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.model.AccountType
import com.example.core.model.AssetType
import com.example.core.model.CategoryKind
import com.example.core.model.DebtDirection
import com.example.core.model.DebtStatus
import com.example.core.model.PulsaSource
import com.example.core.model.TransactionType
import com.example.core.model.TransferLabel

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: AccountType,
    val initialBalance: Long,
    val iconName: String = "wallet",
    val colorHex: String = "#6E56CF",
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "categories",
    indices = [Index("kind")]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: CategoryKind,
    val iconName: String = "category",
    val colorHex: String = "#557A67",
    val isDefault: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["toAccountId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("accountId"),
        Index("toAccountId"),
        Index("categoryId"),
        Index("occurredAt")
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TransactionType,
    val transferLabel: TransferLabel = TransferLabel.NORMAL,
    val amount: Long,
    val accountId: Long,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val title: String,
    val note: String = "",
    val occurredAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val adminFeeAmount: Long = 0L,
    val adminFeeType: String = "FIXED", // "FIXED" or "PERCENT"
    val adminFeeRate: Double = 0.0,
    val receiptPath: String = ""
)

/**
 * Ready for importing Riwayat_Transaksi.XLSX with the exact 10 columns:
 * ID, Produk, Provider, Nominal, ID Plgn, NO. HP, Harga, Pembayaran, Tanggal, Status.
 */
@Entity(
    tableName = "pulsa_transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["externalId"], unique = true),
        Index("transactionDate"),
        Index("status"),
        Index("accountId")
    ]
)
data class PulsaTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val externalId: String,          // Column: ID
    val product: String,             // Column: Produk
    val provider: String,            // Column: Provider
    val nominal: String,             // Column: Nominal
    val customerId: String = "",     // Column: ID Plgn
    val phoneNumber: String = "",    // Column: NO. HP
    val price: Long,                 // Column: Harga (harga jual)
    val paymentMethod: String,       // Column: Pembayaran
    val transactionDate: Long,       // Column: Tanggal (epoch millis)
    val rawDateText: String = "",    // Preserved raw date string from Excel
    val status: String,              // Column: Status (Sukses, Pending, Gagal)
    val costPrice: Long? = null,     // Modal (populated from Excel 'Harga')
    val isPricePending: Boolean = false,
    val isRefunded: Boolean = false,
    val refundTransactionId: Long? = null,
    val accountId: Long? = null,
    val importBatchId: String? = null,
    val source: PulsaSource = PulsaSource.MANUAL,
    val note: String = "",
    val buyerName: String = "",
    val paymentStatus: String = "LUNAS", // "LUNAS" or "KASBON"
    val receiveAccountId: Long? = null,
    val modalTransactionId: Long? = null,
    val incomeTransactionId: Long? = null,
    val linkedDebtId: Long? = null
)

@Entity(
    tableName = "debts",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("direction"), Index("status"), Index("accountId")]
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val direction: DebtDirection,
    val personName: String,
    val principalAmount: Long,
    val paidAmount: Long = 0,
    val dueDate: Long? = null,
    val status: DebtStatus = DebtStatus.BELUM_LUNAS,
    val accountId: Long? = null,
    val note: String = "",
    val phoneNumber: String = "", // Used for PIUTANG (sanitized Indonesian format)
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val linkedPulsaId: Long? = null,
    val linkedSplitBillId: String? = null,
    val linkedSplitParticipantUid: String? = null
)

@Entity(
    tableName = "investments",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("assetType"), Index("accountId")]
)
data class InvestmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val assetName: String,
    val assetType: AssetType,
    val units: Double,
    val averageBuyPrice: Long,
    val currentPrice: Long,
    val accountId: Long? = null,
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "debt_payments",
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("debtId"), Index("createdAt")]
)
data class DebtPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val entryType: String = "PAYMENT", // PAYMENT or TOP_UP
    val amount: Long,
    val accountId: Long? = null,
    val linkedTransactionId: Long? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "transfer_presets")
data class TransferPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val transferLabel: TransferLabel = TransferLabel.SUNTIK_MODAL,
    val fromAccountId: Long? = null,
    val toAccountId: Long? = null,
    val adminFeeType: String = "PERCENT", // "FIXED" or "PERCENT"
    val adminFeeValue: Double = 0.0,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

