package com.calchider.app.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import java.util.List;

@Dao
public interface HistoryDao {
    @Query("SELECT * FROM HistoryItem ORDER BY id DESC LIMIT 100") List<HistoryItem> recent();
    @Insert void add(HistoryItem h);
    @Query("DELETE FROM HistoryItem WHERE id NOT IN (SELECT id FROM HistoryItem ORDER BY id DESC LIMIT 100)") void trim();
    @Query("DELETE FROM HistoryItem") void clear();
}
