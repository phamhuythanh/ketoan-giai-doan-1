package vn.ketoan.fiscal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Luôn lọc theo company_id (lớp bảo vệ 1). RLS trong CSDL là lớp bảo vệ 2.
 */
public interface FiscalYearRepository extends JpaRepository<FiscalYear, UUID> {

    List<FiscalYear> findByCompanyIdOrderByStartDateDesc(UUID companyId);

    Optional<FiscalYear> findByIdAndCompanyId(UUID id, UUID companyId);

    boolean existsByCompanyIdAndName(UUID companyId, String name);
}
