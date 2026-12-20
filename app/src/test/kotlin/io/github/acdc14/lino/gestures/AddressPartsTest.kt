package io.github.acdc14.lino.gestures

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressPartsTest {
    @Test
    fun `what counts as an address`() {
        val addresses =
            listOf(
                "www.ejemplo.com",
                "ejemplo.com",
                "(ejemplo.com/blog).",
                "ejemplo.com:8080",
                "españa.es",
                "http://localhost:3000",
                "ana@mail.ejemplo.com,"
            )
        for (word in addresses) assertTrue(word, AddressParts.isAddress(word))
        val words = listOf("bien-estar", "y/o", "24/7", "3.50", "p.m.", "...", "@ana", "#tema", "a=b", "://", "")
        for (word in words) assertFalse(word, AddressParts.isAddress(word))
    }
}
