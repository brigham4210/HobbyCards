package io.github.brigham4210.hobbycards

import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.util.Log
import java.io.ByteArrayOutputStream

/** Reads a card from another phone that is running [CardHceService]. */
object NfcCardReader {
    private const val CHUNK_SIZE = 200

    /** Returns the card JSON, or null if the tag isn't a HobbyCards phone sharing a card. */
    fun readCardJson(tag: Tag): String? {
        val isoDep = IsoDep.get(tag) ?: return null
        return try {
            isoDep.use { dep ->
                dep.connect()
                dep.timeout = 3000

                val aid = CardHceService.AID
                val select = byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, aid.size.toByte()) + aid + byteArrayOf(0x00)
                val selectResponse = dep.transceive(select)
                if (!isOk(selectResponse) || selectResponse.size != 6) return null

                val total = ((selectResponse[0].toInt() and 0xFF) shl 24) or
                    ((selectResponse[1].toInt() and 0xFF) shl 16) or
                    ((selectResponse[2].toInt() and 0xFF) shl 8) or
                    (selectResponse[3].toInt() and 0xFF)
                if (total <= 0 || total > CardHceService.MAX_PAYLOAD) return null

                val chunkSize = minOf(CHUNK_SIZE, dep.maxTransceiveLength - 2).coerceAtLeast(1)
                val out = ByteArrayOutputStream(total)
                while (out.size() < total) {
                    val offset = out.size()
                    val length = minOf(chunkSize, total - offset)
                    val read = byteArrayOf(
                        CardHceService.CLA_PROPRIETARY,
                        CardHceService.INS_READ,
                        (offset ushr 8).toByte(),
                        offset.toByte(),
                        length.toByte()
                    )
                    val response = dep.transceive(read)
                    if (!isOk(response) || response.size <= 2) return null
                    out.write(response, 0, response.size - 2)
                }
                String(out.toByteArray(), 0, total, Charsets.UTF_8)
            }
        } catch (e: Exception) {
            // Usually the phones moved apart mid-transfer.
            Log.w("NfcCardReader", "NFC read failed", e)
            null
        }
    }

    private fun isOk(response: ByteArray): Boolean =
        response.size >= 2 &&
            response[response.size - 2] == 0x90.toByte() &&
            response[response.size - 1] == 0x00.toByte()
}
