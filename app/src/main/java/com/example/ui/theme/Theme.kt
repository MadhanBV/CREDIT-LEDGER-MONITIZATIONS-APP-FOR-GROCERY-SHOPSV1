package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ShopKhataColorScheme = lightColorScheme(
    primary = KhataPrimary,
    onPrimary = KhataSurface,
    primaryContainer = KhataPrimarySoft,
    onPrimaryContainer = KhataPrimary,
    secondary = KhataPrimary,
    onSecondary = KhataSurface,
    secondaryContainer = KhataPrimarySoft,
    onSecondaryContainer = KhataText,
    background = KhataBackground,
    onBackground = KhataText,
    surface = KhataSurface,
    onSurface = KhataText,
    surfaceVariant = KhataBackground,
    onSurfaceVariant = KhataMutedText,
    outline = KhataLine,
    outlineVariant = KhataLine,
    error = KhataDue,
    onError = KhataSurface,
    errorContainer = KhataDueSoft,
    onErrorContainer = KhataDue,
)

private val ShopKhataShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

@Composable
fun ShopKhataTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ShopKhataColorScheme,
        typography = ShopKhataTypography,
        shapes = ShopKhataShapes,
        content = content,
    )
}
