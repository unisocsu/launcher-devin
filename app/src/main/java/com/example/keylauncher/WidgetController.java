package com.example.keylauncher;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Toast;

import static android.content.Context.MODE_PRIVATE;

public class WidgetController {
    private final Context context;
    private final AppWidgetManager appWidgetManager;
    private final AppWidgetHost appWidgetHost;
    private final FrameLayout widgetContainer;

    private static final int APPWIDGET_HOST_ID = 1024;
    private static final String PREF_NAME = "LauncherPrefs";
    private static final String KEY_WIDGET_ID = "saved_widget_id";

    public WidgetController(Context context, FrameLayout widgetContainer) {
        this.context = context;
        this.widgetContainer = widgetContainer;
        this.appWidgetManager = AppWidgetManager.getInstance(context);
        this.appWidgetHost = new AppWidgetHost(context, APPWIDGET_HOST_ID);
    }

    public void startListening() {
        appWidgetHost.startListening();
    }

    public void stopListening() {
        appWidgetHost.stopListening();
    }

    public int allocateWidgetId() {
        return appWidgetHost.allocateAppWidgetId();
    }

    public void deleteWidgetId(int id) {
        appWidgetHost.deleteAppWidgetId(id);
    }

    public void createWidget(int id, AppWidgetProviderInfo info) {
        AppWidgetHostView hostView = appWidgetHost.createView(context, id, info);
        hostView.setAppWidget(id, info);
        widgetContainer.removeAllViews();
        widgetContainer.addView(hostView);
        widgetContainer.setVisibility(View.VISIBLE);
        context.getSharedPreferences(PREF_NAME, MODE_PRIVATE).edit().putInt(KEY_WIDGET_ID, id).apply();
    }

    public void loadSavedWidget() {
        int id = context.getSharedPreferences(PREF_NAME, MODE_PRIVATE).getInt(KEY_WIDGET_ID, -1);
        if (id != -1) {
            AppWidgetProviderInfo info = appWidgetManager.getAppWidgetInfo(id);
            if (info != null) {
                createWidget(id, info);
                return;
            }
        }
        widgetContainer.setVisibility(View.GONE);
    }

    public void removeWidget() {
        int id = context.getSharedPreferences(PREF_NAME, MODE_PRIVATE).getInt(KEY_WIDGET_ID, -1);
        if (id != -1) {
            deleteWidgetId(id);
            widgetContainer.removeAllViews();
            widgetContainer.setVisibility(View.GONE);
            context.getSharedPreferences(PREF_NAME, MODE_PRIVATE).edit().remove(KEY_WIDGET_ID).apply();
            Toast.makeText(context, "🗑️ וידג'ט הוסר", Toast.LENGTH_SHORT).show();
        }
    }
}
