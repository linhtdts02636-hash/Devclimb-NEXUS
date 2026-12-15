package com.devclimb.report;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.devclimb.admin.ViolationType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Báo cáo của người dùng gửi tới quản trị viên nền tảng. Đúng một trong postId, communityId, targetUserId có giá trị lúc tạo;
// sau đó khoá ngoại ON DELETE SET NULL có thể đưa nó về null, nên targetLabel giữ lại tên để vẫn đọc được báo cáo.
@Entity
@Table(name = "report")
public class Report {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "repo_id")
	private Integer id;

	@Column(name = "user_id", nullable = false)
	private Integer reporterId;

	@Enumerated(EnumType.STRING)
	@Column(name = "repo_targettype", nullable = false, length = 20)
	private ReportTargetType targetType;

	@Column(name = "post_id")
	private Integer postId;

	@Column(name = "comm_id")
	private Integer communityId;

	@Column(name = "repo_targetuserid")
	private Integer targetUserId;

	@Column(name = "repo_targetlabel", length = 255)
	private String targetLabel;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.NAMED_ENUM)
	@Column(name = "repo_type", nullable = false)
	private ViolationType type;

	@Column(name = "repo_reason", columnDefinition = "text")
	private String description;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.NAMED_ENUM)
	@Column(name = "repo_status", nullable = false)
	private ReportStatus status;

	@Column(name = "repo_date", insertable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "repo_reviewedat")
	private Instant reviewedAt;

	@Column(name = "repo_reviewerid")
	private Integer reviewerId;

	protected Report() {
	}

	public Report(Integer reporterId, ReportTargetType targetType, Integer targetId, String targetLabel,
			ViolationType type, String description) {
		this.reporterId = reporterId;
		this.targetType = targetType;
		switch (targetType) {
			case POST -> this.postId = targetId;
			case COMMUNITY -> this.communityId = targetId;
			case USER -> this.targetUserId = targetId;
		}
		this.targetLabel = targetLabel;
		this.type = type;
		this.description = description;
		this.status = ReportStatus.PENDING;
	}

	public void close(ReportStatus newStatus, Integer reviewerId, Instant reviewedAt) {
		this.status = newStatus;
		this.reviewerId = reviewerId;
		this.reviewedAt = reviewedAt;
	}

	public Integer getId() {
		return id;
	}

	public Integer getReporterId() {
		return reporterId;
	}

	public ReportTargetType getTargetType() {
		return targetType;
	}

	public Integer getPostId() {
		return postId;
	}

	public Integer getCommunityId() {
		return communityId;
	}

	public Integer getTargetUserId() {
		return targetUserId;
	}

	public String getTargetLabel() {
		return targetLabel;
	}

	public ViolationType getType() {
		return type;
	}

	public String getDescription() {
		return description;
	}

	public ReportStatus getStatus() {
		return status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getReviewedAt() {
		return reviewedAt;
	}

	public Integer getReviewerId() {
		return reviewerId;
	}
}
