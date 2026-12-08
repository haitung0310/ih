package vn.edgelock;

import android.content.Context;
import android.content.SharedPreferences;

/** Các khoá cài đặt và giá trị mặc định. */
final class Cfg {
    static final String ENABLED = "enabled";
    static final String LEFT = "left";
    static final String RIGHT = "right";
    static final String VISIBLE = "visible";
    static final String VIBRATE = "vibrate";
    static final String WIDTH = "width_dp";     // độ rộng vùng vuốt
    static final String HEIGHT = "height_pct";  // chiều cao vùng vuốt (% màn hình)
    static final String POS = "pos_pct";        // vị trí tâm theo chiều dọc (% màn hình)
    static final String DIST = "dist_dp";       // quãng vuốt cần thiết
    static final String MODE = "mode";          // cách tắt màn hình
    static final String SAVED_TIMEOUT = "saved_timeout"; // thời gian tắt màn hình gốc của máy

    /** Màn hình đen ngay, máy tự tắt nhờ hạ thời gian chờ -> vẫn mở bằng vân tay/khuôn mặt. */
    static final int MODE_SOFT = 0;
    /** Tắt ngay bằng Quản trị thiết bị -> Android bắt nhập mật khẩu khi mở. */
    static final int MODE_ADMIN = 1;

    static final int D_WIDTH = 14;
    static final int D_HEIGHT = 35;
    static final int D_POS = 50;
    static final int D_DIST = 60;

    private Cfg() {}

    static SharedPreferences p(Context c) {
        return c.getSharedPreferences("cfg", Context.MODE_PRIVATE);
    }
}
