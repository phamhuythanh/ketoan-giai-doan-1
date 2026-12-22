package vn.ketoan.fiscal;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import vn.ketoan.security.Permission;
import vn.ketoan.security.PermissionService;

@RestController
public class FiscalYearController {

    public record RegimeDto(String code, String name, String legalBasis, LocalDate yearStartFrom, LocalDate yearStartTo) {
    }

    public record FiscalYearDto(UUID id, String name, LocalDate startDate, LocalDate endDate, String regimeCode,
                                String status, Long version) {
        static FiscalYearDto of(FiscalYear y) {
            return new FiscalYearDto(y.getId(), y.getName(), y.getStartDate(), y.getEndDate(), y.getRegimeCode(),
                    y.getStatus().name(), y.getVersion());
        }
    }

    public record CreateRequest(@NotBlank(message = "Vui lòng nhập tên năm") @Size(max = 20) String name,
                                @NotNull(message = "Vui lòng nhập ngày bắt đầu") LocalDate startDate,
                                @NotNull(message = "Vui lòng nhập ngày kết thúc") LocalDate endDate,
                                @NotBlank(message = "Vui lòng chọn chế độ kế toán") @Size(max = 10) String regimeCode) {
    }

    public record UpdateRequest(@NotBlank(message = "Vui lòng nhập tên năm") @Size(max = 20) String name,
                                @NotBlank(message = "Vui lòng chọn chế độ kế toán") @Size(max = 10) String regimeCode) {
    }

    private final FiscalYearService service;
    private final AccountingRegimeRepository regimes;
    private final PermissionService permissions;

    public FiscalYearController(FiscalYearService service, AccountingRegimeRepository regimes,
                                PermissionService permissions) {
        this.service = service;
        this.regimes = regimes;
        this.permissions = permissions;
    }

    @GetMapping("/api/accounting-regimes")
    @Transactional(readOnly = true)
    public List<RegimeDto> regimes() {
        permissions.current();
        return regimes.findAllByOrderBySortOrderAsc().stream()
                .map(r -> new RegimeDto(r.getCode(), r.getName(), r.getLegalBasis(), r.getYearStartFrom(),
                        r.getYearStartTo()))
                .toList();
    }

    @GetMapping("/api/fiscal-years")
    public List<FiscalYearDto> list() {
        UUID companyId = permissions.require(Permission.NAM_TAI_CHINH_XEM);
        return service.list(companyId).stream().map(FiscalYearDto::of).toList();
    }

    @PostMapping("/api/fiscal-years")
    public FiscalYearDto create(@Valid @RequestBody CreateRequest body) {
        UUID companyId = permissions.require(Permission.NAM_TAI_CHINH_SUA);
        return FiscalYearDto.of(service.create(companyId, body.name(), body.startDate(), body.endDate(),
                body.regimeCode()));
    }

    @PutMapping("/api/fiscal-years/{id}")
    public FiscalYearDto update(@PathVariable UUID id, @Valid @RequestBody UpdateRequest body) {
        UUID companyId = permissions.require(Permission.NAM_TAI_CHINH_SUA);
        return FiscalYearDto.of(service.update(companyId, id, body.name(), body.regimeCode()));
    }

    @PostMapping("/api/fiscal-years/{id}/close")
    public FiscalYearDto close(@PathVariable UUID id) {
        UUID companyId = permissions.require(Permission.KHOA_SO);
        return FiscalYearDto.of(service.setStatus(companyId, id, FiscalYear.Status.CLOSED));
    }

    @PostMapping("/api/fiscal-years/{id}/reopen")
    public FiscalYearDto reopen(@PathVariable UUID id) {
        UUID companyId = permissions.require(Permission.KHOA_SO);
        return FiscalYearDto.of(service.setStatus(companyId, id, FiscalYear.Status.OPEN));
    }
}
