/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.qs.ui.composable

import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

internal const val KEY_QS_MEDIA_PLAYER_MODE = "qs_media_player_mode"
internal const val KEY_COMPACT_MEDIA_PLAYER_MODE = "qs_compact_media_player_mode"

/** Resolved media player modes. Both default to off and the QS media player takes precedence. */
internal data class QsMediaPlayerSettings(
    val qsMediaPlayerEnabled: Boolean,
    val compactMediaPlayerEnabled: Boolean,
)

internal fun resolveQsMediaPlayerSettings(
    qsMediaPlayerValue: Int,
    compactMediaPlayerValue: Int,
): QsMediaPlayerSettings {
    val qsMediaPlayerEnabled = qsMediaPlayerValue != 0
    return QsMediaPlayerSettings(
        qsMediaPlayerEnabled = qsMediaPlayerEnabled,
        compactMediaPlayerEnabled = compactMediaPlayerValue != 0 && !qsMediaPlayerEnabled,
    )
}

internal fun readQsMediaPlayerSettings(context: Context): QsMediaPlayerSettings {
    val cr = context.contentResolver
    return resolveQsMediaPlayerSettings(
        qsMediaPlayerValue = cr.readSystemIntSetting(KEY_QS_MEDIA_PLAYER_MODE),
        compactMediaPlayerValue = cr.readSystemIntSetting(KEY_COMPACT_MEDIA_PLAYER_MODE),
    )
}

internal class QsMediaPlayerSettingsReader(
    private val context: Context,
    private val onChanged: (QsMediaPlayerSettings) -> Unit,
) {
    private val contentResolver = context.contentResolver
    private var registered = false

    var current: QsMediaPlayerSettings = readQsMediaPlayerSettings(context)
        private set

    private val observer =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                val newSettings = readQsMediaPlayerSettings(context)
                if (newSettings != current) {
                    current = newSettings
                    onChanged(newSettings)
                }
            }
        }

    fun register() {
        if (registered) return
        contentResolver.registerContentObserver(
            Settings.System.getUriFor(KEY_QS_MEDIA_PLAYER_MODE),
            false,
            observer,
            UserHandle.USER_ALL,
        )
        contentResolver.registerContentObserver(
            Settings.System.getUriFor(KEY_COMPACT_MEDIA_PLAYER_MODE),
            false,
            observer,
            UserHandle.USER_ALL,
        )
        registered = true
    }

    fun unregister() {
        if (!registered) return
        contentResolver.unregisterContentObserver(observer)
        registered = false
    }
}

@Composable
internal fun rememberQsMediaPlayerSettings(): QsMediaPlayerSettings {
    val context = LocalContext.current
    val state = remember(context) { mutableStateOf(readQsMediaPlayerSettings(context)) }

    DisposableEffect(context) {
        val reader = QsMediaPlayerSettingsReader(context) { state.value = it }
        state.value = reader.current
        reader.register()
        onDispose { reader.unregister() }
    }

    return state.value
}

private fun ContentResolver.readSystemIntSetting(key: String, defaultValue: Int = 0): Int =
    runCatching { Settings.System.getIntForUser(this, key, defaultValue, UserHandle.USER_CURRENT) }
        .getOrDefault(defaultValue)
