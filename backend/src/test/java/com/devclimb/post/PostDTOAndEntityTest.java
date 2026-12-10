package com.devclimb.post;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.community.Community;
import com.devclimb.puzzle.Puzzle;
import com.devclimb.puzzle.PuzzleDifficulty;
import com.devclimb.user.User;

// Lớp này kiểm thử các kịch bản của bài viết dtoand entity bằng JUnit 5 và Mockito.
class PostDTOAndEntityTest {

	// Tình huống: bài viết DTO của xử lý null cộng đồng cho bài puzzle discussion. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void postDtoOf_handlesNullCommunityForPuzzleDiscussion() {
		User author = new User("a@devclimb.dev", "Author", "uid-a", "");
		ReflectionTestUtils.setField(author, "id", 3);
		Puzzle puzzle = new Puzzle(author, null, PuzzleDifficulty.EASY, "Two Sum", "Find pair");
		ReflectionTestUtils.setField(puzzle, "id", 8);

		Post post = new Post(author, puzzle, "Approach", "Use a hash map");
		ReflectionTestUtils.setField(post, "id", 101);

		PostDTO dto = PostDTO.of(post);

		assertThat(dto.id()).isEqualTo(101);
		assertThat(dto.communityId()).isNull();
		assertThat(dto.author().userId()).isEqualTo(3);
		assertThat(dto.title()).isEqualTo("Approach");
		assertThat(dto.content()).isEqualTo("Use a hash map");
	}

	// Tình huống: bài viết DTO của populates mã cộng đồng khi cộng đồng present. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void postDtoOf_populatesCommunityIdWhenCommunityPresent() {
		User author = new User("a@devclimb.dev", "Author", "uid-a", "");
		ReflectionTestUtils.setField(author, "id", 3);
		Community community = new Community("algo", "shout", true, "", "");
		ReflectionTestUtils.setField(community, "id", 15);

		Post post = new Post(author, community, "News", "Hello");
		ReflectionTestUtils.setField(post, "id", 102);

		PostDTO dto = PostDTO.of(post);

		assertThat(dto.communityId()).isEqualTo(15);
	}
}
