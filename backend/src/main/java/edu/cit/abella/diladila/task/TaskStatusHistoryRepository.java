package edu.cit.abella.diladila.task;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TaskStatusHistoryRepository extends JpaRepository<TaskStatusHistory, Long> {

    @Query("select h from TaskStatusHistory h where h.task.id = :taskId order by h.changedAt asc, h.id asc")
    List<TaskStatusHistory> findByTask(@Param("taskId") Long taskId);

    @Modifying
    @Query("delete from TaskStatusHistory h where h.task.id = :taskId")
    void deleteByTask(@Param("taskId") Long taskId);
}
