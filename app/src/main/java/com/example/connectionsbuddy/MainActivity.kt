package com.example.connectionsbuddy

import android.content.Intent
import android.net.Uri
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
import com.example.connectionsbuddy.platform.AndroidStateRepository
import com.example.connectionsbuddy.platform.AndroidWordChecker
import com.example.connectionsbuddy.ui.ConnectionsBuddyApp
import com.example.connectionsbuddy.ui.theme.ConnectionsBuddyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialSharedImage: String? =
            if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true) {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.toString()
            } else {
                null
            }

        setContent {
            ConnectionsBuddyTheme {
                val context = LocalContext.current
                val stateRepository = remember(context) { AndroidStateRepository(context) }
                val ocrEngine = remember(context) { AndroidOcrEngine(context) }
                val wordChecker = remember(context) { AndroidWordChecker(context) }
                val externalActions = remember(context) { AndroidExternalActions(context) }

                var incomingImageRef by remember { mutableStateOf(initialSharedImage) }
                var canPopSharedStack by remember { mutableStateOf(false) }
                var popSharedStack by remember { mutableStateOf<() -> Unit>({}) }

                val photoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia(),
                    onResult = { uri ->
                        if (uri != null) {
                            incomingImageRef = uri.toString()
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
                    appVersion = BuildConfig.VERSION_NAME,
                    buildDate = BuildConfig.BUILD_DATE,
                    incomingImageRef = incomingImageRef,
                    onClearIncomingImage = { incomingImageRef = null },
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
}
