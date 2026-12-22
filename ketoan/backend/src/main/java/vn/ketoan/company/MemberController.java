package vn.ketoan.company;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.ketoan.audit.AuditService;
import vn.ketoan.common.ApiException;
import vn.ketoan.security.Permission;
import vn.ketoan.security.PermissionService;
import vn.ketoan.security.Role;
import vn.ketoan.tenant.TenantContext;
import vn.ketoan.user.AppUser;
import vn.ketoan.user.AppUserRepository;

/** Thành viên của công ty đang chọn (thêm người dùng có sẵn vào công ty, đổi vai trò, gỡ). */
@RestController
@RequestMapping("/api/company/members")
public class MemberController {

    public record MemberDto(UUID id, UUID userId, String username, String fullName, String role, String roleName) {
    }

    public record AddMemberRequest(@NotBlank(message = "Vui lòng nhập tên đăng nhập") @Size(max = 50) String username,
                                   @NotNull(message = "Vui lòng chọn vai trò") Role role) {
    }

    public record ChangeRoleRequest(@NotNull(message = "Vui lòng chọn vai trò") Role role) {
    }

    private final MembershipRepository memberships;
    private final AppUserRepository users;
    private final PermissionService permissions;
    private final AuditService audit;

    public MemberController(MembershipRepository memberships, AppUserRepository users, PermissionService permissions,
                            AuditService audit) {
        this.memberships = memberships;
        this.users = users;
        this.permissions = permissions;
        this.audit = audit;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<MemberDto> list() {
        UUID companyId = permissions.require(Permission.THANH_VIEN_QUAN_LY);
        return memberships.findByCompanyId(companyId).stream()
                .map(m -> users.findById(m.getUserId()).map(u -> dto(m, u)).orElse(null))
                .filter(java.util.Objects::nonNull)
                .sorted(Comparator.comparing(MemberDto::username))
                .toList();
    }

    @PostMapping
    @Transactional
    public MemberDto add(@Valid @RequestBody AddMemberRequest body) {
        UUID companyId = permissions.require(Permission.THANH_VIEN_QUAN_LY);
        String username = body.username().trim().toLowerCase(Locale.ROOT);
        AppUser user = users.findByUsername(username).filter(AppUser::isActive)
                .orElseThrow(() -> ApiException.badRequest("KHONG_CO_NGUOI_DUNG",
                        "Không tìm thấy người dùng đang hoạt động với tên đăng nhập này"));
        if (memberships.findByUserIdAndCompanyId(user.getId(), companyId).isPresent()) {
            throw ApiException.conflict("DA_LA_THANH_VIEN", "Người dùng đã là thành viên của công ty");
        }
        Membership m = new Membership(user.getId(), companyId, body.role());
        memberships.save(m);
        audit.log("THEM_THANH_VIEN", "membership", m.getId(),
                Map.of("taiKhoan", user.getUsername(), "vaiTro", m.getRole().name()));
        return dto(m, user);
    }

    @PutMapping("/{id}")
    @Transactional
    public MemberDto changeRole(@PathVariable UUID id, @Valid @RequestBody ChangeRoleRequest body) {
        UUID companyId = permissions.require(Permission.THANH_VIEN_QUAN_LY);
        Membership m = memberships.findByIdAndCompanyId(id, companyId).orElseThrow(ApiException::notFound);
        preventSelf(m);
        Role old = m.getRole();
        m.setRole(body.role());
        AppUser user = users.findById(m.getUserId()).orElseThrow(ApiException::notFound);
        audit.log("DOI_VAI_TRO", "membership", m.getId(),
                Map.of("taiKhoan", user.getUsername(), "cu", old.name(), "moi", m.getRole().name()));
        return dto(m, user);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public Map<String, Object> remove(@PathVariable UUID id) {
        UUID companyId = permissions.require(Permission.THANH_VIEN_QUAN_LY);
        Membership m = memberships.findByIdAndCompanyId(id, companyId).orElseThrow(ApiException::notFound);
        preventSelf(m);
        String username = users.findById(m.getUserId()).map(AppUser::getUsername).orElse("?");
        memberships.delete(m);
        audit.log("GO_THANH_VIEN", "membership", m.getId(), Map.of("taiKhoan", username, "vaiTro", m.getRole().name()));
        return Map.of("ok", true);
    }

    private void preventSelf(Membership m) {
        TenantContext.State me = permissions.current();
        if (m.getUserId().equals(me.userId())) {
            throw ApiException.badRequest("KHONG_TU_SUA", "Không thể tự đổi vai trò hoặc tự gỡ chính mình");
        }
    }

    private static MemberDto dto(Membership m, AppUser u) {
        return new MemberDto(m.getId(), u.getId(), u.getUsername(), u.getFullName(), m.getRole().name(),
                m.getRole().getDisplayName());
    }
}
