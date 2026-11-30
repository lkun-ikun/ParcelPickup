package com.parcel.pickup;

public class Parcel {
    public long id;
    public String station = "";
    public String code = "";
    public String location = "";
    public String company = "";
    public String source = "短信";
    public String status = "pending";
    public long arrivedAt;
    public long expiresAt;
    public long takenAt;
    public long createdAt;

    public String statusNow() {
        if ("taken".equals(status)) return "taken";
        if ("expired".equals(status)) return "expired";
        if (expiresAt > 0 && expiresAt < System.currentTimeMillis()) return "expired";
        return "pending";
    }

    public boolean isUrgent() {
        return "pending".equals(statusNow())
                && expiresAt > 0
                && expiresAt - System.currentTimeMillis() < 4L * 3600 * 1000;
    }

    public String sub() {
        String s = "";
        if (company != null && company.length() > 0) s = company;
        if (location != null && location.length() > 0) {
            s = s.length() > 0 ? s + " · " + location : location;
        }
        return s.length() > 0 ? s : "取件点";
    }

    public String avatar() {
        String s = station == null ? "" : station;
        if (s.contains("丰巢")) return "巢";
        if (s.contains("菜鸟")) return "菜";
        if (s.contains("京东")) return "京";
        if (s.contains("邮政")) return "邮";
        return "递";
    }

    public String pillText() {
        String now = statusNow();
        if ("pending".equals(now)) return isUrgent() ? "即将过期" : "待取";
        if ("taken".equals(now)) return "已取";
        return "已过期";
    }
}
