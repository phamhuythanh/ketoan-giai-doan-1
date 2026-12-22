package vn.ketoan.auth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import vn.ketoan.audit.AuditService;
import vn.ketoan.common.ApiException;
import vn.ketoan.company.Company;
import vn.ketoan.company.CompanyRepository;
import vn.ketoan.company.Membership;
import vn.ketoan.company.MembershipRepository;
import vn.ketoan.security.Permission;
import vn.ketoan.security.PermissionService;
import vn.ketoan.security.Role;
import vn.ketoan.security.TenantFilter;
import vn.ketoan.tenant.TenantContext;
import vn.ketoan.user.AppUser;
import vn.ketoan.user.AppUserRepository;

/** Thông tin phiên làm việc: người dùng hiện tại, công ty đang chọn, đổi công ty. */
@RestController
public class SessionController {

    public record CompanyItem(UUID id, String code, String name, String role, String roleName) {
    }

    public record Me(UUID id, String username, String fullName, boolean systemAdmin, boolean mustChangePassword,
                     boolean totpEnabled, CompanyItem company, List<String> permissions, List<CompanyItem> companies) {
    }

    public record SelectCompanyRequest(@NotNull UUID companyId) {
    }

    public record RoleItem(String code, String name) {
    }

    private final AppUserRepository users;
    private final MembershipRepository memberships;
    private final CompanyRepository companies;
    private final PermissionService permissions;
    private final AuditService audit;

    public SessionController(AppUserRepository users, MembershipRepository memberships, CompanyRepository companies,
                             PermissionService permissions, AuditService audit) {
        this.users = users;
        this.memberships = memberships;
        this.companies = companies;
        this.permissions = permissions;
        this.audit = audit;
    }

    @GetMapping("/api/auth/me")
    @Transactional(readOnly = true)
    public Me me() {
        TenantContext.State state = permissions.current();
        AppUser user = users.findById(state.userId()).orElseThrow(ApiException::unauthorized);

        List<CompanyItem> list = new ArrayList<>();
        for (Membership m : memberships.findByUserId(user.getId())) {
            Optional<Company> c = companies.findById(m.getCompanyId());
            if (c.isPresent() && c.get().isActive()) {
                list.add(item(c.get(), m.getRole()));
            }
        }
        list.sort(Comparator.comparing(CompanyItem::code));

        CompanyItem current = null;
        List<String> perms = List.of();
        if (state.companyId() != null && state.role() != null) {
            current = list.stream().filter(i -> i.id().equals(state.companyId())).findFirst().orElse(null);
            perms = state.role().getPermissions().stream().map(Permission::name).sorted().toList();
        }
        return new Me(user.getId(), user.getUsername(), user.getFullName(), user.isSystemAdmin(),
                user.isMustChangePassword(), user.isTotpEnabled(), current, perms, list);
    }

    @PostMapping("/api/session/company")
    @Transactional
    public Map<String, Object> selectCompany(@Valid @RequestBody SelectCompanyRequest body, HttpServletRequest request) {
        TenantContext.State state = permissions.current();
        Membership membership = memberships.findByUserIdAndCompanyId(state.userId(), body.companyId())
                .orElseThrow(ApiException::forbidden);
        Company company = companies.findById(membership.getCompanyId())
                .filter(Company::isActive)
                .orElseThrow(ApiException::forbidden);
        request.getSession().setAttribute(TenantFilter.SESSION_COMPANY, company.getId());
        audit.logSystem("CHON_CONG_TY", state.userId(), state.username(), "company", company.getId(),
                Map.of("congTy", company.getCode()));
        return Map.of("ok", true);
    }

    @GetMapping("/api/meta/roles")
    public List<RoleItem> roles() {
        return java.util.Arrays.stream(Role.values()).map(r -> new RoleItem(r.name(), r.getDisplayName())).toList();
    }

    private static CompanyItem item(Company c, Role role) {
        return new CompanyItem(c.getId(), c.getCode(), c.getName(), role.name(), role.getDisplayName());
    }
}
