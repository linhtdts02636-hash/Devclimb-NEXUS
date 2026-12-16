package com.devclimb.common.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {

	MISSING_TOKEN(HttpStatus.UNAUTHORIZED, "Sign in to continue."),
	INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "Your session is no longer valid. Sign in again."),
	EMAIL_NOT_VERIFIED(HttpStatus.FORBIDDEN, "Verify your email address to continue. Check your inbox."),
	EMAIL_UNAVAILABLE(HttpStatus.BAD_REQUEST, "The sign-in provider did not share an email address. Make your email public there, or sign up with email."),
	EMAIL_TOO_LONG(HttpStatus.BAD_REQUEST, "Email addresses can be at most 50 characters long."),
	ACCOUNT_DISABLED(HttpStatus.FORBIDDEN, "This account has been disabled."),
	ACCOUNT_CONFLICT(HttpStatus.CONFLICT, "An account with these details already exists."),
	USER_NOT_FOUND(HttpStatus.NOT_FOUND, "No account found for this session. Sign in again."),
	PROFILE_NOT_FOUND(HttpStatus.NOT_FOUND, "This user does not exist."),
	CANNOT_FOLLOW_SELF(HttpStatus.BAD_REQUEST, "You cannot follow yourself."),
	PUZZLE_NOT_FOUND(HttpStatus.NOT_FOUND, "This puzzle does not exist."),
	PUZZLE_DISCUSSION_LOCKED(HttpStatus.FORBIDDEN, "Pass every test to join the discussion."),
	PUZZLE_LANGUAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "This puzzle does not support the selected language."),
	PUZZLE_LANGUAGE_INVALID(HttpStatus.BAD_REQUEST, "Select a supported language for this puzzle."),
	TESTCASES_NOT_FOUND(HttpStatus.NOT_FOUND, "This puzzle has no test cases yet."),
	LANGUAGE_NOT_SUPPORTED(HttpStatus.BAD_REQUEST, "This language is not supported for submissions yet."),
	INVALID_FUNCTION_HEADER(HttpStatus.BAD_REQUEST, "The puzzle function header is invalid."),
	FUNCTION_HEADER_COMPILE_ERROR(HttpStatus.BAD_REQUEST, "A function header does not compile. Check its syntax."),
	INVALID_SOURCE_CODE(HttpStatus.BAD_REQUEST, "The submitted source code is not valid for this language."),
	JUDGE0_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "The code runner is unavailable. Try again in a moment."),
	JUDGE0_TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, "The code runner took too long. Try again in a moment."),
	INVALID_REQUEST(HttpStatus.BAD_REQUEST, "The request could not be understood. Check the details and try again."),
	TOO_MANY_IDS(HttpStatus.BAD_REQUEST, "Too many communities were requested at once."),
	COMMUNITY_NOT_FOUND(HttpStatus.NOT_FOUND, "This community does not exist."),
	COMMUNITY_NAME_TAKEN(HttpStatus.CONFLICT, "A community with this name already exists."),
	COMMUNITY_NAME_RESERVED(HttpStatus.BAD_REQUEST, "This name is reserved. Choose another name."),
	COMMUNITY_NAME_INVALID(HttpStatus.BAD_REQUEST, "Use 3 to 50 lowercase letters, digits or hyphens. Do not start or end with a hyphen."),
	COMMUNITY_SHOUTOUT_TOO_LONG(HttpStatus.BAD_REQUEST, "The description can be at most 300 characters long."),
	COMMUNITY_FORBIDDEN(HttpStatus.FORBIDDEN, "Only the owner of this community can do that."),
	ALREADY_MEMBER(HttpStatus.CONFLICT, "You are already a member of this community."),
	NOT_A_MEMBER(HttpStatus.NOT_FOUND, "You are not a member of this community."),
	USER_BANNED(HttpStatus.FORBIDDEN, "You are banned from this community."),
	MAX_WARNS_INVALID(HttpStatus.BAD_REQUEST, "The warning limit must be between 1 and 20."),
	WARN_POST_INVALID(HttpStatus.BAD_REQUEST, "That post does not exist, or it was not written by this member in this community."),
	WARN_NOT_FOUND(HttpStatus.NOT_FOUND, "That warning does not exist or has already expired."),
	WARN_CONTENT_EMPTY(HttpStatus.BAD_REQUEST, "Write the reason for the warning."),
	WARN_CONTENT_TOO_LONG(HttpStatus.BAD_REQUEST, "Warning reasons can be at most 1000 characters long."),
	WARN_DURATION_INVALID(HttpStatus.BAD_REQUEST, "A warning lasts between 1 and 365 days."),
	ADMIN_REQUIRED(HttpStatus.FORBIDDEN, "Only platform administrators can do that."),
	CANNOT_MODERATE_SELF(HttpStatus.FORBIDDEN, "You cannot moderate your own account."),
	CANNOT_MODERATE_ADMIN(HttpStatus.FORBIDDEN, "Platform administrators cannot be moderated."),
	TARGET_ALREADY_BANNED(HttpStatus.CONFLICT, "This target is already banned."),
	TARGET_NOT_BANNED(HttpStatus.CONFLICT, "This target is not banned."),
	COMMUNITY_BANNED(HttpStatus.FORBIDDEN, "This community has been frozen by the platform administrators."),
	MEMBER_NOT_BANNED(HttpStatus.CONFLICT, "This person is not banned."),
	ATTACHMENT_LIMIT_REACHED(HttpStatus.BAD_REQUEST, "A post can have at most 10 attachments."),
	ATTACHMENT_INVALID(HttpStatus.BAD_REQUEST, "One of the attachments is not valid. Upload it again."),
	POST_NOT_FOUND(HttpStatus.NOT_FOUND, "This post does not exist."),
	POST_FORBIDDEN(HttpStatus.FORBIDDEN, "Only the author can change this post."),
	POST_CONTENT_EMPTY(HttpStatus.BAD_REQUEST, "The post content cannot be empty."),
	POST_CONTENT_TOO_LONG(HttpStatus.BAD_REQUEST, "Post content can be at most 2000 characters long."),
	COMMENT_CONTENT_TOO_LONG(HttpStatus.BAD_REQUEST, "A comment can be at most 5000 characters long."),
	POST_TITLE_TOO_LONG(HttpStatus.BAD_REQUEST, "Post titles can be at most 255 characters long."),
	PERMISSION_DENIED(HttpStatus.FORBIDDEN, "You do not have permission to do that in this community."),
	PERMISSION_UNKNOWN(HttpStatus.BAD_REQUEST, "One of the selected permissions does not exist."),
	// Lỗi riêng của dashboard thống kê admin.
	ADMIN_ACCESS_DENIED(HttpStatus.FORBIDDEN, "Only a platform admin can view platform statistics."),
	// Lỗi riêng của announcement; giữ ADMIN_ACCESS_DENIED nguyên vẹn cho dashboard thống kê.
	PLATFORM_ADMIN_REQUIRED(HttpStatus.FORBIDDEN, "Only a platform admin can manage announcements."),
	ANNOUNCEMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "This announcement does not exist."),
	ANNOUNCEMENT_TITLE_INVALID(HttpStatus.BAD_REQUEST, "Announcement titles must be 1 to 255 characters long."),
	ANNOUNCEMENT_CONTENT_INVALID(HttpStatus.BAD_REQUEST, "Write the announcement content."),
	ANNOUNCEMENT_CONTENT_TOO_LONG(HttpStatus.BAD_REQUEST, "Announcement content can be at most 10000 characters long."),
	ANNOUNCEMENT_TYPE_INVALID(HttpStatus.BAD_REQUEST, "Select a valid announcement type."),
	ANNOUNCEMENT_PIN_LIMIT_REACHED(HttpStatus.CONFLICT, "Up to 5 announcements can be pinned. Unpin one first."),
	INCOMPLETE_DATE_RANGE(HttpStatus.BAD_REQUEST, "Provide both from and to dates, or omit both."),
	INVALID_DATE_FORMAT(HttpStatus.BAD_REQUEST, "Dates must use the yyyy-MM-dd format."),
	DATE_RANGE_REVERSED(HttpStatus.BAD_REQUEST, "The from date must be on or before the to date."),
	DATE_IN_FUTURE(HttpStatus.BAD_REQUEST, "The to date cannot be in the future."),
	ROLE_NOT_FOUND(HttpStatus.NOT_FOUND, "This role does not exist in this community."),
	ROLE_NAME_INVALID(HttpStatus.BAD_REQUEST, "Role names must be 1 to 50 characters and cannot be Owner or Member."),
	ROLE_NAME_TAKEN(HttpStatus.CONFLICT, "This community already has a role with this name."),
	ROLE_COLOR_INVALID(HttpStatus.BAD_REQUEST, "Use a hex color like #4AD08A."),
	ROLE_PROTECTED(HttpStatus.FORBIDDEN, "The Owner and Member roles cannot be deleted or assigned this way."),
	ROLE_PERMISSION_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "The Member role cannot have moderation permissions, because every member would get them."),
	MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "This person is not a member of this community."),
	MEMBER_PROTECTED(HttpStatus.FORBIDDEN, "The owner and yourself cannot be changed or removed here."),
	CONTEST_NOT_FOUND(HttpStatus.NOT_FOUND, "This contest does not exist."),
	CONTEST_ENDED(HttpStatus.BAD_REQUEST, "This contest has already ended."),
	CONTEST_SCHEDULE_INVALID(HttpStatus.BAD_REQUEST, "End time must be after start time."),
	CONTEST_COMMUNITY_MISMATCH(HttpStatus.BAD_REQUEST, "Contest does not belong to this community."),
	OWNER_CANNOT_LEAVE(HttpStatus.CONFLICT, "The owner cannot leave. Delete the community instead."),
	DELETE_CONFIRMATION_MISMATCH(HttpStatus.BAD_REQUEST, "Type the community name exactly to confirm."),
	IMAGE_URL_INVALID(HttpStatus.BAD_REQUEST, "This image was not uploaded through DevClimb. Upload it again."),
	UPLOAD_REJECTED(HttpStatus.BAD_REQUEST, "Use a JPEG, PNG or WebP image within the size limit."),
	ATTACHMENT_REJECTED(HttpStatus.BAD_REQUEST, "This file type or size is not allowed. Images up to 5 MB, other files up to 20 MB."),
	NOTIFICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "This notification does not exist."),
	MENTION_NOT_ALLOWED(HttpStatus.FORBIDDEN, "You do not have permission to mention everyone or a role in this community."),
	MENTION_TARGET_INVALID(HttpStatus.BAD_REQUEST, "You can only mention people who are members of this community."),
	MENTION_NOT_SUPPORTED(HttpStatus.BAD_REQUEST, "Mentions are not available here."),
	APPEAL_INVALID(HttpStatus.BAD_REQUEST, "Write why you are appealing."),
	APPEAL_CONTENT_TOO_LONG(HttpStatus.BAD_REQUEST, "An appeal can be at most 1000 characters."),
	APPEAL_WARN_NOT_FOUND(HttpStatus.NOT_FOUND, "This warning does not exist."),
	APPEAL_WARN_NOT_APPEALABLE(HttpStatus.CONFLICT, "This warning is no longer active, so it cannot be appealed."),
	APPEAL_ONLY_LATEST(HttpStatus.CONFLICT, "While banned you can only appeal the latest warning."),
	APPEAL_ALREADY_EXISTS(HttpStatus.CONFLICT, "You have already appealed this warning."),
	APPEAL_NOT_FOUND(HttpStatus.NOT_FOUND, "This appeal does not exist."),
	APPEAL_ALREADY_CLOSED(HttpStatus.CONFLICT, "This appeal has already been decided."),
	APPEAL_STATUS_INVALID(HttpStatus.BAD_REQUEST, "Choose approved or rejected."),
	REPORT_INVALID(HttpStatus.BAD_REQUEST, "Choose what you are reporting and a reason."),
	REPORT_DESCRIPTION_TOO_LONG(HttpStatus.BAD_REQUEST, "The description can be at most 500 characters long."),
	CANNOT_REPORT_SELF(HttpStatus.FORBIDDEN, "You cannot report yourself or your own post."),
	REPORT_ALREADY_EXISTS(HttpStatus.CONFLICT, "You already reported this and it is still waiting for review."),
	REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "This report does not exist."),
	REPORT_ALREADY_CLOSED(HttpStatus.CONFLICT, "This report has already been closed."),
	REPORT_STATUS_INVALID(HttpStatus.BAD_REQUEST, "A report can only be marked as resolved or dismissed."),
	EMAIL_IN_USE(HttpStatus.CONFLICT, "This email address is already used by another account."),
	CANNOT_DEACTIVATE_COMMUNITY_OWNER(HttpStatus.CONFLICT,
			"Transfer or delete the communities you own before deactivating your account."),
	MAINTENANCE_MODE(HttpStatus.SERVICE_UNAVAILABLE, "The system is under maintenance. Please try again later."),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong on our side. Try again in a moment.");

	private final HttpStatus httpStatus;
	private final String message;

	ErrorCode(HttpStatus httpStatus, String message) {
		this.httpStatus = httpStatus;
		this.message = message;
	}

	public HttpStatus getHttpStatus() {
		return httpStatus;
	}

	public String getMessage() {
		return message;
	}
}
