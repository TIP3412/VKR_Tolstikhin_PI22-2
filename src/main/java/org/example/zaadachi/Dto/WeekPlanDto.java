package org.example.zaadachi.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import java.util.List;

@Data
@AllArgsConstructor
public class WeekPlanDto {
    private String dayName;
    private String dayDate;
    private List<TaskResponseDto> tasks;
    private int taskCount;
    private String loadLevel; // LOW, MEDIUM, HIGH, OVERLOAD
}