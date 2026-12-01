package com.mediawave.viewer.ui.util

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo

enum class DevicePosture {
    Normal,
    TableTop, // 横ヒンジ・半開き (机に置いたL字型)
    Book // 縦ヒンジ・半開き (本を開いたような姿勢)
}

data class WindowAdaptiveInfo(
    val isExpanded: Boolean,
    val posture: DevicePosture,
    val foldingFeature: FoldingFeature? = null
)

@Composable
fun rememberWindowLayoutInfo(): State<WindowLayoutInfo?> {
    val context = LocalContext.current
    val activity = context as? Activity
    return produceState<WindowLayoutInfo?>(initialValue = null, activity) {
        if (activity != null) {
            WindowInfoTracker.getOrCreate(activity)
                .windowLayoutInfo(activity)
                .collect { value = it }
        }
    }
}

fun calculateAdaptiveInfo(
    widthDp: Dp,
    layoutInfo: WindowLayoutInfo?
): WindowAdaptiveInfo {
    val foldingFeature = layoutInfo?.displayFeatures
        ?.filterIsInstance<FoldingFeature>()
        ?.firstOrNull()

    val posture = when {
        foldingFeature != null && foldingFeature.state == FoldingFeature.State.HALF_OPENED -> {
            if (foldingFeature.orientation == FoldingFeature.Orientation.HORIZONTAL) {
                DevicePosture.TableTop
            } else {
                DevicePosture.Book
            }
        }
        else -> DevicePosture.Normal
    }

    val isExpanded = widthDp >= 600.dp || posture == DevicePosture.Book

    return WindowAdaptiveInfo(
        isExpanded = isExpanded,
        posture = posture,
        foldingFeature = foldingFeature
    )
}
