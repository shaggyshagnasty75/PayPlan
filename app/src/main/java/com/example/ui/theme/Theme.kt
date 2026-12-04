package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class PayPlanSemanticColors(
    val payday: Color,
    val paydayContainer: Color,
    val onPaydayContainer: Color,
    val billRed: Color,
    val billRedContainer: Color,
    val onBillRedContainer: Color,
    val todoBlue: Color,
    val todoBlueContainer: Color,
    val shoppingTeal: Color,
    val shoppingTealContainer: Color,
    val reminderAmber: Color,
    val reminderAmberContainer: Color,
    val notePlum: Color,
    val notePlumContainer: Color,
)

val LocalPayPlanColors = staticCompositionLocalOf {
    PayPlanSemanticColors(
        payday = PaydayGreen,
        paydayContainer = PaydayGreenLightContainer,
        onPaydayContainer = PaydayGreenOnContainer,
        billRed = BillRed,
        billRedContainer = BillRedLightContainer,
        onBillRedContainer = BillRedOnContainer,
        todoBlue = TodoSlate,
        todoBlueContainer = TodoSlateLightContainer,
        shoppingTeal = ShoppingTeal,
        shoppingTealContainer = ShoppingTealLightContainer,
        reminderAmber = ReminderAmber,
        reminderAmberContainer = ReminderAmberLightContainer,
        notePlum = NotePlum,
        notePlumContainer = NotePlumLightContainer,
    )
}

private val LightColorScheme = lightColorScheme(
    primary = PaydayGreen,
    onPrimary = Color.White,
    primaryContainer = PaydayGreenLightContainer,
    onPrimaryContainer = PaydayGreenOnContainer,
    secondary = TodoSlate,
    onSecondary = Color.White,
    secondaryContainer = TodoSlateLightContainer,
    onSecondaryContainer = TodoSlateOnContainer,
    tertiary = ReminderAmber,
    onTertiary = Color.White,
    tertiaryContainer = ReminderAmberLightContainer,
    onTertiaryContainer = ReminderAmberOnContainer,
    error = BillRed,
    onError = Color.White,
    errorContainer = BillRedLightContainer,
    onErrorContainer = BillRedOnContainer,
    background = CreamBackground,
    onBackground = InkDark,
    surface = CrispSurface,
    onSurface = InkDark,
    surfaceVariant = StoneSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = LedgerOutline,
)

private val DarkColorScheme = darkColorScheme(
    primary = PaydayGreenDark,
    onPrimary = Color(0xFF003824),
    primaryContainer = PaydayGreenDarkContainer,
    onPrimaryContainer = PaydayGreenDarkOnContainer,
    secondary = TodoSlateDark,
    onSecondary = Color(0xFF0A243D),
    secondaryContainer = TodoSlateDarkContainer,
    onSecondaryContainer = TodoSlateDarkOnContainer,
    tertiary = ReminderAmberDark,
    onTertiary = Color(0xFF3E2200),
    tertiaryContainer = ReminderAmberDarkContainer,
    onTertiaryContainer = ReminderAmberDarkOnContainer,
    error = BillRedDark,
    onError = Color(0xFF560A0A),
    errorContainer = BillRedDarkContainer,
    onErrorContainer = BillRedDarkOnContainer,
    background = DarkBackground,
    onBackground = InkLight,
    surface = DarkSurface,
    onSurface = InkLight,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = InkLightMuted,
    outline = DarkOutline,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun PayPlanTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        PayPlanSemanticColors(
            payday = PaydayGreenDark,
            paydayContainer = PaydayGreenDarkContainer,
            onPaydayContainer = PaydayGreenDarkOnContainer,
            billRed = BillRedDark,
            billRedContainer = BillRedDarkContainer,
            onBillRedContainer = BillRedDarkOnContainer,
            todoBlue = TodoSlateDark,
            todoBlueContainer = TodoSlateDarkContainer,
            shoppingTeal = ShoppingTealDark,
            shoppingTealContainer = ShoppingTealDarkContainer,
            reminderAmber = ReminderAmberDark,
            reminderAmberContainer = ReminderAmberDarkContainer,
            notePlum = NotePlumDark,
            notePlumContainer = NotePlumDarkContainer,
        )
    } else {
        PayPlanSemanticColors(
            payday = PaydayGreen,
            paydayContainer = PaydayGreenLightContainer,
            onPaydayContainer = PaydayGreenOnContainer,
            billRed = BillRed,
            billRedContainer = BillRedLightContainer,
            onBillRedContainer = BillRedOnContainer,
            todoBlue = TodoSlate,
            todoBlueContainer = TodoSlateLightContainer,
            shoppingTeal = ShoppingTeal,
            shoppingTealContainer = ShoppingTealLightContainer,
            reminderAmber = ReminderAmber,
            reminderAmberContainer = ReminderAmberLightContainer,
            notePlum = NotePlum,
            notePlumContainer = NotePlumLightContainer,
        )
    }

    CompositionLocalProvider(LocalPayPlanColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
