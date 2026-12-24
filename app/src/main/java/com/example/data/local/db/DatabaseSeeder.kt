package com.example.data.local.db

import androidx.room.withTransaction
import com.example.core.model.AccountType
import com.example.core.model.AssetType
import com.example.core.model.CategoryKind
import com.example.core.model.DebtDirection
import com.example.core.model.DebtStatus
import com.example.core.model.PulsaSource
import com.example.core.model.RepeatRule
import com.example.core.model.SchedulePriority
import com.example.core.model.TransactionType
import com.example.core.model.TransferLabel
import com.example.core.util.shiftIsoDate
import com.example.core.util.todayIsoDate
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.ActivityLogEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.InvestmentEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.MoodLogEntity
import com.example.data.local.entity.PulsaTransactionEntity
import com.example.data.local.entity.ScheduleEntity
import com.example.data.local.entity.TransactionEntity

class DatabaseSeeder(private val db: AppDatabase) {

    suspend fun seedDefaultCategoriesOnly() {
        db.withTransaction {
            val existing = db.categoryDao().getAllCategoriesOnce()
            if (existing.isNotEmpty()) return@withTransaction
            db.categoryDao().insertAll(
                listOf(
                    CategoryEntity(name = "Gaji", kind = CategoryKind.PEMASUKAN, iconName = "salary", colorHex = "#6E56CF", isDefault = true),
                    CategoryEntity(name = "Bonus & Freelance", kind = CategoryKind.PEMASUKAN, iconName = "gift", colorHex = "#8E72E3", isDefault = true),
                    CategoryEntity(name = "Penjualan Pulsa", kind = CategoryKind.PEMASUKAN, iconName = "phone", colorHex = "#A25F96", isDefault = true),
                    CategoryEntity(name = "Makan & Kopi", kind = CategoryKind.PENGELUARAN, iconName = "food", colorHex = "#BE4B65", isDefault = true),
                    CategoryEntity(name = "Transportasi", kind = CategoryKind.PENGELUARAN, iconName = "car", colorHex = "#6260B8", isDefault = true),
                    CategoryEntity(name = "Tagihan & Utilitas", kind = CategoryKind.PENGELUARAN, iconName = "bolt", colorHex = "#6C6382", isDefault = true),
                    CategoryEntity(name = "Belanja Harian", kind = CategoryKind.PENGELUARAN, iconName = "shop", colorHex = "#9F70A8", isDefault = true),
                    CategoryEntity(name = "Reksadana & Emas", kind = CategoryKind.INVESTASI, iconName = "trending", colorHex = "#6E56CF", isDefault = true)
                )
            )
        }
    }

    suspend fun seedDemoData() = seedIfEmpty()

    suspend fun seedIfEmpty() {
        if (db.accountDao().count() > 0) return

        val now = System.currentTimeMillis()
        val hour = 3_600_000L
        val day = 86_400_000L
        val today = todayIsoDate()
        val yesterday = shiftIsoDate(today, -1)
        val twoDaysAgo = shiftIsoDate(today, -2)
        val threeDaysAgo = shiftIsoDate(today, -3)

        db.withTransaction {
            if (db.accountDao().count() > 0) return@withTransaction

            // 1. Rekening multi-kantong
            val accountIds = db.accountDao().insertAll(
                listOf(
                    AccountEntity(
                        name = "BCA Pribadi",
                        type = AccountType.PRIBADI,
                        initialBalance = 4_250_000L,
                        iconName = "bank",
                        colorHex = "#6E56CF",
                        sortOrder = 0
                    ),
                    AccountEntity(
                        name = "Dompet Tunai",
                        type = AccountType.PRIBADI,
                        initialBalance = 650_000L,
                        iconName = "wallet",
                        colorHex = "#557A67",
                        sortOrder = 1
                    ),
                    AccountEntity(
                        name = "Saldo Server Pulsa",
                        type = AccountType.BISNIS,
                        initialBalance = 1_850_000L,
                        iconName = "phone",
                        colorHex = "#9B7438",
                        sortOrder = 2
                    ),
                    AccountEntity(
                        name = "Kas Konter",
                        type = AccountType.BISNIS,
                        initialBalance = 720_000L,
                        iconName = "store",
                        colorHex = "#8E72E3",
                        sortOrder = 3
                    ),
                    AccountEntity(
                        name = "Portofolio Bibit",
                        type = AccountType.INVESTASI,
                        initialBalance = 3_500_000L,
                        iconName = "graph",
                        colorHex = "#4A7A76",
                        sortOrder = 4
                    )
                )
            )
            val bcaId = accountIds[0]
            val cashId = accountIds[1]
            val serverId = accountIds[2]
            val konterId = accountIds[3]
            val bibitId = accountIds[4]

            // 2. Kategori default & custom
            val catIds = db.categoryDao().insertAll(
                listOf(
                    CategoryEntity(name = "Gaji", kind = CategoryKind.PEMASUKAN, iconName = "salary", colorHex = "#6E56CF", isDefault = true),
                    CategoryEntity(name = "Bonus & Freelance", kind = CategoryKind.PEMASUKAN, iconName = "gift", colorHex = "#7B61DA", isDefault = true),
                    CategoryEntity(name = "Penjualan Pulsa", kind = CategoryKind.PEMASUKAN, iconName = "phone", colorHex = "#9B7438", isDefault = true),
                    CategoryEntity(name = "Makan & Kopi", kind = CategoryKind.PENGELUARAN, iconName = "food", colorHex = "#C24F68", isDefault = true),
                    CategoryEntity(name = "Transportasi", kind = CategoryKind.PENGELUARAN, iconName = "car", colorHex = "#8E72E3", isDefault = true),
                    CategoryEntity(name = "Tagihan & Utilitas", kind = CategoryKind.PENGELUARAN, iconName = "bolt", colorHex = "#6C6382", isDefault = true),
                    CategoryEntity(name = "Belanja Harian", kind = CategoryKind.PENGELUARAN, iconName = "shop", colorHex = "#9B7438", isDefault = true),
                    CategoryEntity(name = "Reksadana & Emas", kind = CategoryKind.INVESTASI, iconName = "trending", colorHex = "#6E56CF", isDefault = true)
                )
            )
            val catGaji = catIds[0]
            val catPulsa = catIds[2]
            val catMakan = catIds[3]
            val catTransport = catIds[4]
            val catTagihan = catIds[5]
            val catBelanja = catIds[6]
            val catInvest = catIds[7]

            // 3. Transaksi contoh termasuk Suntik Modal & Tarik Untung
            db.transactionDao().insertAll(
                listOf(
                    TransactionEntity(
                        type = TransactionType.PEMASUKAN,
                        amount = 3_200_000L,
                        accountId = bcaId,
                        categoryId = catGaji,
                        title = "Gaji Bulanan",
                        note = "Transfer payroll perusahaan",
                        occurredAt = now - 5 * day
                    ),
                    TransactionEntity(
                        type = TransactionType.TRANSFER,
                        transferLabel = TransferLabel.SUNTIK_MODAL,
                        amount = 1_000_000L,
                        accountId = bcaId,
                        toAccountId = serverId,
                        title = "Suntik Modal Server Pulsa",
                        note = "Top-up saldo stok akhir pekan",
                        occurredAt = now - 4 * day
                    ),
                    TransactionEntity(
                        type = TransactionType.PENGELUARAN,
                        amount = 48_000L,
                        accountId = cashId,
                        categoryId = catMakan,
                        title = "Makan Siang & Es Teh",
                        note = "Warung Sunda dekat kantor",
                        occurredAt = now - 2 * hour
                    ),
                    TransactionEntity(
                        type = TransactionType.PENGELUARAN,
                        amount = 35_000L,
                        accountId = cashId,
                        categoryId = catTransport,
                        title = "Isi BBM Motor",
                        note = "Pertamax full tank",
                        occurredAt = now - day
                    ),
                    TransactionEntity(
                        type = TransactionType.PEMASUKAN,
                        amount = 215_000L,
                        accountId = konterId,
                        categoryId = catPulsa,
                        title = "Rekap Laba Pulsa Mingguan",
                        note = "Margin penjualan paket data & token",
                        occurredAt = now - day
                    ),
                    TransactionEntity(
                        type = TransactionType.TRANSFER,
                        transferLabel = TransferLabel.TARIK_UNTUNG,
                        amount = 300_000L,
                        accountId = konterId,
                        toAccountId = bcaId,
                        title = "Tarik Untung (Prive)",
                        note = "Ambil hasil usaha bulan ini",
                        occurredAt = now - 6 * hour
                    ),
                    TransactionEntity(
                        type = TransactionType.TRANSFER,
                        transferLabel = TransferLabel.NORMAL,
                        amount = 500_000L,
                        accountId = bcaId,
                        toAccountId = bibitId,
                        categoryId = catInvest,
                        title = "Rutin Reksadana Pasar Uang",
                        note = "Auto-alokasi tabungan bulanan",
                        occurredAt = now - 2 * day
                    ),
                    TransactionEntity(
                        type = TransactionType.PENGELUARAN,
                        amount = 165_000L,
                        accountId = bcaId,
                        categoryId = catTagihan,
                        title = "Paket Internet Rumah",
                        note = "Pembayaran tagihan bulanan",
                        occurredAt = now - 3 * day
                    ),
                    TransactionEntity(
                        type = TransactionType.PENGELUARAN,
                        amount = 92_000L,
                        accountId = bcaId,
                        categoryId = catBelanja,
                        title = "Kebutuhan Dapur & Buah",
                        note = "Supermarket terdekat",
                        occurredAt = now - 3 * day + 4 * hour
                    )
                )
            )

            // 4. Transaksi Bisnis Pulsa (struktur identik Riwayat_Transaksi.XLSX)
            db.pulsaTransactionDao().insertAllReplace(
                listOf(
                    PulsaTransactionEntity(
                        externalId = "TRX-20261222-001",
                        product = "Telkomsel Data 15GB",
                        provider = "Telkomsel",
                        nominal = "15GB",
                        customerId = "",
                        phoneNumber = "081234567890",
                        price = 54_000L,
                        costPrice = 49_500L,
                        paymentMethod = "QRIS",
                        transactionDate = now - 1 * hour,
                        rawDateText = "22/12/2026 08:15",
                        status = "Sukses",
                        accountId = serverId,
                        source = PulsaSource.MANUAL
                    ),
                    PulsaTransactionEntity(
                        externalId = "TRX-20261222-002",
                        product = "Token Listrik PLN 50K",
                        provider = "PLN",
                        nominal = "50.000",
                        customerId = "541209887612",
                        phoneNumber = "085712340987",
                        price = 53_000L,
                        costPrice = 50_250L,
                        paymentMethod = "Tunai",
                        transactionDate = now - 3 * hour,
                        rawDateText = "22/12/2026 06:40",
                        status = "Sukses",
                        accountId = serverId,
                        source = PulsaSource.MANUAL
                    ),
                    PulsaTransactionEntity(
                        externalId = "TRX-20261221-019",
                        product = "XL Xtra Combo 10GB",
                        provider = "XL",
                        nominal = "10GB",
                        customerId = "",
                        phoneNumber = "087899001122",
                        price = 42_000L,
                        costPrice = 38_700L,
                        paymentMethod = "Transfer",
                        transactionDate = now - day,
                        rawDateText = "21/12/2026 19:20",
                        status = "Pending",
                        accountId = serverId,
                        source = PulsaSource.MANUAL
                    ),
                    PulsaTransactionEntity(
                        externalId = "TRX-20261221-014",
                        product = "Indosat Pulsa 25K",
                        provider = "Indosat",
                        nominal = "25.000",
                        customerId = "",
                        phoneNumber = "085611223344",
                        price = 27_000L,
                        costPrice = 24_800L,
                        paymentMethod = "Tunai",
                        transactionDate = now - day - 4 * hour,
                        rawDateText = "21/12/2026 15:05",
                        status = "Sukses",
                        accountId = serverId,
                        source = PulsaSource.MANUAL
                    )
                )
            )

            // 5. Hutang & Piutang
            db.debtDao().insertAll(
                listOf(
                    DebtEntity(
                        direction = DebtDirection.PIUTANG,
                        personName = "Raka Pratama",
                        principalAmount = 350_000L,
                        paidAmount = 100_000L,
                        dueDate = now + 5 * day,
                        status = DebtStatus.SEBAGIAN,
                        accountId = bcaId,
                        note = "Talangan beli perlengkapan toko"
                    ),
                    DebtEntity(
                        direction = DebtDirection.HUTANG,
                        personName = "Distributor Pulsa Jaya",
                        principalAmount = 500_000L,
                        paidAmount = 0L,
                        dueDate = now + 3 * day,
                        status = DebtStatus.BELUM_LUNAS,
                        accountId = serverId,
                        note = "Tempo stok saldo minggu ini"
                    )
                )
            )

            // 6. Investasi dimulai bersih tanpa data dummy agar user mengisi aset nyata

            // 7. Mood logs
            db.moodLogDao().insertAll(
                listOf(
                    MoodLogEntity(
                        moodLevel = 4,
                        moodLabel = "Tenang",
                        tags = "Produktif,Fokus",
                        note = "Pagi dimulai dengan rapi dan kopi hangat.",
                        logDate = today,
                        recordedAt = now - 2 * hour
                    ),
                    MoodLogEntity(
                        moodLevel = 5,
                        moodLabel = "Senang",
                        tags = "Usaha,Syukur",
                        note = "Target penjualan pulsa mingguan tercapai.",
                        logDate = yesterday,
                        recordedAt = now - day
                    ),
                    MoodLogEntity(
                        moodLevel = 3,
                        moodLabel = "Netral",
                        tags = "Santai",
                        note = "Hari cukup biasa, istirahat cukup.",
                        logDate = twoDaysAgo,
                        recordedAt = now - 2 * day
                    )
                )
            )

            // 8. Activity logs
            db.activityLogDao().insertAll(
                listOf(
                    ActivityLogEntity(
                        title = "Rekap Pembukuan Pulsa",
                        category = "Bisnis",
                        durationMinutes = 35,
                        energyLevel = 4,
                        note = "Cocokkan mutasi QRIS & kas tunai.",
                        logDate = today,
                        startedAt = now - 3 * hour
                    ),
                    ActivityLogEntity(
                        title = "Jalan Pagi 4 KM",
                        category = "Kesehatan",
                        durationMinutes = 40,
                        energyLevel = 5,
                        note = "Udara segar di taman kota.",
                        logDate = today,
                        startedAt = now - 5 * hour
                    ),
                    ActivityLogEntity(
                        title = "Membaca Buku Keuangan",
                        category = "Belajar",
                        durationMinutes = 25,
                        energyLevel = 4,
                        note = "Bab tentang pemisahan rekening usaha.",
                        logDate = yesterday,
                        startedAt = now - day
                    )
                )
            )

            // 9. Jadwal terdekat
            db.scheduleDao().insertAll(
                listOf(
                    ScheduleEntity(
                        title = "Cek stok saldo server pulsa",
                        description = "Pastikan saldo cukup sebelum jam sibuk sore",
                        startTime = now + 2 * hour,
                        reminderMinutesBefore = 30,
                        priority = SchedulePriority.TINGGI,
                        repeatRule = RepeatRule.DAILY
                    ),
                    ScheduleEntity(
                        title = "Tagih piutang Raka",
                        description = "Sisa Rp 250.000",
                        startTime = now + day,
                        reminderMinutesBefore = 60,
                        priority = SchedulePriority.SEDANG
                    ),
                    ScheduleEntity(
                        title = "Review anggaran bulanan",
                        description = "Evaluasi pengeluaran makan & operasional",
                        startTime = now + 2 * day,
                        reminderMinutesBefore = 120,
                        priority = SchedulePriority.RENDAH,
                        repeatRule = RepeatRule.MONTHLY
                    )
                )
            )

            // 10. Kebiasaan (Habits) & Logs dengan streak
            val habitIds = db.habitDao().insertHabits(
                listOf(
                    HabitEntity(
                        name = "Catat pengeluaran harian",
                        description = "Input setiap transaksi sebelum tidur",
                        iconName = "wallet",
                        colorHex = "#6E56CF",
                        targetPerWeek = 7,
                        reminderTime = "21:00",
                        currentStreak = 4,
                        bestStreak = 12
                    ),
                    HabitEntity(
                        name = "Minum air 2 liter",
                        description = "Jaga hidrasi sepanjang aktivitas",
                        iconName = "water",
                        colorHex = "#8E72E3",
                        targetPerWeek = 7,
                        reminderTime = "14:00",
                        currentStreak = 3,
                        bestStreak = 9
                    ),
                    HabitEntity(
                        name = "Baca 15 halaman buku",
                        description = "Pengembangan diri & literasi finansial",
                        iconName = "book",
                        colorHex = "#9B7438",
                        targetPerWeek = 5,
                        reminderTime = "20:00",
                        currentStreak = 2,
                        bestStreak = 7
                    )
                )
            )
            val fourDaysAgo = shiftIsoDate(today, -4)
            val fiveDaysAgo = shiftIsoDate(today, -5)
            val sixDaysAgo = shiftIsoDate(today, -6)
            val eightDaysAgo = shiftIsoDate(today, -8)
            val nineDaysAgo = shiftIsoDate(today, -9)

            db.habitDao().insertLogs(
                listOf(
                    HabitLogEntity(habitId = habitIds[0], logDate = today),
                    HabitLogEntity(habitId = habitIds[0], logDate = yesterday),
                    HabitLogEntity(habitId = habitIds[0], logDate = twoDaysAgo),
                    HabitLogEntity(habitId = habitIds[0], logDate = threeDaysAgo, completed = false, isFrozen = true),
                    HabitLogEntity(habitId = habitIds[0], logDate = fourDaysAgo),
                    HabitLogEntity(habitId = habitIds[0], logDate = fiveDaysAgo),
                    HabitLogEntity(habitId = habitIds[0], logDate = eightDaysAgo),
                    HabitLogEntity(habitId = habitIds[0], logDate = nineDaysAgo),
                    HabitLogEntity(habitId = habitIds[1], logDate = today),
                    HabitLogEntity(habitId = habitIds[1], logDate = yesterday),
                    HabitLogEntity(habitId = habitIds[1], logDate = twoDaysAgo),
                    HabitLogEntity(habitId = habitIds[1], logDate = fourDaysAgo),
                    HabitLogEntity(habitId = habitIds[1], logDate = sixDaysAgo),
                    HabitLogEntity(habitId = habitIds[2], logDate = yesterday),
                    HabitLogEntity(habitId = habitIds[2], logDate = twoDaysAgo),
                    HabitLogEntity(habitId = habitIds[2], logDate = fiveDaysAgo)
                )
            )

            // 11. Entri Jurnal contoh
            db.journalDao().insertAll(
                listOf(
                    JournalEntryEntity(
                        entryDate = today,
                        title = "Awal pekan yang tenang & terukur",
                        content = "Hari ini berhasil memisahkan uang keuntungan pulsa ke rekening pribadi tanpa mengganggu modal putar. Jalan pagi juga membuat pikiran jauh lebih jernih saat menyusun jadwal.",
                        gratitudeNote = "Bersyukur usaha kecil berjalan lancar dan tubuh tetap bugar.",
                        moodLevel = 4,
                        tags = "Keuangan,Syukur,Fokus"
                    ),
                    JournalEntryEntity(
                        entryDate = yesterday,
                        title = "Evaluasi transaksi akhir minggu",
                        content = "Ada satu transaksi XL yang masih Pending — perlu dicek ulang ke server besok pagi. Target menabung rutin bulan ini sudah tercapai.",
                        gratitudeNote = "Pelanggan tetap setia dan pembayaran QRIS semakin rapi.",
                        moodLevel = 5,
                        tags = "Bisnis,Refleksi"
                    )
                )
            )
        }
    }
}
