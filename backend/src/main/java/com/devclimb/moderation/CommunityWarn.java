package com.devclimb.moderation;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Cảnh cáo của riêng cộng đồng, khác bảng warn cũ. Hết hiệu lực khi endDate đã qua.
@Entity
@Table(name = "cwarn")
public class CommunityWarn {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "cwarn_id")
	private Integer id;

	// Người bị cảnh cáo.
	@Column(name = "user_id", nullable = false)
	private Integer userId;

	@Column(name = "cwarn_warnerid", nullable = false)
	private Integer warnerId;

	@Column(name = "comm_id", nullable = false)
	private Integer communityId;

	@Column(name = "cwarn_content", nullable = false, columnDefinition = "text")
	private String content;

	@Column(name = "cwarn_startdate", nullable = false)
	private Instant startDate;

	@Column(name = "cwarn_enddate", nullable = false)
	private Instant endDate;

	// Bài (hoặc bình luận, vì bình luận cũng là một dòng trong bảng post) gây ra cảnh cáo; null khi cảnh cáo không gắn với nội dung nào.
	// Cột này bị đặt null khi bài bị xoá, nên postTitle giữ lại bản chụp để người bị cảnh cáo vẫn biết đó là bài nào.
	@Column(name = "cwarn_postid")
	private Integer postId;

	@Column(name = "cwarn_posttitle", length = 255)
	private String postTitle;

	// Bài bị xoá cùng lúc cảnh cáo, nên nội dung đầy đủ được chụp lại ở đây để người bị cảnh cáo vẫn đọc được mình đã viết gì.
	@Column(name = "cwarn_postcontent", columnDefinition = "text")
	private String postContent;

	protected CommunityWarn() {
	}

	public CommunityWarn(Integer userId, Integer warnerId, Integer communityId, String content, Instant startDate,
			Instant endDate) {
		this.userId = userId;
		this.warnerId = warnerId;
		this.communityId = communityId;
		this.content = content;
		this.startDate = startDate;
		this.endDate = endDate;
	}

	public CommunityWarn(Integer userId, Integer warnerId, Integer communityId, String content, Instant startDate,
			Instant endDate, Integer postId, String postTitle) {
		this(userId, warnerId, communityId, content, startDate, endDate, postId, postTitle, null);
	}

	public CommunityWarn(Integer userId, Integer warnerId, Integer communityId, String content, Instant startDate,
			Instant endDate, Integer postId, String postTitle, String postContent) {
		this(userId, warnerId, communityId, content, startDate, endDate);
		this.postId = postId;
		this.postTitle = postTitle;
		this.postContent = postContent;
	}

	// Kết thúc cảnh cáo ngay: không còn được tính nhưng vẫn giữ lại làm lịch sử.
	public void endNow(Instant now) {
		// Ràng buộc end > start nên endDate không được lùi về trước hoặc đúng bằng startDate.
		this.endDate = now.isAfter(startDate) ? now : startDate.plusMillis(1);
	}

	public Integer getId() {
		return id;
	}

	public Integer getUserId() {
		return userId;
	}

	public Integer getWarnerId() {
		return warnerId;
	}

	public Integer getCommunityId() {
		return communityId;
	}

	public String getContent() {
		return content;
	}

	public Instant getStartDate() {
		return startDate;
	}

	public Instant getEndDate() {
		return endDate;
	}

	public Integer getPostId() {
		return postId;
	}

	public String getPostTitle() {
		return postTitle;
	}

	public String getPostContent() {
		return postContent;
	}
}
