package com.b84f2246.luxmeter.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ThemePaletteTest {

    @Test
    fun generatedTonalSpotSchemes_matchOfficialMaterialOrangeSeedValues() {
        assertEquals(Color(0xFF8B5024), LightColorScheme.primary)
        assertEquals(Color(0xFFFFFFFF), LightColorScheme.onPrimary)
        assertEquals(Color(0xFFFFDCC7), LightColorScheme.primaryContainer)
        assertEquals(Color(0xFFFFF1EA), LightColorScheme.surfaceContainerLow)
        assertEquals(Color(0xFFFCEBE2), LightColorScheme.surfaceContainer)
        assertEquals(Color(0xFFD7C3B7), LightColorScheme.outlineVariant)
        assertEquals(Color(0xFF755846), LightColorScheme.secondary)

        assertEquals(Color(0xFFFFB787), DarkColorScheme.primary)
        assertEquals(Color(0xFF502400), DarkColorScheme.onPrimary)
        assertEquals(Color(0xFF6E390E), DarkColorScheme.primaryContainer)
        assertEquals(Color(0xFF19120D), DarkColorScheme.surface)
        assertEquals(Color(0xFF221A15), DarkColorScheme.surfaceContainerLow)
        assertEquals(Color(0xFF261E19), DarkColorScheme.surfaceContainer)
        assertEquals(Color(0xFF52443C), DarkColorScheme.outlineVariant)
    }

    @Test
    fun amoledOnlyBackgroundIsPureBlack_otherSurfacesKeepDarkPalette() {
        assertEquals(Color.Black, AmoledColorScheme.background)
        assertEquals(DarkColorScheme.surface, AmoledColorScheme.surface)
        assertEquals(DarkColorScheme.surfaceVariant, AmoledColorScheme.surfaceVariant)
        assertEquals(DarkColorScheme.surfaceDim, AmoledColorScheme.surfaceDim)
        assertEquals(DarkColorScheme.surfaceBright, AmoledColorScheme.surfaceBright)
        assertEquals(DarkColorScheme.surfaceContainerLowest, AmoledColorScheme.surfaceContainerLowest)
        assertEquals(DarkColorScheme.surfaceContainerLow, AmoledColorScheme.surfaceContainerLow)
        assertEquals(DarkColorScheme.surfaceContainer, AmoledColorScheme.surfaceContainer)
        assertEquals(DarkColorScheme.surfaceContainerHigh, AmoledColorScheme.surfaceContainerHigh)
        assertEquals(DarkColorScheme.surfaceContainerHighest, AmoledColorScheme.surfaceContainerHighest)
        assertNotEquals(Color.Black, AmoledColorScheme.surface)
        assertNotEquals(Color.Black, AmoledColorScheme.surfaceContainerLow)
        assertNotEquals(Color.Black, AmoledColorScheme.surfaceContainer)
    }

    @Test
    fun amoledKeepsAmberAccentsAndReadableText_whileRegularDarkIsNotPureBlack() {
        assertEquals(DarkPrimary, AmoledColorScheme.primary)
        assertEquals(DarkOnSurface, AmoledColorScheme.onSurface)
        assertEquals(DarkOnSurfaceVariant, AmoledColorScheme.onSurfaceVariant)
        assertNotEquals(Color.Black, DarkColorScheme.surface)
        assertNotEquals(Color.Black, DarkColorScheme.surfaceContainerLow)
        assertNotEquals(Color.Black, DarkColorScheme.surfaceContainer)
    }

    @Test
    fun pureBlackBackgroundAppliedToDynamicScheme_keepsAllOtherColors() {
        val dynamicLike = darkColorScheme(
            primary = Color(0xFF00AACC),
            secondary = Color(0xFF88CC44),
            onSurface = Color(0xFFE0F0FF),
            surface = Color(0xFF151B20),
            surfaceContainerLow = Color(0xFF202830)
        )

        val result = dynamicLike.withPureBlackBackground()

        assertEquals(Color.Black, result.background)
        assertEquals(dynamicLike.primary, result.primary)
        assertEquals(dynamicLike.secondary, result.secondary)
        assertEquals(dynamicLike.onSurface, result.onSurface)
        assertEquals(dynamicLike.surface, result.surface)
        assertEquals(dynamicLike.surfaceContainerLow, result.surfaceContainerLow)
        assertEquals(dynamicLike.surfaceContainer, result.surfaceContainer)
    }

    @Test
    fun mainTextAndAccentPairsMeetWcagAaContrast() {
        listOf(
            "light onPrimary/primary" to (LightOnPrimary to LightPrimary),
            "light onPrimaryContainer/primaryContainer" to (LightOnPrimaryContainer to LightPrimaryContainer),
            "light onSecondaryContainer/secondaryContainer" to (LightOnSecondaryContainer to LightSecondaryContainer),
            "light onSurface/surface" to (LightOnSurface to LightSurface),
            "light onSurfaceVariant/surfaceVariant" to (LightOnSurfaceVariant to LightSurfaceVariant),
            "light primary/surface" to (LightPrimary to LightSurface),
            "light error/surface" to (LightError to LightSurface),
            "dark onPrimary/primary" to (DarkOnPrimary to DarkPrimary),
            "dark onPrimaryContainer/primaryContainer" to (DarkOnPrimaryContainer to DarkPrimaryContainer),
            "dark onSecondaryContainer/secondaryContainer" to (DarkOnSecondaryContainer to DarkSecondaryContainer),
            "dark onSurface/surface" to (DarkOnSurface to DarkSurface),
            "dark onSurfaceVariant/surfaceVariant" to (DarkOnSurfaceVariant to DarkSurfaceVariant),
            "dark primary/surface" to (DarkPrimary to DarkSurface),
            "dark error/surface" to (DarkError to DarkSurface)
        ).forEach { (label, pair) ->
            val ratio = contrastRatio(pair.first, pair.second)
            assertTrue("$label contrast $ratio should be >= 4.5", ratio >= 4.5)
        }
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        fun linear(channel: Float): Double {
            val v = channel.toDouble()
            return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(color.red) +
            0.7152 * linear(color.green) +
            0.0722 * linear(color.blue)
    }
}
