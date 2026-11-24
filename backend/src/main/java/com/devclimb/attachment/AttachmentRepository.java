package com.devclimb.attachment;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AttachmentRepository extends JpaRepository<Attachment, Integer> {

	// Một truy vấn cho cả trang bài viết, tránh truy vấn từng bài.
	List<Attachment> findByPostIdInOrderByIdAsc(Collection<Integer> postIds);
}
