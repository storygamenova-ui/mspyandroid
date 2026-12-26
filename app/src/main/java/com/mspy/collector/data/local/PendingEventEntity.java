package com.mspy.collector.data.local;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "pending_events")
public class PendingEventEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public String endpoint;
    public String payloadJson;
    public long timestamp;

    public PendingEventEntity(String endpoint, String payloadJson, long timestamp) {
        this.endpoint = endpoint;
        this.payloadJson = payloadJson;
        this.timestamp = timestamp;
    }
}
