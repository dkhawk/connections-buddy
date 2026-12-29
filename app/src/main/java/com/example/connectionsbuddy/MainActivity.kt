package com.example.connectionsbuddy

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.IntentCompat
import com.example.connectionsbuddy.platform.AndroidExternalActions
import com.example.connectionsbuddy.platform.AndroidOcrEngine
import com.example.connectionsbuddy.platform.AndroidReminderScheduler
import com.example.connectionsbuddy.platform.AndroidStateRepository
import com.example.connectionsbuddy.platform.AndroidWordChecker
import com.example.connectionsbuddy.ui.ConnectionsBuddyApp
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme

class MainActivity : ComponentActivity() {
    private var incomingImageRefState = mutableStateOf<String?>(null)
    private var pendingNotificationPermissionCallback: ((Boolean) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Only consume ACTION_SEND on a fresh launch so folding/unfolding, rotation, or process
        // recreation never replays a stale shared screenshot and kicks the user back to Calibrate.
        if (savedInstanceState == null) {
            incomingImageRefState.value = extractAndConsumeSharedImage(intent)
        }

        setContent {
            ConnectionsBuddyTheme {
                val context = LocalContext.current
                val stateRepository = remember(context) { AndroidStateRepository(context) }
                val ocrEngine = remember(context) { AndroidOcrEngine(context) }
                val wordChecker = remember(context) { AndroidWordChecker(context) }
                val externalActions = remember(context) { AndroidExternalActions(context) }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                    onResult = { granted ->
                        pendingNotificationPermissionCallback?.invoke(granted)
                        pendingNotificationPermissionCallback = null
                    }
                )
                val reminderScheduler = remember(context) {
                    AndroidReminderScheduler(context) { onResult ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            pendingNotificationPermissionCallback = onResult
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onResult(true)
                        }
                    }
                }

                val incomingImageRef by incomingImageRefState
                var canPopSharedStack by remember { mutableStateOf(false) }
                var popSharedStack by remember { mutableStateOf<() -> Unit>({}) }

                val photoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia(),
                    onResult = { uri ->
                        if (uri != null) {
                            incomingImageRefState.value = uri.toString()
                        }
                    }
                )

                BackHandler(enabled = canPopSharedStack) {
                    popSharedStack()
                }

                ConnectionsBuddyApp(
                    stateRepository = stateRepository,
                    ocrEngine = ocrEngine,
                    wordChecker = wordChecker,
                    externalActions = externalActions,
                    reminderScheduler = reminderScheduler,
                    appVersion = BuildConfig.VERSION_NAME,
                    buildDate = BuildConfig.BUILD_DATE,
                    incomingImageRef = incomingImageRef,
                    onClearIncomingImage = { incomingImageRefState.value = null },
                    onPickImage = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onBackHandlerChanged = { canGoBack, pop ->
                        canPopSharedStack = canGoBack
                        popSharedStack = pop
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractAndConsumeSharedImage(intent)?.let { imageRef ->
            incomingImageRefState.value = imageRef
        }
    }

    private fun extractAndConsumeSharedImage(intent: Intent?): String? {
        if (intent == null) return null
        if (intent.getBooleanExtra(EXTRA_SHARED_IMAGE_CONSUMED, false)) return null
        if (intent.action != Intent.ACTION_SEND || intent.type?.startsWith("image/") != true) {
            return null
        }
        val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            ?.toString()
            ?: return null
        intent.putExtra(EXTRA_SHARED_IMAGE_CONSUMED, true)
        return uri
    }

    private companion object {
        const val EXTRA_SHARED_IMAGE_CONSUMED = "com.example.connectionsbuddy.EXTRA_SHARED_IMAGE_CONSUMED"
    }
}
