# Vuốt Tắt Màn Hình (EdgeLock)

App Android (Android 8 → Android 16, targetSdk 36): vuốt từ mép trái/phải vào trong để tắt màn hình.
**Không dùng Trợ năng (Accessibility).** Cách hoạt động:

- **Vùng vuốt**: 2 dải trong suốt mỏng ở mép màn hình, dùng quyền *Hiển thị trên ứng dụng khác*.
- **Tắt màn hình**: dùng quyền *Quản trị thiết bị* (chỉ chính sách "khoá màn hình").
- Một thông báo cố định để Android không tắt app; có nút **Tạm dừng / Tắt** ngay trong thông báo.

## Cách lấy file APK

### Cách 1 — GitHub (không cần cài gì, khoảng 5 phút)
1. Tạo tài khoản và một repo mới (Private cũng được) trên github.com.
2. Bấm **Add file → Upload files**, kéo **toàn bộ nội dung** thư mục `EdgeLock` vào (gồm cả thư mục `.github`).
   - Nếu web không nhận thư mục ẩn `.github`: bấm **Add file → Create new file**, đặt tên
     `.github/workflows/build.yml` và dán nội dung file đó vào.
3. Vào tab **Actions** → chọn **Build APK** → chờ dấu ✅ (khoảng 3–5 phút).
4. Mở lần chạy đó, kéo xuống mục **Artifacts** → tải **VuotTatManHinh-apk** → giải nén ra `app-release.apk`.

### Cách 2 — Android Studio
Mở thư mục `EdgeLock` → chờ Gradle sync → **Build → Build APK(s)**.
Hoặc trong terminal: `gradle assembleRelease` → file nằm ở `app/build/outputs/apk/release/`.

APK đã được ký sẵn bằng khoá trong `app/edgelock.keystore`, nên các bản build sau cài đè lên được.

## Cài và sử dụng
1. Cài APK (cho phép "Cài ứng dụng không rõ nguồn gốc" nếu được hỏi).
2. Mở app → bấm lần lượt:
   - **Cho phép hiển thị trên ứng dụng khác** → bật cho app.
   - **Bật quyền Quản trị thiết bị** → Kích hoạt.
   - **Cho phép thông báo**.
3. Bật công tắc **Bật vuốt để tắt màn hình**.
4. Bật tạm **Hiện vùng vuốt** để thấy vị trí, chỉnh độ rộng/chiều cao/vị trí cho vừa tay, rồi tắt đi.

Nếu Android 13+ báo **"Cài đặt bị hạn chế"**: Cài đặt → Ứng dụng → Vuốt Tắt Màn Hình → menu ⋮ →
**Cho phép cài đặt bị hạn chế**, rồi cấp quyền lại.

## Lưu ý
- **Điều hướng bằng cử chỉ**: mép màn hình cũng là cử chỉ "Quay lại". Android chỉ cho mỗi app giữ
  tối đa khoảng 200dp chiều cao ở mỗi mép, nên để chiều cao vùng vuốt khoảng 25–35%. Dùng 3 nút
  điều hướng thì không bị giới hạn này.
- Chạm đơn vào vùng vuốt sẽ không tới app bên dưới, nên giữ vùng vuốt mỏng (10–16dp).
- Sau khi app khoá máy, một số máy (đặc biệt Samsung) có thể bắt nhập PIN/mật khẩu thay vì vân tay ở lần mở khoá đó.
  Đây là cách Android xử lý khoá bằng Quản trị thiết bị.
- Nếu một ứng dụng ngân hàng phàn nàn về "ứng dụng hiển thị đè", bấm **Tạm dừng** trên thông báo.
- **Gỡ app**: mở app → **Thu hồi quyền Quản trị** trước, rồi gỡ như bình thường.
