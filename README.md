# Hướng Dẫn Cài Đặt & Chạy Ứng Dụng Mail Workspace

Tài liệu hướng dẫn cấu hình môi trường, khởi tạo cơ sở dữ liệu PostgreSQL bằng Docker và chạy ứng dụng **Mail Workspace (`TCP/IP • SMTP • POP3 • IMAP`)** trên Windows với **VS Code + Extension Pack for Java**.

## 1. Yêu cầu môi trường

* **Java JDK 22** (đã cài đặt và cấu hình `JAVA_HOME`).
* **Visual Studio Code** kèm **Extension Pack for Java** (tự động đọc `pom.xml`, tải thư viện Maven và biên dịch mà không cần cài Maven CLI).
* **Docker Desktop** (khuyên dùng để dựng PostgreSQL nhanh, không xung đột với PostgreSQL cài sẵn trên Windows) hoặc **PostgreSQL 14+**.
* **pgAdmin 4** (tùy chọn, dùng để xem trực tiếp dữ liệu bảng).

## 2. Cấu hình tệp biến môi trường (`.env`)

Tạo tệp `.env` ngay tại thư mục gốc dự án (`mail-workspace/.env`, cùng cấp với `pom.xml`):

```env
# PostgreSQL Database (Docker map cổng 5433 để tránh đụng PostgreSQL cục bộ ở 5432)
DB_HOST=127.0.0.1
DB_PORT=5433
DB_NAME=mail_workspace_db
DB_USER=mail_pg_user
DB_PASSWORD=mat_khau_cua_ban
DB_POOL_MAX_SIZE=15
DB_POOL_MIN_IDLE=3

# Mail Server Hub (TCP/IP)
SERVER_HOST=127.0.0.1
SMTP_PORT=2525
IMAP_PORT=1143
POP3_PORT=1110

# Gmail SMTP Relay (STARTTLS)
GMAIL_SMTP_HOST=smtp.gmail.com
GMAIL_SMTP_TLS_PORT=587

# Runtime & Tài khoản mẫu
SOCKET_CONNECT_TIMEOUT_MS=8000
SOCKET_READ_TIMEOUT_MS=30000
SERVER_THREAD_POOL_SIZE=32
SAMPLE_USER_PASSWORD=12345678
```

*(Nếu dùng Git, nhớ thêm `.env` vào tệp `.gitignore` để không đẩy mật khẩu lên kho mã nguồn.)*

## 3. Khởi tạo PostgreSQL bằng Docker

### 3.1. Tạo tệp `docker-compose.yml` tại thư mục gốc `mail-workspace/`

```yaml
services:
  postgres:
    image: postgres:16-alpine
    container_name: mail-workspace-db
    restart: unless-stopped
    environment:
      POSTGRES_USER: ${DB_USER:-postgres}
      POSTGRES_PASSWORD: ${DB_PASSWORD:-postgres}
      POSTGRES_DB: ${DB_NAME:-mail_workspace_db}
    ports:
      - "${DB_PORT:-5433}:5432"
    volumes:
      - mail_workspace_pgdata:/var/lib/postgresql/data
      - ./sql/init_schema.sql:/docker-entrypoint-initdb.d/init_schema.sql:ro

volumes:
  mail_workspace_pgdata:
```

### 3.2. Dựng container & kiểm tra bảng dữ liệu

Mở **PowerShell** mới tại thư mục gốc `mail-workspace/` và chạy:

```powershell
docker compose up -d
```

Docker sẽ tự tạo database `mail_workspace_db` và chạy sẵn `sql/init_schema.sql` tạo 4 bảng (`users`, `emails`, `attachments`, `chat_messages`). Kiểm tra nhanh bằng lệnh:

```powershell
docker exec -it mail-workspace-db psql -U mail_pg_user -d mail_workspace_db -c "\dt"
```

### 3.3. Kết nối xem dữ liệu bằng pgAdmin 4 (tùy chọn)

| Trường cấu hình | Giá trị |
| :--- | :--- |
| **Host name/address** | `127.0.0.1` |
| **Port** | `5433` |
| **Maintenance database** | `mail_workspace_db` |
| **Username** | `mail_pg_user` *(khớp `DB_USER` trong `.env`)* |
| **Password** | Giá trị `DB_PASSWORD` trong `.env` |

## 4. Chạy ứng dụng bằng Extension Pack for Java (VS Code)

1. **Mở đúng thư mục gốc:** Trong VS Code chọn **File → Open Folder...** và mở thẳng thư mục chứa `pom.xml` cùng `.env` (ví dụ `...\mail-workspace\mail-workspace`).
2. **Đợi nạp dự án:** Chờ thanh trạng thái góc dưới bên phải VS Code hiện **Java: Ready** và mục **JAVA PROJECTS** không còn lỗi đỏ.
3. **Bấm Run 1 lần duy nhất:**
   * Mở `MailServerLauncher.java` (hoặc `MailServerGUI.java`).
   * Bấm nút **`Run`** ngay phía trên dòng `public static void main(String[] args)` (hoặc biểu tượng **`▷` → Run Java** ở góc trên bên phải).
4. **Kiểm tra khởi chạy:**
   * Cửa sổ **Mail Workspace Server Control Panel** hiện lên, 4 thẻ trạng thái (`SMTP`, `IMAP & Workspace`, `POP3`, `PostgreSQL DB`) chuyển xanh **Listening / Connected**.
   * Cửa sổ **Đăng nhập Mail Workspace** tự động bật lên và hiển thị trên Taskbar.
   * Để mở thêm cửa sổ Client thứ 2 (test 2 tài khoản cùng lúc), bấm nút **`+ Mở Mail Client`** ngay trên giao diện Server.

### Chạy dự phòng bằng Terminal PowerShell (không cần Maven CLI)

Nếu muốn chạy trực tiếp từ Terminal sau khi VS Code đã biên dịch vào `target\classes`:

```powershell
$m2 = "$env:USERPROFILE\.m2\repository"
$jars = (Get-ChildItem "$m2\org\postgresql","$m2\com\zaxxer","$m2\com\fasterxml","$m2\org\mindrot","$m2\org\slf4j" -Recurse -Filter "*.jar" -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName }) -join ";"
java -cp "target\classes;$jars" com.vku.mailworkspace.server.MailServerLauncher
```

*(Thay `com.vku.mailworkspace` thành `com.mailworkspace` nếu dự án trên máy bạn bỏ cấp thư mục `vku`.)*

## 5. Kịch bản kiểm thử nhanh

1. **Đăng nhập 2 tài khoản mẫu:** Khi khởi chạy lần đầu, Server tự tạo sẵn `alice@gmail.com` và `bob@hotmail.com` (mật khẩu theo `SAMPLE_USER_PASSWORD`, mặc định `12345678`). Mở 2 cửa sổ Client và đăng nhập mỗi bên 1 tài khoản.
2. **Gửi/nhận thư nội bộ kèm đính kèm:** Từ `alice@gmail.com`, vào **Soạn thư** → chọn kênh **1. TCP/IP Mail Server** → gửi tới `bob@hotmail.com` kèm 1 tệp ảnh/PDF → kiểm tra thư xuất hiện ở **Hộp thư đến** của Bob và mở/xem trước ảnh bình thường.
3. **Kiểm thử chuyển đổi giao thức IMAP / POP3:** Vào **Cài đặt** → đổi giữa **IMAP (Port 1143)** và **POP3 (Port 1110)** → bấm **Lưu cấu hình TCP/IP** và kiểm tra đồng bộ/xóa mềm thư.
4. **Kiểm thử Trò chuyện (Chat):** Chuyển sang tab **Trò chuyện**, chọn người đã liên lạc và gửi tin nhắn tức thời (lưu riêng trong bảng `chat_messages`, không làm rác Hộp thư đến).
5. **Gửi Gmail thật (SMTP TLS 587):** Vào **Cài đặt → Mục 1**, nhập địa chỉ Gmail thật và **App Password 16 ký tự** của Google → bấm **Xác nhận & Lưu** → chuyển sang **Soạn thư** chọn kênh **2. Gmail Thực tế** để gửi ra hòm thư Internet thật.

## 6. Xử lý nhanh các lỗi thường gặp

| Triệu chứng lỗi | Nguyên nhân | Cách khắc phục |
| :--- | :--- | :--- |
| `Connection refused: 127.0.0.1:1143` | Chưa chạy Server hoặc Server lỗi DB khi khởi động. | Kiểm tra log trên `MailServerGUI`, đảm bảo Docker container đang chạy và `[EnvConfig]` đã nạp đúng `.env`. |
| Docker vẫn giữ cổng `5432:5432` hoặc sai user/mật khẩu | Biến môi trường cũ còn lưu trong phiên PowerShell hoặc volume cũ chưa xóa. | Mở PowerShell mới (hoặc chạy `Remove-Item Env:DB_* -ErrorAction SilentlyContinue`), sau đó chạy `docker compose down -v` rồi `docker compose up -d`. |
| `password authentication failed` trên pgAdmin | Kết nối nhầm cổng `5432` của PostgreSQL cục bộ thay vì `5433` của Docker. | Đổi Port trong pgAdmin sang `5433` và kiểm tra khớp `DB_USER` / `DB_PASSWORD` trong `.env`. |
| VS Code báo lỗi đỏ giả sau khi đổi tên file/package | Cache của Java Language Server bị cũ. | Nhấn `Ctrl + Shift + P` → chạy **Java: Clean Java Language Server Workspace**. |
