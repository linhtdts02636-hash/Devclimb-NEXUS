package com.devclimb.announcement;

// Phải khớp đúng thứ tự và tên với enum public.anno_type_enum trong PostgreSQL.
public enum AnnouncementType {
	GENERAL,
	MAINTENANCE,
	RELEASE,
	FEATURE,
	BUG_FIX,
	SECURITY,
	INCIDENT,
	EVENT
}
