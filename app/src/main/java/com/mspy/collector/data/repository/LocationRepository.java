package com.mspy.collector.data.repository;

import android.content.Context;
import android.location.Location;
import android.location.LocationManager;
import android.util.Log;
import com.google.gson.JsonObject;

public class LocationRepository {
    private static final String TAG = "MSPY_LOC";
    private final Context context;

    public LocationRepository(Context context) {
        this.context = context;
    }

    public JsonObject getLocation() {
        try {
            LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return null;

            Location loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            String provider = "GPS";

            if (loc == null) {
                loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                provider = "NETWORK";
            }

            if (loc == null) {
                loc = lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER);
                provider = "PASSIVE";
            }

            if (loc == null) return null;

            JsonObject payload = new JsonObject();
            payload.addProperty("lat", loc.getLatitude());
            payload.addProperty("lng", loc.getLongitude());
            payload.addProperty("accuracy", loc.getAccuracy());
            payload.addProperty("timestamp", loc.getTime() > 0 ? loc.getTime() : System.currentTimeMillis());
            payload.addProperty("provider", provider);
            return payload;
        } catch (SecurityException e) {
            Log.e(TAG, "Sem permissão de localização: " + e.getMessage());
        } catch (Exception e) {
            Log.e(TAG, "Erro localização: " + e.getMessage(), e);
        }
        return null;
    }
}
