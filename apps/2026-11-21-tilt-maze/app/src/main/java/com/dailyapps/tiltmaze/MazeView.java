package com.dailyapps.tiltmaze;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;

/** Draws every screen and runs the frame loop. */
public class MazeView extends View {
    private static final int MENU = 0, LEVELS = 1, PLAY = 2, PAUSED = 3, RESULT = 4, SKINS = 5,
            SETTINGS = 6;
    private static final int B_PLAY = 1, B_LEVELS = 2, B_DAILY = 3, B_SKINS = 4, B_SETTINGS = 5,
            B_MENU = 6, B_LEVEL = 7, B_PAGE = 8, B_PAUSE = 9, B_RESUME = 10, B_RESTART = 11,
            B_CENTRE = 12, B_NEXT = 13, B_SKIN = 14, B_SENS = 15, B_SOUND = 16, B_BUZZ = 17,
            B_CONTROL = 18, B_ZERO = 19;

    private static final int[] WALLS = {
            0xFF4FC3F7, 0xFFBA68C8, 0xFF81C784, 0xFFFFB74D, 0xFF7986CB, 0xFF4DB6AC
    };
    private static final String[] SKIN_NAMES = {"Amber", "Steel", "Jade", "Ruby", "Night", "Gold"};
    private static final int[] SKIN_BASE = {
            0xFFFFA726, 0xFFB0BEC5, 0xFF26A69A, 0xFFE53935, 0xFF5E35B1, 0xFFFFD54F
    };
    private static final int[] SKIN_MARK = {
            0xFFFFE0B2, 0xFF607D8B, 0xFFB2DFDB, 0xFFFFCDD2, 0xFFFFF59D, 0xFFFFFFFF
    };
    private static final int[] SKIN_COST = {0, 6, 15, 27, 42, 60};
    private static final int PER_PAGE = 20;

    private static final class Button {
        final RectF rect;
        final int id, arg;

        Button(RectF rect, int id, int arg) {
            this.rect = rect;
            this.id = id;
            this.arg = arg;
        }
    }

    private static final class Spark {
        float x, y, vx, vy, life;
        int color;
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Store store;
    private final Sound sound;
    private final Vibrator vibrator;
    private final boolean hasSensor;
    private final ArrayList<Button> buttons = new ArrayList<>();
    private final ArrayList<Spark> sparks = new ArrayList<>();
    private final Random random = new Random();

    private int screen = MENU;
    private Game game;
    private int page;
    private int pressedId, pressedArg;

    // Phone angles in radians, smoothed, and the angle that counts as level.
    private float roll, pitch, zeroRoll, zeroPitch;
    private boolean sensed;
    private boolean dragging;
    private float dragX, dragY, stickX, stickY;

    private float countdown;
    private float clock;
    private float resultTime;
    private boolean newBest;
    private long lastNanos;

    private final StringBuilder recording = new StringBuilder();
    private float nextSample;
    private String ghost = "";
    private final float[] trail = new float[24];
    private float spinX, spinY;

    // Where the board sits on screen: origin and pixels per cell.
    private float ox, oy, s;
    private float u = 1f;

    public MazeView(Context context, boolean hasSensor) {
        super(context);
        this.hasSensor = hasSensor;
        store = new Store(context);
        sound = new Sound();
        sound.setOn(store.get("sound", 1) == 1);
        vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        page = (store.unlocked() - 1) / PER_PAGE;
    }

    // ------------------------------------------------------------ lifecycle and input

    public void resume() {
        lastNanos = 0;
        invalidate();
    }

    public void pause() {
        sound.quiet();
        dragging = false;
        if (screen == PLAY) {
            screen = PAUSED;
        }
    }

    public void release() {
        sound.release();
    }

    /** True if the back button was used up here. */
    public boolean back() {
        if (screen == MENU) {
            return false;
        }
        if (screen == PLAY) {
            screen = PAUSED;
            sound.quiet();
        } else {
            screen = MENU;
        }
        invalidate();
        return true;
    }

    public void setGravity(float x, float y, float z) {
        float r = (float) Math.atan2(x, Math.sqrt(y * y + z * z));
        float p = (float) Math.atan2(y, z);
        if (!sensed) {
            roll = r;
            pitch = p;
            sensed = true;
            return;
        }
        roll += (r - roll) * 0.35f;
        pitch += wrap(p - pitch) * 0.35f;
    }

    private static float wrap(float a) {
        while (a > Math.PI) {
            a -= 2 * Math.PI;
        }
        while (a < -Math.PI) {
            a += 2 * Math.PI;
        }
        return a;
    }

    private boolean touchControl() {
        return !hasSensor || store.get("touch", 0) == 1;
    }

    private void centre() {
        if (store.get("flat", 0) == 1) {
            zeroRoll = 0;
            zeroPitch = 0;
        } else {
            zeroRoll = roll;
            zeroPitch = pitch;
        }
    }

    private float tiltX() {
        float k = 0.5f + store.get("sens", 3) * 0.17f;
        float v = touchControl() ? stickX * 3.5f : -(roll - zeroRoll) * 9.81f;
        return Math.max(-6f, Math.min(6f, v * k));
    }

    private float tiltY() {
        float k = 0.5f + store.get("sens", 3) * 0.17f;
        float v = touchControl() ? stickY * 3.5f : wrap(pitch - zeroPitch) * 9.81f;
        return Math.max(-6f, Math.min(6f, v * k));
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            pressedId = 0;
            for (Button b : buttons) {
                if (b.rect.contains(x, y)) {
                    pressedId = b.id;
                    pressedArg = b.arg;
                }
            }
            if (pressedId == 0 && screen == PLAY && touchControl()) {
                dragging = true;
                dragX = x;
                dragY = y;
            }
        } else if (action == MotionEvent.ACTION_MOVE && dragging) {
            float reach = 60 * u;
            stickX = Math.max(-1f, Math.min(1f, (x - dragX) / reach));
            stickY = Math.max(-1f, Math.min(1f, (y - dragY) / reach));
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            dragging = false;
            stickX = 0;
            stickY = 0;
            if (action == MotionEvent.ACTION_UP && pressedId != 0) {
                for (Button b : buttons) {
                    if (b.id == pressedId && b.arg == pressedArg && b.rect.contains(x, y)) {
                        press(b.id, b.arg);
                        break;
                    }
                }
            }
            pressedId = 0;
        }
        invalidate();
        return true;
    }

    private void press(int id, int arg) {
        switch (id) {
            case B_PLAY:
                start(Maze.campaign(store.unlocked()));
                break;
            case B_LEVELS:
                page = (store.unlocked() - 1) / PER_PAGE;
                screen = LEVELS;
                break;
            case B_DAILY:
                start(Maze.daily(Store.date(0)));
                break;
            case B_SKINS:
                screen = SKINS;
                break;
            case B_SETTINGS:
                screen = SETTINGS;
                break;
            case B_MENU:
                screen = MENU;
                break;
            case B_LEVEL:
                start(Maze.campaign(arg));
                break;
            case B_PAGE:
                page = Math.max(0, page + arg);
                break;
            case B_PAUSE:
                screen = PAUSED;
                sound.quiet();
                break;
            case B_RESUME:
                screen = PLAY;
                break;
            case B_RESTART:
                start(game.maze.daily ? Maze.daily(Store.date(0)) : Maze.campaign(game.maze.level));
                break;
            case B_CENTRE:
                centre();
                screen = PLAY;
                countdown = 0.8f;
                break;
            case B_NEXT:
                start(Maze.campaign(game.maze.level + 1));
                break;
            case B_SKIN:
                if (store.totalStars() >= SKIN_COST[arg]) {
                    store.set("skin", arg);
                }
                break;
            case B_SENS:
                store.set("sens", Math.max(1, Math.min(5, store.get("sens", 3) + arg)));
                break;
            case B_SOUND:
                store.set("sound", 1 - store.get("sound", 1));
                sound.setOn(store.get("sound", 1) == 1);
                break;
            case B_BUZZ:
                store.set("buzz", 1 - store.get("buzz", 1));
                break;
            case B_CONTROL:
                store.set("touch", 1 - store.get("touch", 0));
                break;
            case B_ZERO:
                store.set("flat", 1 - store.get("flat", 0));
                break;
            default:
                break;
        }
    }

    private void start(Maze maze) {
        game = new Game(maze);
        screen = PLAY;
        countdown = 1.4f;
        recording.setLength(0);
        nextSample = 0;
        ghost = maze.daily ? store.dailyGhost(Store.date(0)) : store.ghost(maze.level);
        sparks.clear();
        for (int i = 0; i < trail.length; i += 2) {
            trail[i] = game.x;
            trail[i + 1] = game.y;
        }
    }

    // ------------------------------------------------------------ the frame

    private void update(float dt) {
        clock += dt;
        for (int i = sparks.size() - 1; i >= 0; i--) {
            Spark p = sparks.get(i);
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.vy += 3f * dt;
            p.life -= dt;
            if (p.life <= 0) {
                sparks.remove(i);
            }
        }
        if (screen == RESULT) {
            resultTime += dt;
        }
        if (screen != PLAY) {
            return;
        }
        if (countdown > 0) {
            countdown -= dt;
            if (countdown <= 0) {
                centre();
            }
            return;
        }
        float oldX = game.x, oldY = game.y;
        game.step(dt, tiltX(), tiltY());
        if (Math.abs(game.x - oldX) < 0.5f && Math.abs(game.y - oldY) < 0.5f) {
            spinX += (game.x - oldX) / Game.RADIUS;
            spinY += (game.y - oldY) / Game.RADIUS;
        } else {
            for (int i = 0; i < trail.length; i += 2) {
                trail[i] = game.x;
                trail[i + 1] = game.y;
            }
        }
        System.arraycopy(trail, 0, trail, 2, trail.length - 2);
        trail[0] = game.x;
        trail[1] = game.y;

        // Ten samples a second is plenty for a ghost; stop after five minutes.
        while (game.time >= nextSample && recording.length() < 24000) {
            recording.append(hex(game.x)).append(hex(game.y));
            nextSample += 0.1f;
        }

        float speed = (float) Math.sqrt(game.vx * game.vx + game.vy * game.vy);
        sound.roll(game.falling > 0 || game.finished ? 0 : speed / 5f);
        for (int event : game.events) {
            react(event);
        }
        game.events.clear();
        if (game.finished) {
            finish();
        }
    }

    private static String hex(float v) {
        String h = "000" + Integer.toHexString(Math.max(0, Math.min(65535, Math.round(v * 1000))));
        return h.substring(h.length() - 4);
    }

    private void react(int event) {
        sound.event(event, game.bumpStrength);
        if (event == Game.BUMP) {
            buzz(8 + (int) (14 * game.bumpStrength));
        } else if (event == Game.GEM) {
            burst(game.x, game.y, 0xFF80DEEA, 14);
            buzz(25);
        } else if (event == Game.KEY) {
            burst(game.x, game.y, 0xFFFFD54F, 22);
            buzz(40);
        } else if (event == Game.FALL) {
            buzz(120);
        } else if (event == Game.PORTAL) {
            burst(game.x, game.y, 0xFFCE93D8, 16);
            buzz(30);
        } else if (event == Game.WIN) {
            buzz(150);
        }
    }

    private void finish() {
        sound.quiet();
        burst(game.x, game.y, 0xFF81C784, 50);
        if (game.maze.daily) {
            newBest = store.finishDaily(Store.date(0), game.time, recording.toString());
        } else {
            newBest = store.finish(game.maze.level, game.stars(), game.time, recording.toString());
        }
        resultTime = 0;
        screen = RESULT;
    }

    private void burst(float x, float y, int color, int count) {
        for (int i = 0; i < count; i++) {
            Spark p = new Spark();
            double a = random.nextDouble() * Math.PI * 2;
            float speed = 0.6f + random.nextFloat() * 2.6f;
            p.x = x;
            p.y = y;
            p.vx = (float) Math.cos(a) * speed;
            p.vy = (float) Math.sin(a) * speed - 1f;
            p.life = 0.4f + random.nextFloat() * 0.6f;
            p.color = color;
            sparks.add(p);
        }
    }

    @SuppressWarnings("deprecation")
    private void buzz(long ms) {
        if (store.get("buzz", 1) != 1 || vibrator == null || !vibrator.hasVibrator()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 26) {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } else {
            vibrator.vibrate(ms);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 0.016f : Math.min(0.05f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        u = Math.min(getWidth() / 360f, getHeight() / 640f);
        update(dt);
        setKeepScreenOn(screen == PLAY);
        buttons.clear();
        canvas.drawColor(0xFF0E141B);
        switch (screen) {
            case MENU:
                drawMenu(canvas);
                break;
            case LEVELS:
                drawLevels(canvas);
                break;
            case SKINS:
                drawSkins(canvas);
                break;
            case SETTINGS:
                drawSettings(canvas);
                break;
            default:
                drawPlay(canvas);
                break;
        }
        postInvalidateOnAnimation();
    }

    // ------------------------------------------------------------ drawing helpers

    private void text(Canvas c, String value, float x, float y, float size, int color,
                      Paint.Align align) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setTextSize(size * u);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(align);
        c.drawText(value, x, y, paint);
    }

    private void box(Canvas c, float l, float t, float r, float b, float round, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawRoundRect(new RectF(l, t, r, b), round, round, paint);
    }

    private void dot(Canvas c, float x, float y, float r, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawCircle(x, y, r, paint);
    }

    private void ring(Canvas c, float x, float y, float r, float width, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setColor(color);
        c.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void line(Canvas c, float x0, float y0, float x1, float y1, float width, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(color);
        c.drawLine(x0, y0, x1, y1, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void button(Canvas c, String label, String small, float l, float t, float w, float h,
                        int color, int id, int arg) {
        boolean held = pressedId == id && pressedArg == arg;
        float drop = held ? 1 * u : 4 * u;
        box(c, l, t + 4 * u, l + w, t + h + 4 * u, 14 * u, 0x80000000);
        box(c, l, t + 4 * u - drop, l + w, t + h + 4 * u - drop, 14 * u, color);
        float mid = l + w / 2;
        float y = t + h / 2 + 4 * u - drop;
        if (small == null) {
            // Long labels shrink to stay inside the button.
            float size = h > 40 * u ? 18 : 14;
            paint.setTextSize(size * u);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            size *= Math.min(1f, (w - 16 * u) / Math.max(1f, paint.measureText(label)));
            text(c, label, mid, y + 6 * u, size, 0xFFFFFFFF, Paint.Align.CENTER);
        } else {
            text(c, label, mid, y - 1 * u, 18, 0xFFFFFFFF, Paint.Align.CENTER);
            text(c, small, mid, y + 16 * u, 11, 0xDDFFFFFF, Paint.Align.CENTER);
        }
        buttons.add(new Button(new RectF(l, t, l + w, t + h + 4 * u), id, arg));
    }

    private void star(Canvas c, float x, float y, float r, int color) {
        path.reset();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float k = i % 2 == 0 ? r : r * 0.45f;
            float px = x + (float) Math.cos(a) * k;
            float py = y + (float) Math.sin(a) * k;
            if (i == 0) {
                path.moveTo(px, py);
            } else {
                path.lineTo(px, py);
            }
        }
        path.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawPath(path, paint);
    }

    private void diamond(Canvas c, float x, float y, float r, int color) {
        path.reset();
        path.moveTo(x, y - r);
        path.lineTo(x + r * 0.75f, y);
        path.lineTo(x, y + r);
        path.lineTo(x - r * 0.75f, y);
        path.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        c.drawPath(path, paint);
    }

    private void ball(Canvas c, float x, float y, float r, int skin, float rx, float ry) {
        dot(c, x + r * 0.2f, y + r * 0.3f, r, 0x66000000);
        dot(c, x, y, r, SKIN_BASE[skin]);
        // Two spots on opposite sides of the sphere make the rolling visible.
        for (int k = 0; k < 2; k++) {
            double ax = rx + k * Math.PI;
            double ay = ry + k * Math.PI;
            float depth = (float) (Math.cos(ax) * Math.cos(ay));
            if (depth > 0) {
                dot(c, x + (float) Math.sin(ax) * r * 0.62f, y + (float) Math.sin(ay) * r * 0.62f,
                        r * 0.3f * (0.45f + 0.55f * depth), SKIN_MARK[skin]);
            }
        }
        ring(c, x, y, r * 0.95f, r * 0.12f, 0x33000000);
        dot(c, x - r * 0.35f, y - r * 0.4f, r * 0.22f, 0xAAFFFFFF);
    }

    private int skin() {
        return Math.max(0, Math.min(SKIN_BASE.length - 1, store.get("skin", 0)));
    }

    // ------------------------------------------------------------ menu screens

    private void heading(Canvas c, String title) {
        text(c, title, getWidth() / 2f, 62 * u, 30, 0xFFFFFFFF, Paint.Align.CENTER);
        button(c, "Back", null, 14 * u, getHeight() - 62 * u, getWidth() - 28 * u, 44 * u,
                0xFF37474F, B_MENU, 0);
    }

    private void drawMenu(Canvas c) {
        float w = getWidth();
        float mid = w / 2f;
        float top = Math.max(0, (getHeight() - 640 * u) / 2f);
        // A ball doing laps behind the title.
        float a = clock * 1.3f;
        ring(c, mid, top + 150 * u, 74 * u, 8 * u, 0xFF1E2B38);
        ball(c, mid + (float) Math.cos(a) * 74 * u, top + 150 * u + (float) Math.sin(a) * 74 * u,
                17 * u, skin(), a * 3, a * 2);
        text(c, "TILT", mid, top + 143 * u, 34, 0xFF4FC3F7, Paint.Align.CENTER);
        text(c, "MAZE", mid, top + 178 * u, 34, 0xFFFFB74D, Paint.Align.CENTER);

        float bw = Math.min(w - 48 * u, 300 * u);
        float l = mid - bw / 2;
        float y = top + 270 * u;
        button(c, "Play level " + store.unlocked(), null, l, y, bw, 56 * u, 0xFF2E7D32, B_PLAY, 0);
        y += 72 * u;
        float done = store.dailyTime(Store.date(0));
        String sub = done > 0 ? "Today " + seconds(done) : "A new maze every day";
        if (store.streak() > 0) {
            sub += "  ·  " + store.streak() + " day streak";
        }
        button(c, "Daily maze", sub, l, y, bw, 56 * u, 0xFF6A1B9A, B_DAILY, 0);
        y += 72 * u;
        button(c, "Levels", store.totalStars() + " stars", l, y, bw, 56 * u, 0xFF1565C0,
                B_LEVELS, 0);
        y += 72 * u;
        float half = (bw - 12 * u) / 2;
        button(c, "Balls", null, l, y, half, 48 * u, 0xFF455A64, B_SKINS, 0);
        button(c, "Settings", null, l + half + 12 * u, y, half, 48 * u, 0xFF455A64, B_SETTINGS, 0);
    }

    private void drawLevels(Canvas c) {
        heading(c, "Levels");
        float w = getWidth();
        int unlocked = store.unlocked();
        float cellW = (w - 28 * u) / 4f;
        float cellH = Math.min(76 * u, (getHeight() - 230 * u) / 5f);
        for (int i = 0; i < PER_PAGE; i++) {
            int level = page * PER_PAGE + i + 1;
            float x = 14 * u + (i % 4) * cellW;
            float y = 84 * u + (i / 4) * cellH;
            if (level <= unlocked) {
                button(c, String.valueOf(level), null, x + 4 * u, y + 2 * u, cellW - 8 * u,
                        cellH - 10 * u, level == unlocked ? 0xFF2E7D32 : 0xFF263A4C, B_LEVEL,
                        level);
                int got = store.stars(level);
                for (int k = 0; k < 3; k++) {
                    star(c, x + cellW / 2 + (k - 1) * 15 * u, y + cellH - 17 * u, 6 * u,
                            (got & (1 << k)) != 0 ? 0xFFFFD54F : 0x55000000);
                }
            } else {
                box(c, x + 4 * u, y + 2 * u, x + cellW - 4 * u, y + cellH - 4 * u, 14 * u,
                        0xFF18222D);
                text(c, String.valueOf(level), x + cellW / 2, y + cellH / 2 + 4 * u, 16,
                        0xFF455A64, Paint.Align.CENTER);
            }
        }
        float y = getHeight() - 122 * u;
        if (page > 0) {
            button(c, "< Earlier", null, 14 * u, y, 120 * u, 38 * u, 0xFF455A64, B_PAGE, -1);
        }
        if ((page + 1) * PER_PAGE < unlocked) {
            button(c, "Later >", null, w - 134 * u, y, 120 * u, 38 * u, 0xFF455A64, B_PAGE, 1);
        }
    }

    private void drawSkins(Canvas c) {
        heading(c, "Balls");
        int stars = store.totalStars();
        text(c, "You have " + stars + " stars", getWidth() / 2f, 90 * u, 14, 0xFFB0BEC5,
                Paint.Align.CENTER);
        float rowH = Math.min(72 * u, (getHeight() - 180 * u) / 6f);
        for (int i = 0; i < SKIN_BASE.length; i++) {
            float y = 106 * u + i * rowH;
            boolean open = stars >= SKIN_COST[i];
            box(c, 14 * u, y, getWidth() - 14 * u, y + rowH - 8 * u, 14 * u,
                    i == skin() ? 0xFF2E5E35 : 0xFF18222D);
            float mid = y + (rowH - 8 * u) / 2;
            ball(c, 52 * u, mid, 18 * u, i, clock * 2, 0.5f);
            text(c, SKIN_NAMES[i], 88 * u, mid + 6 * u, 18, open ? 0xFFFFFFFF : 0xFF607D8B,
                    Paint.Align.LEFT);
            String note = i == skin() ? "In use" : open ? "Tap to use"
                    : SKIN_COST[i] + " stars";
            text(c, note, getWidth() - 30 * u, mid + 5 * u, 13, 0xFFB0BEC5, Paint.Align.RIGHT);
            buttons.add(new Button(new RectF(14 * u, y, getWidth() - 14 * u, y + rowH - 8 * u),
                    B_SKIN, i));
        }
    }

    private void drawSettings(Canvas c) {
        heading(c, "Settings");
        float w = getWidth();
        float l = 14 * u;
        float bw = w - 28 * u;
        float y = 100 * u;
        int sens = store.get("sens", 3);
        text(c, "Sensitivity", w / 2f, y, 14, 0xFFB0BEC5, Paint.Align.CENTER);
        y += 14 * u;
        button(c, "-", null, l, y, 70 * u, 46 * u, 0xFF455A64, B_SENS, -1);
        button(c, "+", null, w - l - 70 * u, y, 70 * u, 46 * u, 0xFF455A64, B_SENS, 1);
        for (int i = 0; i < 5; i++) {
            dot(c, w / 2f + (i - 2) * 30 * u, y + 25 * u, 9 * u,
                    i < sens ? 0xFF4FC3F7 : 0xFF263A4C);
        }
        y += 68 * u;
        String control = !hasSensor ? "Control: drag (no tilt sensor)"
                : touchControl() ? "Control: drag a finger" : "Control: tilt the phone";
        button(c, control, null, l, y, bw, 48 * u, 0xFF1565C0, B_CONTROL, 0);
        y += 62 * u;
        button(c, store.get("flat", 0) == 1 ? "Level means: lying flat"
                        : "Level means: how you start holding it", null, l, y, bw, 48 * u,
                0xFF1565C0, B_ZERO, 0);
        y += 62 * u;
        button(c, store.get("sound", 1) == 1 ? "Sound: on" : "Sound: off", null, l, y, bw,
                48 * u, 0xFF455A64, B_SOUND, 0);
        y += 62 * u;
        button(c, store.get("buzz", 1) == 1 ? "Vibration: on" : "Vibration: off", null, l, y, bw,
                48 * u, 0xFF455A64, B_BUZZ, 0);
    }

    // ------------------------------------------------------------ the maze

    private float sx(float x) {
        return ox + x * s;
    }

    private float sy(float y) {
        return oy + y * s;
    }

    private static String seconds(float t) {
        return String.format(Locale.US, "%.1fs", t);
    }

    private void drawPlay(Canvas c) {
        Maze m = game.maze;
        float w = getWidth();
        float hud = 74 * u;
        float margin = 10 * u;
        float availH = getHeight() - hud - 30 * u;
        s = Math.min((w - 2 * margin) / m.cols, availH / m.rows);
        ox = (w - m.cols * s) / 2f;
        oy = hud + (availH - m.rows * s) / 2f;

        drawBoard(c, m);

        // Heads-up display.
        text(c, m.daily ? "Daily maze" : "Level " + m.level, 14 * u, 32 * u, 20, 0xFFFFFFFF,
                Paint.Align.LEFT);
        for (int i = 0; i < m.gems.size(); i++) {
            diamond(c, 22 * u + i * 20 * u, 52 * u, 9 * u,
                    i < game.gemCount ? 0xFF4DD0E1 : 0xFF2A3947);
        }
        if (m.key != null) {
            drawKey(c, 22 * u + m.gems.size() * 20 * u + 14 * u, 52 * u, 9 * u,
                    game.hasKey ? 0xFFFFD54F : 0xFF2A3947);
        }
        text(c, seconds(game.time), w / 2f, 34 * u, 24,
                game.time <= m.par ? 0xFFFFFFFF : 0xFFFFAB91, Paint.Align.CENTER);
        float best = m.daily ? store.dailyTime(Store.date(0)) : store.bestTime(m.level);
        String under = "par " + Math.round(m.par) + "s"
                + (best > 0 ? "  ·  best " + seconds(best) : "");
        text(c, under, w / 2f, 55 * u, 11, 0xFF90A4AE, Paint.Align.CENTER);
        if (screen == PLAY) {
            button(c, "II", null, w - 56 * u, 14 * u, 42 * u, 38 * u, 0xFF37474F, B_PAUSE, 0);
        }

        if (screen == PLAY) {
            String news = m.daily ? null : Maze.news(m.level);
            if (countdown > 0) {
                banner(c, news != null ? news
                        : touchControl() ? "Drag to roll" : "Hold it comfortably...");
            } else if (news != null && game.time < 3.5f) {
                text(c, news, w / 2f, getHeight() - 10 * u, 12, 0xFFFFE082, Paint.Align.CENTER);
            }
            if (dragging) {
                ring(c, dragX, dragY, 60 * u, 2 * u, 0x55FFFFFF);
                dot(c, dragX + stickX * 60 * u, dragY + stickY * 60 * u, 14 * u, 0x66FFFFFF);
            } else if (!touchControl() && countdown <= 0) {
                // A spirit level, so you can see what the game thinks "flat" is.
                float x = w - 30 * u;
                float y = getHeight() - 30 * u;
                if (news == null || game.time >= 3.5f) {
                    ring(c, x, y, 18 * u, 2 * u, 0x55FFFFFF);
                    dot(c, x + tiltX() / 6f * 14 * u, y + tiltY() / 6f * 14 * u, 4 * u,
                            0xCCFFFFFF);
                }
            }
        } else if (screen == PAUSED) {
            drawPaused(c);
        } else {
            drawResult(c);
        }
        for (Spark p : sparks) {
            dot(c, sx(p.x), sy(p.y), 3.5f * u * Math.min(1f, p.life * 2), p.color);
        }
    }

    private void banner(Canvas c, String message) {
        float w = getWidth();
        float y = getHeight() * 0.44f;
        box(c, 16 * u, y - 34 * u, w - 16 * u, y + 40 * u, 16 * u, 0xEE000000);
        paint.setTextSize(15 * u);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        float size = 15 * Math.min(1f, (w - 52 * u) / paint.measureText(message));
        text(c, message, w / 2f, y - 4 * u, size, 0xFFFFFFFF, Paint.Align.CENTER);
        float left = Math.max(0, countdown / 1.4f);
        box(c, w / 2f - 60 * u * left, y + 14 * u, w / 2f + 60 * u * left, y + 22 * u, 4 * u,
                0xFF66BB6A);
    }

    private void drawBoard(Canvas c, Maze m) {
        box(c, ox - 6 * u, oy - 6 * u, sx(m.cols) + 6 * u, sy(m.rows) + 6 * u, 10 * u, 0xFF18222D);
        paint.setStyle(Paint.Style.FILL);
        for (int r = 0; r < m.rows; r++) {
            for (int col = 0; col < m.cols; col++) {
                float x = sx(col), y = sy(r);
                if ((r + col) % 2 == 0) {
                    paint.setColor(0xFF1C2834);
                    c.drawRect(x, y, x + s, y + s, paint);
                }
                if (m.floor[r][col] == Maze.ICE) {
                    paint.setColor(0x6681D4FA);
                    c.drawRect(x, y, x + s, y + s, paint);
                    line(c, x + s * 0.2f, y + s * 0.45f, x + s * 0.45f, y + s * 0.2f, s * 0.05f,
                            0x99FFFFFF);
                    line(c, x + s * 0.55f, y + s * 0.8f, x + s * 0.8f, y + s * 0.55f, s * 0.05f,
                            0x66FFFFFF);
                } else if (m.floor[r][col] == Maze.MUD) {
                    paint.setColor(0xAA5D4037);
                    c.drawRect(x, y, x + s, y + s, paint);
                    dot(c, x + s * 0.3f, y + s * 0.35f, s * 0.09f, 0xFF3E2723);
                    dot(c, x + s * 0.7f, y + s * 0.6f, s * 0.12f, 0xFF3E2723);
                    dot(c, x + s * 0.4f, y + s * 0.78f, s * 0.06f, 0xFF3E2723);
                }
                if (m.boost[r][col] >= 0) {
                    drawArrows(c, x + s / 2, y + s / 2, m.boost[r][col]);
                }
            }
        }

        // Start and goal.
        ring(c, sx(0.5f), sy(0.5f), s * 0.3f, s * 0.05f, 0x55FFFFFF);
        float gx = sx(m.cols - 0.5f), gy = sy(m.rows - 0.5f);
        float pulse = (clock * 0.8f) % 1f;
        dot(c, gx, gy, s * 0.36f, 0xFF2E7D32);
        dot(c, gx, gy, s * 0.22f, 0xFF66BB6A);
        ring(c, gx, gy, s * (0.22f + 0.26f * pulse), s * 0.04f,
                ((int) (200 * (1 - pulse)) << 24) | 0xA5D6A7);

        for (float[] h : m.holes) {
            float x = sx(h[0]), y = sy(h[1]), r = h[2] * s;
            dot(c, x, y, r * 1.2f, 0xFF4E342E);
            dot(c, x, y, r, 0xFF1B1210);
            dot(c, x, y + r * 0.15f, r * 0.75f, 0xFF000000);
        }
        if (m.portals != null) {
            for (int i = 0; i < 2; i++) {
                float x = sx(m.portals[i][0]), y = sy(m.portals[i][1]);
                int color = i == 0 ? 0xFFCE93D8 : 0xFF80CBC4;
                dot(c, x, y, s * 0.32f, (color & 0x00FFFFFF) | 0x44000000);
                for (int k = 0; k < 3; k++) {
                    float a = clock * (i == 0 ? 3 : -3) + k * 2.1f;
                    dot(c, x + (float) Math.cos(a) * s * 0.24f,
                            y + (float) Math.sin(a) * s * 0.24f, s * 0.07f, color);
                }
                ring(c, x, y, s * 0.32f, s * 0.04f, color);
            }
        }
        for (int i = 0; i < m.gems.size(); i++) {
            if (!game.taken[i]) {
                float[] g = m.gems.get(i);
                float bob = (float) Math.sin(clock * 3 + i * 2) * s * 0.04f;
                dot(c, sx(g[0]), sy(g[1]) + s * 0.2f, s * 0.1f, 0x55000000);
                diamond(c, sx(g[0]), sy(g[1]) + bob, s * 0.22f, 0xFF4DD0E1);
                diamond(c, sx(g[0]) - s * 0.03f, sy(g[1]) + bob - s * 0.05f, s * 0.09f,
                        0xFFE0F7FA);
            }
        }
        if (m.key != null && !game.hasKey) {
            drawKey(c, sx(m.key[0]), sy(m.key[1]), s * 0.24f, 0xFFFFD54F);
        }

        // Walls: all shadows first so they never cover a neighbouring wall.
        int color = WALLS[(m.level - 1) % WALLS.length];
        drawWalls(c, m, 0x88000000, 0x88000000, s * 0.07f);
        drawWalls(c, m, color, 0xFFF06292, 0);
        if (m.door != null && !game.hasKey) {
            int r = m.door[0], col = m.door[1], side = m.door[2];
            float[] e = edge(r, col, side);
            line(c, e[0], e[1], e[2], e[3], s * 0.2f, 0xFF8D6E63);
            line(c, e[0], e[1], e[2], e[3], s * 0.07f, 0xFFFFD54F);
        }

        drawGhost(c);

        int skin = skin();
        if (game.falling > 0) {
            float k = game.falling / 0.55f;
            ball(c, sx(game.fallX), sy(game.fallY), Game.RADIUS * s * k, skin, spinX, spinY);
        } else {
            for (int i = trail.length - 2; i >= 2; i -= 2) {
                float k = 1f - i / (float) trail.length;
                dot(c, sx(trail[i]), sy(trail[i + 1]), Game.RADIUS * s * k * 0.7f,
                        (SKIN_BASE[skin] & 0x00FFFFFF) | 0x22000000);
            }
            ball(c, sx(game.x), sy(game.y), Game.RADIUS * s, skin, spinX, spinY);
        }

        if (m.dark && screen != RESULT) {
            drawDark(c, m);
        }
    }

    private void drawDark(Canvas c, Maze m) {
        float x = sx(game.x), y = sy(game.y);
        float l = ox - 6 * u, t = oy - 6 * u, r = sx(m.cols) + 6 * u, b = sy(m.rows) + 6 * u;
        c.save();
        c.clipRect(l, t, r, b);
        // Three translucent sheets with growing holes give a soft edge to the light.
        float[] radius = {1.5f, 1.9f, 2.3f};
        int[] shade = {0x77000000, 0xAA000000, 0xF0000000};
        for (int i = 0; i < 3; i++) {
            path.reset();
            path.setFillType(Path.FillType.EVEN_ODD);
            path.addRect(l - 4 * s, t - 4 * s, r + 4 * s, b + 4 * s, Path.Direction.CW);
            path.addCircle(x, y, radius[i] * s, Path.Direction.CW);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(shade[i]);
            c.drawPath(path, paint);
        }
        path.setFillType(Path.FillType.WINDING);
        c.restore();
        // The goal glows faintly so there is something to aim for.
        ring(c, sx(m.cols - 0.5f), sy(m.rows - 0.5f), s * 0.3f, s * 0.06f, 0x8866BB6A);
    }

    private void drawArrows(Canvas c, float x, float y, int dir) {
        float dx = Maze.DC[dir], dy = Maze.DR[dir];
        for (int k = 0; k < 2; k++) {
            float along = (((clock * 1.5f + k * 0.5f) % 1f) - 0.5f) * s * 0.6f;
            float cx = x + dx * along, cy = y + dy * along;
            float a = s * 0.17f;
            line(c, cx - dx * a - dy * a, cy - dy * a - dx * a, cx, cy, s * 0.09f, 0xCCFFEE58);
            line(c, cx - dx * a + dy * a, cy - dy * a + dx * a, cx, cy, s * 0.09f, 0xCCFFEE58);
        }
    }

    private void drawKey(Canvas c, float x, float y, float r, int color) {
        ring(c, x - r * 0.45f, y, r * 0.45f, r * 0.3f, color);
        line(c, x, y, x + r, y, r * 0.3f, color);
        line(c, x + r * 0.55f, y, x + r * 0.55f, y + r * 0.45f, r * 0.25f, color);
        line(c, x + r, y, x + r, y + r * 0.55f, r * 0.25f, color);
    }

    private float[] edge(int r, int col, int side) {
        float x0 = sx(col), y0 = sy(r), x1 = sx(col + 1), y1 = sy(r + 1);
        switch (side) {
            case 0:
                return new float[] {x0, y0, x1, y0};
            case 1:
                return new float[] {x1, y0, x1, y1};
            case 2:
                return new float[] {x0, y1, x1, y1};
            default:
                return new float[] {x0, y0, x0, y1};
        }
    }

    private void drawWalls(Canvas c, Maze m, int color, int rubber, float drop) {
        float width = Game.WALL * 2 * s;
        for (int r = 0; r < m.rows; r++) {
            for (int col = 0; col < m.cols; col++) {
                for (int side = 0; side < 4; side++) {
                    // Each inner wall is shared, so draw only north and west plus the outer edge.
                    if (side == 1 && col != m.cols - 1 || side == 2 && r != m.rows - 1) {
                        continue;
                    }
                    if ((m.open[r][col] & Maze.BIT[side]) != 0) {
                        continue;
                    }
                    float[] e = edge(r, col, side);
                    boolean bouncy = (m.rubber[r][col] & Maze.BIT[side]) != 0;
                    line(c, e[0] + drop, e[1] + drop, e[2] + drop, e[3] + drop, width,
                            bouncy ? rubber : color);
                }
            }
        }
    }

    private void drawGhost(Canvas c) {
        if (ghost.length() < 16 || screen == RESULT) {
            return;
        }
        int samples = ghost.length() / 8;
        float at = game.time * 10f;
        int i = Math.min((int) at, samples - 1);
        int j = Math.min(i + 1, samples - 1);
        float f = Math.min(1f, at - i);
        try {
            float x0 = read(i * 8), y0 = read(i * 8 + 4);
            float x1 = read(j * 8), y1 = read(j * 8 + 4);
            if (Math.abs(x1 - x0) + Math.abs(y1 - y0) > 1.2f) {
                f = 0; // a fall or a portal: do not slide across the maze
            }
            float x = sx(x0 + (x1 - x0) * f), y = sy(y0 + (y1 - y0) * f);
            dot(c, x, y, Game.RADIUS * s, 0x33FFFFFF);
            ring(c, x, y, Game.RADIUS * s, 1.5f * u, 0x88FFFFFF);
        } catch (NumberFormatException e) {
            ghost = "";
        }
    }

    private float read(int from) {
        return Integer.parseInt(ghost.substring(from, from + 4), 16) / 1000f;
    }

    private void drawPaused(Canvas c) {
        float w = getWidth();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xDD0E141B);
        c.drawRect(0, 0, w, getHeight(), paint);
        float y = getHeight() / 2f - 170 * u;
        text(c, "Paused", w / 2f, y, 30, 0xFFFFFFFF, Paint.Align.CENTER);
        float bw = Math.min(w - 48 * u, 300 * u);
        float l = w / 2f - bw / 2;
        y += 30 * u;
        button(c, "Carry on", null, l, y, bw, 52 * u, 0xFF2E7D32, B_RESUME, 0);
        y += 66 * u;
        if (!touchControl()) {
            button(c, "Recentre tilt and carry on", null, l, y, bw, 52 * u, 0xFF1565C0,
                    B_CENTRE, 0);
            y += 66 * u;
        }
        button(c, "Restart", null, l, y, bw, 52 * u, 0xFF455A64, B_RESTART, 0);
        y += 66 * u;
        button(c, "Menu", null, l, y, bw, 52 * u, 0xFF455A64, B_MENU, 0);
    }

    private void drawResult(Canvas c) {
        Maze m = game.maze;
        float w = getWidth();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xDD0E141B);
        c.drawRect(0, 0, w, getHeight(), paint);
        float y = getHeight() / 2f - 200 * u;
        text(c, m.daily ? "Daily maze done" : "Level " + m.level + " clear", w / 2f, y, 28,
                0xFFFFFFFF, Paint.Align.CENTER);
        y += 66 * u;
        int stars = game.stars();
        String[] labels = {"Finished", "Under " + Math.round(m.par) + "s", "All gems"};
        for (int k = 0; k < 3; k++) {
            boolean got = (stars & (1 << k)) != 0;
            float grow = Math.max(0f, Math.min(1f, (resultTime - 0.2f - k * 0.25f) * 4f));
            float x = w / 2f + (k - 1) * 100 * u;
            star(c, x, y, 30 * u, 0xFF263A4C);
            if (got && grow > 0) {
                star(c, x, y, 30 * u * grow, 0xFFFFD54F);
            }
            text(c, labels[k], x, y + 50 * u, 12, got ? 0xFFFFFFFF : 0xFF607D8B,
                    Paint.Align.CENTER);
        }
        y += 100 * u;
        text(c, seconds(game.time), w / 2f, y, 36, 0xFFFFFFFF, Paint.Align.CENTER);
        String note = newBest ? "New best time!" : game.falls == 0 ? "No falls"
                : game.falls + (game.falls == 1 ? " fall" : " falls");
        text(c, note, w / 2f, y + 24 * u, 14, 0xFFFFE082, Paint.Align.CENTER);
        y += 48 * u;
        float bw = Math.min(w - 48 * u, 300 * u);
        float l = w / 2f - bw / 2;
        // Buttons appear after a moment, so a finger already on the screen cannot skip past.
        if (resultTime < 0.6f) {
            return;
        }
        if (!m.daily) {
            button(c, "Next level", null, l, y, bw, 52 * u, 0xFF2E7D32, B_NEXT, 0);
            y += 66 * u;
        }
        button(c, "Race your ghost", null, l, y, bw, 52 * u, 0xFF6A1B9A, B_RESTART, 0);
        y += 66 * u;
        button(c, "Menu", null, l, y, bw, 52 * u, 0xFF455A64, B_MENU, 0);
    }
}
