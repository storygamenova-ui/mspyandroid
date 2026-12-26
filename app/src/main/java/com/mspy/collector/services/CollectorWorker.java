package com.mspy.collector.services;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import java.util.concurrent.TimeUnit;

public class CollectorWorker extends Worker {
    private static final String TAG = "MSPY";
    private static final String WORK_NAME = "mspy_collector_work";

    public CollectorWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Log.d(TAG, "CollectorWorker: iniciando serviço");
        Context context = getApplicationContext();
        
        Intent service = new Intent(context, CollectorService.class);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(service);
            } else {
                context.startService(service);
            }
        } catch (Exception e) {
            Log.w(TAG, "CollectorWorker: falha ao iniciar CollectorService (restrição de background): " + e.getMessage());
        }
        
        return Result.success();
    }

    public static void schedule(Context context) {
        PeriodicWorkRequest work = new PeriodicWorkRequest.Builder(
                CollectorWorker.class,
                15, // Intervalo mínimo do WorkManager
                TimeUnit.MINUTES
        ).setConstraints(
                new androidx.work.Constraints.Builder()
                        .setRequiresBatteryNotLow(false)
                        .setRequiresCharging(false)
                        .build()
        ).build();

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                work
        );
        
        Log.d(TAG, "CollectorWorker agendado (15 min)");
    }
}
