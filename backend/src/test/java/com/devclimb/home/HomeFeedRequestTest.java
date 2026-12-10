package com.devclimb.home;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

// Kiểm thử đơn vị chuẩn hóa tham số đầu vào HomeFeedRequest (LI-U-05).
@Tag("unit")
class HomeFeedRequestTest {

	@Test
	void safeSeenLists_defaultToEmptyWhenNullAndPreserveValuesWhenPresent() {
		// Danh sách null từ client phải chuyển thành rỗng để tránh NullPointerException khi truyền vào Cypher.
		HomeFeedRequest emptyReq = new HomeFeedRequest(null, null, null, null, null, null, null);

		assertThat(emptyReq.safeSeenPostIds()).isEmpty();
		assertThat(emptyReq.safeSeenPuzzleIds()).isEmpty();
		assertThat(emptyReq.safeSeenUserIds()).isEmpty();
		assertThat(emptyReq.safeSeenCommunityIds()).isEmpty();
		assertThat(emptyReq.isDebug()).isFalse();

		HomeFeedRequest populatedReq = new HomeFeedRequest(
				"seed-1",
				List.of(1, 2),
				List.of(3),
				List.of(4, 5),
				List.of(6),
				50,
				Boolean.TRUE);

		assertThat(populatedReq.safeSeenPostIds()).containsExactly(1, 2);
		assertThat(populatedReq.safeSeenPuzzleIds()).containsExactly(3);
		assertThat(populatedReq.safeSeenUserIds()).containsExactly(4, 5);
		assertThat(populatedReq.safeSeenCommunityIds()).containsExactly(6);
		assertThat(populatedReq.isDebug()).isTrue();
	}

	@Test
	void safeBatchSize_clampsBetweenOneAndMaxAndFallsBackToDefault() {
		// Kẹp kích thước batch trong [1, maxSize] để bảo vệ Neo4j/PostgreSQL khỏi truy vấn quá lớn.
		HomeFeedRequest nullBatch = new HomeFeedRequest(null, null, null, null, null, null, null);
		HomeFeedRequest zeroBatch = new HomeFeedRequest(null, null, null, null, null, 0, null);
		HomeFeedRequest hugeBatch = new HomeFeedRequest(null, null, null, null, null, 999, null);
		HomeFeedRequest validBatch = new HomeFeedRequest(null, null, null, null, null, 50, false);

		assertThat(nullBatch.safeBatchSize(25, 250)).isEqualTo(25);
		assertThat(zeroBatch.safeBatchSize(25, 250)).isEqualTo(1);
		assertThat(hugeBatch.safeBatchSize(25, 250)).isEqualTo(250);
		assertThat(validBatch.safeBatchSize(25, 250)).isEqualTo(50);
		assertThat(validBatch.isDebug()).isFalse();
	}
}
