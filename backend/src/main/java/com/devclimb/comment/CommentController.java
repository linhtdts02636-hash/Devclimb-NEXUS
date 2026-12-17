package com.devclimb.comment;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;

@RestController
public class CommentController {

	// Comment và reply đều lưu trong cùng mô hình Post: parentId xác định cấp cha,
	// root post xác định bài cộng đồng/puzzle và mọi endpoint đều yêu cầu Firebase ID token.
	private static final String FIREBASE_USER = FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE;

	private final CommentService commentService;

	public CommentController(CommentService commentService) {
		this.commentService = commentService;
	}

	// Tạo comment cấp 1 hoặc reply cho một post cộng đồng.
	@PostMapping("/api/posts/{postId}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	public CommentDTO create(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer postId, @RequestBody CreateCommentRequest request) {
		return commentService.create(firebaseUser, postId, request);
	}

	// Lấy danh sách comment cấp 1 (mới -> cũ). Dùng cursor `before` + `limit`.
	@GetMapping("/api/posts/{postId}/comments")
	public CommentPageDTO listTopLevel(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer postId, @RequestParam(required = false) Integer before,
			@RequestParam(required = false) Integer limit) {
		return commentService.listTopLevel(firebaseUser, postId, before, limit);
	}

	// Lấy danh sách reply trực tiếp của một comment (cũ -> mới). Dùng cursor `after` + `limit`.
	@GetMapping("/api/comments/{commentId}/replies")
	public CommentPageDTO listReplies(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer commentId, @RequestParam(required = false) Integer after,
			@RequestParam(required = false) Integer limit) {
		return commentService.listReplies(firebaseUser, commentId, after, limit);
	}

	// Sửa nội dung comment (chỉ chủ comment được phép sửa).
	@PutMapping("/api/comments/{commentId}")
	public CommentDTO update(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer commentId, @RequestBody UpdateCommentRequest request) {
		return commentService.update(firebaseUser, commentId, request);
	}

	// Xóa comment và toàn bộ nhánh reply con (cascade).
	@DeleteMapping("/api/comments/{commentId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer commentId) {
		commentService.delete(firebaseUser, commentId);
	}
}
