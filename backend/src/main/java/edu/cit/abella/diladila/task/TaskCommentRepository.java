package edu.cit.abella.diladila.task;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TaskCommentRepository extends JpaRepository<TaskComment, Long> {

    @Query("select c from TaskComment c where c.task.id = :taskId order by c.createdAt asc, c.id asc")
    List<TaskComment> findByTask(@Param("taskId") Long taskId);

    @Query("select c from TaskComment c where c.id = :commentId and c.task.id = :taskId")
    Optional<TaskComment> findInTask(@Param("commentId") Long commentId, @Param("taskId") Long taskId);

    @Query("select c from TaskComment c where c.task.project.id = :projectId and c.decision = true "
            + "order by c.createdAt desc, c.id desc")
    List<TaskComment> findDecisions(@Param("projectId") Long projectId);

    @Modifying
    @Query("delete from TaskComment c where c.task.id = :taskId")
    void deleteByTask(@Param("taskId") Long taskId);
}
