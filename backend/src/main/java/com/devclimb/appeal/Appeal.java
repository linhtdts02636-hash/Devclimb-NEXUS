package com.devclimb.appeal;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Kháng cáo của người nhận cảnh cáo (hoặc chủ cộng đồng nhận cảnh cáo cho cộng đồng). Mỗi cảnh cáo chỉ kháng cáo một lần.
@Entity
@Table(name = "appeal")
public class Appeal {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "appe_id")
	private Integer id;

	@Column(name = "warn_id", nullable = false)
	private Integer warnId;

	@Column(name = "user_id", nullable = false)
	private Integer userId;

	@Column(name = "appe_content", nullable = false, columnDefinition = "text")
	private String content;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.NAMED_ENUM)
	@Column(name = "appe_status", nullable = false)
	private AppealStatus status;

	@Column(name = "appe_date", insertable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "appe_reviewedat")
	private Instant reviewedAt;

	@Column(name = "appe_reviewerid")
	private Integer reviewerId;

	protected Appeal() {
	}

	public Appeal(Integer warnId, Integer userId, String content) {
		this.warnId = warnId;
		this.userId = userId;
		this.content = content;
		this.status = AppealStatus.PENDING;
	}

	public void close(AppealStatus newStatus, Integer reviewerId, Instant reviewedAt) {
		this.status = newStatus;
		this.reviewerId = reviewerId;
		this.reviewedAt = reviewedAt;
	}

	public Integer getId() {
		return id;
	}

	public Integer getWarnId() {
		return warnId;
	}

	public Integer getUserId() {
		return userId;
	}

	public String getContent() {
		return content;
	}

	public AppealStatus getStatus() {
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
