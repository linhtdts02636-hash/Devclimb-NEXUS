package com.devclimb.admin;

public record AdminBanRequest(ViolationType type, String reason) {
}
