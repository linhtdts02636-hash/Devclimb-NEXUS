package com.devclimb.admin;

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

// Cảnh cáo của quản trị viên nền tảng, dùng lại bảng warn cũ (không còn bảng nào khác dùng nó).
// communityId null: cảnh cáo một người dùng. communityId có giá trị: cảnh cáo cả cộng đồng, warneeId là chủ cộng đồng.
@Entity
@Table(name = "warn")
public class SystemWarn {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "warn_id")
	private Integer id;

	@Column(name = "comm_id")
	private Integer communityId;

	@Column(name = "warn_warnerid", nullable = false)
	private Integer warnerId;

	@Column(name = "warn_warneeid", nullable = false)
	private Integer warneeId;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.NAMED_ENUM)
	@Column(name = "warn_type", nullable = false)
	private ViolationType type;

	@Column(name = "warn_reason", nullable = false, columnDefinition = "text")
	private String reason;

	@Column(name = "warn_isactive", nullable = false)
	private boolean active;

	@Column(name = "warn_startdate", nullable = false)
	private Instant startDate;

	@Column(name = "warn_enddate", nullable = false)
	private Instant endDate;

	protected SystemWarn() {
	}

	public SystemWarn(Integer communityId, Integer warnerId, Integer warneeId, ViolationType type, String reason,
			Instant startDate, Instant endDate) {
		this.communityId = communityId;
		this.warnerId = warnerId;
		this.warneeId = warneeId;
		this.type = type;
		this.reason = reason;
		this.active = true;
		this.startDate = startDate;
		this.endDate = endDate;
	}

	// Duyệt kháng cáo thì cảnh cáo không còn được tính.
	public void deactivate() {
		this.active = false;
	}

	public Integer getId() {
		return id;
	}

	public Integer getCommunityId() {
		return communityId;
	}

	public Integer getWarnerId() {
		return warnerId;
	}

	public Integer getWarneeId() {
		return warneeId;
	}

	public ViolationType getType() {
		return type;
	}

	public String getReason() {
		return reason;
	}

	public boolean isActive() {
		return active;
	}

	public Instant getStartDate() {
		return startDate;
	}

	public Instant getEndDate() {
		return endDate;
	}
}
