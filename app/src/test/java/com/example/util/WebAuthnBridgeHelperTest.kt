package com.example.util

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigInteger
import java.nio.ByteBuffer
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WebAuthnBridgeHelperTest {

    @Test
    fun `encodeCoseEc2P256Key produces exact canonical CTAP2 COSE map`() {
        val x = ByteArray(32) { (it + 1).toByte() }
        val y = ByteArray(32) { (0x40 + it).toByte() }
        val cose = WebAuthnBridgeHelper.encodeCoseEc2P256Key(x, y)

        assertEquals(77, cose.size)
        // Map(5), key 1=2, key 3=-7 (0x26), key -1 (0x20)=1, key -2 (0x21)=bstr(32)
        assertEquals(0xA5.toByte(), cose[0])
        assertEquals(0x01.toByte(), cose[1])
        assertEquals(0x02.toByte(), cose[2])
        assertEquals(0x03.toByte(), cose[3])
        assertEquals(0x26.toByte(), cose[4])
        assertEquals(0x20.toByte(), cose[5])
        assertEquals(0x01.toByte(), cose[6])
        assertEquals(0x21.toByte(), cose[7])
        assertEquals(0x58.toByte(), cose[8])
        assertEquals(0x20.toByte(), cose[9])
        assertArrayEquals(x, cose.copyOfRange(10, 42))
        assertEquals(0x22.toByte(), cose[42])
        assertEquals(0x58.toByte(), cose[43])
        assertEquals(0x20.toByte(), cose[44])
        assertArrayEquals(y, cose.copyOfRange(45, 77))
    }

    @Test
    fun `buildAssertionAuthData encodes rpIdHash UP+UV flags and big-endian signCount`() {
        val rpId = "salam864.shop"
        val authData = WebAuthnBridgeHelper.buildAssertionAuthData(rpId, 7L)

        assertEquals(37, authData.size)
        val expectedHash = MessageDigest.getInstance("SHA-256").digest(rpId.toByteArray(Charsets.UTF_8))
        assertArrayEquals(expectedHash, authData.copyOfRange(0, 32))
        assertEquals(0x05.toByte(), authData[32])
        assertEquals(7, ByteBuffer.wrap(authData, 33, 4).int)
    }

    @Test
    fun `buildAttestationObject wraps none format empty attStmt and authData`() {
        val x = ByteArray(32) { 0x11 }
        val y = ByteArray(32) { 0x22 }
        val credId = ByteArray(32) { 0x33 }
        val authData = WebAuthnBridgeHelper.buildAttestationAuthData("salam864.shop", credId, x, y, 1L)
        val attObj = WebAuthnBridgeHelper.buildAttestationObject(authData)

        // Attestation authData: 32 (rpIdHash) + 1 (flags) + 4 (signCount) + 16 (aaguid) + 2 (len) + 32 (credId) + 77 (COSE) = 164
        assertEquals(164, authData.size)
        assertEquals(0x45.toByte(), authData[32])
        assertEquals(0xA3.toByte(), attObj[0])
        assertTrue(attObj.size > authData.size + 20)
    }

    @Test
    fun `bigIntToFixed32Bytes trims leading sign byte and left-pads short values`() {
        val highBit = BigInteger(1, ByteArray(32) { 0xFF.toByte() })
        val trimmed = WebAuthnBridgeHelper.bigIntToFixed32Bytes(highBit)
        assertEquals(32, trimmed.size)
        assertEquals(0xFF.toByte(), trimmed[0])

        val shortVal = BigInteger.valueOf(0x1234L)
        val padded = WebAuthnBridgeHelper.bigIntToFixed32Bytes(shortVal)
        assertEquals(32, padded.size)
        assertEquals(0x00.toByte(), padded[0])
        assertEquals(0x12.toByte(), padded[30])
        assertEquals(0x34.toByte(), padded[31])
    }

    @Test
    fun `normalizeBase64Url converts standard base64 with padding to unpadded url-safe`() {
        val normalized = WebAuthnBridgeHelper.normalizeBase64Url("abc+/de==")
        assertEquals("abc-_de", normalized)
    }
}
