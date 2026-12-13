package com.example.player

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import com.example.ui.i18n.AppStrings

object PipActions {
    const val ACTION_PIP_CONTROL = "com.example.tubequeue.PIP_CONTROL"
    const val EXTRA_CONTROL_TYPE = "control_type"
    const val CONTROL_PLAY_PAUSE = 1
    const val CONTROL_NEXT = 2
}

internal fun Context.findActivity(): ComponentActivity {
    var context = this
    while (context is ContextWrapper) {
        if (context is ComponentActivity) return context
        context = context.baseContext
    }
    throw IllegalStateException("Picture-in-Picture requires a ComponentActivity context")
}

@Composable
fun rememberIsInPipMode(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val activity = LocalContext.current.findActivity()
    var pipMode by remember { mutableStateOf(activity.isInPictureInPictureMode) }
    DisposableEffect(activity) {
        val observer = Consumer<PictureInPictureModeChangedInfo> { info ->
            pipMode = info.isInPictureInPictureMode
        }
        activity.addOnPictureInPictureModeChangedListener(observer)
        onDispose {
            activity.removeOnPictureInPictureModeChangedListener(observer)
        }
    }
    return pipMode
}

@Composable
fun PipAutoEnterEffect(
    shouldEnterPip: Boolean,
    isPlaying: Boolean,
    sourceRect: Rect?,
    strings: AppStrings
) {
    val context = LocalContext.current
    val currentShouldEnter by rememberUpdatedState(shouldEnterPip)
    val currentIsPlaying by rememberUpdatedState(isPlaying)
    val currentRect by rememberUpdatedState(sourceRect)
    val currentStrings by rememberUpdatedState(strings)

    // Pre-Android 12 (API 26..30): enter PiP when user presses Home (onUserLeaveHint)
    if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
        DisposableEffect(context) {
            val activity = context.findActivity()
            val listener = Runnable {
                if (currentShouldEnter) {
                    val params = buildPipParams(
                        context = context,
                        isPlaying = currentIsPlaying,
                        sourceRect = currentRect,
                        autoEnter = false,
                        strings = currentStrings
                    )
                    runCatching {
                        activity.enterPictureInPictureMode(params)
                    }
                }
            }
            activity.addOnUserLeaveHintListener(listener)
            onDispose {
                activity.removeOnUserLeaveHintListener(listener)
            }
        }
    }
}

@Composable
fun PipBroadcastReceiverEffect(
    isInPipMode: Boolean,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !isInPipMode) return
    val context = LocalContext.current
    val currentToggle by rememberUpdatedState(onTogglePlayPause)
    val currentNext by rememberUpdatedState(onNext)

    DisposableEffect(context, isInPipMode) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != PipActions.ACTION_PIP_CONTROL) return
                when (intent.getIntExtra(PipActions.EXTRA_CONTROL_TYPE, 0)) {
                    PipActions.CONTROL_PLAY_PAUSE -> currentToggle()
                    PipActions.CONTROL_NEXT -> currentNext()
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(PipActions.ACTION_PIP_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
}

fun updatePipParams(
    context: Context,
    shouldEnterPip: Boolean,
    isPlaying: Boolean,
    sourceRect: Rect?,
    strings: AppStrings
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val activity = context.findActivity()
    val params = buildPipParams(
        context = context,
        isPlaying = isPlaying,
        sourceRect = if (shouldEnterPip) sourceRect else null,
        autoEnter = shouldEnterPip,
        strings = strings
    )
    runCatching {
        activity.setPictureInPictureParams(params)
    }
}

fun enterPipManually(
    context: Context,
    isPlaying: Boolean,
    sourceRect: Rect?,
    strings: AppStrings
): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val activity = context.findActivity()
    val params = buildPipParams(
        context = context,
        isPlaying = isPlaying,
        sourceRect = sourceRect,
        autoEnter = false,
        strings = strings
    )
    return runCatching {
        activity.enterPictureInPictureMode(params)
    }.getOrDefault(false)
}

@RequiresApi(Build.VERSION_CODES.O)
private fun buildPipParams(
    context: Context,
    isPlaying: Boolean,
    sourceRect: Rect?,
    autoEnter: Boolean,
    strings: AppStrings
): PictureInPictureParams {
    val builder = PictureInPictureParams.Builder()
        .setAspectRatio(Rational(16, 9))
        .setActions(buildRemoteActions(context, isPlaying, strings))

    if (sourceRect != null && sourceRect.width() > 0 && sourceRect.height() > 0) {
        builder.setSourceRectHint(sourceRect)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        builder.setAutoEnterEnabled(autoEnter)
        builder.setSeamlessResizeEnabled(true)
    }

    return builder.build()
}

@RequiresApi(Build.VERSION_CODES.O)
private fun buildRemoteActions(
    context: Context,
    isPlaying: Boolean,
    strings: AppStrings
): List<RemoteAction> {
    val playPauseIcon = Icon.createWithResource(
        context,
        if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
    )
    val playPauseTitle = if (isPlaying) strings.pipPauseAction else strings.pipPlayAction
    val playPauseIntent = PendingIntent.getBroadcast(
        context,
        PipActions.CONTROL_PLAY_PAUSE,
        Intent(PipActions.ACTION_PIP_CONTROL).apply {
            setPackage(context.packageName)
            putExtra(PipActions.EXTRA_CONTROL_TYPE, PipActions.CONTROL_PLAY_PAUSE)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val nextIcon = Icon.createWithResource(context, android.R.drawable.ic_media_next)
    val nextIntent = PendingIntent.getBroadcast(
        context,
        PipActions.CONTROL_NEXT,
        Intent(PipActions.ACTION_PIP_CONTROL).apply {
            setPackage(context.packageName)
            putExtra(PipActions.EXTRA_CONTROL_TYPE, PipActions.CONTROL_NEXT)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    return listOf(
        RemoteAction(playPauseIcon, playPauseTitle, playPauseTitle, playPauseIntent),
        RemoteAction(nextIcon, strings.pipNextAction, strings.pipNextAction, nextIntent)
    )
}
