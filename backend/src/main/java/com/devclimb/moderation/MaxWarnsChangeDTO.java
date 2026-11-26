package com.devclimb.moderation;

import java.util.List;

import com.devclimb.community.BannedMemberDTO;

public record MaxWarnsChangeDTO(int maxWarns, List<BannedMemberDTO> bannedMembers) {
}
