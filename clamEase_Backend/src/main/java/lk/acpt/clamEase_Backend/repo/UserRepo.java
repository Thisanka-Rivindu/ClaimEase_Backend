package lk.acpt.clamEase_Backend.repo;

import lk.acpt.clamEase_Backend.entity.User;
import lk.acpt.clamEase_Backend.entity.enums.Role;
import lk.acpt.clamEase_Backend.entity.enums.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepo extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByNic(String nic);

    boolean existsByEmail(String email);

    /** The search text must be lower-case. An empty text matches everyone. */
    @Query("""
            select u from User u
            where (:role is null or u.role = :role)
              and (:status is null or u.status = :status)
              and (lower(u.fullName) like concat('%', :search, '%')
                or lower(u.email) like concat('%', :search, '%')
                or lower(u.nic) = :search)
            """)
    Page<User> search(@Param("role") Role role, @Param("status") UserStatus status, @Param("search") String search,
                      Pageable pageable);
}
