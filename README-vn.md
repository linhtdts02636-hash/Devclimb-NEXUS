# DevClimb Nexus

> **Phiên bản:** `1.0.0-stable` · **Trang web:** [nexus.devclimb.online](https://nexus.devclimb.online) · [English](README.md) | Tiếng Việt

## Tổng quan

**DevClimb Nexus** là nền tảng lập trình thi đấu và học tập xã hội lấy cộng đồng làm trung tâm. Nền tảng kết hợp giữa giải bài toán lập trình, chấm bài tự động, tổ chức cuộc thi và thảo luận cộng đồng trên cùng một hệ thống.

DevClimb Nexus là bước phát triển thế hệ tiếp theo từ dự án DevClimb ban đầu—mở rộng từ việc giải bài đơn lẻ sang mô hình các cộng đồng tự quản lý thư viện bài toán, tổ chức cuộc thi riêng và trao đổi kiến thức qua bài viết chuyên sâu.

## Tính năng chính

- **Giải bài toán & Chấm bài tự động**
  - Soạn thảo mã nguồn trực tiếp với CodeMirror 6, hỗ trợ nhiều ngôn ngữ (Java, JavaScript, Python, PHP, v.v.).
  - Chạy thử và nộp bài kiểm tra với các testcase mẫu và testcase ẩn thông qua Judge0.
  - Tham gia khu vực thảo luận riêng của từng bài toán sau khi giải xong.
- **Cuộc thi lập trình (Contests)**
  - Xem danh sách cuộc thi sắp diễn ra và đang mở theo từng cộng đồng.
  - Đăng ký tham gia, làm bộ đề thi và theo dõi thứ hạng trên bảng xếp hạng.
- **Cộng đồng & Kiểm duyệt**
  - Tạo và khám phá cộng đồng công khai hoặc riêng tư với hệ thống vai trò và phân quyền tùy chỉnh (`CommunityPermission`).
  - Ghim bài viết quan trọng, quản lý thành viên, cảnh cáo/cấm tài khoản và xử lý kháng cáo.
- **Soạn thảo văn bản & Tương tác xã hội**
  - Trình soạn thảo Rich Text Editor (Tiptap) hỗ trợ `@mention`, `#tag`, định dạng nội tuyến, khối code và đính kèm ảnh/tệp qua Cloudflare R2.
  - Thả cảm xúc, theo dõi người dùng, bật chuông nhận thông báo từ người dùng/cộng đồng và nhận cảnh báo thời gian thực qua Server-Sent Events (SSE).
  - Xem hồ sơ cá nhân với biểu đồ nhiệt hoạt động, biểu đồ phân tích và chuyển đổi giao diện Sáng/Tối trong phần Cài đặt.
- **Bảng tin cá nhân hóa & Quản trị hệ thống**
  - Khám phá bảng tin đề xuất theo trọng số cá nhân hóa gồm bài viết, bài toán, cộng đồng và người dùng (PostgreSQL + đồng bộ đồ thị Neo4j), hỗ trợ chế độ kiểm tra điểm số Clear-Glass qua `?debug=true`.
  - Quản lý người dùng, cộng đồng, báo cáo vi phạm, kháng cáo, thông báo hệ thống và chế độ bảo trì từ trang quản trị.

## Ảnh minh họa

### Trang giới thiệu (Landing Page)
![Landing Page](DOCS/screenshots/landing.png)

### Đăng nhập & Đăng ký
![Login Page](DOCS/screenshots/login.png)

### Các màn hình sau khi đăng nhập

#### Bảng tin trang chủ (`/home`)
![Bảng tin trang chủ](DOCS/screenshots/home.png)

#### Không gian giải bài (`/puzzle/:id`)
![Không gian giải bài](DOCS/screenshots/puzzle-solve.png)

#### Trang cộng đồng & Trình soạn thảo (`/community/:name`)
![Trang cộng đồng](DOCS/screenshots/community.png)

#### Danh sách cuộc thi (`/contests`)
![Danh sách cuộc thi](DOCS/screenshots/contests.png)

#### Hồ sơ cá nhân (`/user/:id`)
![Hồ sơ cá nhân](DOCS/screenshots/profile.png)

#### Cài đặt hồ sơ & Tài khoản (`/settings`)
![Cài đặt hồ sơ & Tài khoản](DOCS/screenshots/settings.png)

## Hướng dẫn sử dụng

1. **Đăng nhập**: Truy cập `/login` để đăng nhập hoặc đăng ký tài khoản bằng Email/Mật khẩu (yêu cầu xác minh email), Google hoặc GitHub qua Firebase Authentication.
2. **Khám phá Trang chủ & Cộng đồng**: Vào `/home` để xem nội dung đề xuất, hoặc vào `/explore/communities` để tìm và tham gia cộng đồng.
3. **Đăng bài & Thảo luận**: Trong trang cộng đồng (`/community/:name`), dùng trình soạn thảo Rich Text Editor để viết bài với `@mention`, `#tag`, khối code và tệp đính kèm.
4. **Giải bài toán**: Mở một bài toán (`/puzzle/:id`), viết lời giải trên trình soạn code, chạy thử testcase và nộp bài.
5. **Tham gia cuộc thi**: Mở `/contests` hoặc tab **Contests** trong cộng đồng để đăng ký thi và theo dõi bảng xếp hạng.
6. **Tùy chỉnh hồ sơ & Giao diện**: Vào `/settings` để đổi tên hiển thị, bio, ảnh đại diện, ảnh bìa hoặc chuyển đổi chế độ Sáng/Tối.

## Cài đặt và chạy cục bộ

### Yêu cầu môi trường
- **Java Development Kit (JDK) 21** (đã kèm Maven Wrapper `./mvnw`, không cần cài riêng Maven)
- **Node.js & npm**
- **PostgreSQL** (ví dụ: Aiven PostgreSQL)
- **Neo4j** & **Kafka** *(tùy chọn khi chạy local; Neo4j đang được tắt mặc định trong `application.properties.example` cho đến khi cấu hình kết nối—xem thêm [kafka-bridge/](kafka-bridge/))*

### Dịch vụ bên ngoài
- **Firebase Authentication**: Dùng cho đăng nhập ở frontend và xác thực Bearer ID token ở backend.
- **Cloudflare R2**: Dùng để tải ảnh/tệp đính kèm qua presigned URL.
- **Judge0**: Dùng để biên dịch và chấm bài tự động (mặc định trỏ tới `https://ce.judge0.com`).

### 1. Cấu hình & Chạy Backend

1. Sao chép [backend/src/main/resources/application.properties.example](backend/src/main/resources/application.properties.example) thành `backend/src/main/resources/application.properties` (đã nằm trong `.gitignore`).
2. Đặt chứng chỉ SSL của PostgreSQL (`ca.pem`) và tệp cấu hình Firebase Admin (`firebase-service-account.json`) vào thư mục `backend/src/main/resources/`.
3. Điền đầy đủ các khóa cấu hình trong `application.properties` *(tuyệt đối không commit thông tin bí mật)*:
   - **Cơ sở dữ liệu** (`spring.jpa.hibernate.ddl-auto=none` — schema được quản lý bên ngoài): `spring.datasource.url`, `spring.datasource.username`, `spring.datasource.password`
   - **Firebase**: `firebase.service-account-file`, `firebase.api-key`, `firebase.auth-domain`, `firebase.project-id`, `firebase.storage-bucket`, `firebase.messaging-sender-id`, `firebase.app-id`
   - **CORS**: `application.cors.allowed-origin` (mặc định `http://localhost:5173`)
   - **Cloudflare R2**: `r2.account-id`, `r2.access-key-id`, `r2.secret-access-key`, `r2.bucket`, `r2.public-base-url`
   - **Judge0**: `judge0.base-url`, `judge0.auth-token` (tùy chọn với `ce.judge0.com`)
4. Khởi động backend (`http://localhost:8080`):
   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```

### 2. Cấu hình & Chạy Frontend

1. Tạo tệp `frontend/.env.local` và điền thông tin ứng dụng web Firebase:
   ```env
   VITE_FIREBASE_API_KEY=your_api_key
   VITE_FIREBASE_AUTH_DOMAIN=your_project.firebaseapp.com
   VITE_FIREBASE_PROJECT_ID=your_project_id
   VITE_FIREBASE_STORAGE_BUCKET=your_storage_bucket
   VITE_FIREBASE_MESSAGING_SENDER_ID=your_sender_id
   VITE_FIREBASE_APP_ID=your_app_id
   ```
2. Cài đặt thư viện và chạy Vite dev server (`http://localhost:5173`, tự động proxy `/api` sang `http://localhost:8080` theo [frontend/vite.config.js](frontend/vite.config.js)):
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

### 3. Tham khảo triển khai (Production)
Các tệp cấu hình triển khai bằng Docker và biến môi trường mẫu nằm tại [deploy/docker-compose.yml](deploy/docker-compose.yml), [deploy/.env.example](deploy/.env.example) và [deploy/backend.env.example](deploy/backend.env.example).

## Tài liệu

## Công nghệ sử dụng

| Tầng hệ thống | Công nghệ & Vai trò |
|---|---|
| **Frontend** | **Vue 3**, **Vite**, **Pinia**, **Vue Router** (SPA/CSR); **Axios** & **@microsoft/fetch-event-source** (REST & SSE); **Tiptap** (trình soạn thảo văn bản); **CodeMirror 6** (trình soạn code); **Chart.js** / **vue-chartjs** & **vue3-calendar-heatmap** (biểu đồ); **GSAP** (hiệu ứng trang giới thiệu); **Firebase JS SDK** (xác thực); **Vitest** & **Vue Test Utils** (kiểm thử) |
| **Backend** | **Java 21**, **Spring Boot 4.1.2**, **Spring Security**, **Spring Data JPA**, **Spring Data Neo4j**, **Firebase Admin SDK** (xác thực token), **AWS S3 SDK** (presigned URL cho Cloudflare R2), **Judge0** (chấm bài), **JUnit 5** / **Mockito** / **Selenium + TestNG** (kiểm thử) |
| **Dữ liệu & Hạ tầng** | **PostgreSQL**, **Neo4j** (đồ thị gợi ý), **Kafka Bridge** ([kafka-bridge/](kafka-bridge/)), **Docker Compose**, **Caddy**, **Cloudflare Tunnel** ([deploy/](deploy/)) |

## Thành viên đóng góp

- **Trần Duy Linh** — [@linhtdts02636-hash](https://github.com/linhtdts02636-hash)
- **Trần Anh Khoa** — [@JackMarines](https://github.com/JackMarines)
- **Nguyễn Trịnh Thái Hưng** — [@hungnttts02445-svg](https://github.com/hungnttts02445-svg)

**Nhóm phát triển:** **LKH Studio** · Phát hành theo [Giấy phép MIT](LICENSE)
