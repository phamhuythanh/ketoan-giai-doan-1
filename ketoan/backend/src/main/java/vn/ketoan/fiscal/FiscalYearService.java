package vn.ketoan.fiscal;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.ketoan.audit.AuditService;
import vn.ketoan.common.ApiException;

/**
 * Quy tắc năm tài chính:
 * - Tối đa 15 tháng (năm đầu / năm cuối có thể dài hơn 12 tháng), không chồng ngày với năm khác.
 * - Chế độ kế toán phải hợp lệ cho ngày bắt đầu năm (TT200 chỉ cho năm bắt đầu trước 01/01/2026,
 *   TT99 cho năm bắt đầu từ 01/01/2026). Mỗi năm dùng nhất quán một chế độ.
 * - Năm đã khóa sổ thì không sửa được.
 */
@Service
public class FiscalYearService {

    private final FiscalYearRepository years;
    private final AccountingRegimeRepository regimes;
    private final AuditService audit;

    public FiscalYearService(FiscalYearRepository years, AccountingRegimeRepository regimes, AuditService audit) {
        this.years = years;
        this.regimes = regimes;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<FiscalYear> list(UUID companyId) {
        return years.findByCompanyIdOrderByStartDateDesc(companyId);
    }

    @Transactional
    public FiscalYear create(UUID companyId, String rawName, LocalDate start, LocalDate end, String regimeCode) {
        String name = rawName.trim();
        if (!end.isAfter(start)) {
            throw ApiException.badRequest("NGAY_KHONG_HOP_LE", "Ngày kết thúc phải sau ngày bắt đầu");
        }
        if (!end.isBefore(start.plusMonths(15))) {
            throw ApiException.badRequest("NAM_QUA_DAI", "Năm tài chính không được dài quá 15 tháng");
        }
        checkRegime(regimeCode, start);
        if (years.existsByCompanyIdAndName(companyId, name)) {
            throw ApiException.conflict("TRUNG_TEN", "Tên năm tài chính đã tồn tại");
        }
        for (FiscalYear other : years.findByCompanyIdOrderByStartDateDesc(companyId)) {
            if (!other.getStartDate().isAfter(end) && !start.isAfter(other.getEndDate())) {
                throw ApiException.conflict("CHONG_NGAY", "Khoảng ngày bị chồng với năm tài chính " + other.getName());
            }
        }
        FiscalYear year = new FiscalYear(companyId, name, start, end, regimeCode);
        years.save(year);
        audit.log("TAO_NAM_TAI_CHINH", "fiscal_year", year.getId(), Map.of(
                "ten", name, "tuNgay", start.toString(), "denNgay", end.toString(), "cheDo", regimeCode));
        return year;
    }

    @Transactional
    public FiscalYear update(UUID companyId, UUID id, String rawName, String regimeCode) {
        FiscalYear year = years.findByIdAndCompanyId(id, companyId).orElseThrow(ApiException::notFound);
        requireOpen(year);
        String name = rawName.trim();
        if (!name.equals(year.getName()) && years.existsByCompanyIdAndName(companyId, name)) {
            throw ApiException.conflict("TRUNG_TEN", "Tên năm tài chính đã tồn tại");
        }
        checkRegime(regimeCode, year.getStartDate());
        // Giai đoạn 2: khi đã có chứng từ ghi sổ trong năm thì không cho đổi chế độ kế toán.
        String oldRegime = year.getRegimeCode();
        year.setName(name);
        year.setRegimeCode(regimeCode);
        audit.log("SUA_NAM_TAI_CHINH", "fiscal_year", year.getId(),
                Map.of("ten", name, "cheDoCu", oldRegime, "cheDoMoi", regimeCode));
        return year;
    }

    @Transactional
    public FiscalYear setStatus(UUID companyId, UUID id, FiscalYear.Status status) {
        FiscalYear year = years.findByIdAndCompanyId(id, companyId).orElseThrow(ApiException::notFound);
        if (year.getStatus() == status) {
            return year;
        }
        year.setStatus(status);
        audit.log(status == FiscalYear.Status.CLOSED ? "KHOA_SO" : "MO_SO", "fiscal_year", year.getId(),
                Map.of("ten", year.getName()));
        return year;
    }

    private void checkRegime(String regimeCode, LocalDate start) {
        AccountingRegime regime = regimes.findById(regimeCode)
                .orElseThrow(() -> ApiException.badRequest("CHE_DO_KHONG_HOP_LE", "Chế độ kế toán không hợp lệ"));
        if (!regime.appliesToYearStarting(start)) {
            throw ApiException.badRequest("CHE_DO_KHONG_AP_DUNG", regime.getLegalBasis()
                    + " không áp dụng cho năm tài chính bắt đầu ngày " + start
                    + ". TT200 dùng cho năm bắt đầu trước 01/01/2026; TT99 dùng cho năm bắt đầu từ 01/01/2026.");
        }
    }

    private static void requireOpen(FiscalYear year) {
        if (year.getStatus() == FiscalYear.Status.CLOSED) {
            throw ApiException.conflict("DA_KHOA_SO", "Năm tài chính đã khóa sổ, mở sổ trước khi sửa");
        }
    }
}
