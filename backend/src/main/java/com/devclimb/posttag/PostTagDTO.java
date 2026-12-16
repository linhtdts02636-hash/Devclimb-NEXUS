package com.devclimb.posttag;

// DTO trả về thông tin thẻ bài viết kèm số lượng bài viết đang sử dụng.
public record PostTagDTO(Integer id, String name, long postCount) {
}
