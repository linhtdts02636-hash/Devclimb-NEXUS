package com.devclimb.user;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.upload.ImageUploadService;

@Service
public class UserProfileService {

	private final UserRepository userRepository;
	private final AuthenticationService authenticationService;
	private final ImageUploadService imageUploadService;

	public UserProfileService(UserRepository userRepository, AuthenticationService authenticationService,
			ImageUploadService imageUploadService) {
		this.userRepository = userRepository;
		this.authenticationService = authenticationService;
		this.imageUploadService = imageUploadService;
	}

	@Transactional(readOnly = true)
	public UserProfileDTO getProfile(Integer userId) {
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new ApiException(ErrorCode.PROFILE_NOT_FOUND));
		return toProfileDTO(user);
	}

	@Transactional
	public UserProfileDTO updateMyProfile(AuthenticatedFirebaseUser firebaseUser, UpdateProfileRequest request) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		String name = request.name() == null ? "" : request.name().trim();
		if (name.isEmpty()) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}

		String biography = request.bio() == null ? user.getBiography() : request.bio();
		String imageUrl = resolveImageUrl(request.imageUrl(), user.getImageUrl(),
				ImageUploadService.profileAvatarFolder(user.getId()));
		String bannerUrl = resolveImageUrl(request.bannerUrl(), user.getBannerUrl(),
				ImageUploadService.profileBannerFolder(user.getId()));

		user.setName(name);
		user.setBiography(biography);
		user.setImageUrl(imageUrl);
		user.setBannerUrl(bannerUrl);
		// Flush ngay để vi phạm UNIQUE của user_name được dịch thành 409 qua GlobalExceptionHandler.
		return toProfileDTO(userRepository.saveAndFlush(user));
	}

	// Ảnh không đổi được giữ nguyên, kể cả URL bên ngoài (ví dụ ảnh Google cũ).
	private String resolveImageUrl(String requestedUrl, String currentUrl, String folder) {
		if (requestedUrl == null || requestedUrl.isBlank()) {
			return currentUrl;
		}
		if (requestedUrl.equals(currentUrl)) {
			return currentUrl;
		}
		return imageUploadService.requireOwnedUrl(requestedUrl, folder);
	}

	private UserProfileDTO toProfileDTO(User user) {
		return UserProfileDTO.from(user, demoFollowingCount(user.getId()), demoFollowersCount(user.getId()));
	}

	// Following/Followers chỉ để hiển thị demo; không dùng bảng follow.
	private static int demoFollowingCount(Integer userId) {
		return 120 + Math.floorMod(userId, 50);
	}

	private static int demoFollowersCount(Integer userId) {
		return 340 + Math.floorMod(userId, 70);
	}
}
