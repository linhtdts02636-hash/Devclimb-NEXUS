package com.devclimb.admin;

import java.util.List;

import org.springframework.data.domain.Page;

public record AdminPageDTO<T>(List<T> items, int page, int size, long total) {

	public static <T> AdminPageDTO<T> of(Page<T> page) {
		return new AdminPageDTO<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements());
	}
}
