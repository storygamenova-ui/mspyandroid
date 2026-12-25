package com.mspy.collector.services;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "MSPY";
    
    @Override
    public void onReceive(Context context, Intent intent) {
        Log.d(TAG, "BootReceiver: " + intent.getAction());
        
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()) ||
            "android.intent.action.QUICKBOOT_POWERON".equals(intent.getAction()) ||
            "com.htc.intent.action.QUICKBOOT_POWERON".equals(intent.getAction())) {
            
            // Inicia o serviço
            Intent service = new Intent(context, CollectorService.class);
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    context.startForegroundService(service);
                } catch (Exception e) {
                    Log.e(TAG, "Erro ao iniciar foreground service no boot: " + e.getMessage());
                }
            } else {
                context.startService(service);
            }
            
            // Agenda alarmes para garantir execução contínua
            AlarmReceiver.scheduleNextAlarm(context);
            
            Log.d(TAG, "Serviço e alarmes iniciados após boot");
        }
    }
}
