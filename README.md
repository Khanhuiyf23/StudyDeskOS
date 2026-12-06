# StudyDesk OS — Môi Trường Học Tập Giả Lập Máy Tính (macOS Desktop) Cho Android

**StudyDesk OS** là ứng dụng Android Native (Kotlin + Jetpack Compose + nhân Chromium WebView gốc) biến điện thoại Android xoay ngang thành **một không gian làm việc máy tính bản rộng PC phong cách macOS** chuyên phục vụ việc học.

## Tính năng cốt lõi

1. **Giao diện máy tính macOS tối ưu cho màn hình ngang:**
   - Thanh **Top Menu Bar** mảnh (hiển thị tên app, chuyển nhanh Chia đôi / Toàn màn PC / Đổi vị trí, chỉnh bản rộng PC `1024px / 1280px / 1440px` + Zoom `%`, Chế độ Tập trung, Chuột ảo, Pomodoro, Sáng/Tối, Pin & Đồng hồ).
   - Thanh **Dock tự ẩn** ở đáy màn hình (trả 100% chiều cao cho tài liệu, chạm vạch đáy để hiện lại).
   - **Split View kéo được tỷ lệ** (`25% – 75%`, chạm đúp vào thanh chia để đặt lại `50/50`) + bấm 1 chạm phóng to toàn màn hình PC cho từng cửa sổ.
2. **Chromium PC Browser (tối ưu Gemini bản PC):**
   - Dùng nhân Chromium WebView thật, giả lập **User-Agent Chrome Desktop** (loại bỏ token `; wv` để đăng nhập Google & chạy `gemini.google.com` mượt mà ở chế độ bản rộng PC đầy đủ sidebar + canvas).
   - Đa tab, thanh dấu trang học tập, tự động tải file `.pdf` và mở thẳng sang **PDF Viewer PC**.
   - **Chế độ Tập trung học tập (Focus Shield / Whitelist):** Tích hợp sẵn danh sách web học tập (Gemini, Scholar, Wikipedia, Desmos, WolframAlpha, Overleaf, GitHub...) và chặn web gây xao nhãng; tùy chỉnh thêm/xóa dễ dàng trong Cài đặt.
3. **PDF Viewer PC (offline 100% bằng PDF.js) + Cầu nối hỏi Gemini:**
   - Đa tab PDF, thanh bên trái xem trang thu nhỏ & Mục lục (Outline), tìm kiếm chữ, **xem 2 trang song song bản PC**, xoay trang, chế độ đọc **Sáng / Sepia / Đêm (Dark Invert)**, tự nhớ trang đang đọc dở.
   - **Bôi đen văn bản → "Hỏi Gemini":** Giải thích / Tóm tắt / Giải bài / Dịch, gửi thẳng sang cửa sổ Gemini PC bên cạnh.
   - **Chụp vùng công thức (✂ Snip to Gemini):** Khoanh vùng công thức Toán/Lý/đồ thị trực tiếp trên PDF để dán ảnh sang Gemini PC (đồng thời lưu Clipboard dự phòng).
4. **File Explorer PC (phong cách Finder):**
   - Duyệt nhanh `Documents`, `Download`, `StudyDesk`, ghim thư mục môn học, tạo thư mục mới, lọc riêng PDF/Ghi chú, mở tức thì.
5. **Study Notes PC (Markdown + LaTeX KaTeX offline):**
   - Chế độ Soạn / Chia đôi / Xem trước theo thời gian thực, hỗ trợ công thức Toán/Lý LaTeX (`$...$`, `$$...$$`), tự lưu file `.md` vào `Documents/StudyDesk/Notes/`.
6. **Pomodoro & Thống kê giờ học** tích hợp gọn trên thanh Menu Bar (`25/5`, `50/10`, `45/15`, thống kê số phút & phiên học hôm nay).
7. **Máy tính khoa học PC** dạng cửa sổ nổi kéo thả được trên màn hình (`sin/cos/tan`, `DEG/RAD`, `log/ln`, căn, giai thừa, `π`, `e`, `Ans`, copy kết quả 1 chạm).
8. **Chuột ảo PC & Bàn di chuột (Trackpad):** Bật/tắt nhanh từ Menu Bar để di chuột `hover`, cuộn trang hoặc bấm nút nhỏ trên web bản PC.

---

## Cách nhận file `.apk` tự động qua GitHub Actions (không cần cài Android Studio)

Dự án đã tích hợp sẵn workflow tại `.github/workflows/build-apk.yml` để tự tải bộ tài nguyên offline (`PDF.js`, `KaTeX`, `Marked`) và biên dịch file APK trên máy chủ GitHub (miễn phí):

1. Tạo một repository mới trên [GitHub](https://github.com/new) (ví dụ: `StudyDeskOS`, có thể để Private hoặc Public).
2. Mở Terminal tại thư mục dự án và đẩy mã nguồn lên GitHub:
   ```bash
   cd /data/user/0/ai.antigem/files/home/storage/documents/projects/StudyDeskOS
   git init
   git add .
   git commit -m "Initial StudyDesk OS Android PC study app"
   git branch -M main
   git remote add origin https://github.com/<TEN_TAI_KHOAN>/StudyDeskOS.git
   git push -u origin main
   ```
3. Mở repository trên GitHub → vào tab **Actions** → chọn tiến trình **Build StudyDesk OS APK** (mất khoảng 2–3 phút).
4. Khi tiến trình hiện dấu tích xanh, kéo xuống mục **Artifacts** và tải tệp **`StudyDeskOS-debug-apk`** (giải nén sẽ thấy file `.apk` để cài trực tiếp lên điện thoại Android).

---

## Hoặc build trực tiếp trên PC (Android Studio)

1. Chạy script tải bộ thư viện offline cho PDF & LaTeX:
   ```bash
   bash scripts/fetch-web-assets.sh
   ```
2. Mở thư mục `StudyDeskOS` bằng **Android Studio** (JDK 17, Android SDK 35) và bấm **Run** hoặc **Build → Build APK(s)**.
