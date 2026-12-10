package com.devclimb.support;

import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;

// Bộ quản lý giao dịch tối thiểu cho test không có database: chỉ cần phân biệt commit và rollback để Spring kích hoạt
// các synchronization (AFTER_COMMIT, afterCommit...) đúng như khi chạy thật.
public class NoOpTransactionManager extends AbstractPlatformTransactionManager {

	@Override
	protected Object doGetTransaction() {
		return new Object();
	}

	// Không có kết nối để dò, nên coi là "đã có giao dịch" khi giao dịch hiện tại đang hoạt động; nhờ vậy REQUIRED tham
	// gia giao dịch bên ngoài (như khi chạy thật) thay vì tự mở và commit một giao dịch riêng.
	@Override
	protected boolean isExistingTransaction(Object transaction) {
		return TransactionSynchronizationManager.isActualTransactionActive();
	}

	@Override
	protected Object doSuspend(Object transaction) {
		return transaction;
	}

	@Override
	protected void doResume(Object transaction, Object suspendedResources) {
	}

	// Lỗi ở giao dịch tham gia không cần đánh dấu gì thêm: ngoại lệ vẫn lan ra giao dịch ngoài và làm nó rollback.
	@Override
	protected void doSetRollbackOnly(DefaultTransactionStatus status) {
	}

	@Override
	protected void doBegin(Object transaction, TransactionDefinition definition) {
	}

	@Override
	protected void doCommit(DefaultTransactionStatus status) {
	}

	@Override
	protected void doRollback(DefaultTransactionStatus status) {
	}
}
