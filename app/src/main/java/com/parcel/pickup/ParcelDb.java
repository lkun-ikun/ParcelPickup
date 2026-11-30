package com.parcel.pickup;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class ParcelDb extends SQLiteOpenHelper {

    private static final String DB_NAME = "parcels.db";
    private static final int DB_VERSION = 1;
    private static final String TABLE = "parcels";

    private static ParcelDb instance;

    public static synchronized ParcelDb get(Context context) {
        if (instance == null) {
            instance = new ParcelDb(context.getApplicationContext());
        }
        return instance;
    }

    private ParcelDb(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "station TEXT," +
                "code TEXT," +
                "location TEXT," +
                "company TEXT," +
                "source TEXT," +
                "arrived_at INTEGER," +
                "expires_at INTEGER," +
                "taken_at INTEGER," +
                "status TEXT," +
                "created_at INTEGER)");
        db.execSQL("CREATE INDEX idx_parcel_code ON " + TABLE + " (code, station)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // 原型阶段直接重建
    }

    /** 返回新记录 id；重复（同驿站、同取件码、到达时间相近）返回 -1。 */
    public synchronized long insert(Parcel p) {
        SQLiteDatabase db = getWritableDatabase();

        // 同一条短信可能被“实时接收”和“重新扫描收件箱”各处理一次，12 小时内视为同一条
        long window = 12L * 3600 * 1000;
        Cursor cursor = db.query(TABLE, new String[]{"id", "status"},
                "code=? AND station=? AND arrived_at BETWEEN ? AND ?",
                new String[]{
                        p.code, p.station,
                        String.valueOf(p.arrivedAt - window),
                        String.valueOf(p.arrivedAt + window)
                }, null, null, "id DESC", "1");
        boolean exists = cursor.moveToFirst();
        long existingId = exists ? cursor.getLong(0) : -1;
        String existingStatus = exists ? cursor.getString(1) : "";
        cursor.close();

        ContentValues values = new ContentValues();
        values.put("station", p.station);
        values.put("code", p.code);
        values.put("location", p.location);
        values.put("company", p.company);
        values.put("source", p.source);
        values.put("arrived_at", p.arrivedAt);
        values.put("expires_at", p.expiresAt);
        values.put("taken_at", p.takenAt);
        values.put("status", p.status);
        values.put("created_at", p.createdAt);

        if (exists) {
            // 已取/已过期的记录不要被重新扫描“复活”
            if ("pending".equals(existingStatus)) {
                values.remove("created_at");
                values.remove("status");
                values.remove("taken_at");
                db.update(TABLE, values, "id=?", new String[]{String.valueOf(existingId)});
            }
            return -1;
        }
        return db.insert(TABLE, null, values);
    }

    public synchronized List<Parcel> all() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(TABLE, null, null, null, null, null, "id DESC");
        List<Parcel> list = new ArrayList<>();
        while (cursor.moveToNext()) {
            list.add(read(cursor));
        }
        cursor.close();

        Collections.sort(list, new Comparator<Parcel>() {
            @Override
            public int compare(Parcel a, Parcel b) {
                int oa = order(a.statusNow());
                int ob = order(b.statusNow());
                if (oa != ob) return oa - ob;
                if ("pending".equals(a.statusNow())) {
                    return Long.compare(a.expiresAt, b.expiresAt);
                }
                return Long.compare(b.arrivedAt, a.arrivedAt);
            }
        });
        return list;
    }

    private static int order(String status) {
        if ("pending".equals(status)) return 0;
        if ("taken".equals(status)) return 1;
        return 2;
    }

    private Parcel read(Cursor c) {
        Parcel p = new Parcel();
        p.id = c.getLong(c.getColumnIndexOrThrow("id"));
        p.station = value(c, "station");
        p.code = value(c, "code");
        p.location = value(c, "location");
        p.company = value(c, "company");
        p.source = value(c, "source");
        p.arrivedAt = c.getLong(c.getColumnIndexOrThrow("arrived_at"));
        p.expiresAt = c.getLong(c.getColumnIndexOrThrow("expires_at"));
        p.takenAt = c.getLong(c.getColumnIndexOrThrow("taken_at"));
        p.status = value(c, "status");
        p.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return p;
    }

    private static String value(Cursor c, String column) {
        String v = c.getString(c.getColumnIndexOrThrow(column));
        return v == null ? "" : v;
    }

    public synchronized void updateStatus(long id, String status, long takenAt) {
        ContentValues values = new ContentValues();
        values.put("status", status);
        values.put("taken_at", takenAt);
        getWritableDatabase().update(TABLE, values, "id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void delete(long id) {
        getWritableDatabase().delete(TABLE, "id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void clear() {
        getWritableDatabase().delete(TABLE, null, null);
    }

    public synchronized Parcel find(long id) {
        Cursor cursor = getReadableDatabase().query(TABLE, null, "id=?",
                new String[]{String.valueOf(id)}, null, null, null, "1");
        Parcel p = cursor.moveToFirst() ? read(cursor) : null;
        cursor.close();
        return p;
    }
}
