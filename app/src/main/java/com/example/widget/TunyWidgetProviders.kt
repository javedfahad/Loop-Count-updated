package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

abstract class BaseTunyWidgetProvider(
    private val widgetType: TunyWidgetType
) : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        WidgetUpdater.updateType(context, widgetType, appWidgetIds)
    }

    override fun onEnabled(context: Context) {
        WidgetUpdater.updateAll(context)
    }
}

class CapsuleWidgetProvider : BaseTunyWidgetProvider(TunyWidgetType.CAPSULE)
class SearchPlayWidgetProvider : BaseTunyWidgetProvider(TunyWidgetType.SEARCH_PLAY)
class ShortcutsWidgetProvider : BaseTunyWidgetProvider(TunyWidgetType.SHORTCUTS)
class MediumWidgetProvider : BaseTunyWidgetProvider(TunyWidgetType.MEDIUM)
class LargeWidgetProvider : BaseTunyWidgetProvider(TunyWidgetType.LARGE)
