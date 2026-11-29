package com.explainer.app.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.explainer.app.i18n.En
import com.explainer.app.i18n.LocalStrings
import com.explainer.app.i18n.Strings

/** Акцент: заголовки слов, иконки озвучки. */
val Accent = Color(0xFFF2B84B)
val Muted = Color(0xFFA3ACBA)

/** Синий цвет кнопок «объяснить»/«отправить» и логотипа. */
val ButtonBlue = Color(0xFF3390EC)
val ButtonBlueDisabled = Color(0xFF2A3F55)

private val DarkColors = darkColorScheme(
    primary = ButtonBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2B5278),        // мои сообщения в чате
    onPrimaryContainer = Color(0xFFF1F5FA),
    secondary = Color(0xFF8CC8FF),               // перевод, названия времён
    onSecondary = Color(0xFF00213A),
    secondaryContainer = Color(0xFF1C3550),
    onSecondaryContainer = Color(0xFFD3E8FF),
    background = Color(0xFF121418),
    onBackground = Color(0xFFECEFF3),
    surface = Color(0xFF121418),
    onSurface = Color(0xFFECEFF3),
    surfaceVariant = Color(0xFF232832),
    onSurfaceVariant = Muted,
    surfaceContainer = Color(0xFF1A1D23),        // карточки, панели ввода
    surfaceContainerHigh = Color(0xFF22262E),    // ответы ИИ в чате
    surfaceContainerHighest = Color(0xFF272C35), // формы слов
    outline = Color(0xFF3A404C),
    outlineVariant = Color(0xFF2C313B),
    error = Color(0xFFFF8A80),
    errorContainer = Color(0xFF3B1A1A),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Composable
fun ExplainerTheme(strings: Strings = En, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors) {
        // Without this, text outside a Surface is black by default.
        CompositionLocalProvider(
            LocalContentColor provides DarkColors.onBackground,
            LocalStrings provides strings,
            content = content,
        )
    }
}
