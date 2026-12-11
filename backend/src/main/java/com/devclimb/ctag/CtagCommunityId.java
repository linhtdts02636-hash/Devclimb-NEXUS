package com.devclimb.ctag;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class CtagCommunityId implements Serializable {

	private static final long serialVersionUID = 1L;

	@Column(name = "ctag_id")
	private Integer ctagId;

	@Column(name = "comm_id")
	private Integer communityId;

	protected CtagCommunityId() {
	}

	public CtagCommunityId(Integer ctagId, Integer communityId) {
		this.ctagId = ctagId;
		this.communityId = communityId;
	}

	public Integer getCtagId() {
		return ctagId;
	}

	public Integer getCommunityId() {
		return communityId;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof CtagCommunityId that)) {
			return false;
		}
		return Objects.equals(ctagId, that.ctagId)
				&& Objects.equals(communityId, that.communityId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(ctagId, communityId);
	}
}
