package com.devclimb.report;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.post.Post;
import com.devclimb.post.PostRepository;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

// Người dùng báo cáo bài viết (kể cả comment), cộng đồng hoặc người dùng khác cho quản trị viên nền tảng.
@Service
public class ReportService {

	static final int MAXIMUM_DESCRIPTION_LENGTH = 500;
	private static final int MAXIMUM_LABEL_LENGTH = 255;

	private final AuthenticationService authenticationService;
	private final ReportRepository reportRepository;
	private final PostRepository postRepository;
	private final CommunityRepository communityRepository;
	private final UserRepository userRepository;
	private final UserCommunityRepository userCommunityRepository;

	public ReportService(AuthenticationService authenticationService, ReportRepository reportRepository,
			PostRepository postRepository, CommunityRepository communityRepository, UserRepository userRepository,
			UserCommunityRepository userCommunityRepository) {
		this.authenticationService = authenticationService;
		this.reportRepository = reportRepository;
		this.postRepository = postRepository;
		this.communityRepository = communityRepository;
		this.userRepository = userRepository;
		this.userCommunityRepository = userCommunityRepository;
	}

	@Transactional
	public void create(AuthenticatedFirebaseUser firebaseUser, CreateReportRequest request) {
		User reporter = authenticationService.findCurrentUser(firebaseUser);
		if (request == null || request.targetType() == null || request.targetId() == null || request.type() == null) {
			throw new ApiException(ErrorCode.REPORT_INVALID);
		}
		String description = normalizeDescription(request.description());
		String label = resolveTargetLabel(reporter, request.targetType(), request.targetId());

		if (reportRepository.existsPending(reporter.getId(), request.targetType(), request.targetId(),
				ReportStatus.PENDING)) {
			throw new ApiException(ErrorCode.REPORT_ALREADY_EXISTS);
		}
		try {
			reportRepository.saveAndFlush(new Report(reporter.getId(), request.targetType(), request.targetId(), label,
					request.type(), description));
		} catch (DataIntegrityViolationException exception) {
			// Hai yêu cầu gửi cùng lúc: chỉ mục duy nhất uq_report_pending chặn bản thứ hai.
			throw new ApiException(ErrorCode.REPORT_ALREADY_EXISTS);
		}
	}

	private String normalizeDescription(String description) {
		if (description == null || description.isBlank()) {
			return null;
		}
		String trimmed = description.strip();
		if (trimmed.length() > MAXIMUM_DESCRIPTION_LENGTH) {
			throw new ApiException(ErrorCode.REPORT_DESCRIPTION_TOO_LONG);
		}
		return trimmed;
	}

	// Kiểm tra đối tượng tồn tại, người báo cáo xem được nó, và không phải của chính mình; trả về nhãn để lưu lại.
	private String resolveTargetLabel(User reporter, ReportTargetType targetType, Integer targetId) {
		return switch (targetType) {
			case POST -> {
				Post post = postRepository.findById(targetId)
						.orElseThrow(() -> new ApiException(ErrorCode.POST_NOT_FOUND));
				requireVisible(reporter, post.getCommunity(), ErrorCode.POST_NOT_FOUND);
				if (post.getAuthor().getId().equals(reporter.getId())) {
					throw new ApiException(ErrorCode.CANNOT_REPORT_SELF);
				}
				String title = post.getTitle();
				yield truncate(title == null || title.isBlank() ? post.getContent() : title);
			}
			case COMMUNITY -> {
				Community community = communityRepository.findById(targetId)
						.orElseThrow(() -> new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));
				requireVisible(reporter, community, ErrorCode.COMMUNITY_NOT_FOUND);
				yield truncate(community.getName());
			}
			case USER -> {
				if (reporter.getId().equals(targetId)) {
					throw new ApiException(ErrorCode.CANNOT_REPORT_SELF);
				}
				User target = userRepository.findById(targetId)
						.orElseThrow(() -> new ApiException(ErrorCode.PROFILE_NOT_FOUND));
				yield truncate(target.getName());
			}
		};
	}

	// Cộng đồng riêng tư chỉ lộ cho thành viên: người ngoài nhận "không tồn tại", giống các API đọc khác.
	// Bài thảo luận puzzle không thuộc cộng đồng nào nên ai cũng báo cáo được.
	private void requireVisible(User reporter, Community community, ErrorCode notFound) {
		if (community == null || community.isPublic()) {
			return;
		}
		if (!userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(reporter.getId(),
				community.getId())) {
			throw new ApiException(notFound);
		}
	}

	private String truncate(String text) {
		String singleLine = text.strip().replaceAll("\\s+", " ");
		return singleLine.length() <= MAXIMUM_LABEL_LENGTH ? singleLine
				: singleLine.substring(0, MAXIMUM_LABEL_LENGTH - 1) + "…";
	}
}
