package lk.acpt.clamEase_Backend.repo;

import lk.acpt.clamEase_Backend.entity.Policy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PolicyRepo extends JpaRepository<Policy, Long>, JpaSpecificationExecutor<Policy> {

    boolean existsByPolicyNumber(String policyNumber);

    @Override
    @EntityGraph(attributePaths = {"vehicle", "policyholder"})
    Page<Policy> findAll(Specification<Policy> specification, Pageable pageable);
}
