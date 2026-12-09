package com.devclimb.admin;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;

@Service
public class AdminStatsService {

	static final int MINIMUM_DAYS = 7;
	static final int MAXIMUM_DAYS = 90;

	private final AuthenticationService authenticationService;
	private final AdminStatsRepository adminStatsRepository;

	public AdminStatsService(AuthenticationService authenticationService, AdminStatsRepository adminStatsRepository) {
		this.authenticationService = authenticationService;
		this.adminStatsRepository = adminStatsRepository;
	}

	@Transactional(readOnly = true)
	public AdminOverviewDTO overview(AuthenticatedFirebaseUser firebaseUser) {
		authenticationService.findCurrentAdmin(firebaseUser);
		return adminStatsRepository.loadOverview();
	}

	@Transactional(readOnly = true)
	public List<TimeseriesPointDTO> timeseries(AuthenticatedFirebaseUser firebaseUser, String metric, int days) {
		authenticationService.findCurrentAdmin(firebaseUser);
		if (days < MINIMUM_DAYS || days > MAXIMUM_DAYS) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}
		return adminStatsRepository.loadTimeseries(StatsMetric.parse(metric), days);
	}
}
