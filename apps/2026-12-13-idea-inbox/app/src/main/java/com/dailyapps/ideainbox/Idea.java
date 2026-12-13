package com.dailyapps.ideainbox;

/** One captured idea. sentAt is 0 while it is still waiting to be sent. */
final class Idea {
    static final int APP = 0;
    static final int WEB = 1;
    static final int IMPROVE = 2;
    static final String[] KINDS = {"New app", "Web app", "Improvement"};

    long id;
    long created;
    long sentAt;
    int kind;
    String title = "";
    String details = "";

    boolean unsent() {
        return sentAt == 0;
    }

    String fullText() {
        return details.length() == 0 ? title : title + " " + details;
    }
}
