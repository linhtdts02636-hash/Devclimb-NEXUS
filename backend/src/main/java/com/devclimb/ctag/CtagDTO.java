package com.devclimb.ctag;

// Số lượng community đang dùng tag này được tính bằng query aggregate.
public record CtagDTO(Integer id, String name, long communityCount) {
}
