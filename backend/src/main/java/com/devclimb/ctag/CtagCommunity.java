package com.devclimb.ctag;

import com.devclimb.community.Community;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

@Entity
@Table(name = "ctag_community")
public class CtagCommunity {

	@EmbeddedId
	private CtagCommunityId id;

	@MapsId("ctagId")
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "ctag_id", nullable = false)
	private Ctag ctag;

	@MapsId("communityId")
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "comm_id", nullable = false)
	private Community community;

	protected CtagCommunity() {
	}

	public CtagCommunity(Ctag ctag, Community community) {
		this.ctag = ctag;
		this.community = community;
	}

	public CtagCommunityId getId() {
		return id;
	}

	public Ctag getCtag() {
		return ctag;
	}

	public Community getCommunity() {
		return community;
	}
}
