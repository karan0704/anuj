package com.karan.anuj.ui.settings

import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import com.karan.anuj.icon.AppIconSwitcher
import com.karan.anuj.icon.AppIcon
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.karan.anuj.core.domain.settings.AppSettings
import com.karan.anuj.core.domain.settings.ColourStyle
import com.karan.anuj.core.domain.settings.HandSide
import com.karan.anuj.core.domain.settings.ListGlide
import com.karan.anuj.core.domain.settings.ObserveSettingsUseCase
import com.karan.anuj.core.domain.settings.SwipeDistance
import com.karan.anuj.core.domain.settings.TextScale
import com.karan.anuj.core.domain.settings.ThemeMode
import com.karan.anuj.core.domain.settings.ThumbReach
import com.karan.anuj.core.domain.settings.UpdateSettingUseCase
import com.karan.anuj.feature.task.common.WriteScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class SettingsViewModel @Inject constructor(
    observeSettings: ObserveSettingsUseCase,
    private val updateSetting: UpdateSettingUseCase,
    /** A setting tapped just before leaving the screen must still be saved, so saves do not run in this screen's own scope. */
    private val writes: WriteScope,
    private val icons: AppIconSwitcher,
) : ViewModel() {

    private val _appIcon = MutableStateFlow(icons.current())

    /** The picture the app has on the home screen. */
    val appIcon: StateFlow<AppIcon> = _appIcon.asStateFlow()

    fun setAppIcon(icon: AppIcon) {
        icons.use(icon)
        _appIcon.value = icon
    }

    val settings: StateFlow<AppSettings> =
        observeSettings().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setThemeMode(mode: ThemeMode) {
        writes.launch { updateSetting.themeMode(mode) }
    }

    fun setColourStyle(style: ColourStyle) {
        writes.launch { updateSetting.colourStyle(style) }
    }

    fun setHandSide(side: HandSide) {
        writes.launch { updateSetting.handSide(side) }
    }

    fun setThumbReach(reach: ThumbReach) {
        writes.launch { updateSetting.thumbReach(reach) }
    }

    fun setSwipeDistance(distance: SwipeDistance) {
        writes.launch { updateSetting.swipeDistance(distance) }
    }

    fun setListGlide(glide: ListGlide) {
        writes.launch { updateSetting.listGlide(glide) }
    }

    fun setLowerLists(lower: Boolean) {
        writes.launch { updateSetting.lowerLists(lower) }
    }

    fun setTextScale(scale: TextScale) {
        writes.launch { updateSetting.textScale(scale) }
    }

    fun setEmptyTrashAfter(days: Int?) {
        writes.launch { updateSetting.emptyTrashAfter(days) }
    }

    fun setKeepRemovedPhotos(days: Int) {
        writes.launch { updateSetting.keepRemovedPhotos(days) }
    }

    fun setKeepHistory(days: Int?) {
        writes.launch { updateSetting.keepHistory(days) }
    }

    fun setLockAfter(seconds: Int) {
        writes.launch { updateSetting.lockAfter(seconds) }
    }
}
