package com.devclimb.posttag;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Thực thể ánh xạ bảng tag dành riêng cho thẻ của bài viết (post).
@Entity
@Table(name = "tag")
public class PostTag {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "tag_id")
	private Integer id;

	@Column(name = "tag_name", nullable = false, unique = true, length = 50)
	private String name;

	protected PostTag() {
	}

	public PostTag(String name) {
		this.name = name;
	}

	public Integer getId() {
		return id;
	}

	public String getName() {
		return name;
	}
}
