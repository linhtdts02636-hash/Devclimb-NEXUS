package com.devclimb.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// Lớp này kiểm thử các kịch bản của đề cập bằng JUnit 5 và Mockito.
class MentionsTest {

	// Tình huống: parses người dùng vai trò và everyone tokens. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void parsesUserRoleAndEveryoneTokens() {
		Mentions mentions = Mentions.parse("hi @[An](u:7) @[Mods](r:5) @[everyone](e:0)");

		assertThat(mentions.userIdList()).containsExactly(7);
		assertThat(mentions.roleIdList()).containsExactly(5);
		assertThat(mentions.everyone()).isTrue();
	}

	// Tình huống: id too large cho an integer là không atoken instead của crashing. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void idTooLargeForAnIntegerIsNotATokenInsteadOfCrashing() {
		Mentions mentions = Mentions.parse("overflow @[x](u:99999999999)");

		assertThat(mentions.isEmpty()).isTrue();
	}

	// Tình huống: plain văn bản không có đề cập. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void plainTextHasNoMentions() {
		assertThat(Mentions.parse("no tokens here, just an @ sign").isEmpty()).isTrue();
		assertThat(Mentions.parse(null).isEmpty()).isTrue();
	}
}
