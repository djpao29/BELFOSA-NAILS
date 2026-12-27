package com.example

import com.example.util.buildWhatsAppReminderMessage
import com.example.util.buildWhatsAppReminderUrl
import com.example.util.normalizeWhatsAppPhone
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BelfosaWhatsAppReminderTest {

    @Test
    fun `normalizes dominican and international phone numbers`() {
        assertEquals("18095550101", normalizeWhatsAppPhone("809-555-0101"))
        assertEquals("18295551234", normalizeWhatsAppPhone("(829) 555 1234"))
        assertEquals("18495550199", normalizeWhatsAppPhone("+1 849-555-0199"))
        assertEquals("34612345678", normalizeWhatsAppPhone("0034 612 345 678"))
        assertNull(normalizeWhatsAppPhone(""))
        assertNull(normalizeWhatsAppPhone("123"))
    }

    @Test
    fun `reminder message includes full appointment details and optional notes`() {
        val messageWithNotes = buildWhatsAppReminderMessage(
            businessName = "BELFOSA NAILS",
            clientName = "Camila Mendoza",
            serviceName = "Manicura Semipermanente",
            dateIso = "2026-12-23",
            startHour = 15,
            startMinute = 0,
            durationMinutes = 60,
            price = 1200,
            statusLabel = "Confirmada",
            notes = "Tono rosa nude"
        )

        assertTrue(messageWithNotes.contains("Camila Mendoza"))
        assertTrue(messageWithNotes.contains("BELFOSA NAILS"))
        assertTrue(messageWithNotes.contains("Manicura Semipermanente"))
        assertTrue(messageWithNotes.contains("60 min"))
        assertTrue(messageWithNotes.contains("Confirmada"))
        assertTrue(messageWithNotes.contains("RD$ 1,200"))
        assertTrue(messageWithNotes.contains("Tono rosa nude"))
        assertTrue(messageWithNotes.contains("03:00 p. m."))

        val messageWithoutNotes = buildWhatsAppReminderMessage(
            businessName = "BELFOSA NAILS",
            clientName = "Camila Mendoza",
            serviceName = "Manicura Semipermanente",
            dateIso = "2026-12-23",
            startHour = 15,
            startMinute = 0,
            durationMinutes = 60,
            price = 1200,
            statusLabel = "Pendiente",
            notes = "   "
        )
        assertFalse(messageWithoutNotes.contains("Notas:"))
    }

    @Test
    fun `reminder url uses wa me with percent encoded spaces and rejects invalid phone`() {
        val message = "Hola Camila, te esperamos en BELFOSA NAILS"
        val url = buildWhatsAppReminderUrl("809-555-0101", message)
        assertNotNull(url)
        assertTrue(url!!.startsWith("https://wa.me/18095550101?text="))
        assertFalse(url.contains("+"))
        assertTrue(url.contains("%20"))

        val decoded = URLDecoder.decode(url.substringAfter("text="), StandardCharsets.UTF_8.name())
        assertEquals(message, decoded)
        assertNull(buildWhatsAppReminderUrl("sin telefono", message))
    }
}
