package com.devclimb.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

// Lớp này kiểm thử các kịch bản của thông báo danh mục bằng JUnit 5 và Mockito.
class NotificationCategoryTest {

	// Tình huống: every loại belongs đến exactly một danh mục. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void everyKindBelongsToExactlyOneCategory() {
		for (NotificationKind kind : NotificationKind.values()) {
			long owners = Arrays.stream(NotificationCategory.values())
					.filter(category -> category.phrases().contains(kind.getPhrase())).count();
			assertThat(owners).as(kind.name()).isEqualTo(1);
		}
	}

	// Tình huống: không danh mục vượt the truy vấn parameter giới hạn. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void noCategoryExceedsTheQueryParameterLimit() {
		for (NotificationCategory category : NotificationCategory.values()) {
			assertThat(category.phrases().size()).isLessThanOrEqualTo(NotificationCategory.MAXIMUM_PHRASES);
		}
	}

	// Tình huống: parse ignores case và từ chối không xác định names. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void parseIgnoresCaseAndRejectsUnknownNames() {
		assertThat(NotificationCategory.parse(" Content ")).isEqualTo(NotificationCategory.CONTENT);
		assertThatThrownBy(() -> NotificationCategory.parse("nonsense")).isInstanceOf(IllegalArgumentException.class);
	}
}
