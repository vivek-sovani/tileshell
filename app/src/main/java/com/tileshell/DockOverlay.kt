package com.tileshell

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.tileshell.core.data.settings.DockStyle
import com.tileshell.core.data.settings.LauncherSettings
import com.tileshell.core.data.settings.SettingsRepository
import com.tileshell.core.design.TileAccents
import com.tileshell.core.design.TileIcons
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The dock over other apps: a thin tab at the bottom that opens into back, pinned
 * apps, Start and search (hold back for recent apps). It reads nothing from the app
 * underneath; it is hidden while TileShell itself is on screen (which has its own
 * dock), on the lock screen and behind a full-screen app.
 */
class DockOverlay(private val service: AccessibilityService) {

    private val windows = service.getSystemService(WindowManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var settingsJob: Job? = null

    private var settings = LauncherSettings()
    private var view: View? = null
    private var owner: Owner? = null
    private var expanded by mutableStateOf(false)
    private var shown by mutableStateOf(LauncherSettings())
    private var fullScreen = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            expanded = false
            refresh()
        }
    }

    fun start() {
        service.registerReceiver(
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            },
        )
        settingsJob = scope.launch {
            SettingsRepository.create(service).settings.collect {
                settings = it
                shown = it
                refresh()
            }
        }
    }

    fun stop() {
        runCatching { service.unregisterReceiver(screenReceiver) }
        remove()
        scope.cancel()
    }

    /** Adds or takes away the window to match the settings and what is on screen. */
    fun refresh() {
        val locked = service.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
        val wanted = settings.dockOverApps && settings.edgeStripEnabled && !tileShellOnScreen && !locked
        if (!wanted) {
            expanded = false
            remove()
        } else if (view == null) {
            add()
        }
    }

    private fun add() {
        val newOwner = Owner()
        val compose = ComposeView(service).apply { setContent { Dock() } }
        // A plain parent so the insets and outside touches can be watched.
        val root = object : FrameLayout(service) {
            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    expanded = false
                    return true
                }
                return super.dispatchTouchEvent(event)
            }
        }
        root.setViewTreeLifecycleOwner(newOwner)
        root.setViewTreeSavedStateRegistryOwner(newOwner)
        root.addView(compose)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            root.setOnApplyWindowInsetsListener { v, insets ->
                // A video or game hid the status bar, or the keyboard is up: stay out of the way.
                fullScreen = !insets.isVisible(WindowInsets.Type.statusBars()) ||
                    insets.isVisible(WindowInsets.Type.ime())
                v.visibility = if (fullScreen) View.GONE else View.VISIBLE
                insets
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL }
        runCatching { windows.addView(root, params) }.onSuccess {
            view = root
            owner = newOwner
        }
    }

    private fun remove() {
        view?.let { runCatching { windows.removeView(it) } }
        owner?.destroy()
        view = null
        owner = null
    }

    @Composable
    private fun Dock() {
        val current = shown
        val accent = TileAccents.forId(current.accentId)
        var touches by remember { mutableStateOf(0) }
        LaunchedEffect(expanded, touches) {
            if (expanded) {
                delay(HIDE_MS)
                expanded = false
            }
        }
        if (!expanded) {
            // The tab: a comfortable touch target around a thin accent line.
            Box(
                modifier = Modifier.width(96.dp).height(18.dp).combinedClick { expanded = true },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    Modifier.padding(bottom = 2.dp).width(64.dp).height(5.dp)
                        .background(accent, RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)),
                )
            }
            return
        }
        val width = LocalContext.current.resources.configuration.screenWidthDp.dp
        Row(
            modifier = Modifier.width(width).height(48.dp).background(Color(0xF2121218)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            DockButton("back", "back; hold for recent apps", onHold = { act(AccessibilityService.GLOBAL_ACTION_RECENTS) }) {
                touches++
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            }
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (current.dockStyle == DockStyle.APPS) {
                    current.edgeStripApps.forEach { AppButton(it) }
                }
            }
            StartButton { act(AccessibilityService.GLOBAL_ACTION_HOME) }
            DockButton("search", "search") {
                expanded = false
                service.startActivity(
                    Intent(service, MainActivity::class.java)
                        .putExtra(com.tileshell.feature.livetiles.widget.EXTRA_OPEN_HUB, "search")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    private fun act(action: Int) {
        expanded = false
        service.performGlobalAction(action)
    }

    @OptIn(ExperimentalFoundationApi::class)
    private fun Modifier.combinedClick(onClick: () -> Unit) =
        this.then(Modifier.combinedClickable(onClick = onClick))

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun DockButton(icon: String, label: String, onHold: (() -> Unit)? = null, onClick: () -> Unit) {
        Box(
            modifier = Modifier.width(56.dp).height(48.dp)
                .combinedClickable(onClickLabel = label, onLongClick = onHold, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(TileIcons[icon], contentDescription = label, tint = Color.White, modifier = Modifier.size(24.dp))
        }
    }

    /** TileShell's four squares: go to Start. */
    @Composable
    private fun StartButton(onClick: () -> Unit) {
        Box(
            modifier = Modifier.width(56.dp).height(48.dp).combinedClick(onClick),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Canvas(Modifier.size(20.dp)) {
                val side = size.width * 0.46f
                val far = size.width - side
                listOf(0f to 0f, far to 0f, 0f to far, far to far).forEach { (x, y) ->
                    drawRect(
                        Color.White,
                        topLeft = androidx.compose.ui.geometry.Offset(x, y),
                        size = androidx.compose.ui.geometry.Size(side, side),
                    )
                }
            }
        }
    }

    @Composable
    private fun AppButton(packageName: String) {
        val icon = remember(packageName) {
            runCatching {
                service.packageManager.getApplicationIcon(packageName).toBitmap(96, 96).asImageBitmap()
            }.getOrNull()
        } ?: return
        Box(
            modifier = Modifier.size(44.dp, 48.dp).combinedClick {
                expanded = false
                service.packageManager.getLaunchIntentForPackage(packageName)
                    ?.let { service.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            },
            contentAlignment = Alignment.Center,
        ) {
            Image(icon, contentDescription = null, modifier = Modifier.size(30.dp))
        }
    }

    /** What a ComposeView needs from its window when no activity owns it. */
    private class Owner : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

        init {
            saved.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun destroy() {
            registry.currentState = Lifecycle.State.DESTROYED
        }
    }

    companion object {
        private const val HIDE_MS = 4000L

        /** TileShell activities on screen; the overlay stays away while there is one. */
        private var visibleActivities = 0
        private val tileShellOnScreen get() = visibleActivities > 0

        fun activityStarted() {
            visibleActivities++
            LockAccessibilityService.refreshDock()
        }

        fun activityStopped() {
            visibleActivities = (visibleActivities - 1).coerceAtLeast(0)
            LockAccessibilityService.refreshDock()
        }
    }
}
