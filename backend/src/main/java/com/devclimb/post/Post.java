package com.devclimb.post;

import java.time.Instant;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import com.devclimb.community.Community;
import com.devclimb.puzzle.Puzzle;
import com.devclimb.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "post")
public class Post {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "post_id")
	private Integer id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User author;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "comm_id")
	private Community community;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "puzz_id")
	private Puzzle puzzle;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "post_parentid")
	private Post parent;

	@Column(name = "post_title", length = 255)
	private String title;

	@Column(name = "post_content", nullable = false, columnDefinition = "text")
	private String content;

	@Generated(event = EventType.INSERT)
	@Column(name = "post_createdat", insertable = false, updatable = false, nullable = false)
	private Instant createdAt;

	@Column(name = "post_updatedat")
	private Instant updatedAt;

	@Column(name = "post_ispinned", nullable = false)
	private boolean pinned;

	protected Post() {
	}

	public Post(User author, Community community, String title, String content) {
		this.author = author;
		this.community = community;
		this.title = title;
		this.content = content;
	}

	// BA�i th���o lu��-n g��_n v��>i puzzle khA'ng thu��Tc feed c��Tng �`��"ng nA�n comm_id �`��� null.
	public Post(User author, Puzzle puzzle, String title, String content) {
		this.author = author;
		this.puzzle = puzzle;
		this.title = title;
		this.content = content;
	}

	private Post(User author, Community community, Post parent, String content) {
		this.author = author;
		this.community = community;
		this.parent = parent;
		this.content = content;
	}

	// Tạo comment/reply cho bài post cộng đồng. Comment dùng cùng bảng post qua post_parentid.
	// - community được gắn theo post gốc để giữ phạm vi cộng đồng rõ ràng.
	// - parent là post gốc (comment cấp 1) hoặc comment cha (reply).
	public static Post comment(User author, Community community, Post parent, String content) {
		return new Post(author, community, parent, content);
	}

	// Comment/reply của bài thảo luận puzzle: kế thừa puzzle và cộng đồng của post gốc để mọi truy vấn theo phạm vi vẫn khớp.
	public static Post puzzleComment(User author, Post root, Post parent, String content) {
		Post comment = new Post(author, root.getCommunity(), parent, content);
		comment.puzzle = root.getPuzzle();
		return comment;
	}

	public void update(String title, String content) {
		this.title = title;
		this.content = content;
		this.updatedAt = Instant.now();
	}

	// Cập nhật nội dung comment/reply. Chỉ chạm content + updatedAt để không ảnh hưởng post gốc/feed.
	public void updateCommentContent(String content) {
		this.content = content;
		this.updatedAt = Instant.now();
	}

	public void setPinned(boolean pinned) {
		this.pinned = pinned;
	}

	public Integer getId() {
		return id;
	}

	public User getAuthor() {
		return author;
	}

	public Community getCommunity() {
		return community;
	}

	public Puzzle getPuzzle() {
		return puzzle;
	}

	public Post getParent() {
		return parent;
	}

	public String getTitle() {
		return title;
	}

	public String getContent() {
		return content;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public boolean isPinned() {
		return pinned;
	}
}
