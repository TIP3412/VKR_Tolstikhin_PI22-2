package org.example.zaadachi.Dto;

import org.example.zaadachi.enums.TaskPriority;
import org.example.zaadachi.enums.TaskType;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskCreateDto {
    private String description;
    private TaskPriority priority;
    private TaskType type;
}