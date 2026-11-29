package edu.cit.abella.diladila.project;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProjectInvitationRepository extends JpaRepository<ProjectInvitation, Long> {

    @Query("select i from ProjectInvitation i where i.project.id = :projectId and i.email = :email")
    Optional<ProjectInvitation> findByProjectAndEmail(@Param("projectId") Long projectId, @Param("email") String email);

    @Query("select i from ProjectInvitation i where i.project.id = :projectId order by i.createdAt desc")
    List<ProjectInvitation> findByProject(@Param("projectId") Long projectId);

    @Query("select i from ProjectInvitation i where i.email = :email")
    List<ProjectInvitation> findByEmailAddress(@Param("email") String email);
}
