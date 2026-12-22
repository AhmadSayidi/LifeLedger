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
import androidx.compose.ui.unit.dp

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
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LifeLedgerTypography,
            shapes = LifeLedgerShapes,
            content = content
        )
    }
}
