# Ứng dụng Sinh viên UTEHY (Flutter)

Phiên bản viết lại hoàn toàn bằng **Flutter (Dart)** từ ứng dụng Android Kotlin gốc (mã nguồn Kotlin vẫn được giữ nguyên trên nhánh `main`).

## Tính năng chính

- **Giao diện Attio Minimalist**: Hỗ trợ Light / Dark Mode (lưu `SharedPreferences`) và thanh điều hướng đáy nổi Liquid Glass (`BackdropFilter`).
- **Xử lý nút Back (`PopScope`)**: Ưu tiên đóng dialog / bottom sheet / WebView trước, quay về Trang chủ khi đang ở tab phụ, và chỉ thoát ứng dụng khi nhấn Back 2 lần tại Trang chủ.
- **Thông tin cá nhân gộp nhất**: Gộp "Hồ sơ sinh viên", "Thông tin cá nhân" và "Giảng viên & Lớp" thành 1 mục **Thông tin cá nhân** (có trường **Chức vụ** chỉnh sửa được), đồng thời gom nhóm giảng viên từ lịch học thực tế. Nhấn giữ các mục trên Trang chủ để Ghim / Ẩn.
- **Đồng bộ thật bằng `http` / `html`**: Lưu và dùng chung cookie phiên đăng nhập `https://qldaotao.utehy.edu.vn/` để tải hồ sơ (`/SinhVien/ThongTinSinhVien`), lịch học, lịch thi, bảng điểm và thông báo.
- **Bảo mật PIN & Đánh giá học phần**: Khóa bảng điểm bằng mã PIN. Tự động phát hiện môn cần đánh giá học phần/khảo sát, hiện banner nhắc nhở + nút **Đánh giá ngay** mở WebView (`webview_flutter`) dùng chung cookie kèm nút **Hoàn tất & Đồng bộ lại điểm**.
- **Thanh lịch tuần T2 → CN trực quan**: Chỉ lịch học tô xanh dương (`#2563EB`), chỉ lịch thi tô đỏ (`#DC2626`), vừa học vừa thi chia đôi nửa xanh nửa đỏ. Hỗ trợ **+ Thêm lịch thi** (Giữa học phần / Cuối kỳ) và xóa từng môn thi.
- **Học tập AI không dữ liệu giả**: Chỉ tạo đề trắc nghiệm, flashcard tương tác hoặc tóm tắt khi người dùng chọn file (`.txt` / `.pdf`) hoặc dán nội dung bài học.
- **CI/CD tự động**: Workflow `.github/workflows/build-flutter-apk.yml` tự động build `app-release.apk` và đăng lên Releases mỗi khi push lên nhánh `flutter`.

## Chạy kiểm tra

```bash
flutter pub get
flutter analyze
flutter test
flutter build apk --release
```