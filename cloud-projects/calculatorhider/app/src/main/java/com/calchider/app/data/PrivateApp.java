package com.calchider.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity
public class PrivateApp {
    @PrimaryKey @NonNull public String packageName = "";
    public long addedAt;
}
