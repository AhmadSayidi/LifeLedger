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
    income = SagePrimaryLight,
    incomeContainer = SagePrimaryContainerLight,
    expense = SageErrorLight,
    expenseContainer = SageErrorContainerLight,
    transfer = TransferBlueLight,
    transferContainer = TransferBlueContainerLight,
    business = SageTertiaryLight,
    businessContainer = SageTertiaryContainerLight
)

private val DarkSemanticColors = SemanticLedgerColors(
    income = SagePrimaryDark,
    incomeContainer = SagePrimaryContainerDark,
    expense = SageErrorDark,
    expenseContainer = SageErrorContainerDark,
    transfer = TransferBlueDark,
    transferContainer = TransferBlueContainerDark,
    business = SageTertiaryDark,
    businessContainer = SageTertiaryContainerDark
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val DarkColorScheme = darkColorScheme(
    primary = SagePrimaryDark,
    onPrimary = SageOnPrimaryDark,
    primaryContainer = SagePrimaryContainerDark,
    onPrimaryContainer = SageOnPrimaryContainerDark,
    secondary = SageSecondaryDark,
    onSecondary = SageOnSecondaryDark,
    secondaryContainer = SageSecondaryContainerDark,
    onSecondaryContainer = SageOnSecondaryContainerDark,
    tertiary = SageTertiaryDark,
    onTertiary = SageOnTertiaryDark,
    tertiaryContainer = SageTertiaryContainerDark,
    onTertiaryContainer = SageOnTertiaryContainerDark,
    background = SageBackgroundDark,
    onBackground = SageOnBackgroundDark,
    surface = SageSurfaceDark,
    onSurface = SageOnSurfaceDark,
    surfaceVariant = SageSurfaceContainerDark,
    onSurfaceVariant = SageOnSurfaceVariantDark,
    surfaceContainerLowest = SageSurfaceContainerLowestDark,
    surfaceContainerLow = SageSurfaceContainerLowDark,
    surfaceContainer = SageSurfaceContainerDark,
    surfaceContainerHigh = SageSurfaceContainerHighDark,
    outline = SageOutlineDark,
    outlineVariant = SageOutlineVariantDark,
    error = SageErrorDark,
    onError = SageOnErrorDark,
    errorContainer = SageErrorContainerDark,
    onErrorContainer = SageOnErrorContainerDark
)

private val LightColorScheme = lightColorScheme(
    primary = SagePrimaryLight,
    onPrimary = SageOnPrimaryLight,
    primaryContainer = SagePrimaryContainerLight,
    onPrimaryContainer = SageOnPrimaryContainerLight,
    secondary = SageSecondaryLight,
    onSecondary = SageOnSecondaryLight,
    secondaryContainer = SageSecondaryContainerLight,
    onSecondaryContainer = SageOnSecondaryContainerLight,
    tertiary = SageTertiaryLight,
    onTertiary = SageOnTertiaryLight,
    tertiaryContainer = SageTertiaryContainerLight,
    onTertiaryContainer = SageOnTertiaryContainerLight,
    background = SageBackgroundLight,
    onBackground = SageOnBackgroundLight,
    surface = SageSurfaceLight,
    onSurface = SageOnSurfaceLight,
    surfaceVariant = SageSurfaceContainerLight,
    onSurfaceVariant = SageOnSurfaceVariantLight,
    surfaceContainerLowest = SageSurfaceContainerLowestLight,
    surfaceContainerLow = SageSurfaceContainerLowLight,
    surfaceContainer = SageSurfaceContainerLight,
    surfaceContainerHigh = SageSurfaceContainerHighLight,
    outline = SageOutlineLight,
    outlineVariant = SageOutlineVariantLight,
    error = SageErrorLight,
    onError = SageOnErrorLight,
    errorContainer = SageErrorContainerLight,
    onErrorContainer = SageOnErrorContainerLight
)

val LifeLedgerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LifeLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentPalette: AccentPalette = AccentPalette.EMERALD,
    fontScale: FontScaleOption = FontScaleOption.NORMAL,
    content: @Composable () -> Unit
) {
    val baseScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val colorScheme = when (accentPalette) {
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
                primary = Color(0xFF8CC8EE),
                onPrimary = Color(0xFF00344D),
                primaryContainer = Color(0xFF0F4A69),
                onPrimaryContainer = Color(0xFFCFEAFF),
                secondary = Color(0xFFA9C5D6),
                secondaryContainer = Color(0xFF243642),
                onSecondaryContainer = Color(0xFFD7E8F3)
            )
        } else {
            baseScheme.copy(
                primary = Color(0xFF28668F),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFD8ECF8),
                onPrimaryContainer = Color(0xFF0B2E46),
                secondary = Color(0xFF4F6778),
                secondaryContainer = Color(0xFFE3EDF3),
                onSecondaryContainer = Color(0xFF152836)
            )
        }
        AccentPalette.MONOCHROME -> if (darkTheme) {
            baseScheme.copy(
                primary = Color(0xFFD5D9DC),
                onPrimary = Color(0xFF1E2225),
                primaryContainer = Color(0xFF363C40),
                onPrimaryContainer = Color(0xFFECEFF1),
                secondary = Color(0xFFB8BEC2),
                secondaryContainer = Color(0xFF2B3033),
                onSecondaryContainer = Color(0xFFE1E5E8)
            )
        } else {
            baseScheme.copy(
                primary = Color(0xFF3F454A),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE4E7EA),
                onPrimaryContainer = Color(0xFF191D20),
                secondary = Color(0xFF5D6469),
                secondaryContainer = Color(0xFFECEDEF),
                onSecondaryContainer = Color(0xFF222629)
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
                primary = Color(0xFFF0C674),
                onPrimary = Color(0xFF422C00),
                primaryContainer = Color(0xFF5E4100),
                onPrimaryContainer = Color(0xFFFFE1A6),
                secondary = Color(0xFFD9C5A0),
                secondaryContainer = Color(0xFF3D3422),
                onSecondaryContainer = Color(0xFFF3E6CC)
            )
        } else {
            baseScheme.copy(
                primary = Color(0xFFB07D2B),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFBE9C6),
                onPrimaryContainer = Color(0xFF3B2600),
                secondary = Color(0xFF766242),
                secondaryContainer = Color(0xFFF4ECDE),
                onSecondaryContainer = Color(0xFF2B200E)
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
