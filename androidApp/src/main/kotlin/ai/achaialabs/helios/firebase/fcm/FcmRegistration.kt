package ai.achaialabs.helios.firebase.fcm

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds the latest push ID delivered by Firebase Messaging.
 *
 * Since firebase-messaging 26, the ID arrives in
 * [com.google.firebase.messaging.FirebaseMessagingService.onRegistered]
 * after [com.google.firebase.messaging.FirebaseMessaging.register] is called, instead of being
 * returned from getToken(). The service and [PushNotificationServiceImpl] share it through here.
 */
internal object FcmRegistration {

    private val _id = MutableStateFlow<String?>(null)
    val id: StateFlow<String?> = _id.asStateFlow()

    fun onRegistered(id: String) {
        _id.value = id
    }

    fun onUnregistered() {
        _id.value = null
    }
}
