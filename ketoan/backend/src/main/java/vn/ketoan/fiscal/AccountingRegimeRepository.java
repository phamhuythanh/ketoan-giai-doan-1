package vn.ketoan.fiscal;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountingRegimeRepository extends JpaRepository<AccountingRegime, String> {

    List<AccountingRegime> findAllByOrderBySortOrderAsc();
}
