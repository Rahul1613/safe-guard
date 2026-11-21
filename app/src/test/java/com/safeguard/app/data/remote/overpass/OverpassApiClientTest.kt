package com.safeguard.app.data.remote.overpass

import android.location.Location
import com.safeguard.app.domain.model.PlaceCategory
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OverpassApiClientTest {

    private lateinit var client: OverpassApiClient

    @Before
    fun setup() {
        mockkStatic(Location::class)
        every { Location.distanceBetween(any(), any(), any(), any(), any()) } answers {
            val floatArray = args[4] as FloatArray
            floatArray[0] = 450f
        }
        client = OverpassApiClient()
    }

    @After
    fun teardown() {
        unmockkStatic(Location::class)
    }

    @Test
    fun `parseOverpassResponse correctly extracts police, hospital, and pharmacy nodes`() {
        val sampleJson = """
            {
              "elements": [
                {
                  "type": "node",
                  "id": 101,
                  "lat": 19.0760,
                  "lon": 72.8777,
                  "tags": {
                    "amenity": "police",
                    "name": "Bandra Police Station",
                    "addr:street": "Hill Road",
                    "addr:city": "Mumbai",
                    "phone": "+91 22 2642 2222"
                  }
                },
                {
                  "type": "node",
                  "id": 102,
                  "lat": 19.0800,
                  "lon": 72.8800,
                  "tags": {
                    "amenity": "hospital",
                    "name": "Lilavati Hospital"
                  }
                },
                {
                  "type": "node",
                  "id": 103,
                  "lat": 19.0820,
                  "lon": 72.8820,
                  "tags": {
                    "amenity": "pharmacy",
                    "name": "Apollo Pharmacy"
                  }
                }
              ]
            }
        """.trimIndent()

        val places = client.parseOverpassResponse(sampleJson, 19.0750, 72.8760)

        assertEquals(3, places.size)

        val police = places.find { it.type == PlaceCategory.POLICE }
        assertNotNull(police)
        assertEquals("Bandra Police Station", police!!.name)
        assertEquals("+91 22 2642 2222", police.phone)
        assertEquals("Hill Road, Mumbai", police.address)

        val hospital = places.find { it.type == PlaceCategory.HOSPITAL }
        assertNotNull(hospital)
        assertEquals("Lilavati Hospital", hospital!!.name)

        val pharmacy = places.find { it.type == PlaceCategory.PHARMACY }
        assertNotNull(pharmacy)
        assertEquals("Apollo Pharmacy", pharmacy!!.name)
    }

    @Test
    fun `parseOverpassResponse fallbacks to default names when place has no name tag`() {
        val sampleJson = """
            {
              "elements": [
                {
                  "type": "node",
                  "id": 201,
                  "lat": 19.0760,
                  "lon": 72.8777,
                  "tags": {
                    "amenity": "police"
                  }
                }
              ]
            }
        """.trimIndent()

        val places = client.parseOverpassResponse(sampleJson, 19.0750, 72.8760)
        assertEquals(1, places.size)
        assertEquals("Police Station", places[0].name)
        assertEquals(PlaceCategory.POLICE, places[0].type)
    }
}
