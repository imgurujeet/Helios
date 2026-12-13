package ai.achaialabs.helios.firebase.fcm

import ai.achaialabs.helios.notifcations.NotificationHelper
import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class HeliosMessagingService : FirebaseMessagingService() {

    // Replaces the deprecated onNewToken(): called after register(), with the cached
    // ID or a new one, and again whenever Firebase rotates it.
    override fun onRegistered(id: String) {
        super.onRegistered(id)
        FcmRegistration.onRegistered(id)
        Log.d("FCM", "Registered for push: $id")
    }

    override fun onUnregistered(id: String) {
        super.onUnregistered(id)
        FcmRegistration.onUnregistered()
        Log.d("FCM", "Unregistered from push")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        NotificationHelper.show(
            context = this,
            message = message
        )
        Log.d("FCM", message.data.toString())
    }
}
