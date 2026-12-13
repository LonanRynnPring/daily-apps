package com.dailyapps.ideainbox;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Turns ideas into the lines the daily-apps repo understands. */
final class Format {
    static final int REQUESTS = 0;
    static final int IDEAS = 1;
    static final int MESSAGE = 2;
    static final String[] NAMES = {"REQUESTS.md", "IDEAS.md", "Message"};

    private Format() {
    }

    /** Squashes any text onto one line so each idea stays one Markdown list item. */
    static String oneLine(String s) {
        return s == null ? "" : s.replaceAll("\\s+", " ").trim();
    }

    static String body(Idea idea) {
        String title = oneLine(idea.title);
        String details = oneLine(idea.details);
        String prefix = idea.kind == Idea.WEB ? "Web app: "
                : idea.kind == Idea.IMPROVE ? "Improvement: " : "";
        if (details.length() == 0) {
            return prefix + title;
        }
        boolean punctuated = title.endsWith(".") || title.endsWith("!")
                || title.endsWith("?") || title.endsWith(":");
        return prefix + title + (punctuated ? " " : ": ") + details;
    }

    static String slug(String title) {
        String[] words = oneLine(title).toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
        StringBuilder out = new StringBuilder();
        int used = 0;
        for (String w : words) {
            if (w.length() == 0 || w.equals("a") || w.equals("an") || w.equals("the")) {
                continue;
            }
            if (used > 0) {
                out.append('-');
            }
            out.append(w);
            if (++used == 3) {
                break;
            }
        }
        return used == 0 ? "idea" : out.toString();
    }

    static String line(Idea idea, int format) {
        if (format == IDEAS) {
            String date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(idea.created));
            return "- " + date + " " + slug(idea.title) + ": " + body(idea);
        }
        return "- [ ] " + body(idea);
    }

    static String batch(List<Idea> ideas, int format) {
        StringBuilder out = new StringBuilder();
        if (format == MESSAGE) {
            out.append("Please add these to the bottom of \"Specific ideas\" in REQUESTS.md ")
                    .append("in my daily-apps repo, keeping this order:\n\n");
        }
        for (int i = 0; i < ideas.size(); i++) {
            if (i > 0) {
                out.append('\n');
            }
            out.append(line(ideas.get(i), format));
        }
        return out.toString();
    }
}
