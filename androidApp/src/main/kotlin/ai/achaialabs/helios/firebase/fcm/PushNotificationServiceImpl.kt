package ai.achaialabs.helios.firebase.fcm

import ai.achaialabs.helios.heliosApp.firebase.fcm.PushNotificationService
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

class PushNotificationServiceImpl(
    private val context: Context
) : PushNotificationService {

    companion object {
        private const val TAG = "FCM"
        private const val REGISTRATION_TIMEOUT_MS = 10_000L
    }

    private val messaging = FirebaseMessaging.getInstance()

    /**
     * Returns this device's push ID for the backend (saved in user_fcm_tokens).
     *
     * firebase-messaging 26: register() replaces the deprecated getToken(); the ID is delivered
     * to HeliosMessagingService.onRegistered (cached or new) and read back via FcmRegistration.
     * The server sends to it exactly like the old token.
     */
    override suspend fun getToken(): String? {
        val registered = suspendCancellableCoroutine { continuation ->
            try {
                messaging.register()
                    .addOnSuccessListener { continuation.resume(true) }
                    .addOnFailureListener { exception ->
                        Log.e(TAG, "FCM registration failed", exception)
                        continuation.resume(false)
                    }
            } catch (e: IllegalStateException) {
                // Thrown if firebase_messaging_installation_id_enabled is missing from the manifest.
                Log.e(TAG, "FCM register() unavailable", e)
                continuation.resume(false)
            }
        }
        if (!registered) return FcmRegistration.id.value

        val id = withTimeoutOrNull(REGISTRATION_TIMEOUT_MS) {
            FcmRegistration.id.filterNotNull().first()
        }
        if (id == null) Log.w(TAG, "Timed out waiting for onRegistered")
        return id
    }

    override fun subscribeToTopic(topic: String) {
        messaging.subscribeToTopic(topic)
            .addOnSuccessListener {
                Log.d(TAG, "Subscribed to $topic")
            }
            .addOnFailureListener {
                Log.e(TAG, "Failed subscribing to $topic", it)
            }
    }

    override fun unsubscribeFromTopic(topic: String) {
        messaging.unsubscribeFromTopic(topic)
            .addOnSuccessListener {
                Log.d(TAG, "Unsubscribed from $topic")
            }
            .addOnFailureListener {
                Log.e(TAG, "Failed unsubscribing from $topic", it)
            }
    }

    // unregister() replaces the deprecated deleteToken() (which throws in installation-ID mode).
    override suspend fun deleteToken() =
        suspendCancellableCoroutine<Unit> { continuation ->
            try {
                messaging.unregister()
                    .addOnSuccessListener {
                        FcmRegistration.onUnregistered()
                        continuation.resume(Unit)
                    }
                    .addOnFailureListener {
                        Log.e(TAG, "FCM unregister failed", it)
                        continuation.resume(Unit)
                    }
            } catch (e: IllegalStateException) {
                Log.e(TAG, "FCM unregister() unavailable", e)
                continuation.resume(Unit)
            }
        }

    override fun isPermissionGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}