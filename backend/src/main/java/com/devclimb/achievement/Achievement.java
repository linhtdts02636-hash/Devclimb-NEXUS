package com.devclimb.achievement;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "achievement")
public class Achievement {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "achi_id")
	private Integer id;

	@Column(name = "cont_id", nullable = false)
	private Integer contestId;

	@Column(name = "achi_name", nullable = false)
	private String name;

	@Column(name = "achi_content", nullable = false, columnDefinition = "TEXT")
	private String content;

	@Column(name = "achi_image")
	private String image;

	protected Achievement() {
	}

	public Achievement(Integer contestId, String name, String content, String image) {
		this.contestId = contestId;
		this.name = name;
		this.content = content;
		this.image = image;
	}

	public Integer getId() {
		return id;
	}

	public Integer getContestId() {
		return contestId;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}

	public String getImage() {
		return image;
	}

	public void setImage(String image) {
		this.image = image;
	}
}
