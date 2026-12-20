package io.github.iamqwert.hypergreeze.mcu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM tests for the vendored Material Color Utilities math.
 * Golden-style checks: lock HCT round-trips and scheme roles so refactors
 * cannot silently drift the palette.
 */
class McuColorTest {

    @Test
    fun hctFromIntRoundTripsBaselinePurple() {
        val argb = 0xFF6750A4.toInt()
        val hct = Hct.fromInt(argb)
        // Material baseline purple: purple hue, mid tone
        assertTrue("hue≈299 was ${hct.hue}", hct.hue > 280 && hct.hue < 320)
        assertTrue("chroma>20 was ${hct.chroma}", hct.chroma > 20)
        assertTrue("tone≈40 was ${hct.tone}", hct.tone > 30 && hct.tone < 50)
        assertEquals(argb, hct.toInt())
    }

    @Test
    fun hctFromSolvesToStableArgb() {
        val hct = Hct.from(298.0, 48.0, 40.0)
        val again = Hct.from(298.0, 48.0, 40.0)
        assertEquals(hct.toInt(), again.toInt())
        assertTrue(hct.hue > 280 && hct.hue < 320)
    }

    @Test
    fun schemeLightPrimaryIsReadableOnSurface() {
        val scheme = Scheme.create(
            0xFF6750A4.toInt(),
            Scheme.Variant.TONAL_SPOT,
            false,
            Scheme.Spec.SPEC_2025
        )
        // Light theme: primary is a mid/dark accent, surface is near-white
        assertTrue("surface bright", (scheme.surface ushr 16 and 0xFF) > 200)
        assertTrue("primary not white", (scheme.primary ushr 16 and 0xFF) < 200)
        assertTrue("onPrimary defined", scheme.onPrimary != 0)
    }

    @Test
    fun schemeDarkSurfaceIsNearBlack() {
        val scheme = Scheme.create(
            0xFF6750A4.toInt(),
            Scheme.Variant.TONAL_SPOT,
            true,
            Scheme.Spec.SPEC_2021
        )
        val r = scheme.surface ushr 16 and 0xFF
        val g = scheme.surface ushr 8 and 0xFF
        val b = scheme.surface and 0xFF
        assertTrue("dark surface should be dim, was $scheme.surface", r < 80 && g < 80 && b < 80)
    }

    @Test
    fun tonalPaletteToneIsMonotonic() {
        val p = TonalPalette.fromHueAndChroma(280.0, 40.0)
        val t40 = p.tone(40.0)
        val t80 = p.tone(80.0)
        // Higher tone is lighter (higher average RGB)
        fun lum(c: Int) = ((c ushr 16 and 0xFF) + (c ushr 8 and 0xFF) + (c and 0xFF))
        assertTrue("t80 should be lighter than t40", lum(t80) > lum(t40))
    }

    @Test
    fun yellowTone99UsesAveragedArgb() {
        // Hue in yellow band (105..125): tone 99 special-cases to average of 98/100
        val p = TonalPalette.fromHueAndChroma(115.0, 20.0)
        val t99 = p.tone(99.0)
        val t98 = p.tone(98.0)
        val t100 = p.tone(100.0)
        fun ch(c: Int) = (c and 0xFF)
        // Blue channel of 99 is roughly the average of 98 and 100
        val expected = ((ch(t98) + ch(t100)) / 2f).toInt()
        assertTrue(
            "blue t99≈avg was ${ch(t99)} expected≈$expected",
            Math.abs(ch(t99) - expected) <= 1
        )
    }

    /**
     * Every role the app resolves, in [Scheme] field order. These values come from the upstream
     * Java implementation at `e7dd2e6` (Phone platform, contrast 0, single source unless listed),
     * generated with a small driver against `java/` in that revision.
     */
    private fun assertRoles(scheme: Scheme, label: String, expected: List<Int>) {
        val actual = listOf(
            scheme.primary, scheme.onPrimary, scheme.primaryContainer, scheme.onPrimaryContainer,
            scheme.secondary, scheme.onSecondary, scheme.secondaryContainer,
            scheme.onSecondaryContainer,
            scheme.tertiary, scheme.onTertiary, scheme.tertiaryContainer,
            scheme.onTertiaryContainer,
            scheme.surface, scheme.surfaceDim, scheme.surfaceBright,
            scheme.surfaceContainerLowest, scheme.surfaceContainerLow,
            scheme.surfaceContainer, scheme.surfaceContainerHigh,
            scheme.surfaceContainerHighest, scheme.onSurface, scheme.surfaceVariant,
            scheme.onSurfaceVariant, scheme.outline, scheme.outlineVariant,
            scheme.inversePrimary, scheme.inverseSurface, scheme.inverseOnSurface,
            scheme.error, scheme.onError, scheme.errorContainer, scheme.onErrorContainer
        )
        assertEquals("$label role count", expected.size, actual.size)
        expected.forEachIndexed { index, value ->
            assertEquals(
                "$label role #$index",
                "0x" + value.toUInt().toString(16),
                "0x" + actual[index].toUInt().toString(16)
            )
        }
    }

    @Test
    fun phoneSchemesMatchUpstreamGolden() {
        assertRoles(
            Scheme.create(
                0xFF6750A4.toInt(),
                Scheme.Variant.TONAL_SPOT,
                false,
                Scheme.Spec.SPEC_2021
            ),
            "TONAL_SPOT_2021_LIGHT",
            listOf(
                0xFF65558F.toInt(), 0xFFFFFFFF.toInt(), 0xFFE9DDFF.toInt(), 0xFF4D3D75.toInt(), 0xFF625B71.toInt(), 0xFFFFFFFF.toInt(), 0xFFE8DEF8.toInt(), 0xFF4A4458.toInt(),
                0xFF7E5260.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFD9E3.toInt(), 0xFF633B48.toInt(), 0xFFFDF7FF.toInt(), 0xFFDED8E0.toInt(), 0xFFFDF7FF.toInt(), 0xFFFFFFFF.toInt(),
                0xFFF8F2FA.toInt(), 0xFFF2ECF4.toInt(), 0xFFECE6EE.toInt(), 0xFFE6E0E9.toInt(), 0xFF1D1B20.toInt(), 0xFFE7E0EB.toInt(), 0xFF49454E.toInt(), 0xFF7A757F.toInt(),
                0xFFCAC4CF.toInt(), 0xFFCFBDFE.toInt(), 0xFF322F35.toInt(), 0xFFF5EFF7.toInt(), 0xFFBA1A1A.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFDAD6.toInt(), 0xFF93000A.toInt(),
            )
        )

        assertRoles(
            Scheme.create(
                0xFF6750A4.toInt(),
                Scheme.Variant.TONAL_SPOT,
                true,
                Scheme.Spec.SPEC_2025
            ),
            "TONAL_SPOT_2025_DARK",
            listOf(
                0xFFCDC0EC.toInt(), 0xFF443A5F.toInt(), 0xFF574D72.toInt(), 0xFFE9DEFF.toInt(), 0xFFCBC2DB.toInt(), 0xFF433D51.toInt(), 0xFF3E384C.toInt(), 0xFFC4BBD4.toInt(),
                0xFFFFCFEF.toInt(), 0xFF69415F.toInt(), 0xFFF4BFE3.toInt(), 0xFF5F3956.toInt(), 0xFF0F0D12.toInt(), 0xFF0F0D12.toInt(), 0xFF2E2B34.toInt(), 0xFF000000.toInt(),
                0xFF141218.toInt(), 0xFF1B181F.toInt(), 0xFF211E26.toInt(), 0xFF27242D.toInt(), 0xFFEAE3EF.toInt(), 0xFF27242D.toInt(), 0xFFAEA9B4.toInt(), 0xFF78737E.toInt(),
                0xFF4A4650.toInt(), 0xFF645980.toInt(), 0xFFFDF7FE.toInt(), 0xFF575459.toInt(), 0xFFF97386.toInt(), 0xFF490013.toInt(), 0xFF871C34.toInt(), 0xFFFF97A3.toInt(),
            )
        )

        assertRoles(
            Scheme.create(
                0xFF6750A4.toInt(),
                Scheme.Variant.TONAL_SPOT,
                false,
                Scheme.Spec.SPEC_2026
            ),
            "TONAL_SPOT_2026_LIGHT",
            listOf(
                0xFF655789.toInt(), 0xFFFDF7FF.toInt(), 0xFFD4C3FD.toInt(), 0xFF493C6C.toInt(), 0xFF625C71.toInt(), 0xFFFDF7FF.toInt(), 0xFFE8DEF8.toInt(), 0xFF554F63.toInt(),
                0xFF7B5270.toInt(), 0xFFFFF7F9.toInt(), 0xFFF4BFE3.toInt(), 0xFF5F3956.toInt(), 0xFFFDF7FE.toInt(), 0xFFDED8E4.toInt(), 0xFFFDF7FE.toInt(), 0xFFFFFFFF.toInt(),
                0xFFF8F1FA.toInt(), 0xFFF2ECF5.toInt(), 0xFFECE6F0.toInt(), 0xFFE7E0EC.toInt(), 0xFF34313A.toInt(), 0xFFE7E0EC.toInt(), 0xFF615D68.toInt(), 0xFF7D7983.toInt(),
                0xFFB5B0BB.toInt(), 0xFFD4C3FD.toInt(), 0xFF0F0D12.toInt(), 0xFFA09BA1.toInt(), 0xFFA8364B.toInt(), 0xFFFFF7F7.toInt(), 0xFFF97386.toInt(), 0xFF6E0523.toInt(),
            )
        )

        assertRoles(
            Scheme.create(
                0xFF6750A4.toInt(),
                Scheme.Variant.EXPRESSIVE,
                false,
                Scheme.Spec.SPEC_2025
            ),
            "EXPRESSIVE_2025_LIGHT",
            listOf(
                0xFF6850A5.toInt(), 0xFFFDF7FF.toInt(), 0xFFCAB6FF.toInt(), 0xFF442C7F.toInt(), 0xFF4D6645.toInt(), 0xFFEBFFE0.toInt(), 0xFFD3F1C7.toInt(), 0xFF435B3C.toInt(),
                0xFF376B21.toInt(), 0xFFECFFDC.toInt(), 0xFFC2FFA2.toInt(), 0xFF31641B.toInt(), 0xFFFFF7FF.toInt(), 0xFFE9D1FF.toInt(), 0xFFFFF7FF.toInt(), 0xFFFFFFFF.toInt(),
                0xFFFBF0FF.toInt(), 0xFFF7E9FF.toInt(), 0xFFF3E2FF.toInt(), 0xFFEFDBFF.toInt(), 0xFF3D2A51.toInt(), 0xFFEFDBFF.toInt(), 0xFF6B5681.toInt(), 0xFF88729E.toInt(),
                0xFFC1A8D8.toInt(), 0xFFBBA2FE.toInt(), 0xFF130A1E.toInt(), 0xFFA697B2.toInt(), 0xFFAC3149.toInt(), 0xFFFFF7F7.toInt(), 0xFFF76A80.toInt(), 0xFF68001F.toInt(),
            )
        )

        assertRoles(
            Scheme.create(
                0xFF6750A4.toInt(),
                Scheme.Variant.VIBRANT,
                true,
                Scheme.Spec.SPEC_2021
            ),
            "VIBRANT_2021_DARK",
            listOf(
                0xFFCFBCFF.toInt(), 0xFF3A0092.toInt(), 0xFF5400CC.toInt(), 0xFFE9DDFF.toInt(), 0xFFD7BEE4.toInt(), 0xFF3B2948.toInt(), 0xFF523F5F.toInt(), 0xFFF3DAFF.toInt(),
                0xFFE8B7E7.toInt(), 0xFF462349.toInt(), 0xFF5F3961.toInt(), 0xFFFFD6FC.toInt(), 0xFF15121C.toInt(), 0xFF15121C.toInt(), 0xFF3B3743.toInt(), 0xFF0F0D16.toInt(),
                0xFF1D1A24.toInt(), 0xFF211E28.toInt(), 0xFF2C2833.toInt(), 0xFF37333E.toInt(), 0xFFE7E0EF.toInt(), 0xFF494453.toInt(), 0xFFCBC3D5.toInt(), 0xFF948E9F.toInt(),
                0xFF494453.toInt(), 0xFF6F19FF.toInt(), 0xFFE7E0EF.toInt(), 0xFF322F3A.toInt(), 0xFFFFB4AB.toInt(), 0xFF690005.toInt(), 0xFF93000A.toInt(), 0xFFFFDAD6.toInt(),
            )
        )

        assertRoles(
            Scheme.create(
                0xFF6750A4.toInt(),
                Scheme.Variant.CONTENT,
                false,
                Scheme.Spec.SPEC_2021
            ),
            "CONTENT_2021_LIGHT",
            listOf(
                0xFF4F378A.toInt(), 0xFFFFFFFF.toInt(), 0xFF6750A4.toInt(), 0xFFE0D2FF.toInt(), 0xFF63597C.toInt(), 0xFFFFFFFF.toInt(), 0xFFE1D4FD.toInt(), 0xFF645A7D.toInt(),
                0xFF762A5B.toInt(), 0xFFFFFFFF.toInt(), 0xFF924274.toInt(), 0xFFFFCAE5.toInt(), 0xFFFDF7FF.toInt(), 0xFFDED8E0.toInt(), 0xFFFDF7FF.toInt(), 0xFFFFFFFF.toInt(),
                0xFFF8F2FA.toInt(), 0xFFF2ECF4.toInt(), 0xFFECE6EE.toInt(), 0xFFE6E0E9.toInt(), 0xFF1D1B20.toInt(), 0xFFE7E0EE.toInt(), 0xFF494551.toInt(), 0xFF7A7582.toInt(),
                0xFFCBC4D2.toInt(), 0xFFCFBCFF.toInt(), 0xFF322F35.toInt(), 0xFFF5EFF7.toInt(), 0xFFBA1A1A.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFDAD6.toInt(), 0xFF93000A.toInt(),
            )
        )

        assertRoles(
            Scheme.create(
                0xFF6750A4.toInt(),
                Scheme.Variant.CMF,
                false,
                Scheme.Spec.SPEC_2026
            ),
            "CMF_2026_LIGHT_SINGLE",
            listOf(
                0xFF5B4497.toInt(), 0xFFEADEFF.toInt(), 0xFF6750A4.toInt(), 0xFFFCF6FF.toInt(), 0xFF645A7D.toInt(), 0xFFFDF7FF.toInt(), 0xFFDED1FA.toInt(), 0xFF4F4667.toInt(),
                0xFF594982.toInt(), 0xFFEADEFF.toInt(), 0xFF65558F.toInt(), 0xFFFCF6FF.toInt(), 0xFFFDF7FF.toInt(), 0xFFDFD6F0.toInt(), 0xFFFDF7FF.toInt(), 0xFFFFFFFF.toInt(),
                0xFFF8F1FF.toInt(), 0xFFF3EAFF.toInt(), 0xFFEDE4FB.toInt(), 0xFFE8DEF9.toInt(), 0xFF352F43.toInt(), 0xFFE8DEF9.toInt(), 0xFF625C72.toInt(), 0xFF7E778E.toInt(),
                0xFFB7AEC7.toInt(), 0xFFBBA2FD.toInt(), 0xFF100B1D.toInt(), 0xFFA09BA8.toInt(), 0xFF9F3F47.toInt(), 0xFFFFF7F6.toInt(), 0xFFFA868D.toInt(), 0xFF580817.toInt(),
            )
        )

        assertRoles(
            Scheme.create(
                listOf(0xFF6750A4.toInt(), 0xFF006A6A.toInt()),
                Scheme.Variant.CMF,
                false,
                Scheme.Spec.SPEC_2026
            ),
            "CMF_2026_LIGHT_DUAL",
            listOf(
                0xFF5B4497.toInt(), 0xFFEADEFF.toInt(), 0xFF6750A4.toInt(), 0xFFFCF6FF.toInt(), 0xFF645A7D.toInt(), 0xFFFDF7FF.toInt(), 0xFFDED1FA.toInt(), 0xFF4F4667.toInt(),
                0xFF005D5D.toInt(), 0xFFA1F2F1.toInt(), 0xFF006A6A.toInt(), 0xFFDDFFFE.toInt(), 0xFFFDF7FF.toInt(), 0xFFDFD6F0.toInt(), 0xFFFDF7FF.toInt(), 0xFFFFFFFF.toInt(),
                0xFFF8F1FF.toInt(), 0xFFF3EAFF.toInt(), 0xFFEDE4FB.toInt(), 0xFFE8DEF9.toInt(), 0xFF352F43.toInt(), 0xFFE8DEF9.toInt(), 0xFF625C72.toInt(), 0xFF7E778E.toInt(),
                0xFFB7AEC7.toInt(), 0xFFBBA2FD.toInt(), 0xFF100B1D.toInt(), 0xFFA09BA8.toInt(), 0xFF9F3F47.toInt(), 0xFFFFF7F6.toInt(), 0xFFFA868D.toInt(), 0xFF580817.toInt(),
            )
        )

        assertRoles(
            Scheme.create(
                listOf(0xFF6750A4.toInt(), 0xFF006A6A.toInt()),
                Scheme.Variant.CMF,
                true,
                Scheme.Spec.SPEC_2026
            ),
            "CMF_2026_DARK_DUAL",
            listOf(
                0xFFA890E9.toInt(), 0xFF270762.toInt(), 0xFF6750A4.toInt(), 0xFFFCF6FF.toInt(), 0xFFA398BE.toInt(), 0xFF231B3A.toInt(), 0xFF342B4B.toInt(), 0xFFB6AAD2.toInt(),
                0xFF5AABAA.toInt(), 0xFF002525.toInt(), 0xFF006A6A.toInt(), 0xFFDDFFFE.toInt(), 0xFF0F0D16.toInt(), 0xFF0F0D16.toInt(), 0xFF2F293D.toInt(), 0xFF000000.toInt(),
                0xFF15111E.toInt(), 0xFF1B1726.toInt(), 0xFF221D2D.toInt(), 0xFF282336.toInt(), 0xFFEBE1FC.toInt(), 0xFF282336.toInt(), 0xFFB0A7C0.toInt(), 0xFF797289.toInt(),
                0xFF4B455A.toInt(), 0xFF6750A4.toInt(), 0xFFFDF7FF.toInt(), 0xFF57535F.toInt(), 0xFFFA868D.toInt(), 0xFF580817.toInt(), 0xFF4C000F.toInt(), 0xFFEF7E84.toInt(),
            )
        )
    }

    @Test
    fun fixedRolesResolveFromTheCurrentSeed() {
        val seed = 0xFF6750A4.toInt()
        val otherSeed = 0xFF006A6A.toInt()
        val light = Scheme.create(seed, Scheme.Variant.TONAL_SPOT, false, Scheme.Spec.SPEC_2025)
        val other = Scheme.create(otherSeed, Scheme.Variant.TONAL_SPOT, false, Scheme.Spec.SPEC_2025)
        listOf(
            light.primaryFixed,
            light.primaryFixedDim,
            light.onPrimaryFixed,
            light.onPrimaryFixedVariant,
            light.secondaryFixed,
            light.secondaryFixedDim,
            light.onSecondaryFixed,
            light.onSecondaryFixedVariant,
            light.tertiaryFixed,
            light.tertiaryFixedDim,
            light.onTertiaryFixed,
            light.onTertiaryFixedVariant,
        ).forEach { assertTrue(it != 0) }
        assertTrue(light.primaryFixed != other.primaryFixed)
        assertTrue(light.secondaryFixed != other.secondaryFixed)
        assertTrue(light.tertiaryFixed != other.tertiaryFixed)
    }

    @Test
    fun cmfDualSourceUsesSecondSeedForTertiary() {
        val first = Hct.fromInt(0xFF6750A4.toInt())
        val second = Hct.fromInt(0xFF006A6A.toInt())
        val dual = Scheme.create(
            listOf(0xFF6750A4.toInt(), 0xFF006A6A.toInt()),
            Scheme.Variant.CMF,
            false,
            Scheme.Spec.SPEC_2026
        )
        assertEquals(first.hue, dual.primaryPalette.hue, 1e-4)
        assertEquals(second.hue, dual.tertiaryPalette.hue, 1e-4)
        assertEquals(second.chroma, dual.tertiaryPalette.chroma, 1e-4)
        // A repeated second seed collapses to the single-seed rule (three quarters chroma).
        val repeated = Scheme.create(
            listOf(0xFF6750A4.toInt(), 0xFF6750A4.toInt()),
            Scheme.Variant.CMF,
            false,
            Scheme.Spec.SPEC_2026
        )
        val single = Scheme.create(
            0xFF6750A4.toInt(),
            Scheme.Variant.CMF,
            false,
            Scheme.Spec.SPEC_2026
        )
        assertEquals(single.tertiaryPalette.hue, repeated.tertiaryPalette.hue, 1e-4)
        assertEquals(single.tertiaryPalette.chroma, repeated.tertiaryPalette.chroma, 1e-4)
    }
}
