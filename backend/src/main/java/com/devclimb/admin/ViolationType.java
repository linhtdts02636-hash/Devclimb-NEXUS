package com.devclimb.admin;

// Giá trị phải khớp enum violation_type_enum đã có trong PostgreSQL.
public enum ViolationType {
	SPAM,
	HARASSMENT_OR_BULLYING,
	HATE_SPEECH_OR_DISCRIMINATION,
	THREATS_OR_VIOLENCE,
	INAPPROPRIATE_CONTENT,
	FRAUD_OR_PHISHING,
	MALICIOUS_OR_HARMFUL_CONTENT,
	OTHER_VIOLATIONS
}
