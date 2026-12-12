# Sample Project: `db-scheduler` + `db-scheduler-ui` (Spring Boot 3)

Project mẫu minh họa cách quản lý background job bằng **`db-scheduler`** (`16.12.0`) kết hợp giao diện quản trị & lịch sử chạy job **`db-scheduler-ui`** (`5.0.0`) trên **Spring Boot 3.4.5** và **Java 17** (dùng H2 in-memory để chạy ngay không cần cài DB ngoài).

## 1. Cấu trúc các Job mẫu

| Task Name | Loại | Lịch chạy | Mô tả |
|---|---|---|---|
| `heartbeat-report-task` | `RecurringTask` | Mỗi 30 giây (`FixedDelay`) | Job định kỳ kiểm tra sức khỏe hệ thống |
| `cron-cleanup-task` | `RecurringTask` | Mỗi 2 phút (`0 */2 * * * *`) | Job định kỳ theo biểu thức Cron 6 trường |
| `send-email-task` | `OneTimeTask<EmailJobData>` | Đặt lịch động qua API | Job gửi email có payload; hỗ trợ `simulateFailure=true` để test retry (tối đa 3 lần, mỗi lần cách 10s) và xem stacktrace trên UI |
| `order-processing-task` | `OneTimeTask<OrderJobData>` | Đặt lịch động qua API | Job xử lý đơn hàng có payload (`orderId`, `customerName`, `amount`) |

Khi ứng dụng khởi động, `SampleJobsInitializer` sẽ tự động seed sẵn 3 one-time job mẫu để giao diện có dữ liệu ngay.

## 2. Cách chạy ứng dụng

Yêu cầu: **Java 17** (đã kèm sẵn Gradle Wrapper).

```powershell
# Chạy ứng dụng
.\gradlew.bat bootRun

# Chạy integration test
.\gradlew.bat test
```

## 3. Các đường dẫn sau khi chạy

- **db-scheduler-ui Dashboard**: http://localhost:8080/db-scheduler
  - Xem danh sách job đang chờ / đang chạy / thất bại
  - Xem tab **History** (lịch sử thực thi từ bảng `scheduled_execution_logs`)
  - Chạy ngay (**Run now**), đổi lịch (**Reschedule**) hoặc xóa (**Delete**) job trực tiếp trên UI
- **H2 Database Console**: http://localhost:8080/h2-console
  - JDBC URL: `jdbc:h2:mem:schedulerdb`
  - Username: `sa`, Password: *(để trống)*
  - Xem trực tiếp 2 bảng `SCHEDULED_TASKS` và `SCHEDULED_EXECUTION_LOGS`

## 4. REST API mẫu để tạo & quản lý job (`/api/jobs`)

### Xem danh sách job đang lên lịch
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/jobs" -Method Get
```

### Tạo 1 job gửi email chạy sau 5 giây (thành công)
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/jobs/email" -Method Post -ContentType "application/json" -Body '{
  "recipient": "user@example.com",
  "subject": "Hello db-scheduler",
  "body": "Test email job",
  "delaySeconds": 5,
  "simulateFailure": false
}'
```

### Tạo 1 job gửi email giả lập lỗi (để test retry & xem stacktrace trên UI)
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/jobs/email" -Method Post -ContentType "application/json" -Body '{
  "instanceId": "email-fail-demo",
  "recipient": "error@example.com",
  "subject": "Simulated Failure",
  "body": "Job nay se nem exception de test retry",
  "delaySeconds": 0,
  "simulateFailure": true
}'
```

### Tạo 1 job xử lý đơn hàng chạy sau 60 giây
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/jobs/order" -Method Post -ContentType "application/json" -Body '{
  "orderId": "ORD-2026",
  "customerName": "Le Van C",
  "amount": 550000,
  "delaySeconds": 60
}'
```

### Đổi lịch chạy một job (ví dụ chạy ngay sau 0 giây)
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/jobs/order-processing-task/order-ORD-2026/reschedule?delaySeconds=0" -Method Post
```

### Hủy một job đang chờ
```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/jobs/order-processing-task/order-1002-future" -Method Delete
```

## 5. Chuyển sang Database thật (PostgreSQL / MySQL)

1. Thay dependency `com.h2database:h2` trong `build.gradle` bằng driver tương ứng (`org.postgresql:postgresql` hoặc `com.mysql:mysql-connector-j`).
2. Cập nhật `spring.datasource.*` trong `src/main/resources/application.yml`.
3. Cập nhật DDL của 2 bảng `scheduled_tasks` và `scheduled_execution_logs` trong `src/main/resources/schema.sql` theo cú pháp của DB bạn chọn (hoặc quản lý bằng Flyway/Liquibase).
