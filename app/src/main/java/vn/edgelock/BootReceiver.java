package vn.edgelock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

/** Tự bật lại dịch vụ sau khi khởi động máy hoặc cập nhật app. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        String a = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(a) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) return;
        if (!Cfg.p(c).getBoolean(Cfg.ENABLED, false)) return;
        if (!Settings.canDrawOverlays(c)) return;
        try {
            c.startForegroundService(new Intent(c, EdgeService.class));
        } catch (Exception ignored) {
        }
    }
}
