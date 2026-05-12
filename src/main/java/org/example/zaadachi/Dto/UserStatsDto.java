package org.example.zaadachi.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class UserStatsDto {
    private Long id;
    private String username;
    private String role;
    private long completedTasks;
    private long inProgressTasks;
}