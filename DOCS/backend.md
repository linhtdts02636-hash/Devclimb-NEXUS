# DevClimb NEXUS: Backend

Backend của DevClimb NEXUS là một REST API viết bằng Spring Boot. Tài liệu này nói cách chạy, cấu trúc package, cơ sở dữ liệu, phân quyền, API và cách kiểm thử.

## 1. Tổng quan

| Hạng mục | Giá trị |
| --- | --- |
| Framework | Spring Boot 4.1.2 |
| Ngôn ngữ | Java 21 |
| Cơ sở dữ liệu | PostgreSQL (Aiven), truy cập bằng Spring Data JPA |
| Xác thực | Firebase Authentication (Bearer ID token) |
| Lưu file | Cloudflare R2, tải lên bằng presigned URL |
| Chấm bài | Judge0 (gọi qua HTTP, có polling) |
| Build | Maven Wrapper (`./mvnw`) |

Mã nguồn nằm trong `backend/src/main/java/com/devclimb/`. Mỗi package là một nhóm chức năng:

| Package | Vai trò |
| --- | --- |
| `auth` | Đăng nhập phiên, lấy người dùng hiện tại |
| `user` | Thực thể người dùng |
| `community` | Cộng đồng, thành viên, tham gia/rời |
| `role` | Vai trò tùy chỉnh và quyền (`CommunityPermission`) |
| `moderation` | Cảnh cáo, cấm, giới hạn cảnh cáo |
| `post`, `reaction` | Bài viết, cảm xúc |
| `puzzle`, `testcase`, `language`, `ptag`, `submission`, `judge0` | Bài toán, ngôn ngữ, nộp bài và chấm |
| `contest` | Cuộc thi |
| `upload` | Tạo presigned URL cho R2, và các lớp file đính kèm của bài viết (`Attachment*`) |
| `common` | Lỗi (`ErrorCode`, `ApiException`), bảo mật, cấu hình |

Các package `announcement`, `comment`, `ctag`, `notification`, `trophy`, `warn` hiện chưa có controller, tức chưa có API cho chúng. Package `appeal` có API kháng cáo (mục 5, "Kháng cáo").

## 2. Chạy ở máy local

Yêu cầu: JDK 21. Không cần cài Maven vì đã có wrapper.

```bash
cd backend
./mvnw spring-boot:run      # chạy ở http://localhost:8080
./mvnw compile              # chỉ biên dịch
```

Cấu hình nằm ở `backend/src/main/resources/application.properties`. File này nằm trong `.gitignore`. Sao chép từ `application.properties.example` rồi điền giá trị thật. Các nhóm khóa cần điền:

| Nhóm | Khóa |
| --- | --- |
| Cơ sở dữ liệu | `spring.datasource.url`, `.username`, `.password` |
| Firebase | `firebase.service-account-file`, `firebase.project-id`, `firebase.api-key`, … |
| CORS | `application.cors.allowed-origin` |
| R2 | `r2.account-id`, `r2.access-key-id`, `r2.secret-access-key`, `r2.bucket`, `r2.public-base-url` |
| Judge0 | `judge0.base-url`, `judge0.poll-interval-ms`, `judge0.max-poll-attempts` |
| Pool kết nối | `spring.datasource.hikari.*` |

Lưu ý:
- Không đưa khóa thật vào git hoặc vào tài liệu này.
- Neo4j đang bị tắt bằng `spring.autoconfigure.exclude` cho đến khi có kết nối.
- Frontend chạy riêng ở cổng 5173 và gọi backend ở cổng 8080.

## 3. Cơ sở dữ liệu

Backend dùng PostgreSQL với `spring.jpa.hibernate.ddl-auto=none`, nên Hibernate không tự tạo hay sửa bảng. Danh sách bảng, cột và quy tắc của từng bảng nằm riêng trong [database.md](database.md).

Thông báo cần các thay đổi sau (chạy tay trên DB, không có migration tự động): bảng `notification` thêm `noti_important`, `noti_postid`, `noti_commid`, `noti_puzzid`, `noti_contid` và chỉ mục `(noti_userid, noti_createdat DESC)`; bảng mới `notification_subscription` (khóa chính gồm người dùng, loại đích `USER` hoặc `COMMUNITY`, id đích).

## 4. Xác thực và phân quyền

### Xác thực
Frontend đăng nhập bằng Firebase rồi gửi ID token ở mọi request:

```
Authorization: Bearer <firebase-id-token>
```

`FirebaseAuthenticationFilter` chạy trước mọi controller và làm hai việc:

1. Lấy token từ header `Authorization`, nhờ Firebase kiểm tra (kể cả token đã bị thu hồi). Token hợp lệ thì thông tin người dùng được gắn vào request để controller dùng. Thiếu header hoặc header không bắt đầu bằng `Bearer ` thì trả `MISSING_TOKEN`. Token sai, hết hạn hoặc bị thu hồi thì trả `INVALID_TOKEN`.
2. Bỏ qua việc kiểm tra với request `OPTIONS` (trình duyệt gửi trước các request cross-origin, không kèm token).

Trong filter còn hằng `PUBLIC_SUBMISSION_PATH`, dùng để mở tạm một đường dẫn không cần đăng nhập khi test API. Giá trị hiện là chuỗi rỗng, nên không đường dẫn nào của API được mở.

Lỗi xác thực: `MISSING_TOKEN` (401), `INVALID_TOKEN` (401), `EMAIL_NOT_VERIFIED` (403), `ACCOUNT_DISABLED` (403).

### Phân quyền trong cộng đồng
- Owner có mọi quyền và không thể bị cảnh cáo, cấm hay kick.
- Thành viên khác nhận quyền từ các vai trò được gán, cộng với quyền của vai trò mặc định (mặc định tên `Member`, áp cho mọi thành viên còn hoạt động dù không có dòng gán nào).
- `Owner` và `Member` là hai dòng dùng chung trong bảng `role`, không bao giờ bị sửa. Chủ cộng đồng đổi tên hoặc màu của một trong hai (và quyền của vai trò mặc định) thì cộng đồng đó được tạo dòng riêng, id lưu ở `community.comm_ownerroleid` hoặc `community.comm_defaultroleid` (NULL nghĩa là vẫn dùng dòng dùng chung). Hai vai trò này không xóa hay gán được. Quyền của Owner luôn là toàn bộ nên chỉ đổi được tên và màu. Vai trò mặc định chỉ được các quyền trong `CommunityPermission.ALLOWED_FOR_DEFAULT_ROLE`, không có quyền điều hành, nếu không mọi thành viên thành người điều hành (`ROLE_PERMISSION_NOT_ALLOWED`).
- Vai trò riêng có thể vẫn mang tên `Owner` hay `Member`, nên chỉ mục `role_lower_idx` đã bị bỏ và `RoleRepository.findByNameIgnoreCase` lấy dòng có id nhỏ nhất, tức dòng dùng chung. Xóa cộng đồng xóa luôn hai dòng riêng này.
- Người không còn là thành viên hoặc đang bị cấm thì không có quyền nào.
- `CommunityAccessService` là nơi kiểm tra quyền.

| Quyền | Cho phép |
| --- | --- |
| `PIN_POSTS` | Ghim và bỏ ghim bài |
| `REMOVE_CONTENT` | Xóa bài của người khác |
| `CREATE_PUZZLES` | Tạo bài toán trong cộng đồng |
| `RUN_CONTESTS` | Tạo và sửa cuộc thi |
| `MANAGE_MEMBERS` | Gán vai trò, kick thành viên |
| `ATTACH_FILES` | Đính kèm file không phải ảnh (ai cũng đính kèm được ảnh) |
| `COMMENT` | Bình luận (chưa dùng được) |
| `WARN_MEMBERS` | Cảnh cáo thành viên |
| `BAN_MEMBERS` | Cấm và bỏ cấm |

Quy tắc bảo vệ: người dùng không thể tác động lên chính mình, lên owner, hoặc lên người có quyền cao hơn mình (`MEMBER_PROTECTED`, `requireModerationOver`). Khi gán vai trò, vai trò đó không được chứa quyền mà người gán không có.

## 5. API

Tiền tố chung `/api`. Mọi endpoint cần token. Lỗi trả về JSON, xem mục 7.

### Auth
| Method | Đường dẫn | Mô tả |
| --- | --- | --- |
| POST | `/api/auth/session` | Đăng nhập lần đầu tự tạo người dùng trong DB từ thông tin Firebase (email, tên hiển thị, ảnh), các lần sau trả người dùng đã có. Tài khoản email và mật khẩu phải xác minh email trước, nếu không nhận `EMAIL_NOT_VERIFIED` |
| GET | `/api/auth/me` | Thông tin người dùng hiện tại |

### Cộng đồng
| Method | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- |
| POST | `/api/communities` | đăng nhập | Tạo cộng đồng, người tạo thành owner. Body xem mục 6 |
| GET | `/api/communities?ids=1,2` | đăng nhập | Lấy cộng đồng theo danh sách id, tối đa 20 id (quá thì `TOO_MANY_IDS`). Chỉ trả cộng đồng người xem được xem |
| GET | `/api/communities/mine` | đăng nhập | Cộng đồng đã tham gia |
| GET | `/api/communities/explore?q&ctag&sort&page&size` | đăng nhập | Trang khám phá. Chỉ trả cộng đồng công khai đang hoạt động và cộng đồng riêng tư mà người xem là thành viên. `q` tìm không phân biệt hoa thường trong tên và mô tả (tối đa 100 ký tự). `ctag` lặp lại hoặc ngăn cách bằng phẩy, ghép theo AND, tối đa 10 tag. `sort` là `members` (mặc định), `newest` hoặc `name`. `size` 1 đến 50 (mặc định 12). Sai tham số trả `INVALID_REQUEST`. Phản hồi `{items, page, size, total, hasMore}`, mỗi phần tử có `id, name, imageUrl, bannerUrl, shoutout, isPublic, memberCount, isMember, createdAt, tags` |
| GET | `/api/communities/{name}` | xem được | Chi tiết. Trường `membership` là quan hệ của người xem với cộng đồng: `isMember`, `isOwner`, `isBanned` và `permissions` (danh sách quyền) |
| PATCH | `/api/communities/{name}` | owner | Sửa tên, mô tả, hiển thị, ảnh, banner |
| DELETE | `/api/communities/{name}` | owner | Xóa. Body `{confirmName}` phải đúng tên cộng đồng, sai thì trả `DELETE_CONFIRMATION_MISMATCH` |
| GET | `/api/communities/{name}/members` | xem được | Danh sách thành viên |
| GET | `/api/communities/{name}/puzzles` | xem được | Bài toán của cộng đồng. Cộng đồng riêng tư với người ngoài trả `COMMUNITY_NOT_FOUND` |
| POST | `/api/communities/{name}/members` | đăng nhập | Tham gia. Người bị cấm nhận `USER_BANNED`, người đang là thành viên nhận `ALREADY_MEMBER`. Người từng rời hoặc bị kick được bật lại cờ thành viên và nhận vai trò mặc định |
| DELETE | `/api/communities/{name}/members/me` | thành viên | Rời (owner không rời được) |

### Bài viết
| Method | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- |
| POST | `/api/communities/{communityId}/posts` | thành viên | Tạo bài, có thể kèm tối đa 10 `attachments` |
| GET | `/api/communities/{communityId}/posts?before={postId}` | xem được | Bảng tin, mới nhất trước, 20 bài mỗi trang. Cộng đồng công khai đọc được khi đã đăng nhập, cộng đồng riêng tư chỉ thành viên đọc được. Phản hồi có `nextCursor` để truyền vào `before`, giá trị `null` nghĩa là hết bài |
| GET | `/api/communities/{communityId}/posts/pinned` | xem được | Bài đã ghim |
| GET | `/api/posts/{postId}` | xem được | Một bài gốc trong cộng đồng (đích khi bấm thông báo). Bài thảo luận puzzle và bài của cộng đồng riêng tư với người ngoài trả `POST_NOT_FOUND` |
| PUT | `/api/posts/{postId}` | tác giả | Sửa tiêu đề và nội dung, không sửa file đính kèm. Nội dung không đổi thì không đánh dấu đã sửa |
| PUT / DELETE | `/api/posts/{postId}/pin` | `PIN_POSTS` | Ghim / bỏ ghim |
| DELETE | `/api/posts/{postId}` | tác giả hoặc `REMOVE_CONTENT` | Xóa bài. Phần cảnh cáo gắn với bài giữ lại tiêu đề, `cwarn_postid` về null |
| PUT / DELETE | `/api/posts/{postId}/reaction` | đăng nhập | Đặt / bỏ cảm xúc. Chỉ áp dụng cho bài gốc, không áp dụng cho bài có `post_parentid` |

Tạo bài cần quyền `ATTACH_FILES` nếu có file không phải ảnh. URL file phải do chính người dùng tải lên qua mục Upload.

### Vai trò và thành viên
| Method | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- |
| GET | `/api/communities/{name}/roles` | xem được | Danh sách vai trò |
| POST | `/api/communities/{name}/roles` | owner | Tạo vai trò |
| PATCH / DELETE | `/api/communities/{name}/roles/{roleId}` | owner | Sửa / xóa vai trò. Sửa được cả Owner (tên, màu) và vai trò mặc định (tên, màu, quyền nhẹ); hai vai trò này không xóa được |
| PUT / DELETE | `/api/communities/{name}/members/{userId}/roles/{roleId}` | `MANAGE_MEMBERS` | Gán / gỡ vai trò |
| DELETE | `/api/communities/{name}/members/{userId}` | `MANAGE_MEMBERS` | Kick (giữ dòng `user_community`, đặt `ucom_ismember=false`) |

### Cảnh cáo và cấm
| Method | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- |
| POST | `/api/communities/{name}/members/{userId}/warnings` | `WARN_MEMBERS` | Cảnh cáo. Body: `{content, durationDays?, postId?}` |
| GET | `/api/communities/{name}/members/{userId}/warnings` | `WARN_MEMBERS` | Cảnh cáo còn hiệu lực của một người |
| GET | `/api/communities/{name}/warnings/mine` | thành viên | Cảnh cáo còn hiệu lực của chính mình, kèm người cảnh cáo và bài liên quan |
| POST / DELETE | `/api/communities/{name}/members/{userId}/ban` | `BAN_MEMBERS` | Cấm / bỏ cấm |
| GET | `/api/communities/{name}/bans` | `BAN_MEMBERS` | Danh sách người bị cấm |
| GET | `/api/communities/{name}/max-warns/over-limit?maxWarns=N` | owner | Xem trước ai vượt giới hạn nếu hạ xuống N |
| PUT | `/api/communities/{name}/max-warns` | owner | Đổi giới hạn. Body: `{maxWarns, endedWarnIds}` |

### Kháng cáo
| Method | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- |
| GET | `/api/appeals/mine` | đăng nhập, kể cả bị khoá | Cảnh cáo còn hiệu lực của mình (cảnh cáo tài khoản và cảnh cáo cộng đồng mình làm chủ), kèm `banned`, `canAppeal`, trạng thái kháng cáo |
| POST | `/api/appeals` | đăng nhập, kể cả bị khoá | Gửi kháng cáo. Body: `{warnId, content}`. Trả 201 |
| GET | `/api/admin/appeals?status=&page=&size=` | admin | Danh sách kháng cáo, mới nhất trước. `status`: `ALL`, `PENDING`, `APPROVED`, `REJECTED` |
| GET | `/api/admin/appeals/pending-count` | admin | Số kháng cáo `PENDING` cho sidebar |
| PATCH | `/api/admin/appeals/{id}/status` | admin | Duyệt hoặc từ chối. Body: `{status: "APPROVED" \| "REJECTED"}`. Trả 204 |

### Báo cáo
| Method | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- |
| POST | `/api/reports` | đăng nhập | Báo cáo bài viết, cộng đồng hoặc người dùng. Body: `{targetType: POST\|COMMUNITY\|USER, targetId, type, description?}`. Trả 201 |
| GET | `/api/admin/reports?status=&targetType=&page=&size=` | admin | Danh sách báo cáo, mới nhất trước. `status`: ALL, PENDING, RESOLVED, DISMISSED; `targetType`: ALL, POST, COMMUNITY, USER |
| GET | `/api/admin/reports/pending-count` | admin | Số báo cáo đang chờ, hiện ở sidebar admin |
| PATCH | `/api/admin/reports/{id}/status` | admin | Body: `{status}` chỉ nhận RESOLVED hoặc DISMISSED. Trả 204 |

### Bảo trì
| Method | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- |
| GET | `/api/maintenance` | công khai | Trả `{enabled}`; trang bảo trì hỏi khi chưa đăng nhập |
| PUT | `/api/admin/maintenance` | admin | Body: `{enabled: true \| false}`. Trả `{enabled}` |

### Puzzle, cuộc thi, nộp bài
| Method | Đường dẫn | Mô tả |
| --- | --- | --- |
| GET | `/api/puzzles?q=&difficulty=&page=0&size=10` | Tìm và phân trang bài toán. `size` chỉ nhận 10, 30 hoặc 50, `page` từ 0. Cú pháp `q` xem mục 6 |
| POST | `/api/puzzles` | Tạo bài toán. Body có `communityId`, người tạo cần `CREATE_PUZZLES` trong cộng đồng đó |
| GET | `/api/puzzles/{id}` | Chi tiết. Không kiểm tra cộng đồng, nên bài toán của cộng đồng riêng tư vẫn đọc được nếu biết id |
| GET | `/api/tags` | Toàn bộ tag kèm số bài toán đang dùng, không phân trang |
| POST | `/api/submissions` | Nộp bài và chấm bằng Judge0, trả `201`. Cần đăng nhập, không cần là thành viên cộng đồng. Luồng chấm xem mục 6 |
| GET | `/api/contests?communityId&q&page&size` | Danh sách cuộc thi. `q` tìm không phân biệt hoa thường trong tiêu đề (tối đa 100 ký tự) và được ưu tiên hơn `communityId` |
| GET | `/api/languages` | Danh sách tên ngôn ngữ lập trình (sắp theo tên, không phân biệt hoa thường) cho gợi ý lệnh `lang:` ở ô tìm trên navbar |
| GET | `/api/users?q&size` | Tìm người dùng đang hoạt động theo tên, tên khớp đầu chuỗi xếp trước. `size` tối đa 20 (mặc định 8). `q` trống trả `[]`. Mỗi phần tử chỉ có `id, name, imageUrl`, không có email |
| GET | `/api/users/me/following` | Những người dùng mình đang theo dõi (tối đa 20, sắp theo tên, chỉ tài khoản đang hoạt động) cho sidebar. Mỗi phần tử chỉ có `id, name, imageUrl` |
| POST | `/api/contests` | Tạo cuộc thi. Body có `communityId`, người tạo cần `RUN_CONTESTS` trong cộng đồng đó |
| GET | `/api/contests/{id}` | Chi tiết |
| PATCH | `/api/contests/{id}` | Sửa, cần `RUN_CONTESTS` |
| POST | `/api/contests/{id}/contestants` | Đăng ký tham gia. Chỉ cần đăng nhập, không cần là thành viên cộng đồng. Cuộc thi đã kết thúc trả `CONTEST_ENDED` |
| GET | `/api/contests/{id}/contestants` | Thí sinh và bảng xếp hạng điểm |
| GET | `/api/contests/{id}/puzzles` | Bài toán của cuộc thi, kèm điểm và trạng thái đã giải của người xem |

Các endpoint `GET /api/contests`, `GET /api/contests/{id}` và `GET /api/contests/{id}/contestants` không kiểm tra thành viên hay quyền, chỉ cần đã đăng nhập. `GET /api/contests` trả mọi cuộc thi, sắp theo `startTime` giảm dần, kể cả cuộc thi của cộng đồng riêng tư.

### Upload
| Method | Đường dẫn | Mô tả |
| --- | --- | --- |
| POST | `/api/uploads/community-image` | Presigned URL cho ảnh cộng đồng. Body: `{purpose, contentType, size}` với `purpose` là `IMAGE`, `BANNER` hoặc `CONTEST_BANNER` |
| POST | `/api/uploads/post-attachment` | Presigned URL cho file đính kèm bài viết. Body: `{communityId, fileName, contentType, size}` |

### Thông báo
| Method | Đường dẫn | Mô tả |
| --- | --- | --- |
| GET | `/api/notifications?before=&category=&unread=&range=` | Trang thông báo của người dùng, mới nhất trước, 20 dòng mỗi trang, phản hồi `{notifications, nextCursor}`. `category` là `activity` (mention, follow, tổng kết lượt thích), `content` (bài, puzzle, cuộc thi mới) hoặc `moderation` (cảnh cáo, cấm, bỏ cấm, gỡ bài); không truyền là tất cả, giá trị lạ trả `INVALID_REQUEST`. `unread=true` chỉ lấy dòng chưa đọc. `range` là `DAY`, `WEEK` hoặc `MONTH` |
| GET | `/api/notifications/unread-count` | `{count}` |
| POST | `/api/notifications/{id}/read` | Đánh dấu đã đọc, 204. Thông báo của người khác trả `NOTIFICATION_NOT_FOUND` |
| POST | `/api/notifications/read-all` | Đánh dấu đã đọc tất cả, 204 |
| GET | `/api/notifications/stream` | SSE, tên sự kiện `notification`, dữ liệu là một `NotificationDTO`, nhịp tim 25 giây. Cần header Bearer nên frontend dùng `@microsoft/fetch-event-source` thay cho `EventSource` |
| GET / PUT / DELETE | `/api/users/{userId}/bell` | Chuông trên hồ sơ: bật nhận bài, puzzle, cuộc thi mới của người đó. Độc lập với follow. Tự bật chuông của mình trả `CANNOT_FOLLOW_SELF` |
| GET / PUT / DELETE | `/api/communities/{name}/subscription` | Nhận thông báo nội dung mới của cộng đồng. Chỉ thành viên mới bật được (`NOT_A_MEMBER`) |

## 6. Quy tắc nghiệp vụ

### Thông báo và mention

- Luồng: service gọi `NotificationPublisher.publish(NotificationEvent)`. Sau khi giao dịch commit, `NotificationPublisher` gọi thẳng `NotificationDispatcher` trong cùng tiến trình và cùng luồng với request (không qua Kafka). `NotificationDispatcher` tìm người nhận, `NotificationWriter` lưu, `NotificationStreamRegistry` đẩy SSE. Lỗi khi gửi thông báo chỉ được ghi log, không làm hỏng hành động gốc.
- Bảng `notification` không có cột loại. Loại được nhận ra từ cụm từ cố định của `NotificationKind`, nên không bao giờ đổi cụm từ sau khi đã phát hành. Số lượt thích của tổng kết 7 giờ nằm trong chữ của thông báo.
- Người nhận không bao giờ gồm người gây ra sự kiện. Mở rộng theo cộng đồng, vai trò hay người đăng ký chỉ gồm tài khoản còn hoạt động.
- Nội dung mới (`NEW_POST`, `NEW_PUZZLE`, `NEW_CONTEST`) chỉ gửi cho người đăng ký cộng đồng và người bật chuông tác giả. Theo dõi (follow) không tạo thông báo nội dung mới.
- `LikeSummaryJob` chạy mỗi 5 phút, chỉ xét bài từ 7 đến 31 giờ tuổi có ít nhất một lượt thích, và không gửi lại nếu bài đã có thông báo tổng kết.
- Mention nằm ngay trong nội dung bài dưới dạng `@[Tên](u:ID)` (người dùng), `@[Tên](r:ID)` (vai trò), `@[everyone](e:0)`. Mọi thành viên được nhắc tối đa 20 thành viên khác của cộng đồng. `@everyone` và vai trò cần quyền `MENTION_EVERYONE`. Bài thảo luận puzzle không hỗ trợ mention. Bài có `@everyone` chỉ tạo một thông báo mention cho mỗi người, không tạo thêm `NEW_POST`.
- Xóa bài bởi người khác (`REMOVE_CONTENT`) gửi thông báo `CONTENT_REMOVED` cho tác giả.

### Thành viên
- Rời, bị kick hoặc bị cấm đều giữ dòng `user_community` và chỉ đổi cờ.
- Người bị cấm không tham gia lại được cho đến khi được bỏ cấm. Bỏ cấm không tự đưa họ về thành viên: họ phải tham gia lại.

### Cảnh cáo và cấm
- Nội dung bắt buộc, tối đa 1000 ký tự. Thời hạn 1 đến 365 ngày, mặc định 90.
- Một cảnh cáo còn hiệu lực khi `cwarn_enddate` chưa qua. Cảnh cáo hết hạn không được tính.
- Cấm khi số cảnh cáo còn hiệu lực, tính cả cảnh cáo mới, lớn hơn `maxWarns`. Ví dụ với `maxWarns = 3`, cảnh cáo thứ 4 làm người đó bị cấm. Backend đếm cảnh cáo cũ trước khi lưu cảnh cáo mới, rồi cộng thêm 1.
- `maxWarns` nằm trong khoảng 1 đến 20, chỉ owner đổi. Khi hạ giới hạn, owner xem trước danh sách người sẽ vượt, chọn từng cảnh cáo muốn kết thúc sớm (giữ lại làm lịch sử), người còn vượt sẽ bị cấm ngay.
- Cảnh cáo có thể gắn với một bài qua `postId`. Bài phải thuộc đúng cộng đồng và do chính người bị cảnh cáo viết, nếu không trả `WARN_POST_INVALID`. Hệ thống chụp lại tiêu đề (`cwarn_posttitle`, với bài không có tiêu đề thì lấy đoạn đầu nội dung, tối đa 120 ký tự) và toàn bộ nội dung (`cwarn_postcontent`), rồi **xoá bài ngay**. `cwarn_postid` về null nhờ khoá ngoại `ON DELETE SET NULL`. Bài thảo luận puzzle (`comm_id` null) không gắn được vào cảnh cáo.
- Khi một người bị cấm (cấm tay, tự cấm do vượt `maxWarns`, hoặc bị cấm khi hạ giới hạn), mọi bài và bình luận của họ trong cộng đồng đó bị xoá (`BanService.banMember`). Bình luận con, file đính kèm và reaction bị xoá theo qua `ON DELETE CASCADE`. Puzzle họ đã tạo và bài thảo luận puzzle không bị xoá. File đính kèm của các bài bị xoá được xoá khỏi R2 (xem dưới).
- Chưa có thông báo đẩy. Người bị cảnh cáo chỉ thấy khi vào trang cộng đồng.

### Kháng cáo
- Dùng lại bảng `appeal`, thêm cột `appe_reviewerid` và chỉ mục duy nhất `uq_appeal_warn` (mỗi cảnh cáo một kháng cáo; bị từ chối là kết thúc). Cảnh cáo tài khoản và cảnh cáo cộng đồng đều nằm ở bảng `warn` (`SystemWarn`): `comm_id` null là cảnh cáo tài khoản, có giá trị là cảnh cáo cộng đồng và `warn_warneeid` là chủ cộng đồng, nên chủ cộng đồng là người kháng cáo.
- Hai route của người dùng dùng `AuthenticationService.findCurrentUserAllowBanned`: bỏ qua kiểm tra khoá để người bị khoá vẫn đọc được lý do và kháng cáo. Các route khác vẫn trả `ACCOUNT_DISABLED`.
- Nội dung bắt buộc, tối đa 1000 ký tự. Chỉ kháng cáo cảnh cáo của chính mình và còn hiệu lực (`warn_isactive` và `warn_enddate` chưa qua).
- Người (hoặc cộng đồng) đang bị khoá chỉ kháng cáo cảnh cáo mới nhất còn hiệu lực của đối tượng đó (`APPEAL_ONLY_LATEST`); người còn hoạt động kháng cáo được mọi cảnh cáo còn hiệu lực.
- Duyệt (`APPROVED`): nếu đối tượng đang bị khoá thì gỡ khoá và vô hiệu mọi cảnh cáo của đối tượng (cùng hàm với bỏ khoá thủ công); nếu không thì chỉ vô hiệu cảnh cáo đó. Từ chối (`REJECTED`) chỉ đổi trạng thái. Đã quyết định thì không đổi lại (`APPEAL_ALREADY_CLOSED`).
- Chưa có thông báo cho người kháng cáo về kết quả; họ thấy trên trang `/appeal`.

### Báo cáo
- Bảng `report`: người báo cáo `user_id`, đối tượng là một trong `post_id`, `comm_id`, `repo_targetuserid` theo `repo_targettype`. Ba khoá ngoại đều `ON DELETE SET NULL` nên xoá đối tượng không mất báo cáo; `repo_targetlabel` chụp lại tiêu đề hoặc tên lúc báo cáo.
- Lý do dùng `ViolationType` (`repo_type`), mô tả tuỳ chọn tối đa 500 ký tự (`repo_reason`). Vượt thì trả `REPORT_DESCRIPTION_TOO_LONG`.
- Không báo cáo chính mình hoặc bài của mình (`CANNOT_REPORT_SELF`). Bài hoặc cộng đồng riêng tư mà người báo cáo không xem được trả 404 như không tồn tại.
- Đang có báo cáo `PENDING` cùng người, cùng đối tượng thì trả `REPORT_ALREADY_EXISTS` (chỉ mục duy nhất một phần `uq_report_pending`). Sau khi admin đóng thì báo cáo lại được.
- Bình luận là dòng `post` có `post_parentid`, báo cáo được qua `targetType = POST`; link trong trang admin dẫn về bài cha.
- Admin chỉ xem và đổi trạng thái `PENDING` thành `RESOLVED` hoặc `DISMISSED` (ghi `repo_reviewedat`, `repo_reviewerid`). Đã đóng thì không đổi lại (`REPORT_ALREADY_CLOSED`). Cảnh cáo hoặc cấm vẫn làm ở chức năng admin có sẵn.

### Chế độ bảo trì
- Bảng `maintenance` chỉ có một dòng (`maint_id = 1`) với cột `maint_enabled`. Thiếu bảng hoặc lỗi DB thì coi như tắt (không tự làm sập hệ thống).
- Khi bật, `FirebaseAuthenticationFilter` sau khi xác thực token sẽ trả 503 `MAINTENANCE_MODE` kèm header `Retry-After` cho mọi người không phải admin (kể cả người chưa có tài khoản). Admin dùng bình thường.
- Không bị chặn: `OPTIONS`, `/actuator/health*`, `GET /api/maintenance`, các GET công khai của announcements.
- Trạng thái được cache khoảng 3 giây trong mỗi backend (blue/green có cache riêng); đổi công tắc xoá cache của backend đang xử lý.

### Upload và file đính kèm
Luồng tải file lên gồm ba bước:

1. Client gọi endpoint upload để xin presigned URL.
2. Client `PUT` file thẳng lên R2 bằng URL đó.
3. Client gửi URL của file vào request tạo bài. Backend chỉ nhận URL nằm trong thư mục `posts/{userId}/` của chính người gửi. Backend còn gọi `HeadObject` lên R2 để xác nhận file đã thật sự được upload; file không tồn tại thì trả `ATTACHMENT_INVALID`.

Khi bài bị xoá (tác giả hoặc người có `REMOVE_CONTENT` xoá, bài bị gỡ khi cảnh cáo, bài của người bị cấm, hoặc xoá cả cộng đồng), `AttachmentCleanupService` lấy link file của bài trước khi xoá, rồi chỉ xoá object trên R2 sau khi giao dịch commit. Lỗi R2 chỉ được ghi log, không làm hỏng request. Chỉ xoá object nằm trong `posts/`.

Thư mục trên R2: `communities/` cho ảnh và banner cộng đồng, `contests/` cho banner cuộc thi, `posts/{userId}/` cho file đính kèm bài viết.

| Loại | Giới hạn |
| --- | --- |
| Ảnh đại diện cộng đồng | 2 MB |
| Banner cộng đồng | 5 MB |
| Ảnh trong bài | 5 MB |
| File khác trong bài | 20 MB, cần `ATTACH_FILES` |

Đuôi ảnh được nhận: `jpg`, `jpeg`, `png`, `webp`, `gif`. Đuôi file được nhận: `pdf`, `zip`, `7z`, `txt`, `md`, `csv`, `json`, `doc`, `docx`, `xls`, `xlsx`, `ppt`, `pptx`, `java`, `py`, `js`, `ts`, `c`, `cpp`, `h`, `cs`, `go`, `rs`, `sql`. File thực thi, script shell, HTML và SVG bị từ chối vì trình duyệt có thể chạy chúng khi mở từ link công khai. Backend tự chọn content type theo đuôi file và bỏ qua content type client khai.

Bucket R2 cần cấu hình CORS cho phép `PUT` từ origin của frontend.

### Cộng đồng, bài viết và vai trò

Nội dung request:

| Endpoint | Body |
| --- | --- |
| `POST /api/communities` | `{name, shoutout, isPublic, imageUrl, bannerUrl}` |
| `PATCH /api/communities/{name}` | Cùng 5 trường trên. `name` để null thì giữ tên cũ |
| `POST /api/communities/{id}/posts` | `{title, content, attachments: [{url, name, size}]}` |
| `PUT /api/posts/{id}` | `{title, content}` |
| `POST`, `PATCH /api/communities/{name}/roles` | `{name, color, permissions: ["PIN_POSTS", …]}` |

Luật kiểm tra:

- Tên cộng đồng: 3 đến 50 ký tự, chữ thường, số và dấu gạch ngang, không bắt đầu hoặc kết thúc bằng gạch ngang. Backend tự đổi sang chữ thường và cắt khoảng trắng. Sai thì `COMMUNITY_NAME_INVALID`, trùng thì `COMMUNITY_NAME_TAKEN`.
- Đổi tên: link cũ theo tên cũ sẽ không còn tìm thấy cộng đồng. Hệ thống không lưu lịch sử tên.
- Mô tả (`shoutout`): tối đa 300 ký tự, rỗng thì lưu null.
- Ảnh và banner: chỉ nhận URL do chính hệ thống cấp, nằm dưới thư mục `communities/`. URL khác bị từ chối bằng `IMAGE_URL_INVALID`.
- Xóa cộng đồng: xóa theo thứ tự khiếu nại, cảnh cáo cũ, cảnh cáo của cộng đồng (`cwarn`), bài nộp, thành tích, cuộc thi, bài toán, vai trò tùy chỉnh, rồi dòng cộng đồng.
- Bài viết: nội dung bắt buộc, tiêu đề tối đa 255 ký tự. Người bị cấm tạo bài nhận `USER_BANNED`, người không phải thành viên nhận `NOT_A_MEMBER`. Mọi file đính kèm được kiểm tra trước khi lưu, một file bị từ chối thì không lưu bài nào. File không phải ảnh cần `ATTACH_FILES`, ảnh thì thành viên nào cũng đính kèm được.
- Vai trò: tên 1 đến 50 ký tự, không trùng `Owner` hoặc `Member` (không phân biệt hoa thường), không trùng vai trò khác trong cộng đồng, kể cả tên mới của Owner và vai trò mặc định. Riêng Owner và vai trò mặc định được giữ tên gốc của chính nó. Màu dạng `#RRGGBB`. Quyền không tồn tại thì `PERMISSION_UNKNOWN`.
- Sửa Owner hoặc vai trò mặc định qua `PATCH /roles/{roleId}` với id nhận được từ `GET /roles`. Gửi id dòng dùng chung hay id dòng riêng đều tác động lên vai trò của cộng đồng này. Với Owner, phần `permissions` bị bỏ qua và có thể để trống. `memberCount` của Owner là 1, của vai trò mặc định là tổng số thành viên.

### Puzzle

`POST /api/puzzles` nhận:

```json
{
  "title": "…", "difficulty": "EASY", "content": "…", "communityId": 1,
  "languages": [{"languageId": 1, "functionHeader": "…"}],
  "tags": ["array"],
  "testcases": [{"input": "…", "output": "…"}],
  "contestId": null, "contestScore": null
}
```

- `difficulty` là `EASY`, `MEDIUM` hoặc `HARD`.
- Tiêu đề tối đa 200 ký tự. Tối đa 3 ngôn ngữ, 20 tag (mỗi tag tối đa 50 ký tự), 50 testcase. Một ngôn ngữ không được lặp, nếu lặp thì `PUZZLE_LANGUAGE_INVALID`.
- Người tạo cần `CREATE_PUZZLES` trong cộng đồng. Nếu có `contestId` thì cuộc thi phải thuộc cùng cộng đồng, không thì `CONTEST_COMMUNITY_MISMATCH`.
- Backend gọi Judge0 để biên dịch thử mọi `functionHeader` với đúng wrapper lúc chấm bài. Header không biên dịch được thì `FUNCTION_HEADER_COMPILE_ERROR`. Bước này chạy trước khi mở transaction lưu bài toán.
- Với Python và JavaScript, backend thêm thân hàm rỗng nếu header kết thúc bằng `:` hoặc `{`. Với Java, header chỉ là một phương thức thì được bọc vào `class Solution` và thêm thân ném `UnsupportedOperationException`. Lỗi lúc chạy thử không tính, chỉ lỗi biên dịch hoặc lỗi cú pháp (`SyntaxError`, `IndentationError`, `unexpected token`…) mới làm header bị từ chối, vì lần chạy thử không truyền tham số.

Tham số `q` của `GET /api/puzzles` tách theo khoảng trắng, mỗi token là một bộ lọc:

| Token | Ý nghĩa |
| --- | --- |
| `từ` | Khớp tên bài toán |
| `:java` | Phải có ngôn ngữ java |
| `#array` | Phải có tag array |
| `:java\|\|:python`, `#a\|\|#b` | Có ít nhất một trong các giá trị |
| `-từ`, `-:java`, `-#array` | Loại trừ theo tên, ngôn ngữ, tag |

Tag được chuẩn hóa trước khi lưu: cắt khoảng trắng, đổi sang chữ thường, khoảng trắng giữa chữ đổi thành dấu gạch ngang. Tag trùng sau khi chuẩn hóa chỉ tính một lần.

Phản hồi `PuzzleDTO` gồm `id`, `title`, `content`, `difficulty`, `communityId`, `communityName`, `communityImageUrl`, `authorId`, `authorName`, `createdAt`, `languages` và `tags`.

### Nộp bài

Body: `{puzzleId, languageId, code}`. `code` bắt buộc, tối đa 100 000 ký tự. `languageId` là id trong bảng `language` của DevClimb, không phải id của Judge0. Backend tự đổi sang id Judge0.

Luồng chấm:

1. Một transaction ngắn nạp bài toán, header, testcase và người nộp. Bài chưa có testcase thì `TESTCASES_NOT_FOUND`, bài không hỗ trợ ngôn ngữ đó thì `PUZZLE_LANGUAGE_NOT_FOUND`.
2. Backend ghép code của người nộp với wrapper (xem dưới), gửi tất cả testcase lên Judge0 theo một lô.
3. Judge0 không trả kết quả ngay. Nó trả về mã theo dõi (token) cho mỗi testcase, còn việc chấm chạy ngầm. Backend phải chờ rồi hỏi lại. Mỗi vòng, backend nghỉ `judge0.poll-interval-ms` mili giây (mặc định 500), rồi hỏi Judge0 trạng thái của cả lô. Nếu còn testcase đang xếp hàng hoặc đang chạy thì làm vòng tiếp. Nếu tất cả đã xong thì lấy kết quả. Backend làm tối đa `judge0.max-poll-attempts` vòng (mặc định 60). Với giá trị mặc định, thời gian chờ tối đa là 60 × 500 ms = 30 giây, chưa tính thời gian mỗi lần gọi mạng. Hết 60 vòng mà chưa xong thì trả `JUDGE0_TIMEOUT` (504). Judge0 báo lỗi hoặc không trả lời thì trả `JUDGE0_UNAVAILABLE` (502).
4. Một testcase đạt khi Judge0 báo `Accepted` và `stdout` sau khi cắt khoảng trắng đầu cuối bằng đáp án mong đợi.
5. Trạng thái chung chọn theo thứ tự ưu tiên: `COMPILE_ERROR`, `RUNTIME_ERROR`, `TIME_LIMIT`, rồi `WRONG_ANSWER` hoặc `ACCEPTED`.
6. Một transaction khác lưu bản ghi `submission` gồm mã nguồn, trạng thái và thời gian chạy lâu nhất trong các testcase, tính bằng mili giây. Việc gọi Judge0 nằm giữa hai transaction để không giữ kết nối DB khi chờ.

Wrapper là file mẫu trong `src/main/resources/judge0/`, tên theo id Judge0: `62.txt`, `63.txt`, `71.txt`, `91.txt`. Ngôn ngữ chưa có file mẫu nhận `LANGUAGE_NOT_SUPPORTED`. Wrapper đặt sau code người nộp và gọi hàm theo tên lấy từ `functionHeader` của bài toán (`INVALID_FUNCTION_HEADER` nếu không đọc được tên). Với ngôn ngữ cần tên class, backend lấy tên từ khai báo `class` đầu tiên trong code, không có thì `INVALID_SOURCE_CODE`.

Phản hồi gồm `submissionId`, `status`, `passed`, `testCount`, `testPassed`, `testFailed`, `error`, `message`, `compileOutput`, `stderr`, `time`, `memory`, danh sách `tests` và danh sách `failed`.

### Cuộc thi

- Body tạo và sửa: `{title, content, banner, startTime, endTime}`. Tạo thêm `communityId`. Tiêu đề bắt buộc, tối đa 250 ký tự.
- `ContestDTO` trả `id`, `title`, `content`, `banner`, `startTime`, `endTime`, `communityId`, `communityName`, `communityImageUrl`, `registeredCount`, `puzzleCount` và `status`. `status` tính lúc trả: `UPCOMING` trước `startTime`, `OPEN` giữa hai mốc, `CLOSED` sau `endTime`.
- Bảng xếp hạng (`/contestants`) trả `userId`, `userName`, `userImage`, `isAdmin` và `points` cho mỗi thí sinh.
- `endTime` phải sau `startTime`, không thì `CONTEST_SCHEDULE_INVALID`.
- `banner` chỉ nhận URL do hệ thống cấp, nằm dưới thư mục `contests/`.
- Đăng ký thi lần hai không tạo thêm dòng, chỉ trả lại điểm hiện tại.
- Không cần là thành viên của cộng đồng mới đăng ký thi hoặc nộp bài của cộng đồng đó. Chỉ cần đăng nhập.

## 7. Xử lý lỗi

Lỗi nghiệp vụ ném `ApiException(ErrorCode)`. `GlobalExceptionHandler` đổi nó thành phản hồi có HTTP status của mã lỗi và thân JSON:

```json
{ "code": "PERMISSION_DENIED", "message": "You do not have permission to do that in this community." }
```

`message` là tiếng Anh, viết cho người dùng cuối. Một số chỗ trong `PuzzleService` ném `ResponseStatusException` thay vì `ApiException` (`page` hoặc `size` sai, không tìm thấy puzzle). Các lỗi đó có dạng `{code: "400", message: …}` hoặc `{code: "404", message: …}`, trong đó `code` là số HTTP chứ không phải tên `ErrorCode`. Danh sách đầy đủ nằm ở `common/exception/ErrorCode.java`. Một số mã thường gặp:

| Mã | HTTP | Ý nghĩa |
| --- | --- | --- |
| `MISSING_TOKEN`, `INVALID_TOKEN` | 401 | Chưa đăng nhập hoặc token hết hạn |
| `PERMISSION_DENIED` | 403 | Thiếu quyền trong cộng đồng |
| `COMMUNITY_FORBIDDEN` | 403 | Chỉ owner làm được |
| `MEMBER_PROTECTED` | 403 | Không được tác động lên owner hoặc chính mình |
| `USER_BANNED` | 403 | Đang bị cấm khỏi cộng đồng |
| `COMMUNITY_NOT_FOUND`, `POST_NOT_FOUND`, `MEMBER_NOT_FOUND` | 404 | Không tìm thấy |
| `ALREADY_MEMBER`, `ROLE_NAME_TAKEN`, `COMMUNITY_NAME_TAKEN` | 409 | Trùng lặp |
| `ROLE_PERMISSION_NOT_ALLOWED` | 400 | Đặt quyền điều hành cho vai trò mặc định |
| `MEMBER_NOT_BANNED` | 409 | Bỏ cấm người không bị cấm |
| `WARN_CONTENT_EMPTY`, `WARN_CONTENT_TOO_LONG`, `WARN_DURATION_INVALID`, `WARN_POST_INVALID` | 400 | Cảnh cáo không hợp lệ |
| `MAX_WARNS_INVALID` | 400 | Giới hạn ngoài khoảng 1 đến 20 |
| `APPEAL_INVALID`, `APPEAL_CONTENT_TOO_LONG`, `APPEAL_STATUS_INVALID` | 400 | Kháng cáo trống, quá 1000 ký tự, hoặc trạng thái duyệt sai |
| `APPEAL_WARN_NOT_FOUND`, `APPEAL_NOT_FOUND` | 404 | Cảnh cáo không phải của mình, hoặc không có kháng cáo |
| `APPEAL_WARN_NOT_APPEALABLE`, `APPEAL_ONLY_LATEST`, `APPEAL_ALREADY_EXISTS`, `APPEAL_ALREADY_CLOSED` | 409 | Cảnh cáo hết hiệu lực, chỉ kháng cáo được cảnh cáo mới nhất khi bị khoá, đã kháng cáo, hoặc đã quyết định |
| `ATTACHMENT_LIMIT_REACHED`, `ATTACHMENT_INVALID`, `ATTACHMENT_REJECTED` | 400 | Vấn đề về file đính kèm |
| `TOO_MANY_IDS` | 400 | Gửi quá 20 id cộng đồng một lần |
| `NOTIFICATION_NOT_FOUND` | 404 | Thông báo không có hoặc không thuộc về người gọi |
| `MENTION_NOT_ALLOWED` | 403 | Dùng `@everyone` hoặc vai trò khi thiếu `MENTION_EVERYONE` |
| `MENTION_TARGET_INVALID` | 400 | Mention người không phải thành viên, vai trò không tồn tại hoặc quá 20 người |
| `MENTION_NOT_SUPPORTED` | 400 | Mention trong bài thảo luận puzzle |
| `IMAGE_URL_INVALID` | 400 | Ảnh không do hệ thống cấp URL |
| `JUDGE0_UNAVAILABLE` | 502 | Judge0 không trả lời hoặc lỗi |
| `JUDGE0_TIMEOUT` | 504 | Judge0 chấm quá lâu |
| `INTERNAL_ERROR` | 500 | Lỗi phía máy chủ |

## 8. Kiểm thử

Test là unit test dùng JUnit 5 và Mockito, không khởi tạo Spring context và không chạm DB.

```bash
cd backend
./mvnw test
```

Lớp test hiện có: `CommunityServiceTest`, `BanServiceTest`, `WarnServiceTest`, `WarnLimitServiceTest`, `PostServiceTest`, `CommunityAccessServiceTest`, `PostAttachmentUploadServiceTest`. Tổng cộng 120 test, đều đạt ở lần chạy gần nhất. Chưa có test cho puzzle, nộp bài và cuộc thi.

Cách viết một test mới:

- Test không kết nối DB. Thêm `@ExtendWith(MockitoExtension.class)` vào lớp test, khai báo repository và service phụ bằng `@Mock`. Mockito thay chúng bằng đối tượng giả, test tự quy định chúng trả về gì. Service cần test khai báo bằng `@InjectMocks`.
- `support/TestData` có sẵn hàm dựng dữ liệu mẫu: `user(id)`, `community(...)`, `membership(...)`, `firebaseUser()`. `assertErrorCode(...)` kiểm tra một thao tác có ném đúng mã lỗi, ví dụ `USER_BANNED`.
- Entity không có hàm gán `id` vì DB tự sinh. Khi test cần `id`, gán bằng `ReflectionTestUtils.setField(đối tượng, "id", giá trị)`.
- Logic phụ thuộc giờ hiện tại (như hạn cảnh cáo) nhận `Clock` qua constructor. Test truyền `Clock.fixed(...)` để kết quả không đổi theo lúc chạy. `WarnServiceTest` tạo service bằng constructor vì lý do này.
