package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Before
    fun cleanFirebase() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        FirebaseApp.getApps(ctx).toList().forEach { app ->
            try {
                app.delete()
            } catch (_: Exception) {
            }
        }
    }

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("OK Vision Institute", context.getString(R.string.app_name))
    }

    @Test
    fun `MainActivity launches cleanly when Firebase is not initialized`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNotNull(controller.get())
    }

    @Test
    fun `MainActivity launches cleanly when Firebase is initialized`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder()
                .setApplicationId("1:1091374653637:android:fac4de88ed487d8ac5d0ac")
                .setApiKey("test-api-key")
                .setProjectId("test-project-id")
                .build()
        )
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNotNull(controller.get())
    }
}
