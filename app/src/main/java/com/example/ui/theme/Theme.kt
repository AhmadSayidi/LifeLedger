package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.core.model.AccentPalette
import com.example.core.model.FontScaleOption

data class SemanticLedgerColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val transfer: Color,
    val transferContainer: Color,
    val business: Color,
    val businessContainer: Color
)

private val LightSemanticColors = SemanticLedgerColors(
    income = IncomeSoftLight,
    incomeContainer = IncomeSoftContainerLight,
    expense = SaloErrorLight,
    expenseContainer = SaloErrorContainerLight,
    transfer = TransferIndigoLight,
    transferContainer = TransferIndigoContainerLight,
    business = SaloTertiaryLight,
    businessContainer = SaloTertiaryContainerLight
)

private val DarkSemanticColors = SemanticLedgerColors(
    income = IncomeSoftDark,
    incomeContainer = IncomeSoftContainerDark,
    expense = SaloErrorDark,
    expenseContainer = SaloErrorContainerDark,
    transfer = TransferIndigoDark,
    transferContainer = TransferIndigoContainerDark,
    business = SaloTertiaryDark,
    businessContainer = SaloTertiaryContainerDark
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val DarkColorScheme = darkColorScheme(
    primary = SaloPrimaryDark,
    onPrimary = SaloOnPrimaryDark,
    primaryContainer = SaloPrimaryContainerDark,
    onPrimaryContainer = SaloOnPrimaryContainerDark,
    secondary = SaloSecondaryDark,
    onSecondary = SaloOnSecondaryDark,
    secondaryContainer = SaloSecondaryContainerDark,
    onSecondaryContainer = SaloOnSecondaryContainerDark,
    tertiary = SaloTertiaryDark,
    onTertiary = SaloOnTertiaryDark,
    tertiaryContainer = SaloTertiaryContainerDark,
    onTertiaryContainer = SaloOnTertiaryContainerDark,
    background = SaloBackgroundDark,
    onBackground = SaloOnBackgroundDark,
    surface = SaloSurfaceDark,
    onSurface = SaloOnSurfaceDark,
    surfaceVariant = SaloSurfaceContainerDark,
    onSurfaceVariant = SaloOnSurfaceVariantDark,
    surfaceContainerLowest = SaloSurfaceContainerLowestDark,
    surfaceContainerLow = SaloSurfaceContainerLowDark,
    surfaceContainer = SaloSurfaceContainerDark,
    surfaceContainerHigh = SaloSurfaceContainerHighDark,
    outline = SaloOutlineDark,
    outlineVariant = SaloOutlineVariantDark,
    error = SaloErrorDark,
    onError = SaloOnErrorDark,
    errorContainer = SaloErrorContainerDark,
    onErrorContainer = SaloOnErrorContainerDark
)

private val LightColorScheme = lightColorScheme(
    primary = SaloPrimaryLight,
    onPrimary = SaloOnPrimaryLight,
    primaryContainer = SaloPrimaryContainerLight,
    onPrimaryContainer = SaloOnPrimaryContainerLight,
    secondary = SaloSecondaryLight,
    onSecondary = SaloOnSecondaryLight,
    secondaryContainer = SaloSecondaryContainerLight,
    onSecondaryContainer = SaloOnSecondaryContainerLight,
    tertiary = SaloTertiaryLight,
    onTertiary = SaloOnTertiaryLight,
    tertiaryContainer = SaloTertiaryContainerLight,
    onTertiaryContainer = SaloOnTertiaryContainerLight,
    background = SaloBackgroundLight,
    onBackground = SaloOnBackgroundLight,
    surface = SaloSurfaceLight,
    onSurface = SaloOnSurfaceLight,
    surfaceVariant = SaloSurfaceContainerLight,
    onSurfaceVariant = SaloOnSurfaceVariantLight,
    surfaceContainerLowest = SaloSurfaceContainerLowestLight,
    surfaceContainerLow = SaloSurfaceContainerLowLight,
    surfaceContainer = SaloSurfaceContainerLight,
    surfaceContainerHigh = SaloSurfaceContainerHighLight,
    outline = SaloOutlineLight,
    outlineVariant = SaloOutlineVariantLight,
    error = SaloErrorLight,
    onError = SaloOnErrorLight,
    errorContainer = SaloErrorContainerLight,
    onErrorContainer = SaloOnErrorContainerLight
)

val LifeLedgerShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun LifeLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentPalette: AccentPalette = AccentPalette.SALO_PURPLE,
    fontScale: FontScaleOption = FontScaleOption.NORMAL,
    content: @Composable () -> Unit
) {
    val baseScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val colorScheme = when (accentPalette) {
        AccentPalette.SALO_PURPLE,
        AccentPalette.EMERALD -> baseScheme
        AccentPalette.VIOLET -> if (darkTheme) {
            baseScheme.copy(
                primary = Color(0xFFCBB2F5),
                onPrimary = Color(0xFF331B5E),
                primaryContainer = Color(0xFF472F73),
                onPrimaryContainer = Color(0xFFEBDCFF),
                secondary = Color(0xFFC5BBD6),
                secondaryContainer = Color(0xFF352E42),
                onSecondaryContainer = Color(0xFFE6DFF2)
            )
        } else {
            baseScheme.copy(
                primary = Color(0xFF6B4EA0),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFEBE2FB),
                onPrimaryContainer = Color(0xFF28124D),
                secondary = Color(0xFF695E7A),
                secondaryContainer = Color(0xFFEDE8F5),
                onSecondaryContainer = Color(0xFF241B33)
            )
        }
        AccentPalette.OCEAN -> if (darkTheme) {
            baseScheme.copy(
                primary = Color(0xFFB8B6FF),
                onPrimary = Color(0xFF201D6E),
                primaryContainer = Color(0xFF343182),
                onPrimaryContainer = Color(0xFFE6E5FF),
                secondary = Color(0xFFC0BFE0),
                secondaryContainer = Color(0xFF2A2948),
                onSecondaryContainer = Color(0xFFE4E3F6)
            )
        } else {
            baseScheme.copy(
                primary = Color(0xFF6260B8),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE8E7FA),
                onPrimaryContainer = Color(0xFF1D1B54),
                secondary = Color(0xFF5D5B80),
                secondaryContainer = Color(0xFFECEBF5),
                onSecondaryContainer = Color(0xFF1F1E38)
            )
        }
        AccentPalette.MONOCHROME -> if (darkTheme) {
            baseScheme.copy(
                primary = Color(0xFFD5CEDF),
                onPrimary = Color(0xFF261F30),
                primaryContainer = Color(0xFF3B3347),
                onPrimaryContainer = Color(0xFFEEE9F5),
                secondary = Color(0xFFBDB5C9),
                secondaryContainer = Color(0xFF2E2836),
                onSecondaryContainer = Color(0xFFE5DFED)
            )
        } else {
            baseScheme.copy(
                primary = Color(0xFF5D5470),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFEDE8F5),
                onPrimaryContainer = Color(0xFF221C2E),
                secondary = Color(0xFF6F6680),
                secondaryContainer = Color(0xFFF2EFF7),
                onSecondaryContainer = Color(0xFF262030)
            )
        }
        AccentPalette.AMETHYST -> if (darkTheme) {
            baseScheme.copy(
                primary = Color(0xFFE0B3F8),
                onPrimary = Color(0xFF471663),
                primaryContainer = Color(0xFF612B7E),
                onPrimaryContainer = Color(0xFFF5DCFF),
                secondary = Color(0xFFD4BADF),
                secondaryContainer = Color(0xFF3E2D47),
                onSecondaryContainer = Color(0xFFEEE0F5)
            )
        } else {
            baseScheme.copy(
                primary = Color(0xFF8A3FA8),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFF2DDFB),
                onPrimaryContainer = Color(0xFF330A47),
                secondary = Color(0xFF72577D),
                secondaryContainer = Color(0xFFF2E8F6),
                onSecondaryContainer = Color(0xFF291731)
            )
        }
        AccentPalette.GOLD -> if (darkTheme) {
            baseScheme.copy(
                primary = Color(0xFFE8C19B),
                onPrimary = Color(0xFF4A2810),
                primaryContainer = Color(0xFF5E3920),
                onPrimaryContainer = Color(0xFFFCE8D5),
                secondary = Color(0xFFD9C0CE),
                secondaryContainer = Color(0xFF3D2E38),
                onSecondaryContainer = Color(0xFFF3E4ED)
            )
        } else {
            baseScheme.copy(
                primary = Color(0xFF9F70A8),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFF6E8F8),
                onPrimaryContainer = Color(0xFF38163F),
                secondary = Color(0xFF7A5D80),
                secondaryContainer = Color(0xFFF3EBF5),
                onSecondaryContainer = Color(0xFF2C1930)
            )
        }
    }
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale * fontScale.scaleFactor
    )

    CompositionLocalProvider(
        LocalSemanticColors provides semanticColors,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LifeLedgerTypography,
            shapes = LifeLedgerShapes,
            content = content
        )
    }
}
