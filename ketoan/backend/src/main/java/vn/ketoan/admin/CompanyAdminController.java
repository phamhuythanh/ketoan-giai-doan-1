package vn.ketoan.admin;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.ketoan.audit.AuditService;
import vn.ketoan.common.ApiException;
import vn.ketoan.company.Company;
import vn.ketoan.company.CompanyRepository;
import vn.ketoan.company.Membership;
import vn.ketoan.company.MembershipRepository;
import vn.ketoan.security.PermissionService;
import vn.ketoan.security.Role;
import vn.ketoan.tenant.TenantContext;
import vn.ketoan.user.AppUser;
import vn.ketoan.user.AppUserRepository;

/** Quản trị hệ thống: danh mục công ty. */
@RestController
@RequestMapping("/api/admin/companies")
public class CompanyAdminController {

    public record CompanyDto(UUID id, String code, String name, String taxCode, String address, boolean active) {
        static CompanyDto of(Company c) {
            return new CompanyDto(c.getId(), c.getCode(), c.getName(), c.getTaxCode(), c.getAddress(), c.isActive());
        }
    }

    public record CreateCompanyRequest(
            @NotBlank(message = "Vui lòng nhập mã công ty")
            @Pattern(regexp = "[A-Za-z0-9_-]{2,20}", message = "Mã công ty 2-20 ký tự: chữ không dấu, số, _ hoặc -")
            String code,
            @NotBlank(message = "Vui lòng nhập tên công ty") @Size(max = 255) String name,
            @Pattern(regexp = "^$|[0-9]{10}(-[0-9]{3})?", message = "Mã số thuế gồm 10 số hoặc 10 số-3 số") String taxCode,
            @Size(max = 500) String address) {
    }

    public record UpdateCompanyRequest(
            @NotBlank(message = "Vui lòng nhập tên công ty") @Size(max = 255) String name,
            @Pattern(regexp = "^$|[0-9]{10}(-[0-9]{3})?", message = "Mã số thuế gồm 10 số hoặc 10 số-3 số") String taxCode,
            @Size(max = 500) String address,
            @NotNull Boolean active) {
    }

    /** Gán người dùng vào công ty (dùng để chỉ định người quản lý đầu tiên của công ty). */
    public record AssignMemberRequest(@NotBlank(message = "Vui lòng nhập tên đăng nhập") @Size(max = 50) String username,
                                      @NotNull(message = "Vui lòng chọn vai trò") Role role) {
    }

    private final CompanyRepository companies;
    private final MembershipRepository memberships;
    private final AppUserRepository users;
    private final PermissionService permissions;
    private final AuditService audit;

    public CompanyAdminController(CompanyRepository companies, MembershipRepository memberships, AppUserRepository users,
                                  PermissionService permissions, AuditService audit) {
        this.companies = companies;
        this.memberships = memberships;
        this.users = users;
        this.permissions = permissions;
        this.audit = audit;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<CompanyDto> list() {
        permissions.requireSystemAdmin();
        return companies.findAllByOrderByCodeAsc().stream().map(CompanyDto::of).toList();
    }

    @PostMapping
    @Transactional
    public CompanyDto create(@Valid @RequestBody CreateCompanyRequest body) {
        permissions.requireSystemAdmin();
        String code = body.code().trim().toUpperCase(Locale.ROOT);
        if (companies.existsByCode(code)) {
            throw ApiException.conflict("TRUNG_MA", "Mã công ty đã tồn tại");
        }
        Company company = new Company(code, body.name().trim(), blankToNull(body.taxCode()), blankToNull(body.address()));
        companies.save(company);
        log("TAO_CONG_TY", company);
        return CompanyDto.of(company);
    }

    @PutMapping("/{id}")
    @Transactional
    public CompanyDto update(@PathVariable UUID id, @Valid @RequestBody UpdateCompanyRequest body) {
        permissions.requireSystemAdmin();
        Company company = companies.findById(id).orElseThrow(ApiException::notFound);
        company.setName(body.name().trim());
        company.setTaxCode(blankToNull(body.taxCode()));
        company.setAddress(blankToNull(body.address()));
        company.setActive(body.active());
        log("SUA_CONG_TY", company);
        return CompanyDto.of(company);
    }

    @PostMapping("/{id}/members")
    @Transactional
    public Map<String, Object> assignMember(@PathVariable UUID id, @Valid @RequestBody AssignMemberRequest body) {
        permissions.requireSystemAdmin();
        Company company = companies.findById(id).orElseThrow(ApiException::notFound);
        String username = body.username().trim().toLowerCase(Locale.ROOT);
        AppUser user = users.findByUsername(username).filter(AppUser::isActive)
                .orElseThrow(() -> ApiException.badRequest("KHONG_CO_NGUOI_DUNG",
                        "Không tìm thấy người dùng đang hoạt động với tên đăng nhập này"));
        Membership membership = memberships.findByUserIdAndCompanyId(user.getId(), company.getId()).orElse(null);
        if (membership == null) {
            membership = new Membership(user.getId(), company.getId(), body.role());
            memberships.save(membership);
        } else {
            membership.setRole(body.role());
        }
        TenantContext.State s = permissions.current();
        audit.logSystem("GAN_THANH_VIEN", s.userId(), s.username(), "membership", membership.getId(),
                Map.of("congTy", company.getCode(), "taiKhoan", user.getUsername(), "vaiTro", body.role().name()));
        return Map.of("ok", true);
    }

    private void log(String action, Company c) {
        TenantContext.State s = permissions.current();
        audit.logSystem(action, s.userId(), s.username(), "company", c.getId(),
                Map.of("ma", c.getCode(), "ten", c.getName(), "hoatDong", c.isActive()));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
