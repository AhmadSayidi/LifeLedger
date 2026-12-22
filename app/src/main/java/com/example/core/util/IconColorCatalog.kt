package com.example.core.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class IconOption(val key: String, val label: String, val icon: ImageVector)
data class ColorOption(val hex: String, val label: String, val color: Color)

object IconColorCatalog {
    val icons: List<IconOption> = listOf(
        IconOption("wallet", "Dompet", Icons.Outlined.AccountBalanceWallet),
        IconOption("bank", "Bank", Icons.Outlined.AccountBalance),
        IconOption("store", "Usaha", Icons.Outlined.Storefront),
        IconOption("phone", "Pulsa", Icons.Outlined.PhoneAndroid),
        IconOption("savings", "Tabungan", Icons.Outlined.Savings),
        IconOption("graph", "Investasi", Icons.Outlined.AutoGraph),
        IconOption("trending", "Untung", Icons.Outlined.TrendingUp),
        IconOption("cash", "Tunai", Icons.Outlined.Payments),
        IconOption("salary", "Gaji", Icons.Outlined.WorkOutline),
        IconOption("money", "Dana", Icons.Outlined.AttachMoney),
        IconOption("food", "Makan", Icons.Outlined.Restaurant),
        IconOption("car", "Transport", Icons.Outlined.DirectionsCar),
        IconOption("shop", "Belanja", Icons.Outlined.ShoppingBag),
        IconOption("bolt", "Tagihan", Icons.Outlined.Bolt),
        IconOption("home", "Rumah", Icons.Outlined.Home),
        IconOption("health", "Sehat", Icons.Outlined.HealthAndSafety),
        IconOption("school", "Belajar", Icons.Outlined.School),
        IconOption("gift", "Hadiah", Icons.Outlined.CardGiftcard),
        IconOption("water", "Minum", Icons.Outlined.WaterDrop),
        IconOption("book", "Baca", Icons.Outlined.Book),
        IconOption("fitness", "Olahraga", Icons.Outlined.FitnessCenter),
        IconOption("calm", "Tenang", Icons.Outlined.SelfImprovement),
        IconOption("category", "Lainnya", Icons.Outlined.Category)
    )

    val colors: List<ColorOption> = listOf(
        ColorOption("#3D6B57", "Sage", Color(0xFF3D6B57)),
        ColorOption("#557A67", "Eucalyptus", Color(0xFF557A67)),
        ColorOption("#3B6D8C", "Biru Tenang", Color(0xFF3B6D8C)),
        ColorOption("#9B7438", "Ochre", Color(0xFF9B7438)),
        ColorOption("#B34B3E", "Terakota", Color(0xFFB34B3E)),
        ColorOption("#6C6382", "Slate Ungu", Color(0xFF6C6382)),
        ColorOption("#4A7A76", "Teal Halus", Color(0xFF4A7A76)),
        ColorOption("#6D726C", "Batu", Color(0xFF6D726C))
    )

    fun resolveIcon(key: String): ImageVector =
        icons.firstOrNull { it.key == key }?.icon ?: Icons.Outlined.Category

    fun resolveColor(hex: String, fallback: Color = Color(0xFF3D6B57)): Color = try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}
