package com.mediawave.viewer.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.mediawave.viewer.R

enum class AppIconStyle(val label: String) {
    DEFAULT("デフォルト"),
    PASTEL("パステル"),
    CLEAN("ホワイト")
}

enum class AppIconChoice(
    val id: String,
    val aliasClassName: String,
    val label: String,
    val style: AppIconStyle,
    @param:DrawableRes val backgroundRes: Int,
    @param:DrawableRes val foregroundRes: Int,
    val previewSwatchHex: Long
) {
    DAWN_TRIO(
        id = "dawn_trio",
        aliasClassName = "com.mediawave.viewer.LauncherDawn",
        label = "デフォルト",
        style = AppIconStyle.DEFAULT,
        backgroundRes = R.drawable.ic_launcher_background,
        foregroundRes = R.drawable.ic_launcher_foreground,
        previewSwatchHex = 0xFFA78BFA
    ),
    PASTEL_SKY(
        id = "pastel_sky",
        aliasClassName = "com.mediawave.viewer.LauncherPastelSky",
        label = "空色",
        style = AppIconStyle.PASTEL,
        backgroundRes = R.drawable.ic_icon_pastel_sky_bg,
        foregroundRes = R.drawable.ic_icon_pastel_sky_fg,
        previewSwatchHex = 0xFF0EA5E9
    ),
    PASTEL_LAVENDER(
        id = "pastel_lavender",
        aliasClassName = "com.mediawave.viewer.LauncherPastelLavender",
        label = "パープル",
        style = AppIconStyle.PASTEL,
        backgroundRes = R.drawable.ic_icon_pastel_lavender_bg,
        foregroundRes = R.drawable.ic_icon_pastel_lavender_fg,
        previewSwatchHex = 0xFF8B5CF6
    ),
    PASTEL_SAKURA(
        id = "pastel_sakura",
        aliasClassName = "com.mediawave.viewer.LauncherPastelSakura",
        label = "サクラ",
        style = AppIconStyle.PASTEL,
        backgroundRes = R.drawable.ic_icon_pastel_sakura_bg,
        foregroundRes = R.drawable.ic_icon_pastel_sakura_fg,
        previewSwatchHex = 0xFFEC4899
    ),
    PASTEL_MINT(
        id = "pastel_mint",
        aliasClassName = "com.mediawave.viewer.LauncherPastelMint",
        label = "ミント",
        style = AppIconStyle.PASTEL,
        backgroundRes = R.drawable.ic_icon_pastel_mint_bg,
        foregroundRes = R.drawable.ic_icon_pastel_mint_fg,
        previewSwatchHex = 0xFF10B981
    ),
    PASTEL_AMBER(
        id = "pastel_amber",
        aliasClassName = "com.mediawave.viewer.LauncherPastelAmber",
        label = "アンバー",
        style = AppIconStyle.PASTEL,
        backgroundRes = R.drawable.ic_icon_pastel_amber_bg,
        foregroundRes = R.drawable.ic_icon_pastel_amber_fg,
        previewSwatchHex = 0xFFF59E0B
    ),
    PASTEL_SLATE(
        id = "pastel_slate",
        aliasClassName = "com.mediawave.viewer.LauncherPastelSlate",
        label = "モノクロ",
        style = AppIconStyle.PASTEL,
        backgroundRes = R.drawable.ic_icon_pastel_slate_bg,
        foregroundRes = R.drawable.ic_icon_pastel_slate_fg,
        previewSwatchHex = 0xFF334155
    ),
    CLEAN_SKY(
        id = "clean_sky",
        aliasClassName = "com.mediawave.viewer.LauncherCleanSky",
        label = "空色",
        style = AppIconStyle.CLEAN,
        backgroundRes = R.drawable.ic_icon_clean_bg,
        foregroundRes = R.drawable.ic_icon_clean_sky_fg,
        previewSwatchHex = 0xFF0EA5E9
    ),
    CLEAN_LAVENDER(
        id = "clean_lavender",
        aliasClassName = "com.mediawave.viewer.LauncherCleanLavender",
        label = "パープル",
        style = AppIconStyle.CLEAN,
        backgroundRes = R.drawable.ic_icon_clean_bg,
        foregroundRes = R.drawable.ic_icon_clean_lavender_fg,
        previewSwatchHex = 0xFF8B5CF6
    ),
    CLEAN_SAKURA(
        id = "clean_sakura",
        aliasClassName = "com.mediawave.viewer.LauncherCleanSakura",
        label = "サクラ",
        style = AppIconStyle.CLEAN,
        backgroundRes = R.drawable.ic_icon_clean_bg,
        foregroundRes = R.drawable.ic_icon_clean_sakura_fg,
        previewSwatchHex = 0xFFEC4899
    ),
    CLEAN_MINT(
        id = "clean_mint",
        aliasClassName = "com.mediawave.viewer.LauncherCleanMint",
        label = "ミント",
        style = AppIconStyle.CLEAN,
        backgroundRes = R.drawable.ic_icon_clean_bg,
        foregroundRes = R.drawable.ic_icon_clean_mint_fg,
        previewSwatchHex = 0xFF10B981
    ),
    CLEAN_AMBER(
        id = "clean_amber",
        aliasClassName = "com.mediawave.viewer.LauncherCleanAmber",
        label = "アンバー",
        style = AppIconStyle.CLEAN,
        backgroundRes = R.drawable.ic_icon_clean_bg,
        foregroundRes = R.drawable.ic_icon_clean_amber_fg,
        previewSwatchHex = 0xFFF59E0B
    ),
    CLEAN_SLATE(
        id = "clean_slate",
        aliasClassName = "com.mediawave.viewer.LauncherCleanSlate",
        label = "モノクロ",
        style = AppIconStyle.CLEAN,
        backgroundRes = R.drawable.ic_icon_clean_bg,
        foregroundRes = R.drawable.ic_icon_clean_slate_fg,
        previewSwatchHex = 0xFF334155
    );

    companion object {
        fun fromId(id: String?): AppIconChoice =
            entries.firstOrNull { it.id == id } ?: DAWN_TRIO

        fun byStyle(style: AppIconStyle): List<AppIconChoice> =
            entries.filter { it.style == style }
    }
}

object AppIconManager {

    private const val PREFS_NAME = "slope_archive_icon_prefs"
    private const val KEY_ACTIVE_ICON_ID = "active_app_icon_id"
    private const val KEY_PENDING_ICON_ID = "pending_app_icon_id"

    fun getActiveIcon(context: Context): AppIconChoice {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pendingId = prefs.getString(KEY_PENDING_ICON_ID, null)
        if (!pendingId.isNullOrBlank()) {
            return AppIconChoice.fromId(pendingId)
        }
        return getCurrentSystemIcon(context)
    }

    private fun getCurrentSystemIcon(context: Context): AppIconChoice {
        val pm = context.packageManager
        val pkg = context.packageName
        for (choice in AppIconChoice.entries) {
            val state = runCatching {
                pm.getComponentEnabledSetting(ComponentName(pkg, choice.aliasClassName))
            }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return choice
            }
        }
        val savedId = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_ICON_ID, null)
        return AppIconChoice.fromId(savedId)
    }

    /**
     * Queues an icon change to be applied smoothly when the app moves to background (onStop),
     * preventing Android OS from closing the foreground app while the user is still browsing Settings.
     */
    fun scheduleIconChange(context: Context, target: AppIconChoice) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentSystem = getCurrentSystemIcon(context)
        if (target == currentSystem) {
            prefs.edit().remove(KEY_PENDING_ICON_ID).apply()
        } else {
            prefs.edit().putString(KEY_PENDING_ICON_ID, target.id).apply()
        }
    }

    /**
     * Applies any queued icon change when the activity goes to background.
     */
    fun applyPendingIconIfNeeded(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pendingId = prefs.getString(KEY_PENDING_ICON_ID, null) ?: return false
        prefs.edit().remove(KEY_PENDING_ICON_ID).apply()
        val target = AppIconChoice.fromId(pendingId)
        if (target == getCurrentSystemIcon(context)) return false
        return applyIcon(context, target)
    }

    /**
     * Switches the active launcher icon via <activity-alias>.
     * Always enables the target alias FIRST before disabling others so the app never disappears
     * from the launcher even if interrupted.
     */
    fun applyIcon(context: Context, target: AppIconChoice): Boolean {
        val pm = context.packageManager
        val pkg = context.packageName
        return runCatching {
            val targetComp = ComponentName(pkg, target.aliasClassName)
            pm.setComponentEnabledSetting(
                targetComp,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            for (other in AppIconChoice.entries) {
                if (other == target) continue
                val otherComp = ComponentName(pkg, other.aliasClassName)
                val curState = pm.getComponentEnabledSetting(otherComp)
                if (curState != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                    pm.setComponentEnabledSetting(
                        otherComp,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ACTIVE_ICON_ID, target.id)
                .apply()
            true
        }.getOrDefault(false)
    }
}
