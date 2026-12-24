package lk.acpt.clamEase_Backend.repo;

import lk.acpt.clamEase_Backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepo extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByNic(String nic);

    boolean existsByEmail(String email);
}
