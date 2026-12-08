package com.metrodialer.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

/**
 * Windows Phone 8.1 People Hub 3x3 Sharp 0dp Live Tile Home Screen Widget Provider.
 * Front Face: 3x3 sharp 0dp contact photo / accent initial mosaic.
 * Back Face: Live contacts & favorites summary. Tap opens MetroDialer straight to People Hub.
 */
class MetroPeopleTileWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        MetroWidgetUpdater.refreshAllWidgetsAsync(context)
    }

    override fun onEnabled(context: Context) {
        MetroWidgetUpdater.refreshAllWidgetsAsync(context)
    }
}
