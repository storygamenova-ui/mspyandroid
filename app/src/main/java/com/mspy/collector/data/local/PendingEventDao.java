package com.mspy.collector.data.local;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import java.util.List;

@Dao
public interface PendingEventDao {
    @Insert
    void insert(PendingEventEntity event);

    @Query("SELECT * FROM pending_events ORDER BY timestamp ASC LIMIT 100")
    List<PendingEventEntity> getPendingEvents();

    @Delete
    void delete(PendingEventEntity event);

    @Query("DELETE FROM pending_events WHERE id = :id")
    void deleteById(long id);
}
