package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("FollowX", appName)
  }

  @Test
  fun `meta oauth uri returns null when placeholder app id is used`() {
    val uri = com.example.data.remote.MetaIntegrationClient.buildOfficialOAuthUri("nonce_123")
    org.junit.Assert.assertNull(uri)
  }
}
