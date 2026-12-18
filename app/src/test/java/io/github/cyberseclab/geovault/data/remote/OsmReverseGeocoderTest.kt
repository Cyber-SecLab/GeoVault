package io.github.cyberseclab.geovault.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class OsmReverseGeocoderTest {

    @Test
    fun `parses Chinese country and city with local-language display address`() {
        val zhJson = """
            {
              "display_name": "涩谷区, 东京都, 日本",
              "address": {
                "city": "东京都",
                "country": "日本"
              }
            }
        """.trimIndent()

        val localJson = """
            {
              "display_name": "渋谷スクランブル交差点, 宇田川町, 渋谷区, 東京都, 150-0042, 日本",
              "address": {
                "city": "渋谷区",
                "country": "日本"
              }
            }
        """.trimIndent()

        val geocoder = OsmReverseGeocoder()
        val result = geocoder.parseReverseGeocodeJson(zhJson, localJson)

        assertEquals("日本", result.countryZh)
        assertEquals("东京都", result.cityZh)
        assertEquals("渋谷スクランブル交差点, 宇田川町, 渋谷区, 東京都, 150-0042, 日本", result.localAddress)
    }

    @Test
    fun `falls back to town or state when city is absent`() {
        val zhJson = """
            {
              "display_name": "采尔马特, 瓦莱州, 瑞士",
              "address": {
                "town": "采尔马特",
                "state": "瓦莱州",
                "country": "瑞士"
              }
            }
        """.trimIndent()
        val localJson = """
            {
              "display_name": "Bahnhofstrasse, Zermatt, Wallis, Schweiz"
            }
        """.trimIndent()

        val result = OsmReverseGeocoder().parseReverseGeocodeJson(zhJson, localJson)
        assertEquals("瑞士", result.countryZh)
        assertEquals("采尔马特", result.cityZh)
        assertEquals("Bahnhofstrasse, Zermatt, Wallis, Schweiz", result.localAddress)
    }
}
