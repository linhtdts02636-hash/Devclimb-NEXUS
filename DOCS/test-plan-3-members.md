# Kế Hoạch Kiểm Thử Phân Công 3 Thành Viên (DevClimb NEXUS)

> **Nhánh tham chiếu:** `development` (`ba42d2b`)  
> **Chuẩn đối chiếu:** `testplan.txt` (mục tiêu tổng thể **80–95%**, chức năng trọng yếu **90–100%**, chức năng còn lại **>= 70%**)

---

## 1. Hiện trạng đo được trước khi triển khai

| Hạng mục | Kết quả hiện tại | Ghi chú |
|---|---|---|
| **Backend Unit/Service (JUnit 5)** | **282 / 282 pass** (39 file test) | `backend/pom.xml` đang đặt `<skipTests>true</skipTests>` trong `maven-surefire-plugin`; cần bật lại khi chạy CI/local |
| **Backend JaCoCo** | **62.69%** Instruction · **62.58%** Line · **56.11%** Branch | Các vùng **0%**: `com.devclimb.home` (662 dòng), `com.devclimb.ctag` (103 dòng), `com.devclimb.posttag` (32 dòng), hầu hết `*Controller` |
| **Frontend UI (Vitest + Vue Test Utils)** | **124 / 129 pass** (38 / 40 file spec) | **2 file đang fail**: `HomePage.spec.js` (3 fail), `LandingPage.spec.js` (2 fail) |
| **Frontend Coverage (V8)** | **46.64%** Stmts · **41.21%** Branch · **40.24%** Funcs · **48.54%** Lines | Các vùng rất thấp: `features/notification` (4.54%), `useHomeRecommendation.js` (2.17%), `homeApi.js` (0%), `userApi.js` (0%) |
| **E2E (Selenium + TestNG)** | **0 test** | Chưa cấu hình `selenium-java` + `testng` |
| **Kafka Bridge (`kafka-bridge/`)** | **0 test** | 14 script Cypher + `render-connector-configs.mjs` chưa có kiểm thử |

---

## 2. Quy tắc phân công & chống trùng lặp

1. **Tách ranh giới theo module**: Không ai viết test trùng service/component của người khác.
2. **Tách ranh giới theo tầng kiểm thử**:
   - **Unit Test (JUnit 5 + Mockito)**: Chỉ mock dependency, test nghiệp vụ thuần, validation, nhánh lỗi.
   - **Controller / Repository Integration (`@WebMvcTest` / `@DataJpaTest`)**: Mỗi người tự test HTTP status, auth guard, serialization và query JPA của module mình phụ trách.
   - **Cross-Service Integration (`@SpringBootTest`)**: **Khoa** phụ trách các luồng liên module (Post/Mention → Notification → SSE, Community/Role/Warn → Ban, Auth → User, Kafka → Neo4j).
   - **Real Connection Integration**: Đánh tag `@Tag("real-connection")` (JUnit) / group `"real"` (TestNG), chỉ chạy khi có biến môi trường kết nối thật và tự dọn dữ liệu sau test.
   - **UI Component Test (Vitest)**: Test render, tương tác DOM, emit event, error state với API mock.
   - **E2E Browser Test (Selenium + TestNG)**: Mỗi người chỉ viết luồng E2E cho đúng cụm tính năng mình sở hữu.

---

## 3. Ma trận phân công tổng quan

| Thành viên | Backend & Hạ tầng | Frontend (Vitest) | E2E (Selenium + TestNG) |
|---|---|---|---|
| **Khoa** | `community`, `role`, `moderation` (cộng đồng), platform moderation (`UserController`/`UserProfileService` ban/unban), `upload`, `auth`, `notification` + `Mentions` + SSE (`NotificationStreamRegistry`), `kafka-bridge`, **Cross-Service Integration**, **Real Connection Tests** | `features/notification/*`, `features/auth/*`, `features/community/components/*`, `uploadApi.js`, `AdminPage.vue` (phần kiểm duyệt user) | Luồng Auth → Community/Role → Moderation → Mention → Notification/SSE |
| **Linh** | `puzzle`, `submission`, `judge0` boundary, `home` (recommendation backend), `contest`, `user` (UserProfile, Follow), `achievement`, `posttag`, `ptag` (`TagController`) | `features/home/*`, `HomePage.vue`, `LandingPage.vue` (**sửa 2 spec đang fail**), `features/puzzle/*`, `features/submission/*`, `features/contest/*`, `userApi.js`, `UserProfilePage.vue` | Luồng Home Feed → Puzzle Solve/Submit → Contest → User Profile/Follow |
| **Hung** | `post`, `reaction`, `ctag`, `statistics` (admin dashboard) | `features/post/*` (`PostImages`, `PostComposerModal`, `PostList`, `PostDetailPage`), `Reaction.vue`, `CommunityTagsField.vue`, `TagList.vue`, `features/admin/*`, `AdminPage.vue` (phần thống kê) | Luồng Post + PostTag + Reaction + Community Tag + Admin Statistics |

---

## 4. Chi tiết Test Case — KHOA

> **Trọng tâm bù lỗ hổng hiện tại:** `NotificationStreamRegistry` (2.3%), `NotificationController`/`Publisher`/`Writer` (0%), `ModerationController`/`RoleController`/`UploadController`/`AuthenticationController` (0%), `features/notification` (4.54%), `kafka-bridge`, Cross-Service Integration & Real Connection.

### 4.1. Unit & Controller/Repo Integration (JUnit 5)

| Mã TC | Loại | Đối tượng kiểm thử | Kịch bản & Kết quả kỳ vọng |
|---|---|---|---|
| `KH-U-01` | Unit | `NotificationStreamRegistry` | Đăng ký emitter theo `userId`, đẩy event tới nhiều tab cùng user, dọn emitter khi `onCompletion` / `onTimeout` / `IOException` |
| `KH-U-02` | Unit | `NotificationPublisher` & `NotificationWriter` | Phát sự kiện `AFTER_COMMIT` không chạy khi transaction rollback; ghi thông báo bằng transaction mới (`REQUIRES_NEW`) và đẩy qua SSE registry |
| `KH-U-03` | Unit | `Mentions` (`notification`) | Bổ sung case cạnh: >20 mention bị giới hạn đúng ngưỡng cấu hình, `@everyone` không có quyền `MENTION_EVERYONE` bị từ chối/bỏ qua, mention người không phải thành viên bị lọc |
| `KH-I-01` | `@WebMvcTest` | `NotificationController`, `NotificationSubscriptionController` | `GET /api/notifications` phân trang + đếm unread; `PATCH .../read`, `read-all`; `POST/DELETE` subscription trả 200/401/403 đúng chuẩn |
| `KH-I-02` | `@WebMvcTest` | `AuthenticationController` | Đăng nhập/đồng bộ user hợp lệ trả 200; thiếu token Firebase hoặc token không hợp lệ trả 401 |
| `KH-I-03` | `@WebMvcTest` | `CommunityController`, `RoleController`, `ModerationController` | Kiểm tra HTTP 200/201/400/403/404 cho tạo/cập nhật cộng đồng, gán role, đổi `maxWarns`, warn/ban/unban |
| `KH-I-04` | `@WebMvcTest` | `UploadController` | Upload ảnh/đính kèm hợp lệ trả URL; file quá dung lượng, sai MIME hoặc chưa đăng nhập trả 400/401 |
| `KH-I-05` | `@WebMvcTest` | `UserController` (Platform Moderation) | Admin ban/unban user toàn hệ thống thành công (200); user thường gọi API moderation trả 403; user bị ban gọi API bảo vệ bị chặn |

### 4.2. Cross-Service Integration Tests (`@SpringBootTest`)

| Mã TC | Loại | Luồng liên kết | Kịch bản & Kết quả kỳ vọng |
|---|---|---|---|
| `KH-CS-01` | Integration | `Post` + `Mentions` + `Notification` + `SSE` | Tạo bài viết có `@user` và `@everyone` (có quyền) → commit xong tự tạo bản ghi `Notification` trong DB và đẩy event qua `NotificationStreamRegistry` |
| `KH-CS-02` | Integration | `Community` + `Role` + `Moderation` (`Warn` → `Ban`) | Thành viên nhận đủ `maxWarns + 1` cảnh cáo → `BanService` tự động set `ucom_isbanned = true`, `ucom_ismember = false`, không thể đăng bài hay nhận mention cộng đồng |
| `KH-CS-03` | Integration | `Auth` + `User` + `CommunityAccessService` | User đăng nhập lần đầu tự đồng bộ bản ghi `users`; nếu user bị platform ban (`user_isactive = false`), `FirebaseAuthenticationFilter` + access guard chặn mọi thao tác ghi |
| `KH-CS-04` | Integration | `Post` + `AttachmentCleanupService` + `Upload` | Xóa bài viết hoặc thay đổi danh sách đính kèm → file mồ côi được đánh dấu/dọn sạch |

### 4.3. Real Connection Tests (`@Tag("real-connection")`)

| Mã TC | Hệ thống thật | Kịch bản & Kết quả kỳ vọng |
|---|---|---|
| `KH-RC-01` | **Aiven PostgreSQL** | Mở kết nối JDBC, kiểm tra schema/enum cốt lõi (`users`, `community`, `notification`, `cache`, `post_tag`) và rollback/cleanup bản ghi test |
| `KH-RC-02` | **Neo4j Aura** | Chạy Cypher đọc kiểm tra ràng buộc và khả năng truy vấn `:User`, `:Community`, `:Post`, `:Puzzle`, `:Tag`; xác minh không lỗi type/connection timeout |
| `KH-RC-03` | **Kafka Bridge (`kafka-bridge`)** | Chạy `render-connector-configs.mjs` kiểm tra render JSON hợp lệ; đẩy 1 sự kiện test (hoặc kiểm tra luồng Postgres → Kafka → Neo4j) và xác nhận node `:Community`/`:Post`/`:User` có `id` kiểu số nguyên khớp PostgreSQL, sau đó xóa dữ liệu test |
| `KH-RC-04` | **Cloudflare R2** | Upload 1 ảnh nhỏ test lên bucket R2, xác nhận HTTP GET public URL trả 200, sau đó xóa object vừa tạo |
| `KH-RC-05` | **Firebase Auth** | Khởi tạo `FirebaseAuth` từ service account và verify token lỗi/hết hạn ném đúng `FirebaseAuthException` (không treo mạng) |

### 4.4. Frontend UI (Vitest) & E2E (Selenium + TestNG)

| Mã TC | Loại | Phạm vi | Kịch bản & Kết quả kỳ vọng |
|---|---|---|---|
| `KH-UI-01` | Vitest | `notificationApi.js`, `notificationStore.js` | Fetch danh sách, mở kết nối SSE (`EventSource` mock), tăng badge unread khi nhận event, đánh dấu đã đọc |
| `KH-UI-02` | Vitest | `NotificationBell.vue`, `NotificationList.vue`, `NotificationItem.vue`, `NotificationToast.vue` | Hiển thị badge số chưa đọc, mở dropdown, bấm item điều hướng đúng route, hiện toast khi có thông báo realtime |
| `KH-UI-03` | Vitest | `uploadApi.js`, `LoginPage.vue` | Form login validate input, xử lý lỗi Firebase; upload helper gửi `FormData` đúng header |
| `KH-UI-04` | Vitest | `CommunitySettingsPage.vue` (Moderation/Role) | Đổi `maxWarns`, gán role, warn/ban thành viên hiển thị trạng thái cập nhật ngay |
| `KH-E2E-01` | Selenium + TestNG | Luồng Auth → Community → Warn/Ban | Đăng nhập → tạo cộng đồng → mời/tham gia user B → cảnh cáo vượt ngưỡng → xác nhận user B bị ban khỏi cộng đồng |
| `KH-E2E-02` | Selenium + TestNG | Luồng Mention → Notification → SSE | User A đăng bài `@userB` trong cộng đồng → trình duyệt user B nhận toast realtime & tăng số chuông thông báo → bấm vào mở đúng bài viết |

---

## 5. Chi tiết Test Case — LINH

> **Trọng tâm bù lỗ hổng hiện tại:** `com.devclimb.home` (**0% / 662 dòng**), `UserProfileService` (34.5%), `posttag` (**0%**), `ptag` (13.4%), `useHomeRecommendation.js` (2.17%), `homeApi.js` (0%), `userApi.js` (0%), và **sửa 5 test đang fail** ở `HomePage.spec.js` & `LandingPage.spec.js`.

### 5.1. Unit & Controller/Repo Integration (JUnit 5)

| Mã TC | Loại | Đối tượng kiểm thử | Kịch bản & Kết quả kỳ vọng |
|---|---|---|---|
| `LI-U-01` | Unit | `RecommendationScorer` | Test `scorePost`, `scorePuzzle`, `scoreUser`, `scoreCommunity`: kiểm tra chuẩn hóa `logNorm`, `timeDecay`, trùng tag/ngôn ngữ/độ khó, `weightTotalFor(...)` và `FeatureScoreDTO` cho Clear-Glass |
| `LI-U-02` | Unit | `WeightedSampler` | Với cùng `seed` và danh sách ứng viên cho kết quả xếp hạng tái lập 100%; ứng viên điểm cao hơn có xác suất đứng đầu cao hơn; `score = 0` trả `k = 0.0`; `includeTrace = false` trả `trace = null` |
| `LI-U-03` | Unit | `ScoringCacheService` | Cache còn hạn (< 1 giờ) dùng lại snapshot từ `ScoringCacheRepository` không gọi Neo4j; cache hết hạn hoặc rỗng gọi `findScoringMaxes()` và lưu bản ghi mới |
| `LI-U-04` | Unit | `HomeService` | Chạy song song 4 pool, lọc các ID đã seen, `exhausted = true` ngay khi tất cả pool trả ít hơn `limit` phân bổ (`40%/40%/10%/10%`), `getSidebar()` trả tối đa 2 contest + trending tags |
| `LI-U-05` | Unit | `HomeFeedRequest` | `safeBatchSize` kẹp biên `[1, 100]`, danh sách `seen*Ids` null mặc định thành rỗng |
| `LI-U-06` | Unit | `UserProfileService` & `Achievement` | Cập nhật bio/avatar/banner (validate độ dài, URL), lấy overview/solved puzzles/contests phân trang, trao achievement khi đạt mốc |
| `LI-I-01` | `@WebMvcTest` | `HomeController` | `POST /api/home/feed` với `debug=true/false` trả `HomeFeedResponse`; `GET /api/home/sidebar` trả `HomeSidebarResponse`; chưa auth trả 401 |
| `LI-I-02` | `@DataJpaTest` / Mock | `Neo4jRecommendationRepository` & `PuzzleRepository` / `PuzzleLanguageRepository` | Kiểm tra Cypher lọc `toInteger(id) IS NOT NULL` (loại mock node `"c1"`, `"p1"`), `findTrendingTags` giới hạn 7 ngày, `JOIN FETCH` không gây `LazyInitializationException` |
| `LI-I-03` | `@WebMvcTest` | `PuzzleController`, `ContestController`, `TagController`, `UserController` (Profile/Follow) | CRUD puzzle/contest, lọc tag (`ptag`/`posttag`), follow/unfollow và xem profile trả đúng HTTP 200/400/403/404 |
| `LI-RC-01` | Real Connection | **Judge0 Boundary** (`Judge0Client`) | Gửi batch code mẫu đơn giản (Java/Python) tới Judge0 thật và nhận kết quả `ACCEPTED` / `WRONG_ANSWER` / `COMPILE_ERROR` đúng hợp đồng API |

### 5.2. Frontend UI (Vitest) & E2E (Selenium + TestNG)

| Mã TC | Loại | Phạm vi | Kịch bản & Kết quả kỳ vọng |
|---|---|---|---|
| `LI-UI-01` | Vitest (Sửa fail) | `HomePage.spec.js` | Mock `vue-router` (`useRoute`, `useRouter`) + `homeApi`; kiểm tra render feed trộn puzzle/post, xen kẽ carousel, nút `Load more`, chế độ `?debug=true` hiện `ClearGlassBreakdown` + ô nhập `Seed ID` |
| `LI-UI-02` | Vitest (Sửa fail) | `LandingPage.spec.js` | Cập nhật assertion khớp `SAMPLE_LANDING_DATA` hiện tại (số thảo luận, FAQ, nội dung slide GSAP) để 3/3 test pass |
| `LI-UI-03` | Vitest | `useHomeRecommendation.js` & `homeApi.js` | Test batch `25 -> 25 -> 50 -> 100`, giữ `seed`, chống trùng ID, xả ngay `pendingCommunities`/`pendingUsers` khi `mixedBatch.length === 0`, ẩn `Load more` khi `exhausted === true` |
| `LI-UI-04` | Vitest | `ClearGlassBreakdown.vue`, `CommunityCarousel.vue`, `UserCarousel.vue`, `HomeRightRail.vue`, `HomeGreeting.vue` | Kiểm tra hiển thị điểm thành phần Clear-Glass, nút Join/Follow lạc quan & rollback khi lỗi, tiêu đề `"Trending puzzle/post tags this week"` |
| `LI-UI-05` | Vitest | `userApi.js`, `UserProfilePage.vue`, `PuzzleSolvePage.vue`, `ContestsPage.vue` | Render thông tin profile, tab solved/contests, nút follow; editor nộp bài hiển thị trạng thái kết quả |
| `LI-E2E-01` | Selenium + TestNG | Luồng Home Feed & Clear-Glass | Mở `/home` → cuộn tải thêm batch → bật `?debug=true` nhập Seed ID → xác nhận thứ tự bài/puzzle tái lập và các carousel cộng đồng/người dùng hoạt động |
| `LI-E2E-02` | Selenium + TestNG | Luồng Puzzle → Submit → Profile/Follow | Mở puzzle → viết code nộp bài → xem kết quả chấm → vào trang profile tác giả bấm Follow và kiểm tra danh sách solved cập nhật |

---

## 6. Chi tiết Test Case — HUNG

> **Trọng tâm bù lỗ hổng hiện tại:** `com.devclimb.ctag` (**0% / 103 dòng**), `PostController`/`ReactionController`/`CtagController` (0%), `PostService` phần còn thiếu (21.1% missed), và UI `PostImages.vue` (1.51%), `PostComposerModal.vue` (29.94%), `PostList.vue` (33.33%), `Reaction.vue` (54.23%), `CommunityTagsField.vue` (0%).

### 6.1. Unit & Controller/Repo Integration (JUnit 5)

| Mã TC | Loại | Đối tượng kiểm thử | Kịch bản & Kết quả kỳ vọng |
|---|---|---|---|
| `HU-U-01` | Unit | `CtagService` | Lấy danh sách tag cộng đồng, gán/cập nhật tag cho cộng đồng (chỉ người có quyền trong cộng đồng mới sửa được), chuẩn hóa tên tag, loại bỏ trùng lặp và kiểm tra giới hạn số tag |
| `HU-U-02` | Unit | `PostService` (bổ sung nhánh thiếu) | Tạo bài viết kèm `post_tag`, ghim/bỏ ghim bài (`pin`), chỉnh sửa/xóa bài theo quyền tác giả hoặc moderator, cây reply nhiều cấp |
| `HU-U-03` | Unit | `ReactionService` & `Reaction` | Bổ sung nhánh đổi `LIKE` ↔ `DISLIKE` → hủy reaction (toggle), đếm tổng like/dislike, chặn reaction trên bài thuộc cộng đồng riêng tư khi không phải thành viên |
| `HU-U-04` | Unit | `AdminStatisticsService` | Bổ sung edge case: khoảng ngày đảo ngược (`from > to`), dữ liệu rỗng trả mảng `0` liên tục theo ngày, phân bố tỷ lệ người dùng/cộng đồng/bài viết/puzzle |
| `HU-I-01` | `@WebMvcTest` | `PostController` | `GET/POST/PUT/DELETE /api/posts/**` kiểm tra validate payload, quyền truy cập cộng đồng riêng tư (403), bài không tồn tại (404) |
| `HU-I-02` | `@WebMvcTest` | `ReactionController` | `PUT/DELETE` reaction trả đúng DTO đếm mới nhất; chưa đăng nhập trả 401 |
| `HU-I-03` | `@WebMvcTest` | `CtagController` | Lấy toàn bộ `ctag`, cập nhật tag cộng đồng trả 200; user không đủ quyền trả 403 |
| `HU-I-04` | `@WebMvcTest` | `AdminStatisticsController` | Admin truy cập `/api/admin/statistics/**` trả 200; user thường bị chặn 403; tham số ngày sai định dạng trả 400 |

### 6.2. Frontend UI (Vitest) & E2E (Selenium + TestNG)

| Mã TC | Loại | Phạm vi | Kịch bản & Kết quả kỳ vọng |
|---|---|---|---|
| `HU-UI-01` | Vitest | `postApi.js`, `PostComposerModal.vue`, `PostList.vue` | Nhập tiêu đề/nội dung/tag bài viết, đính kèm ảnh/file, validate rỗng, submit gọi `postApi` và phát sự kiện cập nhật danh sách |
| `HU-UI-02` | Vitest | `PostImages.vue`, `PostDetailPage.vue` | Hiển thị lưới nhiều ảnh (1, 2, 3, 4+ ảnh), mở lightbox/xem ảnh phóng to, điều hướng ảnh trước/sau và đóng modal |
| `HU-UI-03` | Vitest | `Reaction.vue` | Bấm Like/Dislike cập nhật số đếm lạc quan, bấm lại để bỏ chọn, hoàn tác khi API lỗi |
| `HU-UI-04` | Vitest | `CommunityTagsField.vue`, `TagList.vue` | Thêm/xóa tag cộng đồng, lọc gợi ý tag, hiển thị đúng trên `TagList` và chặn trùng lặp |
| `HU-UI-05` | Vitest | `AdminPage.vue` (phần Statistics) | Đảm bảo các biểu đồ/KPI/lọc ngày ở nhánh statistics giữ pass 100% và bổ sung case lỗi tải dữ liệu (`error banner` / `retry`) |
| `HU-E2E-01` | Selenium + TestNG | Luồng Post + Tag + Reaction + Ảnh | Vào cộng đồng → mở modal tạo bài viết có ảnh và `#tag` → đăng bài → mở chi tiết bài xem ảnh → bấm Like/Dislike và bình luận → tải lại trang xác nhận dữ liệu giữ nguyên |
| `HU-E2E-02` | Selenium + TestNG | Luồng Community Tag & Admin Statistics | Chủ cộng đồng gắn `ctag` trong cài đặt cộng đồng → kiểm tra tag hiển thị ở Explore/Community; đăng nhập Admin vào `/admin` → lọc khoảng ngày trên dashboard thống kê và kiểm tra biểu đồ/KPI cập nhật |

---

## 7. Tiêu chí nghiệm thu & Lệnh chạy kiểm thử

### 7.1. Ngưỡng đạt chuẩn (theo `testplan.txt`)
- **Backend JaCoCo**: tăng từ **62.6%** lên **>= 80%** toàn hệ thống (`com.devclimb.home`, `submission`, `auth`, `role`, `moderation`, `community` đạt **90–100%**; các package còn lại **>= 70%**).
- **Frontend Vitest**: **100% spec pass** (khắc phục 5 test fail ở `HomePage.spec.js` & `LandingPage.spec.js`), coverage tổng tăng từ **46.6%** lên **>= 75–80%**.
- **Selenium E2E + Real Connection**: 100% luồng trọng yếu pass trên môi trường staging/dev trước khi merge.

### 7.2. Lệnh chạy chuẩn hóa

Mỗi class test JUnit mang đúng một `@Tag`: `unit`, `controller`, `integration` hoặc `real-connection`. Selenium + TestNG dùng nhóm TestNG `e2e`.

```powershell
cd backend

# 1. Backend mặc định = unit + controller + integration (real-connection và e2e không chạy)
.\mvnw.cmd test jacoco:report

# 2. Chạy riêng từng nhóm
.\mvnw.cmd test -Punit          # đơn vị, mock, không chạm mạng
.\mvnw.cmd test -Pcontroller    # @WebMvcTest, filter và exception handler thật
.\mvnw.cmd test -Pintegration   # luồng liên service (repository giả)

# 3. Real connection (Aiven, Neo4j Aura, R2, Firebase, kafka-bridge, Judge0); thiếu thông tin đăng nhập thì lỗi, không bỏ qua
.\mvnw.cmd test -Preal-connection

# 4. E2E Selenium + TestNG (cần frontend chạy ở http://localhost:5173, đổi bằng -De2e.baseUrl; không có thì test tự bỏ qua)
.\mvnw.cmd test -Pe2e

# 5. Một class hoặc một package
.\mvnw.cmd test -Dtest=UploadControllerTest
.\mvnw.cmd test "-Dtest=com.devclimb.integration.*Test"

cd ../frontend

# 6. Frontend Vitest
npm test                  # tất cả
npm run test:coverage     # kèm coverage
npm run test:unit         # api, store, composable, util
npm run test:components   # component .vue
npm run test:pages        # trang
```
