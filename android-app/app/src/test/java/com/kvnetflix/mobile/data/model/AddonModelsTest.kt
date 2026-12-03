package com.kvnetflix.mobile.data.model

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AddonModelsTest {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    @Test
    fun `parses AddonsListResponse cleanly`() {
        val raw = """
            {
              "addons": [
                {
                  "id": 3,
                  "name": "KV Scraper External Addon",
                  "url": "https://scraper-test.example.org",
                  "description": "Standalone scraper",
                  "version": "1.0.0",
                  "source_count": 2,
                  "enabled": true
                }
              ]
            }
        """.trimIndent()
        val adapter = moshi.adapter(AddonsListResponse::class.java)
        val parsed = adapter.fromJson(raw)!!
        assertEquals(1, parsed.addons.size)
        assertEquals("KV Scraper External Addon", parsed.addons[0].name)
        assertEquals(2, parsed.addons[0].sourceCount)
        assertTrue(parsed.addons[0].enabled)
    }

    @Test
    fun `serializes AddAddonRequest and ToggleAddonRequest cleanly`() {
        val addJson = moshi.adapter(AddAddonRequest::class.java).toJson(AddAddonRequest("https://scraper.example.org"))
        val toggleJson = moshi.adapter(ToggleAddonRequest::class.java).toJson(ToggleAddonRequest(false))
        assertTrue(addJson.contains("https://scraper.example.org"))
        assertTrue(toggleJson.contains("false"))
    }
}
