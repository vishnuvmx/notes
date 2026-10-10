package com.notes.tacknotes;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.database.Cursor;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import io.flutter.embedding.android.FlutterActivity;
import io.flutter.embedding.engine.FlutterEngine;
import io.flutter.plugin.common.MethodChannel;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends FlutterActivity {
    private static final String CHANNEL_NAME = "com.notes.tacknotes/process_text";
    private MethodChannel methodChannel;
    private Map<String, Object> pendingPayload;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        createNotificationChannels();
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    @Override
    public void configureFlutterEngine(@NonNull FlutterEngine flutterEngine) {
        super.configureFlutterEngine(flutterEngine);
        methodChannel = new MethodChannel(flutterEngine.getDartExecutor().getBinaryMessenger(), CHANNEL_NAME);
        methodChannel.setMethodCallHandler((call, result) -> {
            switch (call.method) {
                case "getInitialText": {
                    Map<String, Object> payload = pendingPayload;
                    pendingPayload = null;
                    result.success(payload);
                    break;
                }
                case "showQuickCapture": {
                    showQuickCaptureNotification();
                    result.success(true);
                    break;
                }
                case "hideQuickCapture": {
                    hideQuickCaptureNotification();
                    result.success(true);
                    break;
                }
                case "updateShortcuts": {
                    List<Map<String, Object>> list = call.argument("shortcuts");
                    if (list == null) {
                        list = new ArrayList<>();
                    }
                    updateDynamicShortcuts(list);
                    result.success(true);
                    break;
                }
                default:
                    result.notImplemented();
                    break;
            }
        });

        // Deliver any pending payload that arrived before the channel was ready
        if (pendingPayload != null) {
            methodChannel.invokeMethod("onReceiveText", pendingPayload);
        }
    }

    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            if (notificationManager != null) {
                NotificationChannel quickCaptureChannel = new NotificationChannel(
                        "tack_quick_capture",
                        "Quick Capture",
                        NotificationManager.IMPORTANCE_LOW
                );
                quickCaptureChannel.setDescription("1-tap quick note capture in status bar");
                quickCaptureChannel.setShowBadge(false);
                notificationManager.createNotificationChannel(quickCaptureChannel);
            }
        }
    }

    @SuppressWarnings("deprecation")
    private void showQuickCaptureNotification() {
        NotificationManager notificationManager =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (notificationManager == null) return;

        Intent quickIntent = new Intent(this, MainActivity.class);
        quickIntent.setAction("com.notes.tacknotes.QUICK_CAPTURE");
        quickIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                7777,
                quickIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this, "tack_quick_capture");
        } else {
            builder = new Notification.Builder(this);
        }

        builder.setContentTitle("Quick Note")
                .setContentText("Tap to jot down a fast note or checklist")
                .setSmallIcon(R.drawable.ic_stat_tack)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setAutoCancel(false);

        notificationManager.notify(7777, builder.build());
    }

    private void hideQuickCaptureNotification() {
        NotificationManager notificationManager =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (notificationManager != null) {
            notificationManager.cancel(7777);
        }
    }

    private void updateDynamicShortcuts(List<Map<String, Object>> shortcutsList) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            try {
                ShortcutManager shortcutManager = getSystemService(ShortcutManager.class);
                if (shortcutManager == null) return;

                List<ShortcutInfo> shortcuts = new ArrayList<>();
                int limit = Math.min(2, shortcutsList.size());
                for (int index = 0; index < limit; index++) {
                    Map<String, Object> item = shortcutsList.get(index);
                    Object idObj = item.get("id");
                    if (!(idObj instanceof String)) continue;
                    String id = (String) idObj;

                    Object titleObj = item.get("title");
                    String title = (titleObj instanceof String && !((String) titleObj).trim().isEmpty())
                            ? (String) titleObj
                            : "Untitled Note";

                    Intent intent = new Intent(this, MainActivity.class);
                    intent.setAction("com.notes.tacknotes.OPEN_NOTE");
                    intent.putExtra("noteId", id);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

                    String shortLabel = title.length() > 16 ? title.substring(0, 16) : title;
                    String longLabel = title.length() > 30 ? title.substring(0, 30) : title;

                    ShortcutInfo shortcut = new ShortcutInfo.Builder(this, "dynamic_note_" + id)
                            .setShortLabel(shortLabel)
                            .setLongLabel(longLabel)
                            .setRank(index)
                            .setIcon(Icon.createWithResource(this, R.drawable.ic_shortcut_new_note))
                            .setIntent(intent)
                            .build();
                    shortcuts.add(shortcut);
                }
                shortcutManager.setDynamicShortcuts(shortcuts);
            } catch (Exception ignored) {
                // Ignore launcher shortcut exceptions gracefully
            }
        }
    }

    @SuppressWarnings("deprecation")
    private void handleIntent(@Nullable Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (action == null) return;

        if ("com.notes.tacknotes.OPEN_NOTE".equals(action)) {
            String noteId = intent.getStringExtra("noteId");
            if (noteId != null && !noteId.trim().isEmpty()) {
                Map<String, Object> payload = new HashMap<>();
                payload.put("action", "OPEN_NOTE");
                payload.put("noteId", noteId);
                deliverPayload(payload);
            }
            return;
        }

        if ("com.notes.tacknotes.QUICK_CAPTURE".equals(action)) {
            Map<String, Object> payload = new HashMap<>();
            payload.put("action", "QUICK_CAPTURE");
            deliverPayload(payload);
            return;
        }

        if (Intent.ACTION_PROCESS_TEXT.equals(action)
                || Intent.ACTION_SEND.equals(action)
                || Intent.ACTION_SEND_MULTIPLE.equals(action)
                || Intent.ACTION_VIEW.equals(action)) {

            String text = null;
            String fileName = null;
            String title = null;
            String imagePath = null;

            switch (action) {
                case Intent.ACTION_VIEW: {
                    Uri uri = intent.getData();
                    if (uri != null) {
                        // Handle tack:// deep-link shortcuts (long-press app icon)
                        if ("tack".equals(uri.getScheme()) && "action".equals(uri.getHost())) {
                            String shortcutAction = mapShortcutPath(uri.getPath());
                            if (shortcutAction != null) {
                                Map<String, Object> payload = new HashMap<>();
                                payload.put("action", shortcutAction);
                                payload.put("text", "");
                                deliverPayload(payload);
                            }
                            return;
                        }
                        // Regular file open (content:// or file://)
                        fileName = resolveFileName(uri);
                        text = readFileContent(uri);
                    }
                    break;
                }
                case Intent.ACTION_SEND: {
                    String subject = intent.getStringExtra(Intent.EXTRA_SUBJECT);
                    if (subject == null) {
                        subject = intent.getStringExtra(Intent.EXTRA_TITLE);
                    }
                    if (subject != null && !subject.trim().isEmpty()) {
                        title = subject.trim();
                    }

                    Uri streamUri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
                    String mimeType = intent.getType() != null ? intent.getType() : "";

                    if (streamUri != null && (mimeType.startsWith("image/") || isImageUri(streamUri))) {
                        fileName = resolveFileName(streamUri);
                        imagePath = saveImageToInternal(streamUri, fileName);
                        String extraText = intent.getStringExtra(Intent.EXTRA_TEXT);
                        text = extraText != null ? extraText : "";
                    } else if (streamUri != null) {
                        fileName = resolveFileName(streamUri);
                        text = readFileContent(streamUri);
                    } else {
                        text = intent.getStringExtra(Intent.EXTRA_TEXT);
                        if (text == null) {
                            CharSequence cs = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
                            if (cs != null) text = cs.toString();
                        }
                    }
                    break;
                }
                case Intent.ACTION_SEND_MULTIPLE: {
                    String subject = intent.getStringExtra(Intent.EXTRA_SUBJECT);
                    if (subject == null) {
                        subject = intent.getStringExtra(Intent.EXTRA_TITLE);
                    }
                    if (subject != null && !subject.trim().isEmpty()) {
                        title = subject.trim();
                    }

                    ArrayList<Uri> streamUris = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
                    if (streamUris != null && !streamUris.isEmpty()) {
                        Uri firstUri = streamUris.get(0);
                        String mimeType = intent.getType() != null ? intent.getType() : "";
                        if (mimeType.startsWith("image/") || isImageUri(firstUri)) {
                            fileName = resolveFileName(firstUri);
                            imagePath = saveImageToInternal(firstUri, fileName);
                            String extraText = intent.getStringExtra(Intent.EXTRA_TEXT);
                            text = extraText != null ? extraText : "";
                        } else {
                            StringBuilder sb = new StringBuilder();
                            for (Uri u : streamUris) {
                                String content = readFileContent(u);
                                if (content != null && !content.trim().isEmpty()) {
                                    if (sb.length() > 0) sb.append("\n\n---\n\n");
                                    sb.append(content);
                                }
                            }
                            text = sb.toString();
                        }
                    } else {
                        text = intent.getStringExtra(Intent.EXTRA_TEXT);
                    }
                    break;
                }
                case Intent.ACTION_PROCESS_TEXT: {
                    CharSequence cs = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
                    text = cs != null ? cs.toString() : intent.getStringExtra(Intent.EXTRA_PROCESS_TEXT);
                    break;
                }
                default:
                    break;
            }

            // Handle empty selections or unreadable files gracefully
            boolean hasText = text != null && !text.trim().isEmpty();
            boolean hasImage = imagePath != null && !imagePath.trim().isEmpty();
            if (!hasText && !hasImage) {
                return;
            }

            // Strip extension for a clean note title if opened from a file
            if ((title == null || title.trim().isEmpty()) && fileName != null && !fileName.trim().isEmpty()) {
                title = fileName.replaceAll("(?i)\\.(md|markdown|txt|png|jpg|jpeg|webp)$", "");
            }

            // If launched with ACTION_PROCESS_TEXT and not read-only, preserve original text
            if (Intent.ACTION_PROCESS_TEXT.equals(action) && text != null) {
                boolean isReadOnly = intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false);
                if (!isReadOnly) {
                    Intent resultIntent = new Intent();
                    resultIntent.putExtra(Intent.EXTRA_PROCESS_TEXT, text);
                    setResult(Activity.RESULT_OK, resultIntent);
                }
            }

            String packageName = resolveCallingPackage(intent);
            String sourceAppName = getAppNameFromPackage(packageName);

            Map<String, Object> payload = new HashMap<>();
            payload.put("text", text != null ? text : "");
            payload.put("title", title);
            payload.put("fileName", fileName);
            payload.put("imagePath", imagePath);
            payload.put("sourceApp", sourceAppName);
            payload.put("packageName", packageName);
            payload.put("action", action);

            deliverPayload(payload);
        }
    }

    private void deliverPayload(Map<String, Object> payload) {
        if (methodChannel != null) {
            methodChannel.invokeMethod("onReceiveText", payload);
        } else {
            pendingPayload = payload;
        }
    }

    @Nullable
    private String mapShortcutPath(@Nullable String path) {
        if (path == null) return null;
        switch (path) {
            case "/new_note":
                return "NEW_NOTE";
            case "/new_whiteboard":
                return "NEW_WHITEBOARD";
            case "/worth_remembering":
                return "WIDGET_WORTH_REMEMBERING";
            case "/done_works":
                return "WIDGET_DONE_WORKS";
            case "/plan_day":
                return "WIDGET_PLAN_DAY";
            default:
                return null;
        }
    }

    @Nullable
    private String resolveFileName(Uri uri) {
        String name = null;
        if ("content".equals(uri.getScheme())) {
            try (Cursor cursor = getContentResolver().query(
                    uri,
                    new String[]{OpenableColumns.DISPLAY_NAME},
                    null,
                    null,
                    null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (index >= 0) {
                        name = cursor.getString(index);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        if (name == null || name.trim().isEmpty()) {
            name = uri.getLastPathSegment();
        }
        return name;
    }

    @Nullable
    private String readFileContent(Uri uri) {
        try (InputStream stream = getContentResolver().openInputStream(uri)) {
            if (stream == null) return null;
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                char[] buf = new char[4096];
                int read;
                while ((read = reader.read(buf)) != -1) {
                    sb.append(buf, 0, read);
                }
            }
            return sb.toString();
        } catch (Exception ignored) {
            return null;
        }
    }

    @Nullable
    private String resolveCallingPackage(Intent intent) {
        String callingPkg = getCallingPackage();
        if (callingPkg != null && !callingPkg.trim().isEmpty()) return callingPkg;

        ComponentName callingAct = getCallingActivity();
        if (callingAct != null && !callingAct.getPackageName().trim().isEmpty()) {
            return callingAct.getPackageName();
        }

        try {
            Uri refUri = getReferrer();
            if (refUri != null && "android-app".equals(refUri.getScheme())) {
                String host = refUri.getHost();
                if (host != null && !host.trim().isEmpty()) return host;
            }
        } catch (Exception ignored) {
        }

        String extraRef = intent.getStringExtra(Intent.EXTRA_REFERRER_NAME);
        if (extraRef != null && !extraRef.trim().isEmpty()) {
            if (extraRef.startsWith("android-app://")) {
                return extraRef.substring("android-app://".length());
            }
            return extraRef;
        }

        return null;
    }

    @Nullable
    private String getAppNameFromPackage(@Nullable String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) return null;
        try {
            PackageManager pm = getApplicationContext().getPackageManager();
            ApplicationInfo appInfo = pm.getApplicationInfo(packageName, 0);
            return pm.getApplicationLabel(appInfo).toString();
        } catch (Exception ignored) {
            return packageName;
        }
    }

    private boolean isImageUri(Uri uri) {
        String type = getContentResolver().getType(uri);
        if (type != null && type.startsWith("image/")) return true;
        String path = uri.getPath() != null ? uri.getPath().toLowerCase(Locale.ROOT) : "";
        return path.endsWith(".png")
                || path.endsWith(".jpg")
                || path.endsWith(".jpeg")
                || path.endsWith(".webp")
                || path.endsWith(".gif");
    }

    @Nullable
    private String saveImageToInternal(Uri uri, @Nullable String suggestedName) {
        try {
            String extension = "jpg";
            if (suggestedName != null && suggestedName.contains(".")) {
                int dotIdx = suggestedName.lastIndexOf('.');
                if (dotIdx >= 0 && dotIdx < suggestedName.length() - 1) {
                    extension = suggestedName.substring(dotIdx + 1);
                }
            }
            File targetDir = new File(getFilesDir(), "shared_media");
            if (!targetDir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                targetDir.mkdirs();
            }
            File targetFile = new File(targetDir, "img_" + System.currentTimeMillis() + "." + extension);
            try (InputStream input = getContentResolver().openInputStream(uri);
                 OutputStream output = new FileOutputStream(targetFile)) {
                if (input == null) return null;
                byte[] buffer = new byte[8192];
                int len;
                while ((len = input.read(buffer)) != -1) {
                    output.write(buffer, 0, len);
                }
            }
            return targetFile.getAbsolutePath();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
}
