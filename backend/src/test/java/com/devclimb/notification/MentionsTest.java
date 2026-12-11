package com.devclimb.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class MentionsTest {

	@Test
	void parsesUserRoleAndEveryoneTokens() {
		Mentions mentions = Mentions.parse("hi @[An](u:7) @[Mods](r:5) @[everyone](e:0)");

		assertThat(mentions.userIdList()).containsExactly(7);
		assertThat(mentions.roleIdList()).containsExactly(5);
		assertThat(mentions.everyone()).isTrue();
	}

	@Test
	void idTooLargeForAnIntegerIsNotATokenInsteadOfCrashing() {
		Mentions mentions = Mentions.parse("overflow @[x](u:99999999999)");

		assertThat(mentions.isEmpty()).isTrue();
	}

	@Test
	void plainTextHasNoMentions() {
		assertThat(Mentions.parse("no tokens here, just an @ sign").isEmpty()).isTrue();
		assertThat(Mentions.parse(null).isEmpty()).isTrue();
	}
}
