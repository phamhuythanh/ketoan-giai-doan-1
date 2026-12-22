package vn.ketoan.company;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<Company, UUID> {

    boolean existsByCode(String code);

    List<Company> findAllByOrderByCodeAsc();
}
