package com.devclimb.report;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.devclimb.admin.ViolationType;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.post.Post;
import com.devclimb.post.PostRepository;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

	private static final int REPORTER_ID = 1;
	private static final int AUTHOR_ID = 2;
	private static final int COMMENT_ID = 50;

	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private ReportRepository reportRepository;
	@Mock
	private PostRepository postRepository;
	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private UserRepository userRepository;
	@Mock
	private UserCommunityRepository userCommunityRepository;

	private ReportService reportService;
	private User reporter;

	@BeforeEach
	void setUp() {
		reportService = new ReportService(authenticationService, reportRepository, postRepository,
				communityRepository, userRepository, userCommunityRepository);
		reporter = user(REPORTER_ID);
		when(authenticationService.findCurrentUser(any())).thenReturn(reporter);
	}

	// Comment cũng là một Post có parent, nên báo cáo comment đi qua nhánh POST.
	private Post commentBy(User author, String content) {
		Post comment = mock(Post.class);
		when(comment.getAuthor()).thenReturn(author);
		Community communityOfComment = community(10, "algorithms", true, 3);
		when(comment.getCommunity()).thenReturn(communityOfComment);
		lenient().when(comment.getTitle()).thenReturn(null);
		lenient().when(comment.getContent()).thenReturn(content);
		return comment;
	}

	private CreateReportRequest commentReport() {
		return new CreateReportRequest(ReportTargetType.POST, COMMENT_ID, ViolationType.SPAM, "  buy now  ");
	}

	@Test
	void create_commentOfAnotherUser_savesPendingPostReport() {
		Post comment = commentBy(user(AUTHOR_ID), "Spam   comment\nbody");
		when(postRepository.findById(COMMENT_ID)).thenReturn(Optional.of(comment));
		when(reportRepository.existsPending(REPORTER_ID, ReportTargetType.POST, COMMENT_ID, ReportStatus.PENDING))
				.thenReturn(false);

		reportService.create(firebaseUser(), commentReport());

		ArgumentCaptor<Report> saved = ArgumentCaptor.forClass(Report.class);
		verify(reportRepository).saveAndFlush(saved.capture());
		assertThat(saved.getValue().getTargetType()).isEqualTo(ReportTargetType.POST);
		assertThat(saved.getValue().getStatus()).isEqualTo(ReportStatus.PENDING);
	}

	@Test
	void create_ownComment_isRejected() {
		Post comment = commentBy(reporter, "mine");
		when(postRepository.findById(COMMENT_ID)).thenReturn(Optional.of(comment));

		assertErrorCode(() -> reportService.create(firebaseUser(), commentReport()), ErrorCode.CANNOT_REPORT_SELF);

		verify(reportRepository, never()).saveAndFlush(any());
	}

	@Test
	void create_missingComment_isNotFound() {
		when(postRepository.findById(COMMENT_ID)).thenReturn(Optional.empty());

		assertErrorCode(() -> reportService.create(firebaseUser(), commentReport()), ErrorCode.POST_NOT_FOUND);
	}

	@Test
	void create_duplicatePendingReport_isRejected() {
		Post comment = commentBy(user(AUTHOR_ID), "x");
		when(postRepository.findById(COMMENT_ID)).thenReturn(Optional.of(comment));
		when(reportRepository.existsPending(REPORTER_ID, ReportTargetType.POST, COMMENT_ID, ReportStatus.PENDING))
				.thenReturn(true);

		assertErrorCode(() -> reportService.create(firebaseUser(), commentReport()),
				ErrorCode.REPORT_ALREADY_EXISTS);

		verify(reportRepository, never()).saveAndFlush(any());
	}

	@Test
	void create_concurrentDuplicate_mapsUniqueIndexViolationToAlreadyExists() {
		Post comment = commentBy(user(AUTHOR_ID), "x");
		when(postRepository.findById(COMMENT_ID)).thenReturn(Optional.of(comment));
		when(reportRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_report_pending"));

		assertErrorCode(() -> reportService.create(firebaseUser(), commentReport()),
				ErrorCode.REPORT_ALREADY_EXISTS);
	}

	@Test
	void create_descriptionOver500Characters_isRejected() {
		CreateReportRequest request = new CreateReportRequest(ReportTargetType.POST, COMMENT_ID, ViolationType.SPAM,
				"a".repeat(ReportService.MAXIMUM_DESCRIPTION_LENGTH + 1));

		assertErrorCode(() -> reportService.create(firebaseUser(), request), ErrorCode.REPORT_DESCRIPTION_TOO_LONG);
	}

	@Test
	void create_missingFields_isInvalid() {
		assertErrorCode(() -> reportService.create(firebaseUser(),
				new CreateReportRequest(null, COMMENT_ID, ViolationType.SPAM, null)), ErrorCode.REPORT_INVALID);
	}
}
