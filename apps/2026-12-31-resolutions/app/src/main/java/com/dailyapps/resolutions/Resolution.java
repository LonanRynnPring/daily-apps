package com.dailyapps.resolutions;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

/** A resolution plus its check-in history, and all the date and progress maths. */
public class Resolution {
    public static final int ONCE = 0, YEAR = 1, MONTH = 2, WEEK = 3, OPEN = 4;

    public long id;
    public String title = "";
    public String note = "";
    public int type = ONCE;
    public int target = 1;
    public int year;
    public int color;
    public boolean archived;
    public List<Integer> days = new ArrayList<Integer>();

    public static class Status {
        public String text = "";
        public int level; // 0 good, 1 behind, 2 neutral
        public float frac = -1; // -1 = no bar
    }

    // ---------------------------------------------------------- dates (epoch days, UTC)

    public static int today() {
        long now = System.currentTimeMillis();
        long local = now + TimeZone.getDefault().getOffset(now);
        return (int) Math.floorDiv(local, 86400000L);
    }

    private static Calendar cal(int day) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.setTimeInMillis(day * 86400000L);
        return c;
    }

    public static int yearOf(int d) {
        return cal(d).get(Calendar.YEAR);
    }

    public static int monthOf(int d) {
        return cal(d).get(Calendar.MONTH);
    }

    public static int domOf(int d) {
        return cal(d).get(Calendar.DAY_OF_MONTH);
    }

    public static int dayOfYear(int d) {
        return cal(d).get(Calendar.DAY_OF_YEAR);
    }

    public static int daysInYear(int d) {
        return cal(d).getActualMaximum(Calendar.DAY_OF_YEAR);
    }

    public static int daysInMonth(int d) {
        return cal(d).getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    public static int epoch(int y, int m, int dom) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.clear();
        c.set(y, m, dom);
        return (int) (c.getTimeInMillis() / 86400000L);
    }

    /** Monday of the week containing d. */
    public static int weekStart(int d) {
        return d - Math.floorMod(d + 3, 7);
    }

    // ---------------------------------------------------------- counting

    private int count(int from, int to) {
        int n = 0;
        for (int d : days) if (d >= from && d <= to) n++;
        return n;
    }

    public int countYear() {
        if (type == OPEN) return days.size();
        return count(epoch(year, 0, 1), epoch(year, 11, 31));
    }

    public int countMonth(int y, int m) {
        int first = epoch(y, m, 1);
        return count(first, first + daysInMonth(first) - 1);
    }

    public int countWeek(int ws) {
        return count(ws, ws + 6);
    }

    public int lastDay() {
        return days.isEmpty() ? -1 : days.get(days.size() - 1);
    }

    public boolean isDone() {
        return countYear() >= Math.max(1, target);
    }

    public int monthsMet(int upTo) {
        int n = 0;
        for (int m = 0; m <= upTo; m++) if (countMonth(year, m) >= target) n++;
        return n;
    }

    public int weeksMet(int fromWs, int toWs) {
        int n = 0;
        for (int ws = fromWs; ws <= toWs; ws += 7) if (countWeek(ws) >= target) n++;
        return n;
    }

    public int streak(int today) {
        int s = 0;
        if (type == MONTH) {
            int y = yearOf(today), m = monthOf(today);
            if (y != year) return 0;
            if (countMonth(y, m) >= target) s++;
            for (int i = m - 1; i >= 0; i--) {
                if (countMonth(y, i) >= target) s++;
                else break;
            }
            return s;
        }
        if (type == WEEK) {
            int ws = weekStart(today);
            if (countWeek(ws) >= target) s++;
            ws -= 7;
            for (int i = 0; i < 200; i++, ws -= 7) {
                if (countWeek(ws) >= target) s++;
                else break;
            }
            return s;
        }
        int d = today;
        if (count(d, d) == 0) d--;
        while (count(d, d) > 0) {
            s++;
            d--;
        }
        return s;
    }

    // ---------------------------------------------------------- status

    private static String when(int today, int day) {
        int diff = today - day;
        if (diff == 0) return "today";
        if (diff == 1) return "yesterday";
        return diff + " days ago";
    }

    public Status status(int today) {
        Status s = new Status();
        int cy = yearOf(today);
        boolean current = year == cy;
        int tg = Math.max(1, target);
        switch (type) {
            case ONCE: {
                boolean done = isDone();
                s.frac = done ? 1 : 0;
                if (done) {
                    s.level = 0;
                    s.text = "Done!";
                } else if (current) {
                    s.level = 2;
                    s.text = "Not done yet - " + (epoch(year, 11, 31) - today) + " days left this year";
                } else {
                    s.level = year < cy ? 1 : 2;
                    s.text = year < cy ? "Not done" : "Not started";
                }
                break;
            }
            case YEAR: {
                int n = countYear();
                s.frac = Math.min(1f, n / (float) tg);
                if (n >= tg) {
                    s.level = 0;
                    s.text = n + " of " + tg + " - target reached!";
                } else if (current) {
                    double expected = tg * dayOfYear(today) / (double) daysInYear(today);
                    if (n >= expected - 0.5) {
                        s.level = 0;
                        s.text = n + " of " + tg + " - on track";
                    } else {
                        s.level = 1;
                        s.text = n + " of " + tg + " - " + (int) Math.ceil(expected - n) + " behind pace";
                    }
                } else {
                    s.level = year < cy ? 1 : 2;
                    s.text = n + " of " + tg;
                }
                break;
            }
            case MONTH: {
                if (current) {
                    int m = monthOf(today);
                    int n = countMonth(year, m);
                    s.frac = Math.min(1f, n / (float) tg);
                    double expected = tg * domOf(today) / (double) daysInMonth(today);
                    String base = n + " of " + tg + " this month";
                    if (n >= tg) {
                        s.level = 0;
                        s.text = base + " - done!";
                    } else if (n >= expected - 0.5) {
                        s.level = 0;
                        s.text = base + " - on track";
                    } else {
                        s.level = 1;
                        s.text = base + " - behind";
                    }
                } else {
                    int met = monthsMet(year < cy ? 11 : -1);
                    s.frac = Math.min(1f, met / 12f);
                    s.level = year < cy ? (met >= 9 ? 0 : 1) : 2;
                    s.text = year < cy ? "Met in " + met + " of 12 months" : "Starts in " + year;
                }
                break;
            }
            case WEEK: {
                if (current) {
                    int ws = weekStart(today);
                    int n = countWeek(ws);
                    s.frac = Math.min(1f, n / (float) tg);
                    double expected = tg * (today - ws + 1) / 7.0;
                    String base = n + " of " + tg + " this week";
                    if (n >= tg) {
                        s.level = 0;
                        s.text = base + " - done!";
                    } else if (n >= expected - 0.5) {
                        s.level = 0;
                        s.text = base + " - on track";
                    } else {
                        s.level = 1;
                        s.text = base + " - behind";
                    }
                } else {
                    int met = year < cy ? weeksMet(weekStart(epoch(year, 0, 1)), weekStart(epoch(year, 11, 31))) : 0;
                    s.frac = Math.min(1f, met / 52f);
                    s.level = year < cy ? (met >= 39 ? 0 : 1) : 2;
                    s.text = year < cy ? "Met in " + met + " weeks" : "Starts in " + year;
                }
                break;
            }
            default: {
                int n = days.size();
                s.level = 2;
                if (n == 0) s.text = "No check-ins yet";
                else s.text = n + (n == 1 ? " check-in" : " check-ins") + " - last " + when(today, lastDay());
                break;
            }
        }
        return s;
    }

    public String typeLabel() {
        switch (type) {
            case ONCE:
                return "Once in " + year;
            case YEAR:
                return target + (target == 1 ? " time" : " times") + " in " + year;
            case MONTH:
                return target + (target == 1 ? " time" : " times") + " every month";
            case WEEK:
                return target + (target == 1 ? " time" : " times") + " every week";
            default:
                return "No target";
        }
    }

    // ---------------------------------------------------------- storage

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private static String dec(String s) {
        try {
            return URLDecoder.decode(s, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    public String serialize() {
        StringBuilder d = new StringBuilder();
        for (int i = 0; i < days.size(); i++) {
            if (i > 0) d.append(',');
            d.append(days.get(i));
        }
        return id + "|" + enc(title) + "|" + enc(note) + "|" + type + "|" + target + "|" + year + "|" + color + "|"
                + (archived ? 1 : 0) + "|" + d;
    }

    public static Resolution parse(String line) {
        try {
            String[] p = line.split("\\|", -1);
            if (p.length < 9) return null;
            Resolution r = new Resolution();
            r.id = Long.parseLong(p[0]);
            r.title = dec(p[1]);
            r.note = dec(p[2]);
            r.type = Integer.parseInt(p[3]);
            r.target = Integer.parseInt(p[4]);
            r.year = Integer.parseInt(p[5]);
            r.color = Integer.parseInt(p[6]);
            r.archived = p[7].equals("1");
            if (p[8].length() > 0) {
                for (String x : p[8].split(",")) r.days.add(Integer.parseInt(x));
            }
            Collections.sort(r.days);
            return r;
        } catch (Exception e) {
            return null;
        }
    }

    public Resolution copy() {
        Resolution r = new Resolution();
        r.id = id;
        r.title = title;
        r.note = note;
        r.type = type;
        r.target = target;
        r.year = year;
        r.color = color;
        r.archived = archived;
        r.days = new ArrayList<Integer>(days);
        return r;
    }
}
