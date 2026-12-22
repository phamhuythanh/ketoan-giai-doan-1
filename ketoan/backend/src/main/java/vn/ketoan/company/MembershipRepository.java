package vn.ketoan.company;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MembershipRepository extends JpaRepository<Membership, UUID> {

    Optional<Membership> findByUserIdAndCompanyId(UUID userId, UUID companyId);

    Optional<Membership> findByIdAndCompanyId(UUID id, UUID companyId);

    List<Membership> findByUserId(UUID userId);

    List<Membership> findByCompanyId(UUID companyId);
}
