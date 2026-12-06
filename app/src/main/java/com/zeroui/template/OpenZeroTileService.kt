package com.zeroui.template

import android.app.PendingIntent
import com.zeroui.template.data.AppIconSwitcher
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Quick Settings tile that re-opens [MainActivity] explicitly. It is the
 * guaranteed way back into the app after the launcher icon (and every
 * activity-alias) has been hidden, since aliases disabled by the user can no
 * longer resolve.
 */
class OpenZeroTileService : TileService() {

    override fun onStartListening() {
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        tile.label = getString(R.string.quick_settings_tile)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(R.string.quick_settings_tile_sub)
        }
        tile.state = Tile.STATE_ACTIVE
        tile.updateTile()
    }

    override fun onClick() {
        // While the icon is hidden the tile is the switch back in: first tap
        // restores the launcher alias, later taps just open the app.
        if (!AppIconSwitcher.isVisible(this)) {
            AppIconSwitcher.setVisible(this, true)
            refresh()
            return
        }
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }
}
