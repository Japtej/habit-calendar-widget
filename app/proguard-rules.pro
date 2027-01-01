# Keep Jetpack Glance ActionCallback classes & constructors (instantiated via reflection by RemoteViews)
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}
-keep class com.habitwidget.app.widget.** { *; }
