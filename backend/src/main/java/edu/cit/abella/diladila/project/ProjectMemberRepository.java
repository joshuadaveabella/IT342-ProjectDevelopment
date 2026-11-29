package edu.cit.abella.diladila.project;

import edu.cit.abella.diladila.user.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, Long> {

    @Query("select m from ProjectMember m where m.project.id = :projectId and m.user.id = :userId")
    Optional<ProjectMember> findMembership(@Param("projectId") Long projectId, @Param("userId") Long userId);

    @Query("select m from ProjectMember m where m.project.id = :projectId order by m.joinedAt asc")
    List<ProjectMember> findByProject(@Param("projectId") Long projectId);

    @Query("select m from ProjectMember m where m.user.id = :userId")
    List<ProjectMember> findByUser(@Param("userId") Long userId);

    @Query("select count(m) from ProjectMember m where m.project.id = :projectId and m.role = :role")
    long countByProjectAndRole(@Param("projectId") Long projectId, @Param("role") Role role);

    @Query("select count(m) from ProjectMember m where m.project.id = :projectId")
    long countByProject(@Param("projectId") Long projectId);
}
