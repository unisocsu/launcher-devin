package com.example.keylauncher;

import android.app.AlertDialog;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.PopupMenu;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    private boolean isShowingHiddenApps = false;
    private WidgetController widgetController;
    private RecyclerView recyclerView;
    private LauncherAdapter launcherAdapter;
    private List<LauncherItem> launcherItems;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // תצוגת מערכת - סרגל מצב גלוי 📶
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);

        FrameLayout widgetContainer = findViewById(R.id.widget_container);
        widgetController = new WidgetController(this, widgetContainer);
        
        // הוספת אפשרות הסרת וידג'ט בלחיצה ארוכה
        if (widgetContainer != null) {
            widgetContainer.setOnLongClickListener(v -> {
                showWidgetMenu();
                return true;
            });
        }
        
        // תיקון ה-ID לתואם ל-XML שלך
        recyclerView = findViewById(R.id.apps_recycler_view);

        if (recyclerView != null) {
            // אופטימיזציה למכשירים חלשים - 3 עמודות במקום 4
            recyclerView.setLayoutManager(new GridLayoutManager(this, 3));
            recyclerView.setHasFixedSize(true);
            recyclerView.setItemViewCacheSize(20);
            recyclerView.setDrawingCacheEnabled(true);
            recyclerView.setDrawingCacheQuality(View.DRAWING_CACHE_QUALITY_HIGH);
        }

        // טעינת האפליקציות המותקנות במכשיר
        loadInstalledApps();

        launcherAdapter = new LauncherAdapter(this, launcherItems);
        if (recyclerView != null) {
            recyclerView.setAdapter(launcherAdapter);
        }

        // ניהול וידג'טים
        widgetController.loadSavedWidget();
    }

    @Override
    protected void onStart() {
        super.onStart();
        widgetController.startListening();
    }

    @Override
    protected void onStop() {
        super.onStop();
        widgetController.stopListening();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK) {
            if (requestCode == 1) configureWidget(data); // REQUEST_PICK_APPWIDGET
            else if (requestCode == 2) createWidget(data); // REQUEST_CREATE_APPWIDGET
        } else if (requestCode == 1 && data != null) { // REQUEST_PICK_APPWIDGET
            int id = data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
            if (id != -1) widgetController.deleteWidgetId(id);
        }
    }

    private void configureWidget(Intent data) {
        Bundle extras = data.getExtras();
        int id = extras != null ? extras.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) : -1;
        // Need AppWidgetManager in Activity for this, but let's keep it here for now or move to controller
        AppWidgetManager appWidgetManager = AppWidgetManager.getInstance(this);
        AppWidgetProviderInfo info = appWidgetManager.getAppWidgetInfo(id);
        if (info != null && info.configure != null) {
            Intent intent = new Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE);
            intent.setComponent(info.configure);
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
            startActivityForResult(intent, 2); // REQUEST_CREATE_APPWIDGET
        } else {
            createWidget(data);
        }
    }

    private void createWidget(Intent data) {
        Bundle extras = data.getExtras();
        int id = extras != null ? extras.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) : -1;
        if (id == -1) return;
        AppWidgetManager appWidgetManager = AppWidgetManager.getInstance(this);
        AppWidgetProviderInfo info = appWidgetManager.getAppWidgetInfo(id);
        if (info == null) return;
        widgetController.createWidget(id, info);
    }


    // שליפת האפליקציות המותקנות במערכת
    private void loadInstalledApps() {
        launcherItems = new ArrayList<>();
        PackageManager pm = getPackageManager();

        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> appList = pm.queryIntentActivities(mainIntent, 0);
        Set<String> hiddenPackages = HiddenAppsManager.getHiddenPackages(this);

        for (ResolveInfo ri : appList) {
            String pkgName = ri.activityInfo.packageName;
            String label = ri.loadLabel(pm).toString();
            boolean isHidden = hiddenPackages.contains(pkgName);

            // דילוג על אפליקציות מוסתרות במידה ואיננו במצב הצגת מוסתרים
            if (!isHidden || isShowingHiddenApps) {
                launcherItems.add(new AppItem(pkgName, label, null, isHidden));
            }
        }
    }

    // ניהול מקשים, D-Pad וניתוב לווידג'ט
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (WidgetKeyController.handleWidgetKey(this, keyCode)) {
            return true;
        }

        if (keyCode == KeyEvent.KEYCODE_CALL) {
            event.startTracking();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        // לחיצה קצרה על חיוג - לא לעשות כלום
        return super.onKeyUp(keyCode, event);
    }

    @Override
    public boolean onKeyLongPress(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_CALL) {
            openDialer();
            return true;
        }
        return super.onKeyLongPress(keyCode, event);
    }

    private void toggleMousePointerForApp(String packageName) {
        ContentResolver resolver = getContentResolver();
        String mouseSupportList = Settings.Global.getString(resolver, "mouse_support_list");
        
        // יצירת/עדכון הרשימה
        java.util.Set<String> mouseApps = new java.util.HashSet<>();
        if (mouseSupportList != null && !mouseSupportList.isEmpty()) {
            String[] apps = mouseSupportList.split(",");
            for (String app : apps) {
                if (!app.trim().isEmpty()) {
                    mouseApps.add(app.trim());
                }
            }
        }
        
        // הפעלה/כיבוי עכבר לאפליקציה הספציפית
        if (mouseApps.contains(packageName)) {
            mouseApps.remove(packageName);
            Toast.makeText(this, "🖱️ עכבר כובה לאפליקציה", Toast.LENGTH_SHORT).show();
        } else {
            mouseApps.add(packageName);
            Toast.makeText(this, "🖱️ עכבר מופעל לאפליקציה", Toast.LENGTH_SHORT).show();
        }
        
        // שמירת הרשימה המעודכנת
        String newList = String.join(",", mouseApps);
        Settings.Global.putString(resolver, "mouse_support_list", newList);
    }

    private void openDialer() {
        Intent intent = new Intent(Intent.ACTION_DIAL);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    public boolean isPickingDestination() {
        return false;
    }

    public void handleDestinationSelected(int position, View v) {
    }

    public void showContextMenu(View view, int position) {
        if (position >= 0 && position < launcherItems.size()) {
            LauncherItem item = launcherItems.get(position);
            if (!item.isFolder() && item instanceof AppItem) {
                showAppPopupMenu(view, (AppItem) item);
            }
        }
    }

    public void openFolder(FolderItem folder) {
        Toast.makeText(this, "📂 פתיחת תיקייה: " + folder.folderName, Toast.LENGTH_SHORT).show();
    }

    // תפריט אפשרויות (Options Menu)
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1, 0, isShowingHiddenApps ? "🙈 הסתר אפליקציות מוסתרות" : "👁️ הצג אפליקציות מוסתרות");
        menu.add(0, 2, 1, "🧩 הוסף וידג'ט");
        menu.add(0, 3, 2, "🔍 חפש אפליקציה");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case 1:
                isShowingHiddenApps = !isShowingHiddenApps;
                invalidateOptionsMenu();
                loadInstalledApps();
                if (launcherAdapter != null) {
                    launcherAdapter.updateList(launcherItems);
                }
                return true;
            case 2:
                selectWidget();
                return true;
            case 3:
                AppSearchDialog searchDialog = new AppSearchDialog(this, launcherItems);
                searchDialog.show();
                return true;
        }
        return super.onOptionsItemSelected(item);
    }

    // תפריט בלחיצה ארוכה על אפליקציה
    private void showAppPopupMenu(View anchor, AppItem app) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "🎨 ערוך אייקון");
        popup.getMenu().add(0, 2, 1, "✏️ ערוך שם");
        popup.getMenu().add(0, 3, 2, "🖱️ הפעל/כבוי עכבר");
        popup.getMenu().add(0, 4, 3, "📁 העבר לתיקייה");
        popup.getMenu().add(0, 5, 4, "📋 העתק לתיקייה");
        popup.getMenu().add(0, 6, 5, app.isHidden ? "👁️‍🗨️ הצג אפליקציה" : "👁️‍🗨️ הסתר אפליקציה");
        popup.getMenu().add(0, 7, 6, "🗑️ הסר התקנה");

        popup.setOnMenuItemClickListener(menuItem -> {
            switch (menuItem.getItemId()) {
                case 1:
                    showIconEditDialog(app);
                    return true;
                case 2:
                    showRenameDialog(app);
                    return true;
                case 3:
                    toggleMousePointerForApp(app.packageName);
                    return true;
                case 4:
                    moveToFolder(app);
                    return true;
                case 5:
                    copyToFolder(app);
                    return true;
                case 6:
                    app.isHidden = !app.isHidden;
                    HiddenAppsManager.setAppHidden(this, app.packageName, app.isHidden);
                    loadInstalledApps();
                    if (launcherAdapter != null) {
                        launcherAdapter.updateList(launcherItems);
                    }
                    return true;
                case 7:
                    Intent intent = new Intent(Intent.ACTION_DELETE);
                    intent.setData(Uri.parse("package:" + app.packageName));
                    startActivity(intent);
                    return true;
            }
            return false;
        });
        popup.show();
    }

    // ניהול וידג'טים (AppWidgetHost)
    private void selectWidget() {
        int appWidgetId = appWidgetHost.allocateAppWidgetId();
        Intent pickIntent = new Intent(AppWidgetManager.ACTION_APPWIDGET_PICK);
        pickIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        startActivityForResult(pickIntent, REQUEST_PICK_APPWIDGET);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK) {
            if (requestCode == REQUEST_PICK_APPWIDGET) configureWidget(data);
            else if (requestCode == REQUEST_CREATE_APPWIDGET) createWidget(data);
        } else if (requestCode == REQUEST_PICK_APPWIDGET && data != null) {
            int id = data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
            if (id != -1) appWidgetHost.deleteAppWidgetId(id);
        }
    }

    private void configureWidget(Intent data) {
        Bundle extras = data.getExtras();
        int id = extras != null ? extras.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) : -1;
        AppWidgetProviderInfo info = appWidgetManager.getAppWidgetInfo(id);
        if (info != null && info.configure != null) {
            Intent intent = new Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE);
            intent.setComponent(info.configure);
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
            startActivityForResult(intent, REQUEST_CREATE_APPWIDGET);
        } else {
            createWidget(data);
        }
    }

    private void createWidget(Intent data) {
        Bundle extras = data.getExtras();
        int id = extras != null ? extras.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) : -1;
        if (id == -1) return;
        AppWidgetProviderInfo info = appWidgetManager.getAppWidgetInfo(id);
        if (info == null) return;
        AppWidgetHostView hostView = appWidgetHost.createView(this, id, info);
        hostView.setAppWidget(id, info);
        widgetContainer.removeAllViews();
        widgetContainer.addView(hostView);
        widgetContainer.setVisibility(View.VISIBLE);
        getSharedPreferences(PREF_NAME, MODE_PRIVATE).edit().putInt(KEY_WIDGET_ID, id).apply();
    }

    private void loadSavedWidget() {
        int id = getSharedPreferences(PREF_NAME, MODE_PRIVATE).getInt(KEY_WIDGET_ID, -1);
        if (id != -1) {
            AppWidgetProviderInfo info = appWidgetManager.getAppWidgetInfo(id);
            if (info != null) {
                AppWidgetHostView hostView = appWidgetHost.createView(this, id, info);
                hostView.setAppWidget(id, info);
                widgetContainer.removeAllViews();
                widgetContainer.addView(hostView);
                widgetContainer.setVisibility(View.VISIBLE);
                return;
            }
        }
        widgetContainer.setVisibility(View.GONE);
    }

    private void showRenameDialog(AppItem app) {
        EditText input = new EditText(this);
        input.setText(app.customTitle != null ? app.customTitle : app.title);
        new AlertDialog.Builder(this)
            .setTitle("✏️ ערוך שם")
            .setView(input)
            .setPositiveButton("שמור", (d, w) -> {
                app.customTitle = input.getText().toString();
                if (launcherAdapter != null) {
                    launcherAdapter.notifyDataSetChanged();
                }
            })
            .setNegativeButton("ביטול", null)
            .show();
    }

    private void showIconEditDialog(AppItem app) {
        Toast.makeText(this, "🎨 עריכת אייקון - יושם בהמשך", Toast.LENGTH_SHORT).show();
        // TODO: הוספת אפשרות לבחירת אייקון מהגלריה
    }

    private void moveToFolder(AppItem app) {
        Toast.makeText(this, "📁 העברה לתיקייה - יושם בהמשך", Toast.LENGTH_SHORT).show();
        // TODO: הוספת אפשרות לבחירת תיקייה קיימת או יצירת חדשה
    }

    private void copyToFolder(AppItem app) {
        Toast.makeText(this, "📋 העתקה לתיקייה - יושם בהמשך", Toast.LENGTH_SHORT).show();
        // TODO: הוספת אפשרות להעתקה לתיקייה
    }

    private void showWidgetMenu() {
        if (widgetContainer.getChildCount() == 0) {
            Toast.makeText(this, "אין וידג'ט להסרה", Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
            .setTitle("🧩 ניהול וידג'ט")
            .setItems(new String[]{"🗑️ הסר וידג'ט"}, (dialog, which) -> {
                if (which == 0) {
                    removeWidget();
                }
            })
            .show();
    }

    private void removeWidget() {
        int id = getSharedPreferences(PREF_NAME, MODE_PRIVATE).getInt(KEY_WIDGET_ID, -1);
        if (id != -1) {
            appWidgetHost.deleteAppWidgetId(id);
            widgetContainer.removeAllViews();
            widgetContainer.setVisibility(View.GONE);
            getSharedPreferences(PREF_NAME, MODE_PRIVATE).edit().remove(KEY_WIDGET_ID).apply();
            Toast.makeText(this, "🗑️ וידג'ט הוסר", Toast.LENGTH_SHORT).show();
        }
    }

    // מודלים ומחלקות בסיס
    public static class LauncherItem {
        public String title;
        public String customTitle;

        public boolean isFolder() {
            return this instanceof FolderItem;
        }
    }

    public static class AppItem extends LauncherItem {
        public String packageName;
        public String customIconUri;
        public boolean isHidden;

        public AppItem(String packageName, String title, String customTitle, boolean isHidden) {
            this.packageName = packageName;
            this.title = title;
            this.customTitle = customTitle;
            this.isHidden = isHidden;
        }
    }

    public static class FolderItem extends LauncherItem {
        public String folderName;
        public List<AppItem> appsInside;
        public String customIconPath;
        public boolean useFirstAppIcon;

        public FolderItem(String folderName, List<AppItem> appsInside, String customIconPath, boolean useFirstAppIcon) {
            this.folderName = folderName;
            this.title = folderName;
            this.appsInside = appsInside;
            this.customIconPath = customIconPath;
            this.useFirstAppIcon = useFirstAppIcon;
        }
    }
}
