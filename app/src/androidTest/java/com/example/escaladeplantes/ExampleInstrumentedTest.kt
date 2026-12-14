package com.example.escaladeplantes

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4

import org.junit.Test
import org.junit.runner.RunWith

import org.junit.Assert.*

/**
 * Instrumented test, which will execute on an Android device.
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @Test
    fun useAppContext() {
        // Context of the app under test.
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.example.escaladeplantes", appContext.packageName)
    }

    @Test
    fun declaresCiclumeBrand() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("Ciclume", context.applicationInfo.loadLabel(context.packageManager).toString())
        assertEquals("Seu tempo, no seu ritmo.", context.getString(R.string.brand_slogan))
    }
}
