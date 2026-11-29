package edu.cit.abella.diladila.task;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long> {

    @Query("select t from Task t where t.project.id = :projectId")
    List<Task> findByProject(@Param("projectId") Long projectId);

    @Query("select t from Task t where t.id = :taskId and t.project.id = :projectId")
    Optional<Task> findInProject(@Param("taskId") Long taskId, @Param("projectId") Long projectId);

    @Query("select count(t) from Task t where t.project.id = :projectId")
    long countByProject(@Param("projectId") Long projectId);

    @Query("select count(t) from Task t where t.project.id = :projectId and t.status = :status")
    long countByProjectAndStatus(@Param("projectId") Long projectId, @Param("status") TaskStatus status);

    @Query("select count(t) from Task t where t.project.id = :projectId and t.owner.id = :ownerId")
    long countByProjectAndOwner(@Param("projectId") Long projectId, @Param("ownerId") Long ownerId);
}
