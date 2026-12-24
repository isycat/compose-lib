package com.isycat.compose.ui

import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import com.isycat.compose.theme.Ditto
import com.isycat.compose.theme.DittoTheme
import com.isycat.compose.theme.Scheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

@OptIn(ExperimentalTestApi::class)
class DittoMaterialTest {
    @Test
    fun materialTakesDittosLookAndLeavesItsPressesAlone() {
        for (scheme in Scheme.entries) runComposeUiTest {
            var outside: Indication? = null
            setContent {
                DittoTheme(scheme) {
                    outside = LocalIndication.current
                    DittoMaterial {
                        assertEquals(Ditto.colors.primary, MaterialTheme.colorScheme.primary)
                        assertEquals(Ditto.colors.surfaceLow, MaterialTheme.colorScheme.surfaceContainerLow)
                        assertEquals(Ditto.type.body, MaterialTheme.typography.bodyMedium)
                        assertSame(outside, LocalIndication.current)
                    }
                }
            }
        }
    }
}
