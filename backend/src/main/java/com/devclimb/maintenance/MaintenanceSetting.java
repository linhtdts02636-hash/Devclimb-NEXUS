package com.devclimb.maintenance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Bảng maintenance chỉ có đúng một dòng (id cố định); trạng thái bảo trì của cả hệ thống nằm ở dòng đó.
@Entity
@Table(name = "maintenance")
public class MaintenanceSetting {

	public static final Integer SINGLE_ROW_ID = 1;

	@Id
	@Column(name = "maint_id")
	private Integer id;

	@Column(name = "maint_enabled", nullable = false)
	private boolean enabled;

	protected MaintenanceSetting() {
	}

	public MaintenanceSetting(Integer id) {
		this.id = id;
	}

	public void change(boolean enabled) {
		this.enabled = enabled;
	}

	public Integer getId() {
		return id;
	}

	public boolean isEnabled() {
		return enabled;
	}
}
