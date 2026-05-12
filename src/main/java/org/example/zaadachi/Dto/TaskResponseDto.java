package org.example.zaadachi.Dto;

import org.example.zaadachi.enums.TaskPriority;
import org.example.zaadachi.enums.TaskStatus;
import org.example.zaadachi.enums.TaskType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskResponseDto {
    private Long id;
    private String description;
    private TaskStatus status;
    private TaskPriority priority;
    private TaskType type;
    private LocalDateTime deadline;
    private String authorUsername;
    private String assigneeUsername;
    private Double estimatedHours;
    private LocalDate scheduledDate;
}