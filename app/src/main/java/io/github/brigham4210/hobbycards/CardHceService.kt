package io.github.brigham4210.hobbycards

import android.nfc.cardemulation.HostApduService
import android.os.Bundle

/**
 * Lets this phone act like an NFC tag holding a card, so another phone running
 * HobbyCards can read it with a tap. It only answers while [payload] is set,
 * which happens while a card's share dialog is open.
 *
 * Protocol (the reader side is in [NfcCardReader]):
 *  - SELECT our AID          -> 4-byte big-endian payload length + 9000
 *  - 80 B0 <offset hi> <offset lo> <len>  -> that slice of the payload + 9000
 */
class CardHceService : HostApduService() {

    companion object {
        /** Must match the aid-filter in res/xml/apduservice.xml ("F0" + "HOBBYC"). */
        val AID = byteArrayOf(0xF0.toByte(), 0x48, 0x4F, 0x42, 0x42, 0x59, 0x43)

        const val INS_READ: Byte = 0xB0.toByte()
        const val CLA_PROPRIETARY: Byte = 0x80.toByte()

        /** Offsets are 16-bit, so a card can be at most this many bytes. */
        const val MAX_PAYLOAD = 0xFFFF

        /** The card JSON (UTF-8) to hand out on the next tap, or null to not respond. */
        @Volatile
        var payload: ByteArray? = null

        private val SW_OK = byteArrayOf(0x90.toByte(), 0x00)
        private val SW_NOT_FOUND = byteArrayOf(0x6A, 0x82.toByte())
        private val SW_WRONG_PARAMS = byteArrayOf(0x6B, 0x00)
        private val SW_INS_NOT_SUPPORTED = byteArrayOf(0x6D, 0x00)
    }

    override fun processCommandApdu(commandApdu: ByteArray, extras: Bundle?): ByteArray {
        val data = payload
        if (data == null || data.size > MAX_PAYLOAD) return SW_NOT_FOUND

        if (isSelectOurAid(commandApdu)) {
            val n = data.size
            return byteArrayOf(
                (n ushr 24).toByte(), (n ushr 16).toByte(), (n ushr 8).toByte(), n.toByte()
            ) + SW_OK
        }

        if (commandApdu.size >= 5 &&
            commandApdu[0] == CLA_PROPRIETARY &&
            commandApdu[1] == INS_READ
        ) {
            val offset = ((commandApdu[2].toInt() and 0xFF) shl 8) or (commandApdu[3].toInt() and 0xFF)
            val requested = (commandApdu[4].toInt() and 0xFF).let { if (it == 0) 256 else it }
            if (offset >= data.size) return SW_WRONG_PARAMS
            val end = minOf(data.size, offset + requested)
            return data.copyOfRange(offset, end) + SW_OK
        }

        return SW_INS_NOT_SUPPORTED
    }

    override fun onDeactivated(reason: Int) {
        // Nothing to clean up; the reader drives the whole exchange.
    }

    private fun isSelectOurAid(apdu: ByteArray): Boolean {
        // 00 A4 04 00 Lc <AID> [Le]
        if (apdu.size < 5 + AID.size) return false
        if (apdu[0] != 0x00.toByte() || apdu[1] != 0xA4.toByte() || apdu[2] != 0x04.toByte()) return false
        if ((apdu[4].toInt() and 0xFF) != AID.size) return false
        return apdu.copyOfRange(5, 5 + AID.size).contentEquals(AID)
    }
}
