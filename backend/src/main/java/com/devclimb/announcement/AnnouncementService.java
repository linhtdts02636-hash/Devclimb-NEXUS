package com.devclimb.announcement;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.post.AuthorDTO;
import com.devclimb.user.User;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;

@Service
public class AnnouncementService {

	// Thông báo chỉ nằm trên ribbon 7 ngày kể từ lần tạo/sửa gần nhất.
	private static final Duration RIBBON_WINDOW = Duration.ofDays(7);
	private static final int MAXIMUM_PINNED = 5;
	private static final int MAXIMUM_TITLE_LENGTH = 255;
	private static final int SUMMARY_LENGTH = 200;
	// Giới hạn tính trên HTML thô của trình soạn thảo, khớp giới hạn 10000 của frontend.
	private static final int MAXIMUM_CONTENT_LENGTH = 10_000;
	private static final int DEFAULT_PAGE_SIZE = 20;
	private static final int MAXIMUM_PAGE_SIZE = 50;
	// Khóa tư vấn dùng chung cho mọi giao dịch ghim/bỏ ghim để tránh vượt giới hạn 5 khi nhiều admin thao tác cùng lúc.
	private static final long PIN_LOCK_KEY = 7_312_026_121_212L;
	private static final Pattern REPEATED_WHITESPACE = Pattern.compile("\\s+");
	private static final Pattern HTML_BREAK = Pattern.compile("(?i)</(p|h[1-6]|li|blockquote|pre)>|<br\\s*/?>");
	private static final Pattern HTML_TAG = Pattern.compile("<[^>]*>");
	private static final Pattern RICH_TEXT_TAG = Pattern
			.compile("(?i)</?(p|br|h[1-6]|ul|ol|li|blockquote|pre|code|strong|em|b|i|u|s|a|img|span|div)\\b[^>]*>");
	private static final Pattern HTML_IMAGE = Pattern.compile("(?i)<img\\b");

	private final AnnouncementRepository announcementRepository;
	private final AuthenticationService authenticationService;
	private final EntityManager entityManager;

	public AnnouncementService(AnnouncementRepository announcementRepository,
			AuthenticationService authenticationService, EntityManager entityManager) {
		this.announcementRepository = announcementRepository;
		this.authenticationService = authenticationService;
		this.entityManager = entityManager;
	}

	@Transactional(readOnly = true)
	public AnnouncementPageDTO list(Integer page, Integer size) {
		int requestedPage = validatePage(page);
		int requestedSize = validateSize(size);
		List<AnnouncementSummaryDTO> items = announcementRepository
				.findPage(PageRequest.of(requestedPage, requestedSize)).stream()
				.map(this::toSummary)
				.toList();
		long total = announcementRepository.countByPublishedTrue();
		long pinnedCount = announcementRepository.countByPinnedTrueAndPublishedTrue();
		return toPage(items, requestedPage, requestedSize, total, pinnedCount);
	}

	// Admin cần thấy cả bản nháp để sửa/publish, nên dùng query không lọc published.
	@Transactional(readOnly = true)
	public AnnouncementPageDTO listForAdmin(AuthenticatedFirebaseUser firebaseUser, Integer page, Integer size) {
		requirePlatformAdmin(firebaseUser);
		int requestedPage = validatePage(page);
		int requestedSize = validateSize(size);
		List<AnnouncementSummaryDTO> items = announcementRepository
				.findManagePage(PageRequest.of(requestedPage, requestedSize)).stream()
				.map(this::toSummary)
				.toList();
		long total = announcementRepository.count();
		long pinnedCount = announcementRepository.countByPinnedTrue();
		return toPage(items, requestedPage, requestedSize, total, pinnedCount);
	}

	@Transactional(readOnly = true)
	public AnnouncementDTO get(Integer announcementId) {
		Announcement announcement = findAnnouncement(announcementId);
		// Endpoint công khai không được lộ bản nháp; admin dùng getForAdmin.
		if (!announcement.isPublished()) {
			throw new ApiException(ErrorCode.ANNOUNCEMENT_NOT_FOUND);
		}
		return toDTO(announcement);
	}

	@Transactional(readOnly = true)
	public AnnouncementDTO getForAdmin(AuthenticatedFirebaseUser firebaseUser, Integer announcementId) {
		requirePlatformAdmin(firebaseUser);
		return toDTO(findAnnouncement(announcementId));
	}

	@Transactional(readOnly = true)
	public List<AnnouncementRibbonDTO> ribbon() {
		Instant cutoff = Instant.now().minus(RIBBON_WINDOW);
		return announcementRepository.findRibbon(cutoff).stream()
				.map(announcement -> new AnnouncementRibbonDTO(announcement.getId(), announcement.getTitle(),
						announcement.getType(), announcement.effectiveAt()))
				.toList();
	}

	@Transactional
	public AnnouncementDTO create(AuthenticatedFirebaseUser firebaseUser, CreateAnnouncementRequest request) {
		User author = requirePlatformAdmin(firebaseUser);
		boolean published = request.published() == null || request.published();
		Announcement announcement = new Announcement(author, validateTitle(request.title()),
				validateContent(request.content()), validateType(request.type()), published);
		return toDTO(announcementRepository.save(announcement));
	}

	@Transactional
	public AnnouncementDTO update(AuthenticatedFirebaseUser firebaseUser, Integer announcementId,
			UpdateAnnouncementRequest request) {
		requirePlatformAdmin(firebaseUser);
		Announcement announcement = findAnnouncement(announcementId);
		String title = validateTitle(request.title());
		String content = validateContent(request.content());
		AnnouncementType type = validateType(request.type());
		boolean published = request.published() == null ? announcement.isPublished() : request.published();

		// Không đánh dấu "đã sửa" nếu nội dung và trạng thái publish đều không đổi.
		// Publish một bản nháp cũ được tính là thay đổi để mốc ribbon 7 ngày được làm mới.
		if (!Objects.equals(announcement.getTitle(), title)
				|| !Objects.equals(announcement.getContent(), content)
				|| announcement.getType() != type
				|| announcement.isPublished() != published) {
			announcement.update(title, content, type, published, Instant.now());
			announcementRepository.save(announcement);
		}
		return toDTO(announcement);
	}

	@Transactional
	public AnnouncementDTO pin(AuthenticatedFirebaseUser firebaseUser, Integer announcementId) {
		requirePlatformAdmin(firebaseUser);
		// Khóa trước khi đếm để hai admin bấm ghim cùng lúc không cùng thấy còn chỗ.
		lockPinChanges();
		Announcement announcement = findAnnouncement(announcementId);
		if (!announcement.isPinned()) {
			if (announcementRepository.countByPinnedTrue() >= MAXIMUM_PINNED) {
				throw new ApiException(ErrorCode.ANNOUNCEMENT_PIN_LIMIT_REACHED);
			}
			announcement.pin();
			announcementRepository.save(announcement);
		}
		return toDTO(announcement);
	}

	@Transactional
	public AnnouncementDTO unpin(AuthenticatedFirebaseUser firebaseUser, Integer announcementId) {
		requirePlatformAdmin(firebaseUser);
		// Bỏ ghim cũng khóa để không chen giữa lúc admin khác đang kiểm tra giới hạn.
		lockPinChanges();
		Announcement announcement = findAnnouncement(announcementId);
		if (announcement.isPinned()) {
			announcement.unpin();
			announcementRepository.save(announcement);
		}
		return toDTO(announcement);
	}

	@Transactional
	public AnnouncementDeleteResult delete(AuthenticatedFirebaseUser firebaseUser, Integer announcementId) {
		requirePlatformAdmin(firebaseUser);
		Announcement announcement = findAnnouncement(announcementId);
		// Tìm tb cũ hơn liền kề trước khi xóa để frontend biết tb nào thay thế trong luồng mới nhất -> cũ nhất.
		Integer nextAnnouncementId = announcementRepository
				.findOlder(announcement.getCreatedAt(), announcement.getId(), PageRequest.of(0, 1)).stream()
				.findFirst()
				.map(Announcement::getId)
				.orElse(null);
		announcementRepository.delete(announcement);
		return new AnnouncementDeleteResult(nextAnnouncementId);
	}

	private int validatePage(Integer page) {
		int requestedPage = page == null ? 0 : page;
		if (requestedPage < 0) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}
		return requestedPage;
	}

	private int validateSize(Integer size) {
		int requestedSize = size == null ? DEFAULT_PAGE_SIZE : size;
		if (requestedSize < 1 || requestedSize > MAXIMUM_PAGE_SIZE) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}
		return requestedSize;
	}

	private AnnouncementPageDTO toPage(List<AnnouncementSummaryDTO> items, int page, int size, long total,
			long pinnedCount) {
		boolean hasMore = (long) (page + 1) * size < total;
		return new AnnouncementPageDTO(items, page, size, total, hasMore, pinnedCount);
	}

	private User requirePlatformAdmin(AuthenticatedFirebaseUser firebaseUser) {
		if (firebaseUser == null) {
			throw new ApiException(ErrorCode.MISSING_TOKEN);
		}
		User user = authenticationService.findCurrentUser(firebaseUser);
		if (!user.isAdmin()) {
			throw new ApiException(ErrorCode.PLATFORM_ADMIN_REQUIRED);
		}
		return user;
	}

	private void lockPinChanges() {
		Query lockQuery = entityManager.createNativeQuery("select pg_advisory_xact_lock(:lockKey)");
		lockQuery.setParameter("lockKey", PIN_LOCK_KEY);
		lockQuery.getSingleResult();
	}

	private Announcement findAnnouncement(Integer announcementId) {
		return announcementRepository.findById(announcementId)
				.orElseThrow(() -> new ApiException(ErrorCode.ANNOUNCEMENT_NOT_FOUND));
	}

	private String validateTitle(String rawTitle) {
		if (rawTitle == null) {
			throw new ApiException(ErrorCode.ANNOUNCEMENT_TITLE_INVALID);
		}
		String title = rawTitle.strip();
		if (title.isEmpty() || title.codePointCount(0, title.length()) > MAXIMUM_TITLE_LENGTH) {
			throw new ApiException(ErrorCode.ANNOUNCEMENT_TITLE_INVALID);
		}
		return title;
	}

	private String validateContent(String rawContent) {
		if (rawContent == null) {
			throw new ApiException(ErrorCode.ANNOUNCEMENT_CONTENT_INVALID);
		}
		String content = rawContent.strip();
		// Editor rỗng vẫn gửi "<p></p>", nên phải bóc thẻ mới biết có chữ (hoặc ảnh) hay không.
		if (content.isEmpty() || (toPlainText(content).isEmpty() && !HTML_IMAGE.matcher(content).find())) {
			throw new ApiException(ErrorCode.ANNOUNCEMENT_CONTENT_INVALID);
		}
		if (content.codePointCount(0, content.length()) > MAXIMUM_CONTENT_LENGTH) {
			throw new ApiException(ErrorCode.ANNOUNCEMENT_CONTENT_TOO_LONG);
		}
		return content;
	}

	private AnnouncementType validateType(AnnouncementType type) {
		if (type == null) {
			throw new ApiException(ErrorCode.ANNOUNCEMENT_TYPE_INVALID);
		}
		return type;
	}

	private AnnouncementSummaryDTO toSummary(Announcement announcement) {
		return new AnnouncementSummaryDTO(announcement.getId(), announcement.getTitle(),
				summarize(announcement.getContent()), announcement.getType(), AuthorDTO.of(announcement.getAuthor()),
				announcement.getCreatedAt(), announcement.getUpdatedAt(), announcement.isPinned(),
				announcement.isPublished());
	}

	private AnnouncementDTO toDTO(Announcement announcement) {
		return new AnnouncementDTO(announcement.getId(), announcement.getTitle(), announcement.getContent(),
				announcement.getType(), AuthorDTO.of(announcement.getAuthor()), announcement.getCreatedAt(),
				announcement.getUpdatedAt(), announcement.isPinned(), announcement.isPublished());
	}

	// Nội dung có thể là HTML từ trình soạn thảo: ngắt đoạn thành dấu cách, bỏ thẻ và giải mã vài thực thể cơ bản.
	private String toPlainText(String content) {
		// Thông báo cũ là văn bản thuần: chữ như "a <b and c> d" không phải thẻ nên không được cắt bỏ.
		if (!RICH_TEXT_TAG.matcher(content).find()) {
			return REPEATED_WHITESPACE.matcher(content).replaceAll(" ").strip();
		}
		String withBreaks = HTML_BREAK.matcher(content).replaceAll(" ");
		String withoutTags = HTML_TAG.matcher(withBreaks).replaceAll("");
		String decoded = withoutTags.replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
				.replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&");
		return REPEATED_WHITESPACE.matcher(decoded).replaceAll(" ").strip();
	}

	// Gộp mọi khoảng trắng/xuống dòng thành một dấu cách và cắt an toàn theo code point.
	private String summarize(String content) {
		String flattened = toPlainText(content);
		if (flattened.codePointCount(0, flattened.length()) <= SUMMARY_LENGTH) {
			return flattened;
		}
		int endIndex = flattened.offsetByCodePoints(0, SUMMARY_LENGTH);
		return flattened.substring(0, endIndex).stripTrailing() + "…";
	}
}
