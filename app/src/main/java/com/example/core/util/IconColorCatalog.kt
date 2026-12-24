package com.example.core.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.BakeryDining
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.GasMeter
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Icecream
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.LocalGroceryStore
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.LocalParking
import androidx.compose.material.icons.outlined.Loyalty
import androidx.compose.material.icons.outlined.LunchDining
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class IconOption(val key: String, val label: String, val icon: ImageVector, val group: String = "Lainnya")
data class ColorOption(val hex: String, val label: String, val color: Color)
data class CategorySuggestion(val icons: List<IconOption>, val colorHex: String?)

object IconColorCatalog {
    val icons: List<IconOption> = listOf(
        // Keuangan & Bisnis
        IconOption("wallet", "Dompet", Icons.Outlined.AccountBalanceWallet, "Keuangan & Bisnis"),
        IconOption("bank", "Bank", Icons.Outlined.AccountBalance, "Keuangan & Bisnis"),
        IconOption("savings", "Tabungan", Icons.Outlined.Savings, "Keuangan & Bisnis"),
        IconOption("money", "Dana", Icons.Outlined.AttachMoney, "Keuangan & Bisnis"),
        IconOption("trending", "Untung", Icons.Outlined.TrendingUp, "Keuangan & Bisnis"),
        IconOption("graph", "Investasi", Icons.Outlined.AutoGraph, "Keuangan & Bisnis"),
        IconOption("monetization", "Bonus", Icons.Outlined.MonetizationOn, "Keuangan & Bisnis"),
        IconOption("cash", "Tunai", Icons.Outlined.Payments, "Keuangan & Bisnis"),
        IconOption("pie_chart", "Alokasi", Icons.Outlined.PieChart, "Keuangan & Bisnis"),
        IconOption("swap", "Transfer", Icons.Outlined.SwapHoriz, "Keuangan & Bisnis"),
        IconOption("store", "Usaha", Icons.Outlined.Storefront, "Keuangan & Bisnis"),
        IconOption("credit_card", "Kartu", Icons.Outlined.CreditCard, "Keuangan & Bisnis"),

        // Makanan & Minuman
        IconOption("food", "Makan", Icons.Outlined.Restaurant, "Makanan & Minuman"),
        IconOption("fastfood", "Cepat Saji", Icons.Outlined.Fastfood, "Makanan & Minuman"),
        IconOption("cafe", "Kopi / Kafe", Icons.Outlined.LocalCafe, "Makanan & Minuman"),
        IconOption("bar", "Minuman", Icons.Outlined.LocalBar, "Makanan & Minuman"),
        IconOption("bakery", "Roti / Kue", Icons.Outlined.BakeryDining, "Makanan & Minuman"),
        IconOption("icecream", "Dessert", Icons.Outlined.Icecream, "Makanan & Minuman"),
        IconOption("lunch", "Makan Siang", Icons.Outlined.LunchDining, "Makanan & Minuman"),

        // Transportasi & Kendaraan
        IconOption("car", "Mobil", Icons.Outlined.DirectionsCar, "Transportasi & Kendaraan"),
        IconOption("bike", "Motor", Icons.Outlined.TwoWheeler, "Transportasi & Kendaraan"),
        IconOption("gas_station", "Bensin / BBM", Icons.Outlined.LocalGasStation, "Transportasi & Kendaraan"),
        IconOption("bus", "Bus / Angkot", Icons.Outlined.DirectionsBus, "Transportasi & Kendaraan"),
        IconOption("train", "Kereta", Icons.Outlined.Train, "Transportasi & Kendaraan"),
        IconOption("flight", "Pesawat", Icons.Outlined.Flight, "Transportasi & Kendaraan"),
        IconOption("parking", "Parkir", Icons.Outlined.LocalParking, "Transportasi & Kendaraan"),
        IconOption("build", "Servis / Bengkel", Icons.Outlined.Build, "Transportasi & Kendaraan"),

        // Belanja & Kebutuhan
        IconOption("shop", "Belanja", Icons.Outlined.ShoppingBag, "Belanja & Kebutuhan"),
        IconOption("cart", "Keranjang", Icons.Outlined.ShoppingCart, "Belanja & Kebutuhan"),
        IconOption("market", "Toko", Icons.Outlined.Store, "Belanja & Kebutuhan"),
        IconOption("clothes", "Pakaian", Icons.Outlined.Checkroom, "Belanja & Kebutuhan"),
        IconOption("grocery", "Sembako", Icons.Outlined.LocalGroceryStore, "Belanja & Kebutuhan"),
        IconOption("receipt", "Struk / Nota", Icons.Outlined.Receipt, "Belanja & Kebutuhan"),
        IconOption("loyalty", "Promo / Member", Icons.Outlined.Loyalty, "Belanja & Kebutuhan"),

        // Tagihan, Rumah & Utilitas
        IconOption("home", "Rumah", Icons.Outlined.Home, "Tagihan, Rumah & Utilitas"),
        IconOption("bolt", "Listrik", Icons.Outlined.Bolt, "Tagihan, Rumah & Utilitas"),
        IconOption("water", "Air", Icons.Outlined.WaterDrop, "Tagihan, Rumah & Utilitas"),
        IconOption("wifi", "Internet / WiFi", Icons.Outlined.Wifi, "Tagihan, Rumah & Utilitas"),
        IconOption("phone", "Pulsa / HP", Icons.Outlined.PhoneAndroid, "Tagihan, Rumah & Utilitas"),
        IconOption("tv", "TV / Streaming", Icons.Outlined.Tv, "Tagihan, Rumah & Utilitas"),
        IconOption("gas_meter", "Gas / LPG", Icons.Outlined.GasMeter, "Tagihan, Rumah & Utilitas"),

        // Kesehatan & Olahraga
        IconOption("health", "Sehat", Icons.Outlined.HealthAndSafety, "Kesehatan & Olahraga"),
        IconOption("hospital", "Rumah Sakit", Icons.Outlined.LocalHospital, "Kesehatan & Olahraga"),
        IconOption("medication", "Obat", Icons.Outlined.Medication, "Kesehatan & Olahraga"),
        IconOption("fitness", "Olahraga", Icons.Outlined.FitnessCenter, "Kesehatan & Olahraga"),
        IconOption("calm", "Tenang / Yoga", Icons.Outlined.SelfImprovement, "Kesehatan & Olahraga"),
        IconOption("spa", "Perawatan / Spa", Icons.Outlined.Spa, "Kesehatan & Olahraga"),
        IconOption("psychology", "Mental / Konsul", Icons.Outlined.Psychology, "Kesehatan & Olahraga"),

        // Pendidikan & Kerja
        IconOption("school", "Pendidikan", Icons.Outlined.School, "Pendidikan & Kerja"),
        IconOption("menu_book", "Kursus / Buku", Icons.Outlined.MenuBook, "Pendidikan & Kerja"),
        IconOption("book", "Baca", Icons.Outlined.Book, "Pendidikan & Kerja"),
        IconOption("salary", "Gaji", Icons.Outlined.WorkOutline, "Pendidikan & Kerja"),
        IconOption("work", "Kerja / Kantor", Icons.Outlined.Work, "Pendidikan & Kerja"),
        IconOption("laptop", "Laptop / Gadget", Icons.Outlined.Laptop, "Pendidikan & Kerja"),
        IconOption("code", "Software / Tech", Icons.Outlined.Code, "Pendidikan & Kerja"),
        IconOption("brush", "Desain / Seni", Icons.Outlined.Brush, "Pendidikan & Kerja"),
        IconOption("campaign", "Iklan / Promosi", Icons.Outlined.Campaign, "Pendidikan & Kerja"),

        // Hiburan & Hobi
        IconOption("esports", "Game", Icons.Outlined.SportsEsports, "Hiburan & Hobi"),
        IconOption("movie", "Film / Bioskop", Icons.Outlined.Movie, "Hiburan & Hobi"),
        IconOption("music", "Musik", Icons.Outlined.MusicNote, "Hiburan & Hobi"),
        IconOption("headphones", "Audio / Podcast", Icons.Outlined.Headphones, "Hiburan & Hobi"),
        IconOption("pets", "Hewan", Icons.Outlined.Pets, "Hiburan & Hobi"),
        IconOption("camera", "Foto / Kamera", Icons.Outlined.CameraAlt, "Hiburan & Hobi"),
        IconOption("celebration", "Pesta / Acara", Icons.Outlined.Celebration, "Hiburan & Hobi"),
        IconOption("gift", "Hadiah / Kado", Icons.Outlined.CardGiftcard, "Hiburan & Hobi"),

        // Lainnya
        IconOption("category", "Lainnya", Icons.Outlined.Category, "Lainnya")
    )

    val colors: List<ColorOption> = listOf(
        ColorOption("#6E56CF", "Salo Purple", Color(0xFF6E56CF)),
        ColorOption("#8E72E3", "Lavender", Color(0xFF8E72E3)),
        ColorOption("#A25F96", "Orchid", Color(0xFFA25F96)),
        ColorOption("#6C6382", "Slate Ungu", Color(0xFF6C6382)),
        ColorOption("#6260B8", "Iris", Color(0xFF6260B8)),
        ColorOption("#9F70A8", "Plum Lembut", Color(0xFF9F70A8)),
        ColorOption("#BE4B65", "Berry Rose", Color(0xFFBE4B65)),
        ColorOption("#B07D2B", "Emas Lembut", Color(0xFFB07D2B))
    )

    private data class SuggestionRule(
        val keywords: List<String>,
        val iconKeys: List<String>,
        val colorHex: String
    )

    private val suggestionRules: List<SuggestionRule> = listOf(
        SuggestionRule(
            keywords = listOf("kopi", "coffee", "kafe", "cafe", "ngopi", "teh", "starbucks", "janji jiwa", "boba"),
            iconKeys = listOf("cafe", "bar", "bakery", "icecream"),
            colorHex = "#9B7438"
        ),
        SuggestionRule(
            keywords = listOf("makan", "kuliner", "resto", "warung", "nasi", "bakso", "mie", "sate", "lunch", "sarapan", "dinner", "jajan", "roti", "kue", "snack", "es krim", "food", "bakery"),
            iconKeys = listOf("food", "lunch", "fastfood", "bakery", "icecream"),
            colorHex = "#B34B3E"
        ),
        SuggestionRule(
            keywords = listOf("bensin", "bbm", "pertalite", "pertamax", "solar", "spbu", "shell", "isi bensin"),
            iconKeys = listOf("gas_station", "bike", "car", "build"),
            colorHex = "#9B7438"
        ),
        SuggestionRule(
            keywords = listOf("ojol", "gojek", "grab", "motor", "mobil", "transport", "parkir", "tol", "bus", "angkot", "kereta", "krl", "mrt", "lrt", "pesawat", "tiket", "bengkel", "servis", "oli", "ban", "cuci motor", "cuci mobil"),
            iconKeys = listOf("car", "bike", "bus", "train", "flight"),
            colorHex = "#8E72E3"
        ),
        SuggestionRule(
            keywords = listOf("baju", "kaos", "celana", "sepatu", "fashion", "pakaian", "outfit", "hijab", "tas", "uniqlo"),
            iconKeys = listOf("clothes", "shop", "loyalty", "market"),
            colorHex = "#6C6382"
        ),
        SuggestionRule(
            keywords = listOf("belanja", "minimarket", "indomaret", "alfamart", "supermarket", "sembako", "pasar", "dapur", "groseri", "grocery", "kebutuhan", "sabun", "skincare", "makeup", "kosmetik", "shopee", "tokopedia", "lazada", "tiktok shop"),
            iconKeys = listOf("grocery", "cart", "shop", "market", "receipt"),
            colorHex = "#9B7438"
        ),
        SuggestionRule(
            keywords = listOf("listrik", "pln", "token", "daya", "tagihan", "bill", "iuran"),
            iconKeys = listOf("bolt", "home", "receipt", "credit_card"),
            colorHex = "#B34B3E"
        ),
        SuggestionRule(
            keywords = listOf("wifi", "internet", "indihome", "biznet", "kuota", "paket data", "pulsa", "telkomsel", "xl", "indosat", "tri", "smartfren", "hp", "telepon"),
            iconKeys = listOf("wifi", "phone", "bolt", "laptop"),
            colorHex = "#7B61DA"
        ),
        SuggestionRule(
            keywords = listOf("air", "pdam", "galon", "aqua", "gas", "lpg", "kos", "kontrakan", "sewa", "rumah", "kpr", "kebersihan", "sampah"),
            iconKeys = listOf("home", "water", "gas_meter", "receipt"),
            colorHex = "#4A7A76"
        ),
        SuggestionRule(
            keywords = listOf("obat", "apotek", "dokter", "rs", "rumah sakit", "klinik", "bpjs", "kesehatan", "sehat", "vitamin", "gigi", "lab", "medis"),
            iconKeys = listOf("hospital", "medication", "health", "psychology"),
            colorHex = "#B34B3E"
        ),
        SuggestionRule(
            keywords = listOf("olahraga", "gym", "fitness", "lari", "jogging", "renang", "futsal", "badminton", "yoga", "meditasi", "spa", "pijat", "salon", "barber", "potong rambut"),
            iconKeys = listOf("fitness", "calm", "spa", "health"),
            colorHex = "#557A67"
        ),
        SuggestionRule(
            keywords = listOf("kuliah", "sekolah", "spp", "ukt", "kursus", "les", "bimbel", "belajar", "pendidikan", "buku", "alat tulis", "kampus", "seminar", "workshop"),
            iconKeys = listOf("school", "menu_book", "book", "laptop"),
            colorHex = "#8E72E3"
        ),
        SuggestionRule(
            keywords = listOf("gaji", "salary", "upah", "honor", "fee", "freelance", "proyek", "komisi", "thr", "bonus", "insentif", "dividen", "bunga", "cashback"),
            iconKeys = listOf("salary", "money", "monetization", "wallet", "trending"),
            colorHex = "#6E56CF"
        ),
        SuggestionRule(
            keywords = listOf("bisnis", "usaha", "jualan", "modal", "stok", "agen", "laba", "untung", "omzet", "toko", "iklan", "ads", "marketing", "promosi", "kantor", "kerja", "software", "hosting", "domain"),
            iconKeys = listOf("store", "trending", "campaign", "work", "code"),
            colorHex = "#6E56CF"
        ),
        SuggestionRule(
            keywords = listOf("investasi", "saham", "reksadana", "crypto", "kripto", "emas", "obligasi", "deposito", "nabung", "tabungan", "saving", "darurat", "bank", "kartu kredit", "cicilan", "hutang", "piutang", "pinjaman", "pajak", "admin", "transfer"),
            iconKeys = listOf("graph", "savings", "bank", "pie_chart", "swap"),
            colorHex = "#4A7A76"
        ),
        SuggestionRule(
            keywords = listOf("game", "topup", "steam", "mlbb", "ff", "film", "bioskop", "netflix", "disney", "spotify", "musik", "konser", "karaoke", "hiburan", "hobi", "liburan", "wisata", "hotel", "kucing", "anjing", "hewan", "pet", "kamera", "foto", "kado", "hadiah", "ulang tahun", "nikahan", "kondangan", "sedekah", "donasi", "zakat", "infaq"),
            iconKeys = listOf("esports", "movie", "music", "celebration", "gift"),
            colorHex = "#6C6382"
        ),
        SuggestionRule(
            keywords = listOf("seni", "lukis", "desain", "gambar", "kreatif", "podcast", "audio", "tv", "streaming", "youtube"),
            iconKeys = listOf("brush", "headphones", "tv", "camera"),
            colorHex = "#6C6382"
        )
    )

    fun suggestForCategoryName(rawName: String): CategorySuggestion {
        val normalized = rawName.trim().lowercase()
        if (normalized.length < 2) return CategorySuggestion(emptyList(), null)

        val matchedRule = suggestionRules.firstOrNull { rule ->
            rule.keywords.any { kw -> normalized.contains(kw) }
        }

        if (matchedRule != null) {
            val iconMap = icons.associateBy { it.key }
            val suggestedIcons = matchedRule.iconKeys.mapNotNull { iconMap[it] }.take(5)
            return CategorySuggestion(suggestedIcons, matchedRule.colorHex)
        }

        // Fallback: match directly against icon labels
        val directMatches = icons.filter {
            it.key != "category" && (
                it.label.lowercase().contains(normalized) ||
                    normalized.split(" ", "/", "-").any { token ->
                        token.length >= 3 && it.label.lowercase().contains(token)
                    }
                )
        }.take(5)

        return if (directMatches.isNotEmpty()) {
            CategorySuggestion(directMatches, null)
        } else {
            CategorySuggestion(emptyList(), null)
        }
    }

    fun resolveIcon(key: String): ImageVector =
        icons.firstOrNull { it.key == key }?.icon ?: Icons.Outlined.Category

    fun resolveColor(hex: String, fallback: Color = Color(0xFF6E56CF)): Color = try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}
