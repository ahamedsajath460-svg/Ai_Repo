package com.calchider.app.data;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity
public class HistoryItem {
    @PrimaryKey(autoGenerate = true) public long id;
    public String expression;
    public String result;
    public long timestamp;
}
