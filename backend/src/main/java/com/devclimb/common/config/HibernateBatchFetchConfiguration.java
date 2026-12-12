package com.devclimb.common.config;

import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class HibernateBatchFetchConfiguration {

	// Bằng kích thước trang lớn nhất (50) để một trang danh sách nạp hết tác giả, cộng đồng bằng 1 truy vấn IN thay vì mỗi người một truy vấn.
	// Cơ sở dữ liệu ở xa (khoảng 170 ms mỗi lượt), nên mỗi truy vấn thừa làm chậm API thêm chừng đó.
	private static final int BATCH_FETCH_SIZE = 50;

	@Bean
	public HibernatePropertiesCustomizer batchFetchCustomizer() {
		return properties -> properties.put("hibernate.default_batch_fetch_size", BATCH_FETCH_SIZE);
	}
}
