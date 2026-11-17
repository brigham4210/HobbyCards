package com.example.hobbycards

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import java.util.UUID

/**
 * Finds other devices on the bump screen (Google Nearby Connections over
 * Bluetooth/Wi-Fi), connects to all of them, and swaps cards with the one that
 * was bumped.
 *
 * How a bump is matched: when this device feels a bump it tells every connected
 * device "BUMP". If a "BUMP" from a device arrives within [BUMP_WINDOW_MS] of our
 * own bump (in either order), that's the device we knocked against, and both
 * sides send their card. Using local arrival time avoids relying on the two
 * devices' clocks agreeing.
 *
 * Fallback: tapping Swap next to a device sends a swap request the other person
 * accepts or declines.
 *
 * All Nearby callbacks arrive on the main thread, so state here is plain Compose state.
 */
class BumpExchange(
    context: Context,
    private val onCardReceived: (Card) -> Unit,
) {
    companion object {
        private const val TAG = "BumpExchange"
        private const val SERVICE_ID = "com.example.hobbycards.bump"
        private val STRATEGY = Strategy.P2P_CLUSTER
        const val BUMP_WINDOW_MS = 1500L
        private const val CARD_HOLD_MS = 5000L

        private const val MSG_HELLO = "HELLO"
        private const val MSG_BUMP = "BUMP"
        private const val MSG_CARD = "CARD"
        private const val MSG_SWAP_REQUEST = "SWAP_REQUEST"
        private const val MSG_SWAP_ACCEPT = "SWAP_ACCEPT"
        private const val MSG_SWAP_DECLINE = "SWAP_DECLINE"
    }

    data class Peer(val endpointId: String, val name: String)
    data class SwapRequest(val endpointId: String, val name: String)

    private val client = Nearby.getConnectionsClient(context)

    /** Advertised as our endpoint name; only used to decide which side connects. */
    private val sessionId = UUID.randomUUID().toString().take(8)

    /** The card we hand out. The screen keeps this up to date. */
    var myCard: Card? = null

    val peers = mutableStateMapOf<String, Peer>()
    var status by mutableStateOf("Starting…")
        private set
    var incomingSwap by mutableStateOf<SwapRequest?>(null)
        private set
    var failed by mutableStateOf(false)
        private set
    /** Nearby on some devices still requires location permission; the screen asks for it. */
    var needsLocation by mutableStateOf(false)
        private set

    private var lastLocalBump = 0L
    private val peerBumpAt = mutableMapOf<String, Long>()
    private val matchedAt = mutableMapOf<String, Long>()
    private val heldCards = mutableMapOf<String, Pair<String, Long>>()
    private val swapRequestCards = mutableMapOf<String, String>()
    private val outgoingSwaps = mutableSetOf<String>()
    private var running = false

    fun start() {
        if (running) return
        running = true
        failed = false
        needsLocation = false
        status = "Looking for nearby devices…"

        // Clear anything left over from an earlier attempt.
        client.stopAdvertising()
        client.stopDiscovery()

        client.startAdvertising(
            sessionId, SERVICE_ID, connectionCallback,
            AdvertisingOptions.Builder().setStrategy(STRATEGY).build()
        ).addOnFailureListener { fail("advertise", it) }

        client.startDiscovery(
            SERVICE_ID, discoveryCallback,
            DiscoveryOptions.Builder().setStrategy(STRATEGY).build()
        ).addOnFailureListener { fail("discover", it) }
    }

    fun stop() {
        if (!running) return
        running = false
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
        peers.clear()
    }

    /** Called by [BumpDetector] when this device feels a bump. */
    fun onLocalBump() {
        val now = SystemClock.elapsedRealtime()
        lastLocalBump = now
        if (peers.isEmpty()) {
            status = "Felt a bump, but no devices are connected yet."
            return
        }
        status = "Felt a bump…"
        peers.keys.forEach { send(it, MSG_BUMP, "") }
        peerBumpAt.filterValues { now - it < BUMP_WINDOW_MS }.keys.forEach { match(it) }
    }

    fun requestSwap(endpointId: String) {
        val card = myCard ?: return
        outgoingSwaps += endpointId
        send(endpointId, MSG_SWAP_REQUEST, CardShareFormat.toJson(card))
        status = "Waiting for ${peerName(endpointId)} to accept…"
    }

    fun respondToSwap(accept: Boolean) {
        val request = incomingSwap ?: return
        incomingSwap = null
        val theirCard = swapRequestCards.remove(request.endpointId)
        val card = myCard
        if (accept && card != null && theirCard != null) {
            send(request.endpointId, MSG_SWAP_ACCEPT, CardShareFormat.toJson(card))
            deliver(theirCard)
        } else {
            send(request.endpointId, MSG_SWAP_DECLINE, "")
            status = "Looking for nearby devices…"
        }
    }

    // ---- matching ----

    private fun match(endpointId: String) {
        val now = SystemClock.elapsedRealtime()
        val previous = matchedAt[endpointId]
        if (previous != null && now - previous < CARD_HOLD_MS) return
        matchedAt[endpointId] = now
        peerBumpAt.remove(endpointId)

        val card = myCard ?: return
        status = "Bumped with ${peerName(endpointId)}! Swapping…"
        send(endpointId, MSG_CARD, CardShareFormat.toJson(card))

        // Their card may have arrived before we matched.
        heldCards.remove(endpointId)?.let { (json, at) ->
            if (now - at < CARD_HOLD_MS) deliver(json)
        }
    }

    private fun deliver(json: String) {
        val card = CardShareFormat.fromJson(json)
        if (card == null) {
            status = "Got something that wasn't a card."
            return
        }
        status = "Got ${card.name}'s card!"
        onCardReceived(card)
    }

    private fun handleMessage(endpointId: String, type: String, body: String) {
        val now = SystemClock.elapsedRealtime()
        when (type) {
            MSG_HELLO -> peers[endpointId] = Peer(endpointId, body.ifBlank { "Nearby device" })
            MSG_BUMP -> {
                peerBumpAt[endpointId] = now
                if (now - lastLocalBump < BUMP_WINDOW_MS) match(endpointId)
            }
            MSG_CARD -> {
                val matched = matchedAt[endpointId]
                if (matched != null && now - matched < CARD_HOLD_MS) {
                    deliver(body)
                } else {
                    heldCards[endpointId] = body to now
                }
            }
            MSG_SWAP_REQUEST -> {
                swapRequestCards[endpointId] = body
                incomingSwap = SwapRequest(endpointId, peerName(endpointId))
            }
            MSG_SWAP_ACCEPT -> if (outgoingSwaps.remove(endpointId)) deliver(body)
            MSG_SWAP_DECLINE -> {
                outgoingSwaps.remove(endpointId)
                status = "${peerName(endpointId)} declined the swap."
            }
        }
    }

    // ---- Nearby plumbing ----

    private fun send(endpointId: String, type: String, body: String) {
        client.sendPayload(endpointId, Payload.fromBytes("$type\n$body".toByteArray(Charsets.UTF_8)))
            .addOnFailureListener { Log.w(TAG, "send $type failed", it) }
    }

    private fun peerName(endpointId: String) = peers[endpointId]?.name ?: "the other device"

    private fun fail(what: String, e: Exception) {
        Log.e(TAG, "Nearby $what failed", e)
        val code = (e as? ApiException)?.statusCode
        val detail = e.message.orEmpty()
        // 8001/8002: already advertising/discovering from an earlier start; not a real problem.
        if (code == 8001 || code == 8002) return
        if (!running) return

        stop()
        failed = true
        if (detail.contains("LOCATION", ignoreCase = true)) {
            needsLocation = true
            status = "This device's Nearby service needs location permission to find other devices."
        } else {
            status = "Couldn't start nearby search. Make sure Bluetooth and Wi-Fi are on.\n" +
                "(Error: ${detail.ifBlank { code?.toString() ?: e.javaClass.simpleName }})"
        }
    }

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            if (info.serviceId != SERVICE_ID) return
            // Both sides discover each other; only the "smaller" id connects, so
            // they don't both request at once.
            if (sessionId < info.endpointName) {
                client.requestConnection(sessionId, endpointId, connectionCallback)
                    .addOnFailureListener { Log.w(TAG, "requestConnection failed", it) }
            }
        }

        override fun onEndpointLost(endpointId: String) = Unit
    }

    private val connectionCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            client.acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (!result.status.isSuccess) return
            peers[endpointId] = Peer(endpointId, "Nearby device")
            send(endpointId, MSG_HELLO, myCard?.name.orEmpty())
            status = "Connected. Gently bump your devices together."
        }

        override fun onDisconnected(endpointId: String) {
            peers.remove(endpointId)
            if (peers.isEmpty() && running) status = "Looking for nearby devices…"
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val text = payload.asBytes()?.toString(Charsets.UTF_8) ?: return
            val type = text.substringBefore('\n')
            val body = text.substringAfter('\n', "")
            handleMessage(endpointId, type, body)
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }
}
