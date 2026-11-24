package com.devclimb.attachment;

import java.time.Instant;

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Dòng attachment bị xoá theo bài viết nhờ ON DELETE CASCADE ở khoá ngoại post_id.
@Entity
@Table(name = "attachment")
public class Attachment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "atta_id")
	private Integer id;

	@Column(name = "post_id", nullable = false)
	private Integer postId;

	@Column(name = "atta_url", nullable = false, columnDefinition = "text")
	private String url;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.NAMED_ENUM)
	@Column(name = "atta_type", nullable = false)
	private AttachmentType type;

	@Column(name = "atta_name", length = 255)
	private String name;

	@Column(name = "atta_size")
	private Long size;

	@Column(name = "atta_contenttype", length = 100)
	private String contentType;

	@Generated(event = EventType.INSERT)
	@Column(name = "atta_createdat", insertable = false, updatable = false)
	private Instant createdAt;

	protected Attachment() {
	}

	public Attachment(Integer postId, String url, AttachmentType type, String name, Long size, String contentType) {
		this.postId = postId;
		this.url = url;
		this.type = type;
		this.name = name;
		this.size = size;
		this.contentType = contentType;
	}

	public Integer getId() {
		return id;
	}

	public Integer getPostId() {
		return postId;
	}

	public String getUrl() {
		return url;
	}

	public AttachmentType getType() {
		return type;
	}

	public String getName() {
		return name;
	}

	public Long getSize() {
		return size;
	}

	public String getContentType() {
		return contentType;
	}
}
