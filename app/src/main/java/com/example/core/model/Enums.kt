package com.example.core.model

enum class AccountType(val label: String) {
    PRIBADI("Pribadi"),
    BISNIS("Bisnis"),
    INVESTASI("Investasi")
}

enum class CategoryKind(val label: String) {
    PEMASUKAN("Pemasukan"),
    PENGELUARAN("Pengeluaran"),
    INVESTASI("Investasi")
}

enum class TransactionType(val label: String) {
    PEMASUKAN("Pemasukan"),
    PENGELUARAN("Pengeluaran"),
    TRANSFER("Transfer")
}

enum class TransferLabel(val label: String) {
    NORMAL("Transfer Biasa"),
    SUNTIK_MODAL("Suntik Modal / Top-Up"),
    TARIK_UNTUNG("Tarik Untung / Prive")
}

enum class DebtDirection(val label: String) {
    HUTANG("Hutang"),
    PIUTANG("Piutang")
}

enum class DebtStatus(val label: String) {
    BELUM_LUNAS("Belum Lunas"),
    SEBAGIAN("Sebagian"),
    LUNAS("Lunas")
}

enum class AssetType(val label: String) {
    REKSADANA("Reksadana"),
    SAHAM("Saham"),
    EMAS("Emas"),
    KRIPTO("Kripto"),
    DEPOSITO("Deposito"),
    LAINNYA("Lainnya")
}

enum class PulsaSource {
    MANUAL,
    EXCEL_IMPORT
}

enum class SchedulePriority(val label: String) {
    RENDAH("Rendah"),
    SEDANG("Sedang"),
    TINGGI("Tinggi")
}

enum class RepeatRule(val label: String) {
    NONE("Sekali"),
    DAILY("Harian"),
    WEEKLY("Mingguan"),
    MONTHLY("Bulanan")
}

enum class ThemeMode(val label: String) {
    SYSTEM("Ikuti Sistem"),
    LIGHT("Mode Terang"),
    DARK("Mode Gelap")
}

enum class HabitTargetPeriod(val label: String, val unitLabel: String) {
    DAILY("Harian", "hari"),
    WEEKLY("Mingguan", "minggu"),
    MONTHLY("Bulanan", "bulan")
}

enum class AccentPalette(val label: String, val swatchHex: Long) {
    EMERALD("Hijau Emerald", 0xFF3D6B57),
    VIOLET("Ungu Violet", 0xFF6B4EA0),
    OCEAN("Biru Laut", 0xFF28668F),
    MONOCHROME("Monokrom", 0xFF3F454A),
    AMETHYST("Ametis", 0xFF8A3FA8),
    GOLD("Emas", 0xFFB07D2B)
}

enum class FontScaleOption(val label: String, val scaleFactor: Float) {
    SMALL("Kecil", 0.90f),
    NORMAL("Normal", 1.0f),
    LARGE("Besar", 1.12f)
}
