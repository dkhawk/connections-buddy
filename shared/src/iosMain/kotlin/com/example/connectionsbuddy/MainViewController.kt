package com.example.connectionsbuddy

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.window.ComposeUIViewController
import com.example.connectionsbuddy.platform.IosExternalActions
import com.example.connectionsbuddy.platform.IosOcrEngine
import com.example.connectionsbuddy.platform.IosReminderScheduler
import com.example.connectionsbuddy.platform.IosStateRepository
import com.example.connectionsbuddy.platform.IosWordChecker
import com.example.connectionsbuddy.ui.ConnectionsBuddyApp
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme
import kotlinx.coroutines.flow.MutableStateFlow
import platform.UIKit.UIViewController

/**
 * Swift-friendly bridge hosting the shared Compose Multiplatform [ConnectionsBuddyApp].
 */
class IosAppController(
    private val appVersion: String,
    private val buildDate: String,
    private val onPickImage: () -> Unit
) {
    private val stateRepository = IosStateRepository()
    private val ocrEngine = IosOcrEngine()
    private val wordChecker = IosWordChecker()
    private val externalActions = IosExternalActions()
    private val reminderScheduler = IosReminderScheduler()
    private val incomingImageRef = MutableStateFlow<String?>(null)

    fun setIncomingImage(imageRef: String?) {
        incomingImageRef.value = imageRef
    }

    fun createViewController(): UIViewController = ComposeUIViewController {
        val imageRef by incomingImageRef.collectAsState()
        ConnectionsBuddyTheme {
            ConnectionsBuddyApp(
                stateRepository = stateRepository,
                ocrEngine = ocrEngine,
                wordChecker = wordChecker,
                externalActions = externalActions,
                reminderScheduler = reminderScheduler,
                appVersion = appVersion,
                buildDate = buildDate,
                incomingImageRef = imageRef,
                onClearIncomingImage = { incomingImageRef.value = null },
                onPickImage = onPickImage
            )
        }
    }
}
