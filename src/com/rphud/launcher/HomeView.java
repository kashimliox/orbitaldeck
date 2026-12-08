package com.rphud.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathDashPathEffect;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.Vibrator;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Canvas home screen: pages, dock, folders, drag reorder. */
public class HomeView extends View {

    public interface Host {
        void openFolder(String folderId);

        void openDrawer();

        void openSettings();

        void showSlotMenu(int page, int index, boolean dock);

        void showEmptyMenu(int page, int index, boolean dock);
    }

    private int CYAN = 0xFF63E7FF;
    private int PALE = 0xFFB8F7FF;
    private int AMBER = 0xFFFF9B4A;
    private int MUTED = 0xFF5A7C88;

    private final Host host;
    private Core.Layout layout;
    private int page = 0;

    private Bitmap background;
    private float s = 1f;
    private int w, h;

    private String clock = "00:00";
    private String date = "";

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final List<RectF> tileRects = new ArrayList<>();
    private final List<RectF> dockRects = new ArrayList<>();
    private final List<RectF> dotRects = new ArrayList<>();
    private final RectF gearRect = new RectF();
    private final RectF drawerRect = new RectF();

    private float pageOffset = 0f;
    private boolean swiping = false;
    private float downX, downY;
    private long downAt = 0L, lastAt = 0L;
    private float lastX = 0f, vx = 0f;
    private int pressed = -1;
    private int cornerHit = 0;
    private boolean longFired = false;

    private boolean dragging = false;
    private boolean dragDock = false;
    private boolean longMoved = false;
    private boolean pressDock = false;
    private int dragIndex = -1;
    private int dragPage = 0;
    private float dragX, dragY;

    // ---- animation state ----
    private static final long FRAME_MS = 40;          // ~25 fps, leaves headroom
    private long lastFrameMs = 0;
    private float animT = 0f;                         // seconds since first frame
    private boolean animationOn = true;
    private float pressT = 0f;                        // 1 -> 0 decay on press
    private float flashT = 0f;                        // 1 -> 0 decay on launch
    private Bitmap glowBmp;
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sweepPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Shader sweepShader;
    private float[] starX, starY, starPhase, starSpeed, starRadius;
    private final android.graphics.DashPathEffect dashRing =
            new android.graphics.DashPathEffect(new float[]{14f, 10f}, 0f);

    // ---- per-tile sci-fi decoration ----
    private final List<Path> tilePaths = new ArrayList<>();
    private final PathMeasure pathMeasure = new PathMeasure();
    private final Path segPath = new Path();
    private final Path segPath2 = new Path();
    private float pageShownAt = 0f;
    private float pagePulseAt = -10f;
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] posTan = new float[2];
    private Bitmap clockGlowBmp;
    private String clockGlowKey = "";
    private PathMeasure[] tileMeasures;
    private float[] tileLens;
    private int frameNo = 0;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            if (pressed < 0) return;
            longFired = true;
            Core.Slot slot = slotAt(page, pressed, pressDock);
            if (slot == null || slot.isEmpty()) {
                host.showEmptyMenu(page, pressed, pressDock);
                pressed = -1;
                return;
            }
            if (pressDock) {
                host.showSlotMenu(page, pressed, true);
                pressed = -1;
                return;
            }
            dragging = true;
            longMoved = false;
            dragDock = false;
            dragIndex = pressed;
            dragPage = page;
            dragX = downX;
            dragY = downY;
            vibrate();
            invalidate();
        }
    };

    public HomeView(Context context, Host host) {
        super(context);
        this.host = host;
        this.layout = Core.load(context);
        setFocusable(true);
        setFocusableInTouchMode(true);
        stroke.setStyle(Paint.Style.STROKE);
        refreshClock();
    }

    public void reload(Core.Layout l) {
        this.layout = l;
        applyPalette();
        if (page >= l.pages.size()) page = Math.max(0, l.pages.size() - 1);
        buildGeometry();
        invalidate();
    }

    /** Re-read the hue from settings and rebuild every derived colour. */
    public void applyPalette() {
        Core.Palette p = Core.palette(getContext());
        CYAN = p.accent;
        PALE = p.accentSoft;
        AMBER = p.secondary;
        MUTED = p.muted;
        // colour-keyed decor is regenerated below; cached layers must be dropped
        clockGlowBmp = null;
        clockGlowKey = "";
        if (w > 0 && h > 0) {
            background = buildBackground(w, h);
            setBackground(new android.graphics.drawable.BitmapDrawable(getResources(), background));
            buildAnimationAssets();
        }
    }

    public void refreshClock() {
        Date now = new Date();
        clock = new SimpleDateFormat("HH:mm", Locale.US).format(now);
        date = new SimpleDateFormat("yyyy.MM.dd  /  EEE", Locale.US)
                .format(now).toUpperCase(Locale.US);
        invalidate();
    }

    public boolean handleBack() {
        if (dragging) {
            dragging = false;
            invalidate();
            return true;
        }
        if (page != 0) {
            goPage(0);
            return true;
        }
        return false;
    }

    // ---------------- geometry ----------------

    @Override
    protected void onSizeChanged(int nw, int nh, int ow, int oh) {
        super.onSizeChanged(nw, nh, ow, oh);
        w = nw;
        h = nh;
        s = w / 1920f;
        background = buildBackground(w, h);
        setBackground(new android.graphics.drawable.BitmapDrawable(getResources(), background));
        buildAnimationAssets();
        buildGeometry();
    }

    private void buildAnimationAssets() {
        // bottom breathing glow (drawn with modulated alpha each frame)
        int gw = Math.max(1, w);
        int gh = Math.max(1, (int) (h * 0.55f));
        glowBmp = Bitmap.createBitmap(gw, gh, Bitmap.Config.ARGB_8888);
        Canvas gc = new Canvas(glowBmp);
        Paint gp = new Paint();
        gp.setShader(new RadialGradient(gw * 0.5f, gh, gh * 1.05f,
                new int[]{withAlpha(Core.palette(getContext()).glow, 0.33f), withAlpha(Core.palette(getContext()).glow, 0.13f), 0x00000000},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        gc.drawRect(0, 0, gw, gh, gp);

        // moving scan band shader (kept static; canvas translate moves it)
        float band = 190 * s;
        sweepShader = new LinearGradient(0, 0, 0, band,
                new int[]{0x00000000, withAlpha(CYAN, 0.10f), withAlpha(CYAN, 0.20f), 0x00000000},
                new float[]{0f, 0.35f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        sweepPaint.setShader(sweepShader);

        // twinkling star field
        int n = 110;
        starX = new float[n];
        starY = new float[n];
        starPhase = new float[n];
        starSpeed = new float[n];
        starRadius = new float[n];
        Random rnd = new Random(911);
        for (int i = 0; i < n; i++) {
            starX[i] = rnd.nextFloat() * w;
            starY[i] = rnd.nextFloat() * h * 0.78f;
            starPhase[i] = rnd.nextFloat() * 6.283f;
            starSpeed[i] = 0.6f + rnd.nextFloat() * 1.9f;
            starRadius[i] = (0.7f + rnd.nextFloat() * 1.5f) * Math.max(0.6f, s);
        }
    }

    private void buildGeometry() {
        tileRects.clear();
        dockRects.clear();
        dotRects.clear();
        int cols = Math.max(1, layout.cols);
        int rows = Math.max(1, layout.rows);
        float left = 96 * s, right = w - 96 * s;
        float top = 470 * s, bottom = 900 * s;
        float gapX = 26 * s, gapY = 20 * s;
        float tw = (right - left - gapX * (cols - 1)) / cols;
        float th = (bottom - top - gapY * (rows - 1)) / rows;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                float l = left + c * (tw + gapX);
                float t = top + r * (th + gapY);
                tileRects.add(new RectF(l, t, l + tw, t + th));
            }
        }
        int count = Math.max(1, layout.dock.size());
        float spacing = 118 * s;
        float startX = w / 2f - (count - 1) * spacing / 2f;
        for (int i = 0; i < count; i++) {
            float cx = startX + i * spacing;
            dockRects.add(new RectF(cx - 32 * s, 946 * s, cx + 32 * s, 1010 * s));
        }
        int pages = Math.max(1, layout.pages.size());
        float dotY = 1042 * s;
        for (int i = 0; i < pages; i++) {
            float cx = w / 2f + (i - (pages - 1) / 2f) * 24 * s;
            dotRects.add(new RectF(cx - 8 * s, dotY - 8 * s, cx + 8 * s, dotY + 8 * s));
        }

        // persistent corner controls: settings (gear) and app drawer
        gearRect.set(w - 150 * s, 30 * s, w - 86 * s, 94 * s);
        drawerRect.set(w - 246 * s, 30 * s, w - 182 * s, 94 * s);

        // cached tile outlines (used for the travelling current effect)
        tilePaths.clear();
        for (RectF r : tileRects) {
            tilePaths.add(cutCorner(r, 20 * s));
        }
        tileMeasures = new PathMeasure[tilePaths.size()];
        tileLens = new float[tilePaths.size()];
        for (int i = 0; i < tilePaths.size(); i++) {
            PathMeasure pm = new PathMeasure(tilePaths.get(i), false);
            tileMeasures[i] = pm;
            tileLens[i] = pm.getLength();
        }
    }

    private static int withAlpha(int color, float k) {
        int a = (int) (((color >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, k)));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    private static int darken(int color, float k) {
        int r = (int) (((color >> 16) & 0xFF) * k);
        int g = (int) (((color >> 8) & 0xFF) * k);
        int b = (int) ((color & 0xFF) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    // ---------------- drawing ----------------

    private Bitmap buildBackground(int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint();

        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{darken(Core.palette(getContext()).panelTop, 0.55f), Core.palette(getContext()).panelMid, darken(Core.palette(getContext()).panelMid, 0.6f), darken(Core.palette(getContext()).panelTop, 0.7f)},
                new float[]{0f, 0.5f, 0.85f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        p.setShader(new RadialGradient(w * 0.5f, h * 1.22f, h * 0.95f,
                new int[]{Core.withAlpha(Core.palette(getContext()).glow, 0.34f), Core.withAlpha(Core.palette(getContext()).glow, 0.12f), 0x00000000},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);

        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF planet = new RectF(w * 0.5f - 1580 * s, h + 860 * s,
                w * 0.5f + 1580 * s, h + 2760 * s);
        rim.setStyle(Paint.Style.FILL);
        rim.setColor(0xCC050F16);
        c.drawOval(planet, rim);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1.2f, 2.4f * s));
        rim.setColor(withAlpha(CYAN, 0.47f));
        c.drawOval(planet, rim);

        Random rnd = new Random(20261207L);
        for (int i = 0; i < 460; i++) {
            float x = rnd.nextFloat() * w;
            float y = rnd.nextFloat() * h * 0.8f;
            p.setShader(null);
            p.setColor(Color.argb(24 + rnd.nextInt(120), 170, 225, 245));
            c.drawCircle(x, y, Math.max(0.6f, rnd.nextFloat() * 1.6f), p);
        }

        p.setColor(withAlpha(CYAN, 0.04f));
        p.setStrokeWidth(Math.max(1f, s));
        for (float x = 0; x < w; x += 48 * s) c.drawLine(x, 0, x, h, p);
        for (float y = 0; y < h; y += 48 * s) c.drawLine(0, y, w, y, p);

        p.setShader(new RadialGradient(w / 2f, h / 2f, (float) Math.hypot(w, h) * 0.55f,
                new int[]{0x00000000, 0x00000000, 0x99000000},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        p.setColor(withAlpha(PALE, 0.03f));
        for (float y = 0; y < h; y += 4 * s) c.drawLine(0, y, w, y, p);

        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
        f.setStyle(Paint.Style.STROKE);
        f.setColor(withAlpha(CYAN, 0.59f));
        f.setStrokeWidth(Math.max(1.5f, 3 * s));
        float m = 56 * s, arm = 88 * s;
        Path path = new Path();
        path.moveTo(m, m + arm);
        path.lineTo(m, m);
        path.lineTo(m + arm, m);
        path.moveTo(w - m - arm, m);
        path.lineTo(w - m, m);
        path.lineTo(w - m, m + arm);
        path.moveTo(w - m, h - m - arm);
        path.lineTo(w - m, h - m);
        path.lineTo(w - m - arm, h - m);
        path.moveTo(m + arm, h - m);
        path.lineTo(m, h - m);
        path.lineTo(m, h - m - arm);
        c.drawPath(path, f);

        f.setStrokeWidth(Math.max(1f, 2 * s));
        for (int i = 0; i < 14; i++) {
            float y = (300 + i * 34) * s;
            float len = (i % 4 == 0 ? 26 : 12) * s;
            f.setColor(withAlpha(CYAN, 0.43f));
            c.drawLine(m + 18 * s, y, m + 18 * s + len, y, f);
            f.setColor(withAlpha(AMBER, 0.55f));
            c.drawLine(w - m - 18 * s - len, y + 60 * s, w - m - 18 * s, y + 60 * s, f);
        }
        return bmp;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        long now = SystemClock.uptimeMillis();
        if (lastFrameMs == 0) lastFrameMs = now;
        float dt = Math.min(0.1f, (now - lastFrameMs) / 1000f);
        lastFrameMs = now;
        if (animationOn) {
            animT += dt;
            frameNo++;
            if (pressT > 0f) pressT = Math.max(0f, pressT - dt * 4.5f);
            if (flashT > 0f) flashT = Math.max(0f, flashT - dt * 1.9f);
        }

        // background is a View layer (see onSizeChanged); only dynamic content is redrawn
        boolean fast = swiping || pageOffset != 0f || dragging;
        drawDynamicLayer(canvas, fast);

        canvas.save();
        canvas.translate(pageOffset * 0.10f, 0);
        drawHeader(canvas);
        canvas.restore();

        if (pageOffset == 0f) {
            drawPage(canvas, page, 0f, false);
        } else {
            drawPage(canvas, page, pageOffset, false);
            int neighbor = pageOffset > 0 ? page - 1 : page + 1;
            if (neighbor >= 0 && neighbor < layout.pages.size()) {
                drawPage(canvas, neighbor, pageOffset + (pageOffset > 0 ? -w : w), true);
            }
        }

        drawDock(canvas);
        drawDots(canvas);
        drawCornerButtons(canvas);

        if (dragging) {
            Core.Slot slot = slotAt(dragPage, dragIndex, dragDock);
            if (slot != null) {
                int keep = fill.getAlpha();
                fill.setAlpha(210);
                drawSlotIcon(canvas, slot, dragX - 34 * s, dragY - 34 * s, 68 * s);
                fill.setAlpha(keep);
            }
        }

        drawFlash(canvas);

        // keep gestures at ~60 fps, idle at a cheaper rate
        if (animationOn) postInvalidateDelayed(fast ? 16 : FRAME_MS);
    }

    public int currentPage() {
        return page;
    }

    public void setAnimating(boolean on) {
        animationOn = on;
        lastFrameMs = 0;
        if (on) invalidate();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        // stop the render loop when the window is not visible (screen off, app hidden)
        animationOn = visibility == VISIBLE;
        lastFrameMs = 0;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        animationOn = false;
    }

    // ---------------- dynamic layer ----------------

    private void drawDynamicLayer(Canvas c, boolean fast) {
        float t = animT;
        if (fast) {
            // during gestures skip every decorative layer: frames must stay under budget
            drawPagePulse(c, t);
            return;
        }
        if (glowBmp != null) {
            int a = (int) (58 + 30 * (0.5f + 0.5f * Math.sin(animT * 0.8f)));
            glowPaint.setAlpha(Math.min(255, a));
            c.drawBitmap(glowBmp, 0, h - glowBmp.getHeight(), glowPaint);
        }
        drawRings(c, t);
        drawScan(c, t);
        drawTwinkle(c, t);
        drawTicks(c, t);
        drawPagePulse(c, t);
    }

    /** Expanding ring emitted whenever the visible page changes. */
    private void drawPagePulse(Canvas c, float t) {
        float age = t - pagePulseAt;
        if (age < 0f || age > 0.75f) return;
        float k = age / 0.75f;
        float cx = w / 2f, cy = 690 * s;
        Paint p = stroke;
        p.setStyle(Paint.Style.STROKE);
        p.setPathEffect(null);
        p.setStrokeWidth(Math.max(1f, (3.4f - 2.2f * k) * s));
        p.setColor(withAlpha(CYAN, 0.55f * (1f - k)));
        c.drawCircle(cx, cy, (160 + 420 * k) * s, p);
        p.setColor(withAlpha(PALE, 0.30f * (1f - k)));
        c.drawCircle(cx, cy, (120 + 520 * k) * s, p);
    }

    private void drawRings(Canvas c, float t) {
        float cx = w / 2f, cy = 690 * s;
        Paint p = stroke;
        p.setStyle(Paint.Style.STROKE);
        p.setPathEffect(null);
        p.setStrokeWidth(Math.max(1f, 1.4f * s));
        p.setColor(withAlpha(CYAN, 0.10f));
        c.drawCircle(cx, cy, 262 * s, p);
        p.setColor(withAlpha(CYAN, 0.07f));
        c.drawCircle(cx, cy, 366 * s, p);

        c.save();
        c.rotate((t * 10f) % 360f, cx, cy);
        p.setPathEffect(dashRing);
        p.setStrokeWidth(Math.max(1.4f, 2f * s));
        p.setColor(withAlpha(CYAN, 0.24f));
        c.drawCircle(cx, cy, 312 * s, p);
        c.restore();

        c.save();
        c.rotate((t * 26f) % 360f, cx, cy);
        p.setPathEffect(null);
        p.setStrokeWidth(Math.max(1.2f, 1.8f * s));
        p.setColor(withAlpha(AMBER, 0.27f));
        c.drawLine(cx, cy, cx + 300 * s, cy, p);
        c.restore();
        p.setPathEffect(null);
    }

    private void drawScan(Canvas c, float t) {
        float band = 190 * s;
        float span = h + band * 2f;
        float y = h + band - ((t * 130 * s) % span);
        c.save();
        c.translate(0, y);
        sweepPaint.setAlpha(255);
        c.drawRect(0, 0, w, band, sweepPaint);
        c.restore();
    }

    private void drawTwinkle(Canvas c, float t) {
        Paint p = fill;
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < starX.length; i++) {
            if (i % 2 != frameNo % 2) continue;   // alternate halves each frame
            float a = 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(t * starSpeed[i] + starPhase[i]));
            p.setColor(Color.argb((int) (a * 150), 190, 238, 255));
            c.drawCircle(starX[i], starY[i], starRadius[i], p);
        }
    }

    private void drawTicks(Canvas c, float t) {
        Paint p = stroke;
        p.setStyle(Paint.Style.STROKE);
        p.setPathEffect(null);
        p.setStrokeWidth(Math.max(1f, 2 * s));
        float span = 430 * s;
        for (int i = 0; i < 14; i++) {
            float y = 300 * s + ((i * 30 * s + t * 22 * s) % span);
            float len = (i % 3 == 0 ? 22 : 10) * s;
            p.setColor(withAlpha(AMBER, 0.40f));
            c.drawLine(w - 84 * s, y, w - 84 * s + len, y, p);
            p.setColor(withAlpha(CYAN, 0.33f));
            c.drawLine(84 * s, y + 20 * s, 84 * s + len, y + 20 * s, p);
        }
    }

    private void drawFlash(Canvas c) {
        if (flashT <= 0f) return;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Color.argb((int) (90 * flashT), 99, 231, 255));
        c.drawRect(0, 0, w, h, fill);
    }

    private void drawHeader(Canvas c) {
        text.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        text.setStyle(Paint.Style.FILL);
        text.setTextAlign(Paint.Align.LEFT);

        drawSpaced(c, getContext().getString(R.string.hud_title), 96 * s, 96 * s, 26 * s, 4 * s, PALE);
        drawSpaced(c, getContext().getString(R.string.hud_subtitle), 96 * s, 134 * s, 22 * s, 3 * s, MUTED);
        drawSpaced(c, Telemetry.deviceName(), 1448 * s, 96 * s, 22 * s, 3 * s, MUTED);
        drawSpaced(c, getContext().getString(R.string.hud_link) + " " + Telemetry.memory(getContext()),
                1448 * s, 134 * s, 26 * s, 3 * s, CYAN);
        drawSpaced(c, getContext().getString(R.string.hud_eyebrow), 96 * s, 228 * s, 22 * s, 6 * s, PALE);

        text.setTextSize(132 * s);
        text.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        int glowA = (int) (110 + 58 * (0.5f + 0.5f * Math.sin(animT * 1.15f)));
        ensureClockGlow();
        if (clockGlowBmp != null) {
            text.setAlpha(Math.max(0, Math.min(255, glowA)));
            c.drawBitmap(clockGlowBmp, 92 * s - 20 * s, 400 * s - 132 * s, text);
            text.setAlpha(255);
        }
        text.setColor(PALE);
        c.drawText(clock, 92 * s, 400 * s, text);

        float cw = text.measureText(clock);
        text.setTextSize(24 * s);
        text.setColor(MUTED);
        c.drawText(getContext().getString(R.string.hud_local), 92 * s + cw - 8 * s, 350 * s, text);

        drawSpaced(c, date, 96 * s, 446 * s, 26 * s, 2 * s, MUTED);
        drawSpaced(c, getContext().getString(R.string.hud_sector), 96 * s, 196 * s, 22 * s, 4 * s, AMBER);
        drawSpaced(c, getContext().getString(R.string.hud_sys), 1640 * s, 196 * s, 22 * s, 4 * s, AMBER);

        drawSpaced(c, getContext().getString(R.string.hud_temp) + " " + Telemetry.cpu(getContext()),
                96 * s, 936 * s, 22 * s, 3 * s, CYAN);
        drawSpaced(c, getContext().getString(R.string.hud_gravity) + " / "
                        + Telemetry.chargingLabel(getContext()),
                96 * s, 972 * s, 19 * s, 2 * s, MUTED);
        drawSpaced(c, getContext().getString(R.string.hud_power) + " " + Telemetry.battery(getContext()),
                1392 * s, 936 * s, 22 * s, 3 * s, CYAN);
        drawSpaced(c, getContext().getString(R.string.hud_thermal) + " " + Telemetry.temp(getContext()),
                1310 * s, 972 * s, 19 * s, 2 * s, MUTED);
    }

    private void drawSpaced(Canvas c, String str, float x, float y, float size,
                            float tracking, int color) {
        text.setTextSize(size);
        text.setColor(color);
        float cx = x;
        for (int i = 0; i < str.length(); i++) {
            String ch = String.valueOf(str.charAt(i));
            c.drawText(ch, cx, y, text);
            cx += text.measureText(ch) + tracking;
        }
    }

    private void drawPage(Canvas c, int pageIndex, float offset, boolean simplified) {
        if (pageIndex < 0 || pageIndex >= layout.pages.size()) return;
        c.save();
        c.translate(offset, 0);
        List<Core.Slot> slots = layout.pages.get(pageIndex);
        boolean animateIn = pageIndex == page && pageOffset == 0f && animationOn;
        for (int i = 0; i < tileRects.size(); i++) {
            Core.Slot slot = i < slots.size() ? slots.get(i) : null;
            RectF r = tileRects.get(i);
            Path path = i < tilePaths.size() ? tilePaths.get(i) : cutCorner(r, 20 * s);
            boolean isPressed = pressed == i && pageOffset == 0f;

            float appear = 1f;
            if (animateIn) {
                appear = (animT - pageShownAt - i * 0.030f) / 0.30f;
                appear = Math.max(0f, Math.min(1f, appear));
            }
            if (appear <= 0.02f) continue;

            float shrink = isPressed ? 1f - 0.035f * pressT : 1f;
            float grow = 0.94f + 0.06f * appear;
            c.save();
            c.scale(shrink * grow, shrink * grow, r.centerX(), r.centerY());

            fill.setStyle(Paint.Style.FILL);
            int fillColor = isPressed ? 0xAA10323D
                    : (slot == null || slot.isEmpty() ? 0x33061018 : 0x77061018);
            fill.setColor(withAlpha(fillColor, appear));
            c.drawPath(path, fill);

            stroke.setStyle(Paint.Style.STROKE);
            stroke.setPathEffect(null);
            stroke.setStrokeWidth(Math.max(1.4f, 2.2f * s));
            int strokeColor = isPressed ? PALE
                    : (slot == null || slot.isEmpty() ? withAlpha(CYAN, 0.13f) : withAlpha(CYAN, 0.62f));
            stroke.setColor(withAlpha(strokeColor, appear));
            c.drawPath(path, stroke);

            if (slot != null && !slot.isEmpty() && !simplified) {
                if (appear >= 0.999f && !isPressed) drawCurrent(c, path, i);

                float iconSize = Math.min(76 * s, r.height() * 0.42f);
                float ix = r.centerX() - iconSize / 2f;
                float iy = r.top + r.height() * 0.18f;
                drawIconPlate(c, ix - 7 * s, iy - 7 * s, iconSize + 14 * s, appear);
                drawSlotIcon(c, slot, ix, iy, iconSize, appear);

                if (layout.labels) {
                    text.setTextAlign(Paint.Align.CENTER);
                    text.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
                    text.setTextSize(Math.min(22 * s, r.height() * 0.13f));
                    text.setColor(withAlpha(0xFFE0FAFF, appear));
                    String label = labelOf(slot);
                    if (label.length() > 14) label = label.substring(0, 13) + "…";
                    c.drawText(label, r.centerX(), r.bottom - r.height() * 0.16f, text);
                    text.setTextAlign(Paint.Align.LEFT);
                }
            }
            c.restore();
        }
        c.restore();
    }

    /** A bright segment travelling along a tile outline. */
    private void drawCurrent(Canvas c, Path path, int index) {
        if (tileMeasures == null || index >= tileMeasures.length) return;
        if (swiping || pageOffset != 0f) return;  // skip edge currents while pages slide
        if ((index + frameNo) % 2 != 0) return;   // alternate tiles: halves the cost
        PathMeasure measure = tileMeasures[index];
        float len = tileLens[index];
        if (len <= 0f) return;
        float segLen = len * 0.20f;
        float head = (animT * len * 0.42f + index * len * 0.17f) % len;
        float tail = head + segLen;

        segPath.reset();
        segPath2.reset();
        if (tail <= len) {
            measure.getSegment(head, tail, segPath, true);
        } else {
            measure.getSegment(head, len, segPath, true);
            measure.getSegment(0f, tail - len, segPath2, true);
        }

        Paint p = stroke;
        p.setStyle(Paint.Style.STROKE);
        p.setPathEffect(null);

        p.setStrokeWidth(Math.max(3.5f, 7 * s));
        p.setColor(withAlpha(CYAN, 0.18f));
        c.drawPath(segPath, p);
        c.drawPath(segPath2, p);

        p.setStrokeWidth(Math.max(1.6f, 2.4f * s));
        p.setColor(withAlpha(PALE, 0.80f));
        c.drawPath(segPath, p);
        c.drawPath(segPath2, p);
    }

    /** Pre-render the blurred clock halo; it only changes when the minute changes. */
    private void ensureClockGlow() {
        if (clockGlowBmp != null && clock.equals(clockGlowKey)) return;
        clockGlowKey = clock;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        p.setTextSize(132 * s);
        float tw = p.measureText(clock);
        int bw = (int) Math.max(2, tw + 60 * s);
        int bh = (int) Math.max(2, 200 * s);
        try {
            Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            Canvas gc = new Canvas(bmp);
            p.setColor(CYAN);
            p.setMaskFilter(new BlurMaskFilter(9 * s, BlurMaskFilter.Blur.NORMAL));
            gc.drawText(clock, 30 * s, 160 * s, p);
            clockGlowBmp = bmp;
        } catch (OutOfMemoryError e) {
            clockGlowBmp = null;
        }
    }

    private void drawDock(Canvas c) {
        for (int i = 0; i < dockRects.size(); i++) {
            RectF r = dockRects.get(i);
            Core.Slot slot = i < layout.dock.size() ? layout.dock.get(i) : null;
            boolean empty = slot == null || slot.isEmpty();
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(empty ? 0x22061018 : 0x66061018);
            c.drawCircle(r.centerX(), r.centerY(), 30 * s, fill);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(Math.max(1.2f, 2 * s));
            stroke.setColor(empty ? withAlpha(CYAN, 0.20f) : withAlpha(CYAN, 0.54f));
            c.drawCircle(r.centerX(), r.centerY(), 30 * s, stroke);
            if (!empty) {
                drawSlotIcon(c, slot, r.centerX() - 21 * s, r.centerY() - 21 * s, 42 * s);
            }
        }
    }

    /** Always-visible gear and drawer buttons in the top-right corner. */
    private void drawCornerButtons(Canvas c) {
        drawCornerButton(c, gearRect, true);
        drawCornerButton(c, drawerRect, false);
    }

    private void drawCornerButton(Canvas c, RectF r, boolean gear) {
        Path plate = cutCorner(r, 10 * s);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0x6610242B);
        c.drawPath(plate, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setPathEffect(null);
        stroke.setStrokeWidth(Math.max(1.2f, 1.8f * s));
        stroke.setColor(withAlpha(CYAN, 0.55f));
        c.drawPath(plate, stroke);

        float cx = r.centerX(), cy = r.centerY(), size = r.width() * 0.52f;
        if (gear) {
            drawGlyph(c, 6, cx, cy, size);
        } else {
            // 3x3 dot grid = application drawer
            float gap = size * 0.24f;
            for (int i = -1; i <= 1; i++) {
                for (int j = -1; j <= 1; j++) {
                    fill.setColor(withAlpha(PALE, 0.85f));
                    c.drawCircle(cx + i * gap, cy + j * gap, size * 0.075f, fill);
                }
            }
        }
    }

    private void drawDots(Canvas c) {
        fill.setStyle(Paint.Style.FILL);
        float pulse = 0.5f + 0.5f * (float) Math.sin(animT * 2.6f);
        for (int i = 0; i < dotRects.size(); i++) {
            boolean active = i == page;
            if (active) {
                fill.setColor(withAlpha(CYAN, 0.20f));
                c.drawCircle(dotRects.get(i).centerX(), dotRects.get(i).centerY(),
                        (9f + 3f * pulse) * s, fill);
            }
            fill.setColor(active ? CYAN : withAlpha(CYAN, 0.33f));
            float radius = active ? (4.6f + 1.1f * pulse) * s : 4 * s;
            c.drawCircle(dotRects.get(i).centerX(), dotRects.get(i).centerY(), radius, fill);
        }
    }

    private void drawSlotIcon(Canvas c, Core.Slot slot, float x, float y, float size) {
        drawSlotIcon(c, slot, x, y, size, 1f);
    }

    /** Shared HUD plate behind every icon so all apps read as one system. */
    private void drawIconPlate(Canvas c, float x, float y, float size, float alpha) {
        Path plate = cutCorner(new RectF(x, y, x + size, y + size), size * 0.16f);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(withAlpha(0x4D08191F, alpha));
        c.drawPath(plate, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setPathEffect(null);
        stroke.setStrokeWidth(Math.max(1f, 1.3f * s));
        stroke.setColor(withAlpha(CYAN, 0.48f * alpha));
        c.drawPath(plate, stroke);
    }

    private void drawSlotIcon(Canvas c, Core.Slot slot, float x, float y, float size,
                              float alpha) {
        int a = (int) (255 * Math.max(0f, Math.min(1f, alpha)));
        boolean drawn = false;
        if ("app".equals(slot.type)) {
            Bitmap bmp = Core.displayIcon(getContext(), slot.value, (int) Math.max(1, size * 1.6f));
            if (bmp != null) {
                iconPaint.setAlpha(a);
                c.drawBitmap(bmp, null, new RectF(x, y, x + size, y + size), iconPaint);
                drawn = true;
            }
        }
        if (!drawn) {
            int kind;
            if ("app".equals(slot.type)) kind = 15;
            else if ("folder".equals(slot.type)) kind = 3;
            else if ("power".equals(slot.type)) kind = 7;
            else kind = 15;
            int keep = stroke.getAlpha();
            stroke.setAlpha(a);
            drawGlyph(c, kind, x + size / 2f, y + size / 2f, size * 0.8f);
            stroke.setAlpha(keep);
        }
    }

    private void drawGlyph(Canvas c, int kind, float cx, float cy, float size) {
        Paint p = stroke;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.4f, size * 0.07f));
        p.setStrokeCap(Paint.Cap.ROUND);
        // keep whatever alpha the caller set on the paint
        p.setColor((p.getColor() & 0xFF000000) | (PALE & 0x00FFFFFF));
        float h = size / 2f;
        if (kind == 3) {
            Path f = new Path();
            f.moveTo(cx - h, cy - h * 0.15f);
            f.lineTo(cx - h, cy - h * 0.55f);
            f.lineTo(cx - h * 0.2f, cy - h * 0.55f);
            f.lineTo(cx - h * 0.02f, cy - h * 0.3f);
            f.lineTo(cx + h, cy - h * 0.3f);
            f.lineTo(cx + h, cy + h * 0.5f);
            f.lineTo(cx - h, cy + h * 0.5f);
            f.close();
            c.drawPath(f, p);
            return;
        }
        if (kind == 7) {
            // power: outer containment ring, power symbol and two charge ticks
            int keepColor = p.getColor();
            p.setStrokeWidth(Math.max(1f, size * 0.035f));
            p.setColor((keepColor & 0x00FFFFFF) | 0x55000000);
            c.drawCircle(cx, cy, h * 0.94f, p);

            p.setStrokeWidth(Math.max(1.6f, size * 0.075f));
            p.setColor(keepColor);
            RectF arc = new RectF(cx - h * 0.60f, cy - h * 0.60f, cx + h * 0.60f, cy + h * 0.60f);
            c.drawArc(arc, -58, 296, false, p);
            c.drawLine(cx, cy - h * 0.72f, cx, cy - h * 0.06f, p);

            p.setStrokeWidth(Math.max(1.2f, size * 0.05f));
            p.setColor((keepColor & 0x00FFFFFF) | 0x99000000);
            c.drawLine(cx - h * 0.86f, cy + h * 0.36f, cx - h * 0.66f, cy + h * 0.36f, p);
            c.drawLine(cx + h * 0.66f, cy + h * 0.36f, cx + h * 0.86f, cy + h * 0.36f, p);
            p.setColor(keepColor);
            return;
        }
        if (kind == 6) {
            // gear: hub plus eight teeth
            c.drawCircle(cx, cy, h * 0.34f, p);
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * i / 4.0;
                c.drawLine(cx + (float) Math.cos(a) * h * 0.5f,
                        cy + (float) Math.sin(a) * h * 0.5f,
                        cx + (float) Math.cos(a) * h * 0.86f,
                        cy + (float) Math.sin(a) * h * 0.86f, p);
            }
            return;
        }
        // default hex
        Path hex = new Path();
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 3 * i + Math.PI / 6;
            float px = cx + (float) Math.cos(a) * h * 0.9f;
            float py = cy + (float) Math.sin(a) * h * 0.9f;
            if (i == 0) hex.moveTo(px, py);
            else hex.lineTo(px, py);
        }
        hex.close();
        c.drawPath(hex, p);
    }

    private Path cutCorner(RectF r, float cut) {
        Path path = new Path();
        path.moveTo(r.left + cut, r.top);
        path.lineTo(r.right, r.top);
        path.lineTo(r.right, r.bottom - cut);
        path.lineTo(r.right - cut, r.bottom);
        path.lineTo(r.left, r.bottom);
        path.lineTo(r.left, r.top + cut);
        path.close();
        return path;
    }

    private String labelOf(Core.Slot slot) {
        if ("app".equals(slot.type)) {
            Core.App a = Core.find(getContext(), slot.value);
            return a == null ? slot.value : a.label;
        }
        if ("folder".equals(slot.type)) {
            return "emu".equals(slot.value) ? "EMULATORS" : "SOFT";
        }
        if ("power".equals(slot.type)) return getContext().getString(R.string.label_power);
        return "";
    }

    // ---------------- input ----------------

    private Core.Slot slotAt(int p, int index, boolean dock) {
        if (dock) {
            return index >= 0 && index < layout.dock.size() ? layout.dock.get(index) : null;
        }
        if (p < 0 || p >= layout.pages.size()) return null;
        List<Core.Slot> slots = layout.pages.get(p);
        return index >= 0 && index < slots.size() ? slots.get(index) : null;
    }

    private int hitTile(float x, float y) {
        for (int i = 0; i < tileRects.size(); i++) {
            RectF r = tileRects.get(i);
            if (x >= r.left && x <= r.right && y >= r.top && y <= r.bottom) return i;
        }
        return -1;
    }

    private int hitDock(float x, float y) {
        for (int i = 0; i < dockRects.size(); i++) {
            RectF r = dockRects.get(i);
            if (x >= r.left && x <= r.right && y >= r.top && y <= r.bottom) return i;
        }
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                downX = e.getX();
                downY = e.getY();
                downAt = SystemClock.uptimeMillis();
                lastX = downX;
                lastAt = downAt;
                vx = 0f;
                cornerHit = 0;
                if (gearRect.contains(downX, downY)) {
                    cornerHit = 1;
                } else if (drawerRect.contains(downX, downY)) {
                    cornerHit = 2;
                }
                pressed = cornerHit > 0 ? -1 : hitTile(downX, downY);
                boolean onDock = false;
                if (pressed < 0) {
                    int dockHit = hitDock(downX, downY);
                    if (dockHit >= 0) {
                        pressed = dockHit;
                        onDock = true;
                    }
                }
                dragging = false;
                longFired = false;
                longMoved = false;
                swiping = false;
                pressDock = onDock;
                if (pressed >= 0) {
                    pressT = 1f;
                    ui.removeCallbacks(longPress);
                    ui.postDelayed(longPress, 420);
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getX() - downX;
                float dy = e.getY() - downY;
                long now = SystemClock.uptimeMillis();
                if (now > lastAt) {
                    float inst = (e.getX() - lastX) / (float) (now - lastAt) * 1000f;
                    vx = vx * 0.65f + inst * 0.35f;
                    lastX = e.getX();
                    lastAt = now;
                }
                if (dragging) {
                    dragX = e.getX();
                    dragY = e.getY();
                    if (Math.abs(dragX - downX) > 18 * s || Math.abs(dragY - downY) > 18 * s) {
                        longMoved = true;
                    }
                    invalidate();
                    return true;
                }
                if (!swiping && Math.abs(dx) > 18 * s && Math.abs(dx) > Math.abs(dy) * 1.25f) {
                    swiping = true;
                    ui.removeCallbacks(longPress);
                    if (pressed >= 0) pressed = -1;
                }
                if (swiping) {
                    float raw = dx;
                    boolean atStart = page == 0 && raw > 0;
                    boolean atEnd = page >= layout.pages.size() - 1 && raw < 0;
                    // rubber-band at the ends instead of a hard stop
                    pageOffset = (atStart || atEnd) ? raw * 0.32f : raw;
                    invalidate();
                    return true;
                }
                if (Math.abs(dx) > 8 * s || Math.abs(dy) > 8 * s) {
                    longFired = false;
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                ui.removeCallbacks(longPress);
                if (dragging) {
                    if (!longMoved) {
                        // long-pressed but not moved: treat as context menu
                        dragging = false;
                        host.showSlotMenu(dragPage, dragIndex, false);
                        invalidate();
                        return true;
                    }
                    dropAt(e.getX(), e.getY());
                    dragging = false;
                    invalidate();
                    return true;
                }
                if (cornerHit == 1) {
                    cornerHit = 0;
                    host.openSettings();
                    return true;
                }
                if (cornerHit == 2) {
                    cornerHit = 0;
                    host.openDrawer();
                    return true;
                }
                if (swiping) {
                    float dx = e.getX() - downX;
                    float dist = Math.abs(dx);
                    float speed = Math.abs(vx);
                    // commit the page if the drag is long enough OR the fling is fast enough
                    boolean fling = speed > 950f * s && dist > 40 * s;
                    boolean far = dist > w * 0.14f;
                    boolean forward = dx < 0;
                    boolean canFwd = page < layout.pages.size() - 1;
                    boolean canBack = page > 0;
                    if ((far || fling) && ((forward && canFwd) || (!forward && canBack))) {
                        snapTo(forward ? page + 1 : page - 1);
                    } else {
                        snapBack();
                    }
                    swiping = false;
                    return true;
                }
                // swipe up opens the app drawer
                float udy = e.getY() - downY;
                float udx = e.getX() - downX;
                if (udy < -110 * s && Math.abs(udy) > Math.abs(udx) * 1.5f) {
                    host.openDrawer();
                    pressed = -1;
                    return true;
                }
                // swipe down opens settings
                if (udy > 150 * s && Math.abs(udy) > Math.abs(udx) * 1.5f) {
                    host.openSettings();
                    pressed = -1;
                    return true;
                }
                if (longFired) {
                    longFired = false;
                    return true;
                }
                if (pressed >= 0) {
                    int dockHit = hitDock(e.getX(), e.getY());
                    int tileHit = hitTile(e.getX(), e.getY());
                    if (dockHit == pressed && dockHit >= 0) {
                        Core.Slot slot = slotAt(page, dockHit, true);
                        if (slot != null && !slot.isEmpty()) activate(slot);
                    } else if (tileHit == pressed && tileHit >= 0) {
                        Core.Slot slot = slotAt(page, tileHit, false);
                        if (slot != null) {
                            if (slot.isEmpty()) host.showEmptyMenu(page, tileHit, false);
                            else activate(slot);
                        }
                    }
                    pressed = -1;
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                ui.removeCallbacks(longPress);
                dragging = false;
                swiping = false;
                pressed = -1;
                snapBack();
                return true;
            }
        }
        return super.onTouchEvent(e);
    }

    private void activate(Core.Slot slot) {
        flashT = 0.5f;
        invalidate();
        if ("app".equals(slot.type)) Core.launch(getContext(), slot.value);
        else if ("folder".equals(slot.type)) host.openFolder(slot.value);
        else if ("power".equals(slot.type)) {
            try {
                getContext().startActivity(new android.content.Intent(
                        android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) {
            }
        }
    }

    private void dropAt(float x, float y) {
        int t = hitTile(x, y);
        if (t >= 0) {
            swap(dragPage, dragIndex, page, t);
            return;
        }
        int d = hitDock(x, y);
        if (d >= 0) {
            swapDock(dragIndex, d);
        }
    }

    private void swap(int fromPage, int from, int toPage, int to) {
        if (fromPage == toPage && from == to) return;
        List<Core.Slot> a = layout.pages.get(fromPage);
        List<Core.Slot> b = layout.pages.get(toPage);
        while (a.size() <= from) a.add(Core.Slot.empty());
        while (b.size() <= to) b.add(Core.Slot.empty());
        Core.Slot tmp = a.get(from);
        a.set(from, b.get(to));
        b.set(to, tmp);
        Core.save(getContext(), layout);
    }

    private void swapDock(int from, int to) {
        while (layout.dock.size() <= Math.max(from, to)) layout.dock.add(Core.Slot.empty());
        Core.Slot tmp = layout.dock.get(from);
        layout.dock.set(from, layout.dock.get(to));
        layout.dock.set(to, tmp);
        Core.save(getContext(), layout);
    }

    private void snapTo(final int target) {
        float end = target > page ? -w : w;
        float start = pageOffset;
        float dist = Math.abs(end - start);
        long dur = (long) Math.max(110, 210 * (dist / Math.max(1f, (float) w)));
        ValueAnimator anim = ValueAnimator.ofFloat(start, end);
        anim.setDuration(dur);
        anim.setInterpolator(new DecelerateInterpolator(1.7f));
        anim.addUpdateListener(a -> {
            pageOffset = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator a) {
                page = target;
                pageOffset = 0;
                pageShownAt = animT;
                pagePulseAt = animT;
                invalidate();
            }
        });
        anim.start();
    }

    private void snapBack() {
        if (pageOffset == 0) return;
        float dist = Math.abs(pageOffset);
        long dur = (long) Math.max(90, 170 * (dist / Math.max(1f, (float) w)));
        ValueAnimator anim = ValueAnimator.ofFloat(pageOffset, 0f);
        anim.setDuration(dur);
        anim.setInterpolator(new DecelerateInterpolator(1.5f));
        anim.addUpdateListener(a -> {
            pageOffset = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
    }

    private void goPage(int p) {
        page = Math.max(0, Math.min(layout.pages.size() - 1, p));
        pageOffset = 0;
        pageShownAt = animT;
        pagePulseAt = animT;
        invalidate();
    }

    private void vibrate() {
        try {
            Vibrator v = (Vibrator) getContext().getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(18);
        } catch (Exception ignored) {
        }
    }
}
