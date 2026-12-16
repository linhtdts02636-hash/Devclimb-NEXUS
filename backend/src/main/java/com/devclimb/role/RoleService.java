package com.devclimb.role;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.user.User;

@Service
public class RoleService {

	private static final int MAXIMUM_NAME_LENGTH = 50;
	// Ký tự điều khiển, ký tự định dạng cùng các chữ và ký hiệu trông như khoảng trắng (Hangul filler, Braille trống) mà trim() không loại được.
	private static final Pattern INVISIBLE_CHARACTERS = Pattern.compile("[\\p{C}\\p{Zl}\\p{Zp}\\u1160\\u115F\\u3164\\u2800]");
	private static final Pattern REPEATED_WHITESPACE = Pattern.compile("\\s+");
	private static final Pattern HEX_COLOR = Pattern.compile("#[0-9A-Fa-f]{6}");

	// Hai dòng Owner và Member dùng chung không bao giờ bị sửa (chủ cộng đồng đổi tên hay quyền thì cộng đồng đó được tạo dòng riêng),
	// nên giữ trong bộ nhớ để mỗi lần xem danh sách vai trò bớt 4 truy vấn tới DB ở xa.
	private final Map<String, Role> systemRoleCache = new ConcurrentHashMap<>();

	// Id hai vai trò Owner và Member riêng của một cộng đồng; null nghĩa là cộng đồng chưa đổi gì và vẫn dùng dòng dùng chung.
	// Vai trò đã đổi tên không nhận ra được bằng tên nữa, nên phải so theo id.
	private record RoleIds(Integer ownerRoleId, Integer defaultRoleId) {

		static final RoleIds SHARED = new RoleIds(null, null);

		static RoleIds of(Community community) {
			return new RoleIds(community.getOwnerRoleId(), community.getDefaultRoleId());
		}

		RoleType typeOf(Role role) {
			if (Objects.equals(role.getId(), ownerRoleId)) {
				return RoleType.OWNER;
			}
			if (Objects.equals(role.getId(), defaultRoleId)) {
				return RoleType.DEFAULT;
			}
			return RoleType.of(role);
		}

		// Owner ở trên cùng, rồi các vai trò tuỳ chỉnh từ nhiều đến ít quyền nhất, vai trò Member mặc định ở cuối.
		Comparator<Role> displayOrder() {
			return Comparator.comparingInt((Role role) -> switch (typeOf(role)) {
				case OWNER -> 0;
				case CUSTOM -> 1;
				case DEFAULT -> 2;
			})
					.thenComparing(Comparator.comparingInt((Role role) -> role.getPermissions().size()).reversed())
					.thenComparing(role -> role.getName().toLowerCase(Locale.ROOT));
		}
	}

	private final RoleRepository roleRepository;
	private final UserCommunityRoleRepository userCommunityRoleRepository;
	private final UserCommunityRepository userCommunityRepository;
	private final CommunityRepository communityRepository;
	private final CommunityAccessService communityAccessService;
	private final AuthenticationService authenticationService;

	public RoleService(RoleRepository roleRepository, UserCommunityRoleRepository userCommunityRoleRepository,
			UserCommunityRepository userCommunityRepository, CommunityRepository communityRepository,
			CommunityAccessService communityAccessService, AuthenticationService authenticationService) {
		this.roleRepository = roleRepository;
		this.userCommunityRoleRepository = userCommunityRoleRepository;
		this.userCommunityRepository = userCommunityRepository;
		this.communityRepository = communityRepository;
		this.communityAccessService = communityAccessService;
		this.authenticationService = authenticationService;
	}

	@Transactional
	public void assignOwnerRole(Integer userId, Integer communityId) {
		assignSystemRole(userId, communityId, RoleType.OWNER_ROLE_NAME);
	}

	@Transactional
	public void assignDefaultRole(Integer userId, Integer communityId) {
		assignSystemRole(userId, communityId, RoleType.DEFAULT_ROLE_NAME);
	}

	// Rời, bị kick hoặc bị ban giữ lại dòng user_community nên các dòng vai trò không còn tự bị xoá theo.
	@Transactional
	public void clearRolesOf(Integer userId, Integer communityId) {
		userCommunityRoleRepository.deleteByIdUserIdAndIdCommunityId(userId, communityId);
	}

	// Dòng vai trò tuỳ chỉnh không có khoá ngoại tới community nên phải xoá trước dòng community.
	@Transactional
	public void deleteCustomRolesOf(Integer communityId) {
		roleRepository.deleteCustomRolesOf(communityId);
	}

	@Transactional(readOnly = true)
	public List<RoleDTO> listRoles(AuthenticatedFirebaseUser firebaseUser, String communityName) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Community community = requireVisibleCommunity(communityName, user);
		Integer communityId = community.getId();
		RoleIds ids = RoleIds.of(community);

		List<Role> customRoles = roleRepository.findCustomRolesOf(communityId);
		Set<Integer> customRoleIds = customRoles.stream().map(Role::getId).collect(Collectors.toSet());
		Integer ownerUserId = findOwnerUserId(communityId);
		Map<Integer, Long> holderCounts = new HashMap<>();
		for (UserCommunityRole assignment : userCommunityRoleRepository.findByIdCommunityId(communityId)) {
			boolean isOwnersMarkerRow = assignment.getId().userId().equals(ownerUserId)
					&& customRoleIds.contains(assignment.getId().roleId());
			if (!isOwnersMarkerRow) {
				holderCounts.merge(assignment.getId().roleId(), 1L, Long::sum);
			}
		}

		List<Role> roles = new ArrayList<>(customRoles);
		roles.add(effectiveSystemRole(ids, RoleType.OWNER));
		roles.add(effectiveSystemRole(ids, RoleType.DEFAULT));
		roles.sort(ids.displayOrder());
		// Mọi thành viên đều giữ vai trò mặc định và chủ cộng đồng giữ Owner, nên số người lấy từ danh sách thành viên
		// chứ không đếm dòng gán (phần lớn thành viên không có dòng gán nào).
		long totalMembers = userCommunityRepository.countByIdCommunityIdAndMemberTrue(communityId);
		return roles.stream().map(role -> {
			RoleType type = ids.typeOf(role);
			long holderCount = switch (type) {
				case OWNER -> 1L;
				case DEFAULT -> totalMembers;
				case CUSTOM -> holderCounts.getOrDefault(role.getId(), 0L);
			};
			return toDto(role, type, holderCount);
		}).toList();
	}

	@Transactional(readOnly = true)
	public Map<Integer, List<MemberRoleDTO>> rolesByMemberOf(Integer communityId) {
		Integer ownerUserId = findOwnerUserId(communityId);
		RoleIds ids = roleIdsOf(communityId);
		List<UserCommunityRole> assignments = userCommunityRoleRepository.findByIdCommunityId(communityId);
		Map<Integer, Role> rolesById = loadRoles(assignments, ids);

		Map<Integer, List<MemberRoleDTO>> rolesByMember = new HashMap<>();
		for (UserCommunityRole assignment : assignments) {
			Role assigned = rolesById.get(assignment.getId().roleId());
			RoleType type = RoleType.of(assigned);
			if (type == RoleType.CUSTOM && assignment.getId().userId().equals(ownerUserId)) {
				continue;
			}
			Role role = effectiveRole(assigned, ids, rolesById);
			rolesByMember.computeIfAbsent(assignment.getId().userId(), key -> new ArrayList<>())
					.add(new MemberRoleDTO(role.getId(), role.getName(), role.getColor(), type));
		}
		Comparator<MemberRoleDTO> displayOrder = Comparator.comparing(MemberRoleDTO::type)
				.thenComparing(memberRole -> memberRole.name().toLowerCase(Locale.ROOT));
		rolesByMember.values().forEach(memberRoles -> memberRoles.sort(displayOrder));
		return rolesByMember;
	}

	// Chủ cộng đồng cùng mọi người có vai trò cấp bất kỳ quyền điều hành nào.
	@Transactional(readOnly = true)
	public Set<Integer> moderatorUserIdsOf(Integer communityId) {
		Set<Integer> moderatorUserIds = new HashSet<>();
		moderatorUserIds.add(findOwnerUserId(communityId));
		List<UserCommunityRole> assignments = userCommunityRoleRepository.findByIdCommunityId(communityId);
		Map<Integer, Role> rolesById = roleRepository
				.findAllById(assignments.stream().map(assignment -> assignment.getId().roleId()).distinct().toList())
				.stream().collect(Collectors.toMap(Role::getId, Function.identity()));
		for (UserCommunityRole assignment : assignments) {
			Role role = rolesById.get(assignment.getId().roleId());
			if (role.getPermissions().stream().anyMatch(CommunityPermission.MODERATION::contains)) {
				moderatorUserIds.add(assignment.getId().userId());
			}
		}
		return moderatorUserIds;
	}

	// Vai trò hiện cạnh tên thành viên: Owner, nếu không thì vai trò tuỳ chỉnh có nhiều quyền nhất.
	// Người chỉ có vai trò Member mặc định thì không có mục nào.
	@Transactional(readOnly = true)
	public Map<Integer, MemberRoleDTO> displayRolesByMemberOf(Integer communityId) {
		Integer ownerUserId = findOwnerUserId(communityId);
		RoleIds ids = roleIdsOf(communityId);
		List<UserCommunityRole> assignments = userCommunityRoleRepository.findByIdCommunityId(communityId);
		Map<Integer, Role> rolesById = loadRoles(assignments, ids);
		Comparator<Role> displayOrder = ids.displayOrder();

		Map<Integer, Role> strongestRoleByMember = new HashMap<>();
		for (UserCommunityRole assignment : assignments) {
			Role assigned = rolesById.get(assignment.getId().roleId());
			RoleType type = RoleType.of(assigned);
			boolean isOwnersMarkerRow = type == RoleType.CUSTOM && assignment.getId().userId().equals(ownerUserId);
			if (type == RoleType.DEFAULT || isOwnersMarkerRow) {
				continue;
			}
			strongestRoleByMember.merge(assignment.getId().userId(), effectiveRole(assigned, ids, rolesById),
					(current, candidate) -> displayOrder.compare(current, candidate) <= 0 ? current : candidate);
		}
		return strongestRoleByMember.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
				entry -> new MemberRoleDTO(entry.getValue().getId(), entry.getValue().getName(),
						entry.getValue().getColor(), ids.typeOf(entry.getValue()))));
	}

	@Transactional
	public RoleDTO createRole(AuthenticatedFirebaseUser firebaseUser, String communityName, SaveRoleRequest request) {
		User owner = authenticationService.findCurrentUser(firebaseUser);
		Community community = requireOwnedCommunity(communityName, owner);
		RoleIds ids = RoleIds.of(community);
		List<Role> customRoles = roleRepository.findCustomRolesOf(community.getId());
		ValidatedRole validated = validate(request, customRoles, null, null, systemRoleNames(ids, null));
		Role role = roleRepository.saveAndFlush(new Role(validated.name(), validated.color(), validated.permissions()));
		// Dòng đánh dấu của chủ cộng đồng là thứ gắn vai trò này với cộng đồng; dòng này bị ẩn khỏi danh sách và số đếm người giữ vai trò.
		userCommunityRoleRepository.save(new UserCommunityRole(owner.getId(), community.getId(), role.getId()));
		return toDto(role, RoleType.CUSTOM, 0);
	}

	@Transactional
	public RoleDTO updateRole(AuthenticatedFirebaseUser firebaseUser, String communityName, Integer roleId,
			SaveRoleRequest request) {
		User owner = authenticationService.findCurrentUser(firebaseUser);
		Community community = requireOwnedCommunity(communityName, owner);
		RoleIds ids = RoleIds.of(community);
		Role target = roleRepository.findById(roleId).orElseThrow(() -> new ApiException(ErrorCode.ROLE_NOT_FOUND));
		RoleType targetType = typeOf(ids, target);
		if (targetType != RoleType.CUSTOM) {
			return updateSystemRole(community, ids, targetType, request);
		}
		Role role = requireCustomRoleOf(community, roleId);

		ValidatedRole validated = validate(request, roleRepository.findCustomRolesOf(community.getId()), role.getId(),
				null, systemRoleNames(ids, null));
		role.update(validated.name(), validated.color(), validated.permissions());
		long holderCount = userCommunityRoleRepository.findByIdCommunityId(community.getId()).stream()
				.filter(assignment -> assignment.getId().roleId().equals(roleId))
				.filter(assignment -> !assignment.getId().userId().equals(owner.getId())).count();
		return toDto(roleRepository.save(role), RoleType.CUSTOM, holderCount);
	}

	// Đổi tên, màu (và quyền, với vai trò mặc định) của Owner hoặc Member. Hai dòng dùng chung không bao giờ bị sửa:
	// lần sửa đầu tạo dòng riêng cho cộng đồng và ghi id vào bảng community, các lần sau sửa dòng riêng đó.
	private RoleDTO updateSystemRole(Community community, RoleIds ids, RoleType type, SaveRoleRequest request) {
		List<Role> customRoles = roleRepository.findCustomRolesOf(community.getId());
		ValidatedRole validated = validate(request, customRoles, null, type, systemRoleNames(ids, type));

		Integer ownRoleId = type == RoleType.OWNER ? ids.ownerRoleId() : ids.defaultRoleId();
		// Con trỏ treo (dòng riêng đã mất) được xử lý như chưa có: tạo lại, tuyệt đối không sửa dòng dùng chung.
		Role role = ownRoleId == null ? null : roleRepository.findById(ownRoleId).orElse(null);
		if (role == null) {
			role = roleRepository.saveAndFlush(new Role(validated.name(), validated.color(), validated.permissions()));
			if (type == RoleType.OWNER) {
				community.useOwnerRole(role.getId());
			} else {
				community.useDefaultRole(role.getId());
			}
			communityRepository.save(community);
		} else {
			role.update(validated.name(), validated.color(), validated.permissions());
			role = roleRepository.save(role);
		}
		long holderCount = type == RoleType.OWNER ? 1L
				: userCommunityRepository.countByIdCommunityIdAndMemberTrue(community.getId());
		return toDto(role, type, holderCount);
	}

	@Transactional
	public void deleteRole(AuthenticatedFirebaseUser firebaseUser, String communityName, Integer roleId) {
		User owner = authenticationService.findCurrentUser(firebaseUser);
		Community community = requireOwnedCommunity(communityName, owner);
		roleRepository.delete(requireCustomRoleOf(community, roleId));
	}

	@Transactional
	public void assignRole(AuthenticatedFirebaseUser firebaseUser, String communityName, Integer targetUserId,
			Integer roleId) {
		User actor = authenticationService.findCurrentUser(firebaseUser);
		Community community = requireVisibleCommunity(communityName, actor);
		Set<CommunityPermission> actorPermissions = requireMemberManager(community, actor);
		requireChangeableMember(community, targetUserId);

		Role role = roleRepository.findById(roleId).orElseThrow(() -> new ApiException(ErrorCode.ROLE_NOT_FOUND));
		RoleType type = typeOf(RoleIds.of(community), role);
		if (type == RoleType.OWNER) {
			throw new ApiException(ErrorCode.ROLE_PROTECTED);
		}
		if (type == RoleType.DEFAULT) {
			return;
		}
		requireCustomRoleOf(community, roleId);
		requireWithin(actorPermissions, role.getPermissions());

		UserCommunityRoleId id = new UserCommunityRoleId(targetUserId, community.getId(), roleId);
		if (!userCommunityRoleRepository.existsById(id)) {
			userCommunityRoleRepository.save(new UserCommunityRole(targetUserId, community.getId(), roleId));
		}
	}

	@Transactional
	public void unassignRole(AuthenticatedFirebaseUser firebaseUser, String communityName, Integer targetUserId,
			Integer roleId) {
		User actor = authenticationService.findCurrentUser(firebaseUser);
		Community community = requireVisibleCommunity(communityName, actor);
		Set<CommunityPermission> actorPermissions = requireMemberManager(community, actor);
		requireChangeableMember(community, targetUserId);

		Role role = requireCustomRoleOf(community, roleId);
		requireWithin(actorPermissions, role.getPermissions());
		userCommunityRoleRepository.deleteById(new UserCommunityRoleId(targetUserId, community.getId(), roleId));
	}

	@Transactional
	public void removeMember(AuthenticatedFirebaseUser firebaseUser, String communityName, Integer targetUserId) {
		User actor = authenticationService.findCurrentUser(firebaseUser);
		Community community = requireVisibleCommunity(communityName, actor);
		Set<CommunityPermission> actorPermissions = requireMemberManager(community, actor);
		if (targetUserId.equals(actor.getId())) {
			throw new ApiException(ErrorCode.MEMBER_PROTECTED);
		}
		requireChangeableMember(community, targetUserId);
		requireWithin(actorPermissions, communityAccessService.permissionsOf(targetUserId, community.getId()));
		UserCommunity membership = userCommunityRepository.findById(new UserCommunityId(targetUserId, community.getId()))
				.orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
		membership.leave();
		userCommunityRepository.save(membership);
		clearRolesOf(targetUserId, community.getId());
	}

	private void assignSystemRole(Integer userId, Integer communityId, String roleName) {
		Role role = findSystemRole(roleName);
		userCommunityRoleRepository.save(new UserCommunityRole(userId, communityId, role.getId()));
	}

	private Role findSystemRole(String roleName) {
		String cacheKey = roleName.toLowerCase(Locale.ROOT);
		Role cached = systemRoleCache.get(cacheKey);
		if (cached != null) {
			return cached;
		}
		Role loaded = roleRepository.findByNameIgnoreCase(roleName).orElseThrow(() -> new IllegalStateException(
				"System role '" + roleName + "' is missing. Run DOCS/migrations/community-roles.sql."));
		// Quyền của vai trò nạp EAGER nên đã có sẵn khi entity tách khỏi phiên.
		loaded.getPermissions().size();
		systemRoleCache.put(cacheKey, loaded);
		return loaded;
	}

	private Integer findOwnerUserId(Integer communityId) {
		return userCommunityRepository.findOwnerUserIdOf(communityId)
				.orElseThrow(() -> new IllegalStateException("Community " + communityId + " has no owner."));
	}

	// Cộng đồng riêng tư trả về "không tồn tại" cho người ngoài để không lộ việc nó có tồn tại.
	private Community requireVisibleCommunity(String name, User user) {
		Community community = communityRepository.findByNameAndActiveTrue(name)
				.orElseThrow(() -> new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));
		boolean isMember = userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(user.getId(),
				community.getId());
		if (!community.isPublic() && !isMember) {
			throw new ApiException(ErrorCode.COMMUNITY_NOT_FOUND);
		}
		return community;
	}

	private Community requireOwnedCommunity(String name, User user) {
		Community community = requireVisibleCommunity(name, user);
		boolean isOwner = userCommunityRepository.findById(new UserCommunityId(user.getId(), community.getId()))
				.filter(UserCommunity::isMember).map(UserCommunity::isOwner).orElse(false);
		if (!isOwner) {
			throw new ApiException(ErrorCode.COMMUNITY_FORBIDDEN);
		}
		return community;
	}

	private Set<CommunityPermission> requireMemberManager(Community community, User actor) {
		Set<CommunityPermission> actorPermissions = communityAccessService.permissionsOf(actor.getId(), community.getId());
		if (!actorPermissions.contains(CommunityPermission.MANAGE_MEMBERS)) {
			throw new ApiException(ErrorCode.PERMISSION_DENIED);
		}
		return actorPermissions;
	}

	private void requireChangeableMember(Community community, Integer targetUserId) {
		UserCommunity membership = userCommunityRepository.findById(new UserCommunityId(targetUserId, community.getId()))
				.filter(UserCommunity::isMember).orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
		if (membership.isOwner()) {
			throw new ApiException(ErrorCode.MEMBER_PROTECTED);
		}
	}

	// Thiếu bước này, người có quyền Manage members có thể trao (hoặc gỡ) vai trò mạnh hơn chính họ.
	private void requireWithin(Set<CommunityPermission> actorPermissions, Set<CommunityPermission> targetPermissions) {
		if (!actorPermissions.containsAll(targetPermissions)) {
			throw new ApiException(ErrorCode.PERMISSION_DENIED);
		}
	}

	// Loại của vai trò do client gửi lên. Trùng tên Owner/Member chỉ tính là vai trò hệ thống khi là dòng dùng chung hoặc
	// dòng riêng của chính cộng đồng này; vai trò cùng tên của cộng đồng khác là CUSTOM nên bị từ chối vì không thuộc cộng đồng.
	private RoleType typeOf(RoleIds ids, Role role) {
		if (Objects.equals(role.getId(), ids.ownerRoleId())) {
			return RoleType.OWNER;
		}
		if (Objects.equals(role.getId(), ids.defaultRoleId())) {
			return RoleType.DEFAULT;
		}
		RoleType byName = RoleType.of(role);
		if (byName == RoleType.CUSTOM) {
			return RoleType.CUSTOM;
		}
		String sharedName = byName == RoleType.OWNER ? RoleType.OWNER_ROLE_NAME : RoleType.DEFAULT_ROLE_NAME;
		return Objects.equals(role.getId(), findSystemRole(sharedName).getId()) ? byName : RoleType.CUSTOM;
	}

	private Role requireCustomRoleOf(Community community, Integer roleId) {
		Role role = roleRepository.findById(roleId).orElseThrow(() -> new ApiException(ErrorCode.ROLE_NOT_FOUND));
		if (typeOf(RoleIds.of(community), role) != RoleType.CUSTOM) {
			throw new ApiException(ErrorCode.ROLE_PROTECTED);
		}
		boolean belongsToCommunity = roleRepository.findCustomRolesOf(community.getId()).stream()
				.anyMatch(customRole -> customRole.getId().equals(roleId));
		if (!belongsToCommunity) {
			throw new ApiException(ErrorCode.ROLE_NOT_FOUND);
		}
		return role;
	}

	// systemType là Owner hoặc Member khi sửa chính vai trò đó (null khi tạo hoặc sửa vai trò tuỳ chỉnh): vai trò đó
	// được giữ tên gốc của nó, còn tên Owner và Member vẫn dành riêng với mọi vai trò khác.
	// takenSystemNames là tên đang dùng của các vai trò hệ thống còn lại trong cộng đồng này.
	private ValidatedRole validate(SaveRoleRequest request, List<Role> communityCustomRoles, Integer ignoredRoleId,
			RoleType systemType, Collection<String> takenSystemNames) {
		boolean permissionsRequired = systemType != RoleType.OWNER;
		if (request == null || request.name() == null || request.color() == null
				|| (permissionsRequired && request.permissions() == null)) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}

		String name = cleanName(request.name());
		int nameLength = name.codePointCount(0, name.length());
		String ownReservedName = switch (systemType == null ? RoleType.CUSTOM : systemType) {
			case OWNER -> RoleType.OWNER_ROLE_NAME;
			case DEFAULT -> RoleType.DEFAULT_ROLE_NAME;
			case CUSTOM -> null;
		};
		boolean isReservedName = (name.equalsIgnoreCase(RoleType.OWNER_ROLE_NAME)
				|| name.equalsIgnoreCase(RoleType.DEFAULT_ROLE_NAME)) && !name.equalsIgnoreCase(ownReservedName);
		if (nameLength == 0 || nameLength > MAXIMUM_NAME_LENGTH || isReservedName) {
			throw new ApiException(ErrorCode.ROLE_NAME_INVALID);
		}
		boolean nameTaken = communityCustomRoles.stream().filter(role -> !role.getId().equals(ignoredRoleId))
				.anyMatch(role -> role.getName().equalsIgnoreCase(name))
				|| takenSystemNames.stream().anyMatch(name::equalsIgnoreCase);
		if (nameTaken) {
			throw new ApiException(ErrorCode.ROLE_NAME_TAKEN);
		}

		String color = request.color().trim();
		if (!HEX_COLOR.matcher(color).matches()) {
			throw new ApiException(ErrorCode.ROLE_COLOR_INVALID);
		}

		// Owner luôn có mọi quyền nên bỏ qua phần quyền trong yêu cầu.
		Set<CommunityPermission> permissions = EnumSet.noneOf(CommunityPermission.class);
		if (permissionsRequired) {
			for (String permissionName : request.permissions()) {
				try {
					permissions.add(CommunityPermission.valueOf(permissionName));
				} catch (IllegalArgumentException | NullPointerException exception) {
					throw new ApiException(ErrorCode.PERMISSION_UNKNOWN);
				}
			}
		}
		if (systemType == RoleType.DEFAULT && !CommunityPermission.ALLOWED_FOR_DEFAULT_ROLE.containsAll(permissions)) {
			throw new ApiException(ErrorCode.ROLE_PERMISSION_NOT_ALLOWED);
		}
		return new ValidatedRole(name, color.toUpperCase(Locale.ROOT), permissions);
	}

	private RoleIds roleIdsOf(Integer communityId) {
		return communityRepository.findById(communityId).map(RoleIds::of).orElse(RoleIds.SHARED);
	}

	// Tải mọi vai trò đang được gán, kèm hai vai trò Owner và Member riêng của cộng đồng để thay cho dòng dùng chung.
	private Map<Integer, Role> loadRoles(Collection<UserCommunityRole> assignments, RoleIds ids) {
		Set<Integer> roleIds = assignments.stream().map(assignment -> assignment.getId().roleId())
				.collect(Collectors.toCollection(HashSet::new));
		if (ids.ownerRoleId() != null) {
			roleIds.add(ids.ownerRoleId());
		}
		if (ids.defaultRoleId() != null) {
			roleIds.add(ids.defaultRoleId());
		}
		return roleRepository.findAllById(roleIds).stream().collect(Collectors.toMap(Role::getId, Function.identity()));
	}

	// Dòng Owner hoặc Member dùng chung được thay bằng dòng riêng của cộng đồng (nếu có) để tên và màu hiện đúng.
	private Role effectiveRole(Role role, RoleIds ids, Map<Integer, Role> rolesById) {
		Integer ownRoleId = switch (RoleType.of(role)) {
			case OWNER -> ids.ownerRoleId();
			case DEFAULT -> ids.defaultRoleId();
			case CUSTOM -> null;
		};
		return ownRoleId == null ? role : rolesById.getOrDefault(ownRoleId, role);
	}

	// type là OWNER hoặc DEFAULT: trả dòng riêng của cộng đồng nếu có, không thì dòng dùng chung.
	private Role effectiveSystemRole(RoleIds ids, RoleType type) {
		Integer ownRoleId = type == RoleType.OWNER ? ids.ownerRoleId() : ids.defaultRoleId();
		String sharedName = type == RoleType.OWNER ? RoleType.OWNER_ROLE_NAME : RoleType.DEFAULT_ROLE_NAME;
		if (ownRoleId == null) {
			return findSystemRole(sharedName);
		}
		return roleRepository.findById(ownRoleId).orElseGet(() -> findSystemRole(sharedName));
	}

	// Tên đang dùng của Owner và Member trong cộng đồng này, bỏ qua loại except; dùng để không cho vai trò khác trùng tên.
	private List<String> systemRoleNames(RoleIds ids, RoleType except) {
		List<String> names = new ArrayList<>();
		for (RoleType type : List.of(RoleType.OWNER, RoleType.DEFAULT)) {
			if (type != except) {
				names.add(effectiveSystemRole(ids, type).getName());
			}
		}
		return names;
	}

	private String cleanName(String rawName) {
		String normalizedName = Normalizer.normalize(rawName, Normalizer.Form.NFKC);
		String visibleName = INVISIBLE_CHARACTERS.matcher(normalizedName).replaceAll("");
		return REPEATED_WHITESPACE.matcher(visibleName).replaceAll(" ").trim();
	}

	private RoleDTO toDto(Role role, RoleType type, long holderCount) {
		Set<CommunityPermission> permissions = type == RoleType.OWNER ? EnumSet.allOf(CommunityPermission.class)
				: role.getPermissions();
		return new RoleDTO(role.getId(), role.getName(), role.getColor(), type,
				CommunityPermission.namesOf(permissions), holderCount);
	}

	private record ValidatedRole(String name, String color, Set<CommunityPermission> permissions) {
	}
}
