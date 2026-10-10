package com.notes.tacknotes;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * BroadcastReceiver handling background notification actions like "Unpin".
 */
public class NotificationActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if ("com.notes.tacknotes.UNPIN_NOTE".equals(intent.getAction())) {
            String noteId = intent.getStringExtra("noteId");
            if (noteId != null && !noteId.trim().isEmpty()) {
                NotificationManager notificationManager =
                        (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
                if (notificationManager != null) {
                    notificationManager.cancel(noteId.hashCode());
                }
            }
        }
    }
}
