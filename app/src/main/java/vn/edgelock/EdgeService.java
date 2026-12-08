package vn.edgelock;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.IBinder;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Dịch vụ chạy nền (foreground) đặt 2 dải cảm ứng mỏng ở mép trái/phải màn hình
 * (cửa sổ TYPE_APPLICATION_OVERLAY). Vuốt từ mép vào trong -> DevicePolicyManager.lockNow().
 * Không dùng AccessibilityService.
 */
public class EdgeService extends Service {

    public static final String ACTION_REFRESH = "vn.edgelock.REFRESH";
    public static final String ACTION_PAUSE = "vn.edgelock.PAUSE";
    public static final String ACTION_STOP = "vn.edgelock.STOP";

    private static final String CHANNEL = "edge_service";
    private static final int NOTIF_ID = 1;

    public static volatile boolean running = false;

    private WindowManager wm;
    private final List<View> views = new ArrayList<>();
    private boolean paused = false;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL,
                "Dịch vụ vuốt tắt màn hình", NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
        running = true;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_PAUSE.equals(action)) paused = !paused;

        // Luôn gọi startForeground trước tiên (bắt buộc với startForegroundService).
        goForeground();

        if (ACTION_STOP.equals(action)) {
            Cfg.p(this).edit().putBoolean(Cfg.ENABLED, false).apply();
            shutdown();
            return START_NOT_STICKY;
        }
        if (!Settings.canDrawOverlays(this)) {
            shutdown();
            return START_NOT_STICKY;
        }
        buildViews();
        return START_STICKY;
    }

    private void shutdown() {
        removeViews();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (!paused && Settings.canDrawOverlays(this)) buildViews(); // xoay màn hình
    }

    @Override
    public void onDestroy() {
        removeViews();
        running = false;
        super.onDestroy();
    }

    // ---------------- Notification ----------------

    private void goForeground() {
        Notification n = buildNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, n);
        }
    }

    private Notification buildNotification() {
        int f = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), f);
        PendingIntent pause = PendingIntent.getService(this, 1,
                new Intent(this, EdgeService.class).setAction(ACTION_PAUSE), f);
        PendingIntent stop = PendingIntent.getService(this, 2,
                new Intent(this, EdgeService.class).setAction(ACTION_STOP), f);
        Icon icon = Icon.createWithResource(this, R.drawable.ic_stat);

        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(paused ? "Đang tạm dừng" : "Vuốt từ mép để tắt màn hình")
                .setContentText(paused ? "Bấm \"Tiếp tục\" để bật lại" : "Chạm để mở cài đặt")
                .setContentIntent(open)
                .setOngoing(true)
                .setShowWhen(false)
                .addAction(new Notification.Action.Builder(icon,
                        paused ? "Tiếp tục" : "Tạm dừng", pause).build())
                .addAction(new Notification.Action.Builder(icon, "Tắt", stop).build());
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return b.build();
    }

    // ---------------- Overlay edges ----------------

    private void removeViews() {
        for (View v : views) {
            try {
                wm.removeView(v);
            } catch (Exception ignored) {
            }
        }
        views.clear();
    }

    private void buildViews() {
        removeViews();
        if (paused) return;

        SharedPreferences p = Cfg.p(this);
        float d = getResources().getDisplayMetrics().density;

        int sw, sh;
        if (Build.VERSION.SDK_INT >= 30) {
            Rect r = wm.getCurrentWindowMetrics().getBounds();
            sw = r.width();
            sh = r.height();
        } else {
            DisplayMetrics m = new DisplayMetrics();
            wm.getDefaultDisplay().getRealMetrics(m);
            sw = m.widthPixels;
            sh = m.heightPixels;
        }

        int w = Math.max(1, Math.round(p.getInt(Cfg.WIDTH, Cfg.D_WIDTH) * d));
        w = Math.min(w, sw / 4);
        int h = Math.max(w, sh * p.getInt(Cfg.HEIGHT, Cfg.D_HEIGHT) / 100);
        int center = sh * p.getInt(Cfg.POS, Cfg.D_POS) / 100;
        int y = Math.max(0, Math.min(sh - h, center - h / 2));
        float dist = p.getInt(Cfg.DIST, Cfg.D_DIST) * d;
        boolean visible = p.getBoolean(Cfg.VISIBLE, false);

        if (p.getBoolean(Cfg.LEFT, true)) addEdge(true, w, h, y, dist, visible);
        if (p.getBoolean(Cfg.RIGHT, true)) addEdge(false, w, h, y, dist, visible);
    }

    private void addEdge(boolean left, int w, int h, int y, float dist, boolean visible) {
        EdgeView v = new EdgeView(this, left, dist);
        v.setBackgroundColor(visible ? 0x6633B5E5 : 0x00000000);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = (left ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP;
        lp.x = 0;
        lp.y = y;
        if (Build.VERSION.SDK_INT >= 30) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        lp.setTitle(left ? "EdgeLockLeft" : "EdgeLockRight");
        try {
            wm.addView(v, lp);
            views.add(v);
        } catch (Exception e) {
            Toast.makeText(this, "Không thể tạo vùng vuốt: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ---------------- Lock ----------------

    void lockScreen() {
        DevicePolicyManager dpm = getSystemService(DevicePolicyManager.class);
        ComponentName admin = new ComponentName(this, AdminReceiver.class);
        if (dpm == null || !dpm.isAdminActive(admin)) {
            Toast.makeText(this, "Chưa bật quyền Quản trị thiết bị — mở app để cấp quyền.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (Cfg.p(this).getBoolean(Cfg.VIBRATE, true)) vibrate();
        try {
            dpm.lockNow();
        } catch (SecurityException e) {
            Toast.makeText(this, "Không khoá được: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @SuppressWarnings("deprecation")
    private void vibrate() {
        try {
            Vibrator vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (vib != null && vib.hasVibrator()) {
                vib.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE));
            }
        } catch (Exception ignored) {
        }
    }

    /** Dải cảm ứng ở mép màn hình. */
    static class EdgeView extends View {
        private final EdgeService svc;
        private final boolean left;
        private final float dist;
        private float sx, sy;
        private boolean fired;

        EdgeView(EdgeService svc, boolean left, float dist) {
            super(svc);
            this.svc = svc;
            this.left = left;
            this.dist = dist;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    sx = e.getRawX();
                    sy = e.getRawY();
                    fired = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!fired) {
                        float dx = e.getRawX() - sx;
                        if (!left) dx = -dx;               // mép phải: vuốt sang trái
                        float dy = Math.abs(e.getRawY() - sy);
                        if (dx >= dist && dx > dy) {        // đủ xa và chủ yếu theo chiều ngang
                            fired = true;
                            svc.lockScreen();
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    performClick();
                    return true;
                default:
                    return true;
            }
        }

        @Override
        public boolean performClick() {
            return super.performClick();
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            // Xin hệ thống nhường cử chỉ "Quay lại" ở vùng này (tối đa ~200dp mỗi mép theo giới hạn Android).
            if (Build.VERSION.SDK_INT >= 29) {
                setSystemGestureExclusionRects(Collections.singletonList(new Rect(0, 0, r - l, b - t)));
            }
        }
    }
}
