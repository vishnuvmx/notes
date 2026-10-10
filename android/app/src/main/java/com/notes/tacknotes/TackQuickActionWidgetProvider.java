package com.notes.tacknotes;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.RemoteViews;

/**
 * 3x3 Responsive Home Screen Quick Actions App Widget ("Make Today's").
 * Surfaces 3 instant tactile capture actions:
 * 1. "Worth remembering...." -> Quick note / memory capture
 * 2. "Done with your works?" -> Task checklist / to-do note
 * 3. "Plan your day" -> Daily plan / priorities
 */
public class TackQuickActionWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(
            Context context,
            AppWidgetManager appWidgetManager,
            int appWidgetId,
            Bundle newOptions) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions);
        updateAppWidget(context, appWidgetManager, appWidgetId);
    }

    private void updateAppWidget(Context context, AppWidgetManager appWidgetManager, int appWidgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_quick_actions);

        // 1. Root / Header tap launches main Tack dashboard
        Intent mainIntent = new Intent(context, MainActivity.class);
        mainIntent.setAction(Intent.ACTION_MAIN);
        mainIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent mainPendingIntent = PendingIntent.getActivity(
                context,
                100,
                mainIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        views.setOnClickPendingIntent(R.id.widget_header, mainPendingIntent);

        // 2. "Worth remembering...." action
        Intent rememberingIntent = new Intent(context, MainActivity.class);
        rememberingIntent.setAction(Intent.ACTION_VIEW);
        rememberingIntent.setData(Uri.parse("tack://action/worth_remembering"));
        rememberingIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent rememberingPendingIntent = PendingIntent.getActivity(
                context,
                101,
                rememberingIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        views.setOnClickPendingIntent(R.id.btn_worth_remembering, rememberingPendingIntent);

        // 3. "Done with your works?" action
        Intent doneWorksIntent = new Intent(context, MainActivity.class);
        doneWorksIntent.setAction(Intent.ACTION_VIEW);
        doneWorksIntent.setData(Uri.parse("tack://action/done_works"));
        doneWorksIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent doneWorksPendingIntent = PendingIntent.getActivity(
                context,
                102,
                doneWorksIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        views.setOnClickPendingIntent(R.id.btn_done_works, doneWorksPendingIntent);

        // 4. "Plan your day" action
        Intent planDayIntent = new Intent(context, MainActivity.class);
        planDayIntent.setAction(Intent.ACTION_VIEW);
        planDayIntent.setData(Uri.parse("tack://action/plan_day"));
        planDayIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent planDayPendingIntent = PendingIntent.getActivity(
                context,
                103,
                planDayIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        views.setOnClickPendingIntent(R.id.btn_plan_day, planDayPendingIntent);

        appWidgetManager.updateAppWidget(appWidgetId, views);
    }
}
