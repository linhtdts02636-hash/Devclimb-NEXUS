package com.devclimb.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

@Tag("unit")
class UserSearchServiceTest {

	private final UserRepository userRepository = mock(UserRepository.class);
	private final UserSearchService userSearchService = new UserSearchService(userRepository);

	@Test
	void search_returnsEmpty_withoutQueryingWhenTextIsBlank() {
		assertThat(userSearchService.search("   ", 8)).isEmpty();

		verifyNoInteractions(userRepository);
	}

	@Test
	void search_escapesWildcardsAndOmitsEmail() {
		User user = new User("secret@mail.com", "Minh_Tran", "uid-1", null);
		ReflectionTestUtils.setField(user, "id", 7);
		when(userRepository.searchActiveByName("%minh\\_t%", "minh\\_t%", PageRequest.of(0, 20)))
				.thenReturn(List.of(user));

		List<UserSearchResultDTO> results = userSearchService.search("Minh_T", 500);

		verify(userRepository).searchActiveByName("%minh\\_t%", "minh\\_t%", PageRequest.of(0, 20));
		assertThat(results).hasSize(1);
		assertThat(results.get(0).id()).isEqualTo(7);
		assertThat(results.get(0).name()).isEqualTo("Minh_Tran");
	}
}
