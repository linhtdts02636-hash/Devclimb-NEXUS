package com.devclimb.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

// Lớp này kiểm thử các kịch bản của người dùng tìm kiếm dịch vụ bằng JUnit 5 và Mockito.
class UserSearchServiceTest {

	private final UserRepository userRepository = mock(UserRepository.class);
	private final UserSearchService userSearchService = new UserSearchService(userRepository);

	// Tình huống: tìm kiếm trả về rỗng không truy vấn khi văn bản là rỗng. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void search_returnsEmpty_withoutQueryingWhenTextIsBlank() {
		assertThat(userSearchService.search("   ", 8)).isEmpty();

		verifyNoInteractions(userRepository);
	}

	// Tình huống: tìm kiếm escape ký tự đại diện và bỏ email. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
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
