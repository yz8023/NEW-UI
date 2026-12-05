package com.zeroui.template.feature.settings

import androidx.annotation.StringRes
import com.zeroui.template.R

/** Where the home background image comes from. */
enum class WallpaperSource(@StringRes val labelRes: Int) {
    Local(R.string.wallpaper_source_local),
    System(R.string.wallpaper_source_system),
    Network(R.string.wallpaper_source_network),
}
