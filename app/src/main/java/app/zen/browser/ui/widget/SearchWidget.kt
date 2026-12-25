/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import app.zen.browser.R
import app.zen.browser.ui.main.ACTION_FOCUS_ADDRESS
import app.zen.browser.ui.main.ACTION_NEW_PRIVATE_TAB
import app.zen.browser.ui.main.ACTION_NEW_TAB
import app.zen.browser.ui.main.ShortcutActivity

/** What fits: the bar with its full text, the bar with a short text, or buttons only (no private button). */
enum class WidgetSize { Wide, Medium, Narrow }

// A 3-cell widget is about 203dp wide and a 4-cell one about 276dp.
internal fun widgetSize(widthDp: Int): WidgetSize = when {
    widthDp < 180 -> WidgetSize.Narrow
    widthDp < 260 -> WidgetSize.Medium
    else -> WidgetSize.Wide
}

internal fun widgetLayout(size: WidgetSize): Int =
    if (size == WidgetSize.Narrow) R.layout.widget_search_narrow else R.layout.widget_search

/** Request codes differ so that no tap replaces another's PendingIntent. */
internal enum class WidgetTap(val action: String, val requestCode: Int) {
    Search(ACTION_FOCUS_ADDRESS, 1),
    NewTab(ACTION_NEW_TAB, 2),
    NewPrivateTab(ACTION_NEW_PRIVATE_TAB, 3),
}

/** An explicit component of this app, so an application id suffix works too. Carries no tab data. */
internal fun widgetIntent(context: Context, tap: WidgetTap): Intent =
    Intent(context, ShortcutActivity::class.java).setAction(tap.action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private fun pending(context: Context, tap: WidgetTap): PendingIntent =
    PendingIntent.getActivity(context, tap.requestCode, widgetIntent(context, tap), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

/** Search bar, New tab and New private tab. Nothing about tabs is ever put on it. */
class SearchWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it, manager.getAppWidgetOptions(it)) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        update(context, manager, id, options)
    }

    private fun update(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        val size = widgetSize(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 } ?: 250)
        val views = RemoteViews(context.packageName, widgetLayout(size))
        views.setOnClickPendingIntent(R.id.widget_search, pending(context, WidgetTap.Search))
        views.setOnClickPendingIntent(R.id.widget_new_tab, pending(context, WidgetTap.NewTab))
        if (size != WidgetSize.Narrow) {
            views.setOnClickPendingIntent(R.id.widget_new_private, pending(context, WidgetTap.NewPrivateTab))
            if (size == WidgetSize.Medium) views.setTextViewText(R.id.widget_search_text, context.getString(R.string.widget_search_short))
        }
        manager.updateAppWidget(id, views)
    }
}
