package com.devclimb.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class NotificationCategoryTest {

	@Test
	void everyKindBelongsToExactlyOneCategory() {
		for (NotificationKind kind : NotificationKind.values()) {
			long owners = Arrays.stream(NotificationCategory.values())
					.filter(category -> category.phrases().contains(kind.getPhrase())).count();
			assertThat(owners).as(kind.name()).isEqualTo(1);
		}
	}

	@Test
	void noCategoryExceedsTheQueryParameterLimit() {
		for (NotificationCategory category : NotificationCategory.values()) {
			assertThat(category.phrases().size()).isLessThanOrEqualTo(NotificationCategory.MAXIMUM_PHRASES);
		}
	}

	@Test
	void parseIgnoresCaseAndRejectsUnknownNames() {
		assertThat(NotificationCategory.parse(" Content ")).isEqualTo(NotificationCategory.CONTENT);
		assertThatThrownBy(() -> NotificationCategory.parse("nonsense")).isInstanceOf(IllegalArgumentException.class);
	}
}
