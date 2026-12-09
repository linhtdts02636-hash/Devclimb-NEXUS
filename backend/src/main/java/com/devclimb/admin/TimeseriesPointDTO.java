package com.devclimb.admin;

// date có dạng yyyy-MM-dd theo UTC.
public record TimeseriesPointDTO(String date, long count) {
}
