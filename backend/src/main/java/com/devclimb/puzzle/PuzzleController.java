package com.devclimb.puzzle;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;
import com.devclimb.post.CreatePostRequest;
import com.devclimb.post.PostDTO;
import com.devclimb.post.PostPageDTO;
import com.devclimb.post.PostService;
import com.devclimb.submission.SubmissionCardDTO;
import com.devclimb.submission.SubmissionService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/puzzles")
public class PuzzleController {

	private final PuzzleService puzzleService;
	private final PostService postService;
	private final SubmissionService submissionService;

	public PuzzleController(PuzzleService puzzleService, PostService postService, SubmissionService submissionService) {
		this.puzzleService = puzzleService;
		this.postService = postService;
		this.submissionService = submissionService;
	}

	@GetMapping
	public List<PuzzleDTO> findPuzzles(
			@RequestParam(required = false) String q,
			@RequestParam(required = false) String difficulty,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size) {
		return puzzleService.findPuzzles(q, difficulty, page, size);
	}

	@GetMapping("/{id}")
	public PuzzleDTO findPuzzle(@PathVariable Integer id) {
		return puzzleService.findPuzzle(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public PuzzleDTO createPuzzle(
			@Valid @RequestBody CreatePuzzleRequest request,
			@RequestAttribute(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) AuthenticatedFirebaseUser firebaseUser) {
		return puzzleService.createPuzzle(request, firebaseUser);
	}

	@GetMapping("/{id}/posts")
	public PostPageDTO listPuzzlePosts(
			@PathVariable Integer id,
			@RequestParam(required = false) Integer before,
			@RequestAttribute(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) AuthenticatedFirebaseUser firebaseUser) {
		return postService.listForPuzzle(firebaseUser, id, before);
	}

	@GetMapping("/{id}/posts/{postId}")
	public PostDTO getPuzzlePost(
			@PathVariable Integer id,
			@PathVariable Integer postId,
			@RequestAttribute(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) AuthenticatedFirebaseUser firebaseUser) {
		return postService.getForPuzzle(firebaseUser, id, postId);
	}

	@PostMapping("/{id}/posts")
	@ResponseStatus(HttpStatus.CREATED)
	public PostDTO createPuzzlePost(
			@PathVariable Integer id,
			@RequestBody CreatePostRequest request,
			@RequestAttribute(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) AuthenticatedFirebaseUser firebaseUser) {
		return postService.createForPuzzle(firebaseUser, id, request);
	}

	@GetMapping("/{id}/submissions")
	public List<SubmissionCardDTO> listPuzzleSubmissions(
			@PathVariable Integer id,
			@RequestAttribute(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) AuthenticatedFirebaseUser firebaseUser) {
		return submissionService.listForPuzzle(id, firebaseUser);
	}
}
