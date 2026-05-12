package org.example.zaadachi.repository;

import org.example.zaadachi.entity.Task;
import org.example.zaadachi.enums.TaskStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;


public interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findByAuthorId(Long authorId);
    List<Task> findByAuthorIdAndStatus(Long authorId, TaskStatus status);
    List<Task> findByStatusAndAssigneeIsNull(TaskStatus status);
    List<Task> findByAssigneeIdAndStatus(Long assigneeId, TaskStatus status);
    List<Task> findByAssigneeId(Long assigneeId);

    long countByAssigneeIdAndStatusIn(Long id, List<TaskStatus> activeStatuses);
    long countByAssigneeId(Long assigneeId);
    List<Task> findByAuthorIdAndStatusIn(Long id, List<TaskStatus> activeStatuses);

    List<Task> findByAuthorIdAndStatusAndAssigneeIsNull(Long authorId, TaskStatus status);

    Page<Task> findByAssigneeIsNull(Pageable pageable);

    List<Task> findByStatusIn(List<TaskStatus> statuses);

    long countByAssigneeIdAndStatus(Long assigneeId, TaskStatus status);

    @Query("SELECT t FROM Task t WHERE t.status IN :statuses")
    Page<Task> findTasksByStatuses(@Param("statuses") List<TaskStatus> statuses, Pageable pageable);
}

