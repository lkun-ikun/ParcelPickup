package com.parcel.pickup;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 从取件短信里解析驿站、取件码、货架/柜机、快递公司。
 * 规则集中在这里，便于维护和扩展。
 */
public final class Parser {

    public static class Result {
        public String station = "";
        public String code = "";
        public String location = "";
        public String company = "";
        public String raw = "";

        public boolean hasCode() {
            return code != null && code.length() > 0;
        }
    }

    private static final Pattern[] CODE_PATTERNS = new Pattern[]{
            Pattern.compile("(?:取件码|取货码|提货码|领取码|密码)\\s*[：:是为]?\\s*([0-9A-Za-z][0-9A-Za-z\\-]{2,15})"),
            Pattern.compile("(?:取件码|取货码|提货码|领取码)\\s*([0-9\\-]{3,12})"),
            Pattern.compile("(?:^|[^\\d])(\\d{1,2}-\\d{1,2}-\\d{3,5})(?:[^\\d]|$)")
    };

    private static final Pattern STATION_ACTION = Pattern.compile(
            "(?:已到|到达|已送达|已放入|已存放于|送至|放在|位于)\\s*([^，。；;\\s]{2,26}?(?:驿站|快递柜|智能柜|自提点|服务点|便利店|超市|店))");

    private static final Pattern STATION_PLAIN = Pattern.compile(
            "([\\u4e00-\\u9fa5A-Za-z0-9·（）()\\-]{2,24}?(?:驿站|快递柜|智能柜|自提点|服务点))");

    private static final Pattern STATION_BRACKET = Pattern.compile("【([^】]{2,24})】");

    private static final Pattern LOC_SHELF = Pattern.compile("货架\\s*([0-9]{1,2})\\s*层");
    private static final Pattern LOC_CABINET = Pattern.compile("柜机\\s*([A-Za-z]?\\s*-?\\s*[0-9]{1,4})");
    private static final Pattern LOC_NUMBER = Pattern.compile("([A-Za-z]?[0-9]{1,3}\\s*号柜)");
    private static final Pattern LOC_ADDRESS = Pattern.compile("(?:地址|位置)[：:]\\s*([^，。；;\\s]{2,24})");

    private static final String[][] COMPANIES = new String[][]{
            {"顺丰", "顺丰速运"},
            {"中通", "中通快递"},
            {"圆通", "圆通速递"},
            {"韵达", "韵达快递"},
            {"申通", "申通快递"},
            {"极兔", "极兔速递"},
            {"邮政", "中国邮政"},
            {"EMS", "中国邮政"},
            {"京东", "京东快递"},
            {"德邦", "德邦快递"},
            {"宅急送", "宅急送"}
    };

    private Parser() {
    }

    public static Result parse(String raw) {
        Result result = new Result();
        if (raw == null) return result;

        String text = raw.replace('\u3000', ' ').trim();
        result.raw = clean(text);
        result.code = detectCode(text);
        result.station = detectStation(text);
        result.location = detectLocation(text);
        result.company = detectCompany(text);

        String prefix = brandPrefix(text);
        if (!prefix.isEmpty() && !result.station.isEmpty() && !result.station.contains(prefix)) {
            result.station = prefix + " · " + result.station;
        }
        if (result.station.isEmpty()) {
            result.station = prefix;
        }
        return result;
    }

    private static String detectCode(String text) {
        for (Pattern pattern : CODE_PATTERNS) {
            Matcher m = pattern.matcher(text);
            if (m.find() && m.group(1) != null) {
                return m.group(1).replaceAll("\\s+", "");
            }
        }
        return "";
    }

    private static String detectStation(String text) {
        Matcher m = STATION_ACTION.matcher(text);
        if (m.find()) return clean(m.group(1));

        m = STATION_PLAIN.matcher(text);
        if (m.find()) return clean(m.group(1));

        m = STATION_BRACKET.matcher(text);
        if (m.find()) {
            String bracket = m.group(1);
            if (bracket.matches(".*(驿站|柜|快递|自提|超市|店).*")) {
                return clean(bracket);
            }
        }
        return "";
    }

    private static String detectLocation(String text) {
        Matcher m = LOC_SHELF.matcher(text);
        if (m.find()) return "货架 " + m.group(1) + " 层";

        m = LOC_CABINET.matcher(text);
        if (m.find()) return "柜机 " + m.group(1).replaceAll("\\s+", "");

        m = LOC_NUMBER.matcher(text);
        if (m.find()) return m.group(1).replaceAll("\\s+", "");

        m = LOC_ADDRESS.matcher(text);
        if (m.find()) return clean(m.group(1));

        return "";
    }

    private static String detectCompany(String text) {
        for (String[] company : COMPANIES) {
            if (text.contains(company[0])) return company[1];
        }
        return "";
    }

    private static String brandPrefix(String text) {
        if (text.contains("菜鸟驿站")) return "菜鸟驿站";
        if (text.contains("丰巢")) return "丰巢";
        return "";
    }

    private static String clean(String s) {
        if (s == null) return "";
        String out = s.replaceAll("\\s+", " ").trim();
        out = out.replaceAll("^[，,。；;：:\\s]+", "");
        out = out.replaceAll("[，,。；;：:\\s]+$", "");
        return out.trim();
    }
}
