package com.memex.document.auth;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);

    long countByRole(Role role);

    long countByRoleAndDisabledFalse(Role role);

    long countByDisabledTrue();

    List<User> findAllByOrderByCreatedAtDesc();
}
