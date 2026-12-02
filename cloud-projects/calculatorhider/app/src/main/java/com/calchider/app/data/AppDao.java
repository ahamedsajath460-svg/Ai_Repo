package com.calchider.app.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface AppDao {
    @Query("SELECT packageName FROM PrivateApp") List<String> all();
    @Query("SELECT COUNT(*) FROM PrivateApp WHERE packageName = :p") int exists(String p);
    @Insert(onConflict = OnConflictStrategy.REPLACE) void add(PrivateApp a);
    @Query("DELETE FROM PrivateApp WHERE packageName = :p") void remove(String p);
}
