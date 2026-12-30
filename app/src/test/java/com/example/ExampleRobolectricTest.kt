package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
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
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `aiMetadataCodec round trips web sources and weather card`() {
    val sources = listOf(com.example.ui.screens.ai.AiWebSource("Android Docs", "https://developer.android.com"))
    val decodedSources = com.example.ui.screens.ai.AiMetadataCodec.decodeSources(
      com.example.ui.screens.ai.AiMetadataCodec.encodeSources(sources)
    )
    org.junit.Assert.assertEquals(sources, decodedSources)

    val queries = listOf("latest android news", "weather tokyo")
    val decodedQueries = com.example.ui.screens.ai.AiMetadataCodec.decodeQueries(
      com.example.ui.screens.ai.AiMetadataCodec.encodeQueries(queries)
    )
    org.junit.Assert.assertEquals(queries, decodedQueries)

    val weather = com.example.ui.screens.ai.AiWeatherCardData(
      cityName = "London",
      country = "UK",
      tempCelsius = 14.5,
      condition = "Light rain",
      humidity = 78,
      windSpeedKmh = 18.0,
      rainChancePct = 65,
      uvIndex = 2.0,
      aqiEpaIndex = 1,
      isFromCache = false
    )
    val decodedWeather = com.example.ui.screens.ai.AiMetadataCodec.decodeWeather(
      com.example.ui.screens.ai.AiMetadataCodec.encodeWeather(weather)
    )
    org.junit.Assert.assertEquals(weather, decodedWeather)
  }
}
