package com.parcel.pickup;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;

import java.util.Calendar;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SmsProcessor {

    public static final String ACTION_REFRESH = "com.parcel.pickup.REFRESH";

    private static final Pattern TIME_BEFORE = Pattern.compile("(\\d{1,2})[:：](\\d{2})\\s*前");
    private static final Pattern DATE_CN = Pattern.compile("(\\d{1,2})月(\\d{1,2})日");

    private SmsProcessor() {
    }

    public static boolean handle(Context context, String text, String sender, long when, boolean notify) {
        if (text == null || text.trim().isEmpty()) return false;

        Parser.Result result = Parser.parse(text);
        if (!result.hasCode()) return false;

        Parcel parcel = new Parcel();
        parcel.station = result.station.isEmpty() ? "快递驿站" : result.station;
        parcel.code = result.code;
        parcel.location = result.location;
        parcel.company = result.company;
        parcel.source = "短信";
        parcel.arrivedAt = when;
        parcel.expiresAt = parseExpiry(text, when);
        parcel.status = "pending";
        parcel.createdAt = System.currentTimeMillis();

        long id = ParcelDb.get(context).insert(parcel);
        if (id == -1) return false;

        parcel.id = id;
        if (notify) {
            NotificationHelper.show(context, parcel);
        }
        context.sendBroadcast(new Intent(ACTION_REFRESH).setPackage(context.getPackageName()));
        return true;
    }

    /** 扫描收件箱，把历史取件短信补进来。since &gt; 0 时只查该时间之后的短信。返回新增条数。 */
    public static int importInbox(Context context, long since) {
        int added = 0;
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(
                    Uri.parse("content://sms/inbox"),
                    new String[]{"address", "body", "date"},
                    since > 0 ? "date >= ?" : null,
                    since > 0 ? new String[]{String.valueOf(since)} : null,
                    "date DESC");
            int scanned = 0;
            while (cursor != null && cursor.moveToNext() && scanned < 400) {
                String body = cursor.getString(1);
                long date = cursor.getLong(2);
                if (body == null || !looksLikePickup(body)) continue;
                scanned++;
                String sender = cursor.getString(0);
                if (handle(context, body, sender, date, false)) {
                    added++;
                }
            }
        } catch (Exception ignored) {
            // 没授权或系统限制时静默失败
        } finally {
            if (cursor != null) cursor.close();
        }
        return added;
    }

    private static boolean looksLikePickup(String body) {
        boolean codeWord = body.contains("取件码") || body.contains("取货码") || body.contains("提货码");
        boolean place = body.contains("驿站") || body.contains("快递柜") || body.contains("丰巢")
                || body.contains("自提点");
        return codeWord || (place && body.contains("取件"));
    }

    /** 从短信里找“21:00 前”“3月5日”这类过期时间，找不到就默认 24 小时。 */
    private static long parseExpiry(String text, long base) {
        Calendar now = Calendar.getInstance();
        now.setTimeInMillis(base == 0 ? System.currentTimeMillis() : base);

        Matcher time = TIME_BEFORE.matcher(text);
        if (time.find()) {
            int hour = Integer.parseInt(time.group(1));
            int minute = Integer.parseInt(time.group(2));
            if (hour <= 23 && minute <= 59) {
                Calendar target = Calendar.getInstance();
                target.setTimeInMillis(base);
                target.set(Calendar.HOUR_OF_DAY, hour);
                target.set(Calendar.MINUTE, minute);
                target.set(Calendar.SECOND, 0);
                target.set(Calendar.MILLISECOND, 0);
                if (target.getTimeInMillis() <= now.getTimeInMillis()) {
                    target.add(Calendar.DAY_OF_MONTH, 1);
                }
                return target.getTimeInMillis();
            }
        }

        Matcher date = DATE_CN.matcher(text);
        if (date.find()) {
            int month = Integer.parseInt(date.group(1));
            int day = Integer.parseInt(date.group(2));
            Calendar target = Calendar.getInstance();
            target.setTimeInMillis(base);
            target.set(Calendar.MONTH, month - 1);
            target.set(Calendar.DAY_OF_MONTH, day);
            target.set(Calendar.HOUR_OF_DAY, 23);
            target.set(Calendar.MINUTE, 59);
            if (target.getTimeInMillis() < now.getTimeInMillis()) {
                target.add(Calendar.YEAR, 1);
            }
            return target.getTimeInMillis();
        }

        return base + 24L * 3600 * 1000;
    }
}
