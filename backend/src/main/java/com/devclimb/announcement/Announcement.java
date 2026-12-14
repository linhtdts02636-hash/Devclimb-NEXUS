package com.devclimb.announcement;

import java.time.Instant;

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

import com.devclimb.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

// Bảng announcement đã có sẵn trong DB; entity chỉ ánh xạ đúng tên cột thực tế.
@Entity
@Table(name = "announcement")
public class Announcement {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "anno_id")
	private Integer id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User author;

	@Column(name = "anno_title", nullable = false, length = 255)
	private String title;

	@Column(name = "anno_content", nullable = false, columnDefinition = "text")
	private String content;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.NAMED_ENUM)
	@Column(name = "anno_type", nullable = false)
	private AnnouncementType type;

	@Column(name = "anno_ispinned", nullable = false)
	private boolean pinned;

	// Cột có sẵn trong DB: false nghĩa là bản nháp, chỉ admin nhìn thấy.
	@Column(name = "anno_ispublished", nullable = false)
	private boolean published = true;

	@Generated(event = EventType.INSERT)
	@Column(name = "anno_createdat", insertable = false, updatable = false, nullable = false)
	private Instant createdAt;

	@Column(name = "anno_updatedat")
	private Instant updatedAt;

	protected Announcement() {
	}

	public Announcement(User author, String title, String content, AnnouncementType type) {
		this(author, title, content, type, true);
	}

	public Announcement(User author, String title, String content, AnnouncementType type, boolean published) {
		this.author = author;
		this.title = title;
		this.content = content;
		this.type = type;
		this.pinned = false;
		this.published = published;
	}

	public void update(String title, String content, AnnouncementType type, boolean published, Instant updatedAt) {
		this.title = title;
		this.content = content;
		this.type = type;
		this.published = published;
		this.updatedAt = updatedAt;
	}

	public void pin() {
		this.pinned = true;
	}

	public void unpin() {
		this.pinned = false;
	}

	// Mốc hiệu lực của ribbon: lần sửa gần nhất, nếu chưa sửa thì lấy lúc tạo.
	public Instant effectiveAt() {
		return updatedAt != null ? updatedAt : createdAt;
	}

	public Integer getId() {
		return id;
	}

	public User getAuthor() {
		return author;
	}

	public String getTitle() {
		return title;
	}

	public String getContent() {
		return content;
	}

	public AnnouncementType getType() {
		return type;
	}

	public boolean isPinned() {
		return pinned;
	}

	public boolean isPublished() {
		return published;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
