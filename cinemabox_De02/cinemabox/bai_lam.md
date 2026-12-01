# Bài làm CinemaBox – Database + Backend

Họ tên: Trương Công Quý
Mã sinh viên: 101118
Lớp: CNTT1

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [x] I1  - [x] I2  - [x] I3  - [x] Endpoint GET /api/bookings/{id}
- [x] F1  - [x] F2  - [x] F3  - [x] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có):

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

Dùng khoá bi quan (`@Lock(LockModeType.PESSIMISTIC_WRITE)` – sinh câu lệnh `SELECT ... FOR UPDATE`) trên `ShowtimeRepository.findByIdForUpdate` kết hợp `@Transactional` ở `BookingService.create`. Khi nhiều request cùng đặt một suất chiếu, các giao dịch trên cùng dòng `showtimes` phải chờ lần lượt lấy khoá trước khi kiểm tra `available_seats` và trừ ghế, còn các suất chiếu khác nhau vẫn chạy độc lập. Đã kiểm chứng luồng đặt vé qua bộ test `BookingApiTest`.

### Cách bạn hoàn tác khi thanh toán lỗi

Toàn bộ logic đặt vé trong `BookingService.create` chạy trong `@Transactional`. Sau khi trừ `available_seats`, dịch vụ gọi `PaymentGateway.charge(...)`; khi cổng thanh toán ném `PaymentFailedException` (là `RuntimeException`), Spring tự động rollback toàn bộ transaction nên `available_seats` giữ nguyên và không có vé nào được lưu, đồng thời `GlobalExceptionHandler` trả về HTTP `402 PAYMENT_FAILED`.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

- `Phase1ApiAndSqlTest`:
  - `sqlInternQueriesMatchExpectedColumnsAndOrder`: kiểm tra kết quả, tên cột và thứ tự sắp xếp của `i1_phim_dai.sql`, `i2_suat_theo_gia.sql`, `i3_ve_da_huy.sql`.
  - `sqlFresherQueriesAndPromotionsConstraintsWork`: kiểm tra `f2_doanh_thu_theo_phong.sql`, `f3_phim_ban_chay.sql` và các ràng buộc `CHECK`, `UNIQUE`, `FOREIGN KEY`, `NOT NULL`, `DEFAULT` của bảng `promotions` trong `f1_promotions.sql`.
  - `bookingDetailEndpointWorksAndHandlesNotFound`: kiểm tra `GET /api/bookings/{id}` (trạng thái `CANCELLED`, `CONFIRMED`, `404 NOT_FOUND`, `400 BAD_REQUEST`).
  - `customerEndpointsCreateGetListAndValidate`: kiểm tra `POST/GET /api/customers` gồm mặc định `STANDARD`, trùng email (`409`), validate field (`400 VALIDATION_FAILED`), phân trang và lỗi đầu vào (`400 BAD_REQUEST`).
- `BookingApiTest`:
  - `datVeThanhCong_standardVaGoldGiam15PhanTram`: kiểm tra đặt vé `201`, giảm giá 15% cho hạng `GOLD` và trừ đúng `available_seats`.
  - `datVeThanhToanBiTuChoi_duLieuDuocHoanTac`: kiểm tra thanh toán vượt 1.000.000 đồng bị từ chối (`402 PAYMENT_FAILED`) và hoàn tác đúng số ghế cũng như số bản ghi `bookings`.
  - `datVeKhongDuGhe_tra409VaKhongDoiDuLieu`: kiểm tra suất hết ghế trả `409 NOT_ENOUGH_SEATS` và không làm thay đổi dữ liệu.
  - `datVeDuLieuSaiHoacKhongTonTai`: kiểm tra `quantity` ngoài 1..8 trả `400 VALIDATION_FAILED` và `customerId` không tồn tại trả `404 NOT_FOUND`.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Cách chống bán vượt số ghế khi nhiều request đặt cùng lúc trên H2 | Dùng `@Lock(LockModeType.PESSIMISTIC_WRITE)` trên `ShowtimeRepository` kết hợp `@Transactional` | Giữ: phù hợp cấu hình `LOCK_TIMEOUT=10000` có sẵn trong `application.properties`, dễ hiểu và tránh bán âm ghế |
| 2 | Cách hoàn tác khi `FakePaymentGateway` ném `PaymentFailedException` | Đặt toàn bộ quy trình trong `@Transactional` và ánh xạ `PaymentFailedException` sang `402 PAYMENT_FAILED` trong `GlobalExceptionHandler` | Giữ và kiểm chứng bằng test `datVeThanhToanBiTuChoi_duLieuDuocHoanTac` xác nhận `available_seats` và `bookings` không đổi |
| 3 | Cách tính giảm giá 15% cho khách `GOLD` | Dùng số nguyên `(baseAmount * 85) / 100` để làm tròn xuống tới đồng | Giữ: tránh sai số dấu phẩy động của `double` |