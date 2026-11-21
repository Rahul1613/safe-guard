package com.safeguard.app.domain.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class PlateOcrScannerTest {

    private lateinit var scanner: PlateOcrScanner

    @Before
    fun setup() {
        scanner = PlateOcrScanner()
    }

    @Test
    fun `extractIndianPlate recognizes standard Indian number plate formats`() {
        // Maharashtra
        val mh = scanner.extractIndianPlate("Vehicle registration: MH 02 AB 1234 on rear bumper")
        assertEquals("MH 02 AB 1234", mh)

        // Delhi
        val dl = scanner.extractIndianPlate("DL 1C AA 1111")
        assertEquals("DL 1C AA 1111", dl)

        // Karnataka
        val ka = scanner.extractIndianPlate("Plate: KA 05 M 9999")
        assertEquals("KA 05 M 9999", ka)

        // Haryana with dashes
        val hr = scanner.extractIndianPlate("Car HR-26-DQ-5555 detected")
        assertEquals("HR 26 DQ 5555", hr)

        // Telangana
        val ts = scanner.extractIndianPlate("TS 09 EA 4321")
        assertEquals("TS 09 EA 4321", ts)
    }

    @Test
    fun `extractIndianPlate returns null on non-plate text`() {
        assertNull(scanner.extractIndianPlate("Hello world, this is a cab"))
        assertNull(scanner.extractIndianPlate("Just some random numbers 12345678"))
        assertNull(scanner.extractIndianPlate("UBER TRIP RECEIPT"))
    }
}
