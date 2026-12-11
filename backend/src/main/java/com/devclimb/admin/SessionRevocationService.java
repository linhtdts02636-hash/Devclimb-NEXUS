package com.devclimb.admin;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;

// Đá phiên đăng nhập của người bị khoá. Bộ lọc xác thực dùng verifyIdToken(..., true) nên token cũ bị từ chối ngay sau khi thu hồi.
// Không dùng setDisabled: tài khoản bị tắt phía Firebase sẽ không đăng nhập nổi nên người dùng không bao giờ thấy lý do bị khoá.
@Service
public class SessionRevocationService {

	private static final Logger LOGGER = LoggerFactory.getLogger(SessionRevocationService.class);

	private final ObjectProvider<FirebaseAuth> firebaseAuthProvider;

	public SessionRevocationService(ObjectProvider<FirebaseAuth> firebaseAuthProvider) {
		this.firebaseAuthProvider = firebaseAuthProvider;
	}

	// Chỉ thu hồi sau khi giao dịch khoá tài khoản đã commit; giao dịch bị huỷ thì người dùng phải còn đăng nhập được.
	public void revokeAfterCommit(String firebaseUid) {
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			revoke(firebaseUid);
			return;
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				revoke(firebaseUid);
			}
		});
	}

	// Lỗi Firebase chỉ được ghi log: tài khoản đã bị khoá trong DB nên mọi yêu cầu sau đó vẫn bị chặn.
	private void revoke(String firebaseUid) {
		FirebaseAuth firebaseAuth = firebaseAuthProvider.getIfAvailable();
		if (firebaseAuth == null) {
			return;
		}
		try {
			firebaseAuth.revokeRefreshTokens(firebaseUid);
		} catch (FirebaseAuthException | RuntimeException exception) {
			LOGGER.warn("Could not revoke Firebase sessions of {}", firebaseUid, exception);
		}
	}
}
