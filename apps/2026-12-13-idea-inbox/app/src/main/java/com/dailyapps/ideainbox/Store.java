package com.dailyapps.ideainbox;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** All saved data. The list order is the queue order: first is sent first. */
final class Store {
    final SharedPreferences prefs;
    final List<Idea> ideas = new ArrayList<>();

    Store(Context context) {
        prefs = context.getSharedPreferences("inbox", Context.MODE_PRIVATE);
        try {
            merge(prefs.getString("ideas", "[]"));
        } catch (JSONException e) {
            // Keep the unreadable text so that the next save cannot destroy it.
            prefs.edit().putString("ideas_damaged", prefs.getString("ideas", "")).apply();
        }
    }

    /** Adds the ideas in the JSON that are not already here. Returns how many were added. */
    int merge(String json) throws JSONException {
        JSONArray array = new JSONArray(json);
        List<Idea> incoming = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.getJSONObject(i);
            Idea idea = new Idea();
            idea.id = o.getLong("id");
            idea.created = o.optLong("created", idea.id);
            idea.sentAt = o.optLong("sent", 0);
            idea.kind = Math.max(0, Math.min(Idea.KINDS.length - 1, o.optInt("kind", 0)));
            idea.title = o.getString("title");
            idea.details = o.optString("details", "");
            if (find(idea.id) == null) {
                incoming.add(idea);
            }
        }
        ideas.addAll(incoming);
        return incoming.size();
    }

    String toJson() {
        JSONArray array = new JSONArray();
        try {
            for (Idea idea : ideas) {
                JSONObject o = new JSONObject();
                o.put("id", idea.id);
                o.put("created", idea.created);
                o.put("sent", idea.sentAt);
                o.put("kind", idea.kind);
                o.put("title", idea.title);
                o.put("details", idea.details);
                array.put(o);
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return array.toString();
    }

    void save() {
        prefs.edit().putString("ideas", toJson()).apply();
    }

    void replaceAll(String json) {
        ideas.clear();
        try {
            merge(json);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        save();
    }

    Idea find(long id) {
        for (Idea idea : ideas) {
            if (idea.id == id) {
                return idea;
            }
        }
        return null;
    }

    Idea add(String title, String details, int kind) {
        Idea idea = new Idea();
        long now = System.currentTimeMillis();
        idea.id = now;
        while (find(idea.id) != null) {
            idea.id++;
        }
        idea.created = now;
        idea.title = title;
        idea.details = details;
        idea.kind = kind;
        ideas.add(idea);
        save();
        return idea;
    }

    List<Idea> unsent() {
        List<Idea> out = new ArrayList<>();
        for (Idea idea : ideas) {
            if (idea.unsent()) {
                out.add(idea);
            }
        }
        return out;
    }

    /** Swaps an unsent idea with its unsent neighbour (-1 is earlier, +1 is later). */
    void move(Idea idea, int direction) {
        List<Idea> queue = unsent();
        int at = queue.indexOf(idea);
        int to = at + direction;
        if (at < 0 || to < 0 || to >= queue.size()) {
            return;
        }
        int a = ideas.indexOf(idea);
        int b = ideas.indexOf(queue.get(to));
        ideas.set(a, queue.get(to));
        ideas.set(b, idea);
        save();
    }

    void toFront(Idea idea) {
        ideas.remove(idea);
        ideas.add(0, idea);
        save();
    }
}
