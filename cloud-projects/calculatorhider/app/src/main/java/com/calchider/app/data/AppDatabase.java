package com.calchider.app.data;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {PrivateApp.class, HistoryItem.class}, version = 1, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {
    private static volatile AppDatabase inst;
    public abstract AppDao appDao();
    public abstract HistoryDao historyDao();

    public static AppDatabase get(Context c) {
        if (inst == null) {
            synchronized (AppDatabase.class) {
                if (inst == null) {
                    inst = Room.databaseBuilder(c.getApplicationContext(), AppDatabase.class, "hider.db").build();
                }
            }
        }
        return inst;
    }
}
