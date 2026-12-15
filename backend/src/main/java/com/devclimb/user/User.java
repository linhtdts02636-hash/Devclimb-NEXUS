package com.devclimb.user;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "user_id")
	private Integer id;

	@Column(name = "user_email", nullable = false, unique = true, length = 50)
	private String email;

	@Column(name = "user_name", nullable = false, unique = true, length = 50)
	private String name;

	@Column(name = "user_firebaseuid", nullable = false, unique = true, length = 300)
	private String firebaseUid;

	@Column(name = "user_isadmin", nullable = false)
	private boolean admin;

	@Column(name = "user_image")
	private String imageUrl;

	@Column(name = "user_bio")
	private String bio;

	@Column(name = "user_banner")
	private String bannerUrl;

	@Column(name = "user_isactive", nullable = false)
	private boolean active;

	@Column(name = "user_createdat", insertable = false, updatable = false)
	private Instant createdAt;

	protected User() {
	}

	public User(String email, String name, String firebaseUid, String imageUrl) {
		this.email = email;
		this.name = name;
		this.firebaseUid = firebaseUid;
		this.imageUrl = imageUrl;
		this.admin = false;
		this.active = true;
	}

	public Integer getId() {
		return id;
	}

	public String getEmail() {
		return email;
	}

	public String getName() {
		return name;
	}

	public String getFirebaseUid() {
		return firebaseUid;
	}

	public boolean isAdmin() {
		return admin;
	}

	public String getImageUrl() {
		return imageUrl;
	}

	public String getBio() {
		return bio;
	}

	public String getBannerUrl() {
		return bannerUrl;
	}

	public boolean isActive() {
		return active;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	// Khoá tài khoản: AuthenticationService từ chối mọi yêu cầu của người dùng không còn active.
	public void ban() {
		this.active = false;
	}

	public void unban() {
		this.active = true;
	}

	public void setName(String name) {
		this.name = name;
	}

	public void setImageUrl(String imageUrl) {
		this.imageUrl = imageUrl;
	}

	public void setBio(String bio) {
		this.bio = bio;
	}

	public void setBannerUrl(String bannerUrl) {
		this.bannerUrl = bannerUrl;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	// Tự vô hiệu hoá tài khoản (soft delete): đánh dấu inactive và xoá thông tin hồ sơ công khai.
	public void deactivate() {
		this.active = false;
		this.bio = null;
		this.imageUrl = null;
		this.bannerUrl = null;
	}
}
