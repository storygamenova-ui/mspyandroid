package com.mspy.collector.data.repository;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.provider.Telephony;
import android.util.Log;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

public class SmsRepository {
    private static final String TAG = "MSPY_SMS";
    private final Context context;

    public SmsRepository(Context context) {
        this.context = context;
    }

    public JsonArray getSmsBatch(long lastSmsDate, int maxBatch) {
        JsonArray messages = new JsonArray();
        try {
            ContentResolver cr = context.getContentResolver();
            String selection = lastSmsDate > 0 ? Telephony.Sms.DATE + " > ?" : null;
            String[] selectionArgs = lastSmsDate > 0 ? new String[]{String.valueOf(lastSmsDate)} : null;

            try (Cursor cursor = cr.query(
                    Telephony.Sms.CONTENT_URI,
                    new String[]{Telephony.Sms.ADDRESS, Telephony.Sms.BODY,
                            Telephony.Sms.DATE, Telephony.Sms.TYPE},
                    selection,
                    selectionArgs,
                    Telephony.Sms.DATE + " DESC")) {

                if (cursor != null) {
                    int count = 0;
                    while (cursor.moveToNext() && count < maxBatch) {
                        String phone = cursor.getString(0);
                        String body = cursor.getString(1);
                        long date = cursor.getLong(2);
                        int type = cursor.getInt(3);

                        JsonObject msg = new JsonObject();
                        msg.addProperty("phone", phone != null ? phone : "");
                        msg.addProperty("body", body != null ? body : "");
                        msg.addProperty("date", date);
                        msg.addProperty("type", type == 1 ? "received" : "sent");
                        messages.add(msg);
                        count++;
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Erro SMS: " + e.getMessage(), e);
        }
        return messages;
    }
}
