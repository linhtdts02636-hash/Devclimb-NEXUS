package com.devclimb.admin;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.firebaseUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;

@ExtendWith(MockitoExtension.class)
class AdminStatsServiceTest {

	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private AdminStatsRepository adminStatsRepository;
	@InjectMocks
	private AdminStatsService service;

	@Test
	void nonAdminCannotReadStatistics() {
		when(authenticationService.findCurrentAdmin(any())).thenThrow(new ApiException(ErrorCode.ADMIN_REQUIRED));

		assertErrorCode(() -> service.overview(firebaseUser()), ErrorCode.ADMIN_REQUIRED);
		verify(adminStatsRepository, never()).loadOverview();
	}

	@Test
	void timeseriesParsesTheMetricCaseInsensitively() {
		List<TimeseriesPointDTO> points = List.of(new TimeseriesPointDTO("2026-12-01", 4));
		when(adminStatsRepository.loadTimeseries(StatsMetric.POSTS, 30)).thenReturn(points);

		assertThat(service.timeseries(firebaseUser(), "posts", 30)).isEqualTo(points);
	}

	@Test
	void timeseriesRejectsUnknownMetricAndOutOfRangeDays() {
		assertErrorCode(() -> service.timeseries(firebaseUser(), "passwords", 30), ErrorCode.INVALID_REQUEST);
		assertErrorCode(() -> service.timeseries(firebaseUser(), "users", 3), ErrorCode.INVALID_REQUEST);
		assertErrorCode(() -> service.timeseries(firebaseUser(), "users", 400), ErrorCode.INVALID_REQUEST);
		verify(adminStatsRepository, never()).loadTimeseries(any(), org.mockito.ArgumentMatchers.anyInt());
	}
}
