package edu.cit.abella.diladila.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByRole(Role role);

    List<AppUser> findAllByOrderByCreatedAtDesc();

    Page<AppUser> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
