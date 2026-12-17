package com.devclimb.post;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.community.Community;
import com.devclimb.puzzle.Puzzle;
import com.devclimb.puzzle.PuzzleDifficulty;
import com.devclimb.user.User;

@Tag("unit")
// Test ánh xạ entity Post sang PostDTO: giữ communityId trong bài thường
// và để communityId null cho bài thảo luận puzzle.
class PostDTOAndEntityTest {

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
