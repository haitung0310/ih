package vn.edgelock;

import android.Manifest;
import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private LinearLayout root;
    private TextView overlayStatus, adminStatus, notifStatus, writeStatus;
    private Switch mainSwitch;
    private boolean updating = false;
    private DevicePolicyManager dpm;
    private ComponentName admin;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dpm = getSystemService(DevicePolicyManager.class);
        admin = new ComponentName(this, AdminReceiver.class);

        ScrollView sv = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        root.setPadding(pad, pad, pad, pad);
        sv.addView(root);
        sv.setOnApplyWindowInsetsListener((v, insets) -> {
            int l, t, r, b;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                l = i.left; t = i.top; r = i.right; b = i.bottom;
            } else {
                l = insets.getSystemWindowInsetLeft(); t = insets.getSystemWindowInsetTop();
                r = insets.getSystemWindowInsetRight(); b = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(l, t, r, b);
            return insets;
        });
        setContentView(sv);

        TextView title = text("Vuốt Tắt Màn Hình", 24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);
        root.addView(text("Vuốt từ mép trái hoặc phải vào trong để tắt màn hình. "
                + "Không dùng Trợ năng (Accessibility) — dùng quyền Quản trị thiết bị để khoá máy.", 14));

        // --- Cách tắt ---
        section("1. Cách tắt màn hình");
        RadioGroup rg = new RadioGroup(this);
        RadioButton rSoft = new RadioButton(this);
        rSoft.setId(1001);
        rSoft.setText("Giữ vân tay / khuôn mặt (khuyên dùng)\nMàn hình đen ngay, máy tự tắt hẳn sau vài giây. "
                + "Mở lại dùng vân tay bình thường.");
        rSoft.setTextSize(15);
        rSoft.setPadding(0, dp(6), 0, dp(6));
        RadioButton rAdmin = new RadioButton(this);
        rAdmin.setId(1002);
        rAdmin.setText("Tắt ngay lập tức\nDùng quyền Quản trị thiết bị — Android sẽ bắt nhập mật khẩu khi mở máy.");
        rAdmin.setTextSize(15);
        rAdmin.setPadding(0, dp(6), 0, dp(6));
        rg.addView(rSoft);
        rg.addView(rAdmin);
        rg.check(Cfg.p(this).getInt(Cfg.MODE, Cfg.MODE_SOFT) == Cfg.MODE_ADMIN ? 1002 : 1001);
        rg.setOnCheckedChangeListener((g, id) -> {
            Cfg.p(this).edit().putInt(Cfg.MODE, id == 1002 ? Cfg.MODE_ADMIN : Cfg.MODE_SOFT).apply();
            refreshStatus();
        });
        root.addView(rg);

        // --- Quyền ---
        section("2. Cấp quyền");
        overlayStatus = text("", 14);
        root.addView(overlayStatus);
        button("Cho phép hiển thị trên ứng dụng khác", () -> startActivity(new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));

        writeStatus = text("", 14);
        root.addView(writeStatus);
        button("Cho phép thay đổi cài đặt hệ thống (cho chế độ giữ vân tay)", () -> startActivity(new Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName()))));

        adminStatus = text("", 14);
        root.addView(adminStatus);
        button("Bật quyền Quản trị thiết bị (chỉ cho chế độ tắt ngay)", () -> {
            Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin);
            i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Chỉ dùng để tắt màn hình (khoá máy) khi bạn vuốt từ mép.");
            startActivity(i);
        });

        notifStatus = text("", 14);
        root.addView(notifStatus);
        button("Cho phép thông báo (khuyên dùng)", () -> {
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
            }
        });

        // --- Bật/tắt ---
        section("3. Bật tính năng");
        mainSwitch = new Switch(this);
        mainSwitch.setText("Bật vuốt để tắt màn hình");
        mainSwitch.setTextSize(17);
        mainSwitch.setPadding(0, dp(8), 0, dp(8));
        mainSwitch.setOnCheckedChangeListener((b, on) -> {
            if (updating) return;
            if (on) {
                if (!Settings.canDrawOverlays(this)) {
                    toast("Hãy cấp quyền \"Hiển thị trên ứng dụng khác\" trước.");
                    setSwitch(false);
                    return;
                }
                if (isAdminMode() && !dpm.isAdminActive(admin)) {
                    toast("Lưu ý: chưa bật quyền Quản trị thiết bị nên vuốt sẽ chưa tắt được màn hình.");
                } else if (!isAdminMode() && !Settings.System.canWrite(this)) {
                    toast("Lưu ý: chưa cho phép thay đổi cài đặt hệ thống nên vuốt sẽ chưa tắt được màn hình.");
                }
                Cfg.p(this).edit().putBoolean(Cfg.ENABLED, true).apply();
                startForegroundService(new Intent(this, EdgeService.class));
            } else {
                Cfg.p(this).edit().putBoolean(Cfg.ENABLED, false).apply();
                stopService(new Intent(this, EdgeService.class));
            }
        });
        root.addView(mainSwitch);

        // --- Tuỳ chỉnh ---
        section("4. Tuỳ chỉnh");
        check("Mép trái", Cfg.LEFT, true);
        check("Mép phải", Cfg.RIGHT, true);
        check("Hiện vùng vuốt (để căn chỉnh)", Cfg.VISIBLE, false);
        check("Rung khi tắt màn hình", Cfg.VIBRATE, true);
        seek("Độ rộng vùng vuốt", " dp", Cfg.WIDTH, 6, 48, Cfg.D_WIDTH);
        seek("Chiều cao vùng vuốt", "% màn hình", Cfg.HEIGHT, 10, 100, Cfg.D_HEIGHT);
        seek("Vị trí theo chiều dọc (0 = trên, 100 = dưới)", "%", Cfg.POS, 0, 100, Cfg.D_POS);
        seek("Quãng vuốt cần thiết", " dp", Cfg.DIST, 20, 200, Cfg.D_DIST);

        // --- Khác ---
        section("5. Khác");
        button("Thử tắt màn hình ngay", () -> {
            if (!Cfg.p(this).getBoolean(Cfg.ENABLED, false) || !Settings.canDrawOverlays(this)) {
                toast("Hãy bật \"Bật vuốt để tắt màn hình\" trước.");
                return;
            }
            startForegroundService(new Intent(this, EdgeService.class).setAction(EdgeService.ACTION_LOCK));
        });
        button("Thu hồi quyền Quản trị (cần làm trước khi gỡ app)", () -> {
            if (dpm.isAdminActive(admin)) dpm.removeActiveAdmin(admin);
            toast("Đã thu hồi quyền Quản trị. Chế độ giữ vân tay vẫn dùng bình thường.");
            root.postDelayed(this::refreshStatus, 600);
        });

        section("Mẹo");
        root.addView(text(
                "• Nếu dùng điều hướng bằng cử chỉ, mép màn hình cũng là cử chỉ \"Quay lại\". "
                        + "Android chỉ cho app giành tối đa khoảng 200dp chiều cao mỗi mép, nên hãy để chiều cao "
                        + "vùng vuốt khoảng 25–35% và đặt ở giữa/trên. Dùng 3 nút điều hướng thì không bị giới hạn này.\n"
                        + "• Có thể tạm dừng nhanh từ thông báo của app.\n"
                        + "• Nếu Android báo \"Cài đặt bị hạn chế\" khi cấp quyền: vào Cài đặt → Ứng dụng → "
                        + "Vuốt Tắt Màn Hình → menu ⋮ → \"Cho phép cài đặt bị hạn chế\", rồi thử lại.\n"
                        + "• Chế độ giữ vân tay: máy tắt hẳn sau khoảng thời gian chờ ngắn nhất mà máy cho phép "
                        + "(thường vài giây đến 10 giây); trong lúc đó màn hình đen, chạm vào để huỷ. "
                        + "App tự trả lại thời gian tắt màn hình cũ ngay sau đó.\n"
                        + "• Nếu đang dùng chế độ giữ vân tay, bạn có thể thu hồi quyền Quản trị thiết bị ở mục 5.", 13));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private void refreshStatus() {
        boolean overlay = Settings.canDrawOverlays(this);
        boolean adm = dpm.isAdminActive(admin);
        boolean notif = Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        boolean write = Settings.System.canWrite(this);
        boolean adminMode = isAdminMode();
        overlayStatus.setText((overlay ? "✅" : "❌") + " Hiển thị trên ứng dụng khác");
        writeStatus.setText((write ? "✅" : (adminMode ? "➖" : "❌")) + " Thay đổi cài đặt hệ thống"
                + (adminMode ? " (không cần cho chế độ đang chọn)" : ""));
        adminStatus.setText((adm ? "✅" : (adminMode ? "❌" : "➖")) + " Quản trị thiết bị"
                + (adminMode ? "" : " (không cần cho chế độ đang chọn)"));
        notifStatus.setText((notif ? "✅" : "⚠️") + " Thông báo");

        boolean enabled = Cfg.p(this).getBoolean(Cfg.ENABLED, false);
        if (enabled && overlay && !EdgeService.running) {
            startForegroundService(new Intent(this, EdgeService.class));
        }
        setSwitch(enabled && overlay);
    }

    private boolean isAdminMode() {
        return Cfg.p(this).getInt(Cfg.MODE, Cfg.MODE_SOFT) == Cfg.MODE_ADMIN;
    }

    private void setSwitch(boolean on) {
        updating = true;
        mainSwitch.setChecked(on);
        updating = false;
    }

    private void refreshService() {
        if (Cfg.p(this).getBoolean(Cfg.ENABLED, false) && Settings.canDrawOverlays(this)) {
            startForegroundService(new Intent(this, EdgeService.class).setAction(EdgeService.ACTION_REFRESH));
        }
    }

    // ---------------- UI helpers ----------------

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView text(String s, int sp) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private void section(String s) {
        TextView t = text(s, 18);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(20), 0, dp(6));
        root.addView(t);
    }

    private void button(String label, Runnable r) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(v -> r.run());
        root.addView(b);
    }

    private void check(String label, String key, boolean def) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setTextSize(15);
        c.setChecked(Cfg.p(this).getBoolean(key, def));
        c.setOnCheckedChangeListener((b, on) -> {
            Cfg.p(this).edit().putBoolean(key, on).apply();
            refreshService();
        });
        root.addView(c);
    }

    private void seek(String label, String unit, String key, int min, int max, int def) {
        TextView tv = text("", 14);
        SeekBar sb = new SeekBar(this);
        sb.setMin(min);
        sb.setMax(max);
        int val = Cfg.p(this).getInt(key, def);
        sb.setProgress(val);
        tv.setText(label + ": " + val + unit);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int v, boolean fromUser) {
                tv.setText(label + ": " + v + unit);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                Cfg.p(MainActivity.this).edit().putInt(key, s.getProgress()).apply();
                refreshService();
            }
        });
        root.addView(tv);
        root.addView(sb);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
