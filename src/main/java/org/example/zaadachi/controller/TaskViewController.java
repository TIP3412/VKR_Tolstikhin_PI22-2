package org.example.zaadachi.controller;

import lombok.RequiredArgsConstructor;
import org.example.zaadachi.Dto.TaskCreateDto;
import org.example.zaadachi.Dto.TaskResponseDto;
import org.example.zaadachi.Dto.TaskUpdateDto;
import org.example.zaadachi.Dto.WeekPlanDto;
import org.example.zaadachi.entity.Task;
import org.example.zaadachi.entity.User;
import org.example.zaadachi.enums.TaskStatus;
import org.example.zaadachi.repository.TaskRepository;
import org.example.zaadachi.service.TaskService;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/tasks")
@RequiredArgsConstructor
public class TaskViewController {

    private final TaskService taskService;
    private final TaskRepository taskRepository;

    @GetMapping("/my")
    @PreAuthorize("hasAnyRole('ROLE_USER', 'ROLE_EXECUTOR', 'ROLE_ADMIN')")
    public String getMyTasks(Model model) {
        List<TaskResponseDto> tasks = taskService.getMyTasks();
        model.addAttribute("tasks", tasks);
        return "tasks/my-tasks";
    }

    @GetMapping("/my/active")
    @PreAuthorize("hasAnyRole('ROLE_USER', 'ROLE_EXECUTOR', 'ROLE_ADMIN')")
    public String getMyActiveTasks(Model model) {
        List<TaskResponseDto> tasks = taskService.getMyActiveTasks();
        model.addAttribute("tasks", tasks);
        return "tasks/my-active-tasks";
    }

    @GetMapping("/create")
    @PreAuthorize("hasAnyRole('ROLE_USER', 'ROLE_ADMIN')")
    public String showCreateForm(Model model) {
        model.addAttribute("taskDto", new TaskCreateDto());
        return "tasks/create";
    }

    @PostMapping("/create")
    @PreAuthorize("hasAnyRole('ROLE_USER', 'ROLE_ADMIN')")
    public String createTask(@ModelAttribute TaskCreateDto dto, RedirectAttributes redirectAttributes) {
        taskService.createTask(dto);
        redirectAttributes.addFlashAttribute("successMessage", "Задача создана");
        return "redirect:/tasks/my";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize("hasAnyRole('ROLE_USER', 'ROLE_EXECUTOR', 'ROLE_ADMIN')")
    public String showEditForm(@PathVariable Long id, Model model) {
        Task task = taskService.getTaskById(id);
        TaskUpdateDto dto = new TaskUpdateDto(
                task.getDescription(),
                task.getDeadline(),
                task.getStatus(),
                null
        );
        model.addAttribute("taskDto", dto);
        model.addAttribute("taskId", id);
        return "tasks/edit";
    }

    @PostMapping("/{id}/edit")
    @PreAuthorize("hasAnyRole('ROLE_USER', 'ROLE_EXECUTOR', 'ROLE_ADMIN')")
    public String updateTask(@PathVariable Long id, @ModelAttribute TaskUpdateDto dto, RedirectAttributes redirectAttributes) {
        taskService.updateTask(id, dto);
        redirectAttributes.addFlashAttribute("successMessage", "Задача обновлена");
        return "redirect:/tasks/my";
    }

    @GetMapping("/executor/unassigned-active")
    @PreAuthorize("hasAnyRole('ROLE_EXECUTOR', 'ROLE_ADMIN')")
    public String getUnassignedActiveTasks(Model model) {
        List<TaskResponseDto> tasks = taskService.getUnassignedActiveTasks();
        model.addAttribute("tasks", tasks);
        return "tasks/executor-unassigned";
    }

    @GetMapping("/executor/my-completed")
    @PreAuthorize("hasAnyRole('ROLE_EXECUTOR', 'ROLE_ADMIN')")
    public String getMyCompletedTasks(Model model) {
        List<TaskResponseDto> tasks = taskService.getMyCompletedTasks();
        model.addAttribute("tasks", tasks);
        return "tasks/executor-completed";
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public String adminAssignTask(@PathVariable Long id, @RequestParam String assigneeUsername, RedirectAttributes redirectAttributes) {
        taskService.adminAssignTask(id, assigneeUsername);
        redirectAttributes.addFlashAttribute("successMessage", "Задача назначена пользователю " + assigneeUsername);
        return "redirect:/tasks/admin/all";
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public String adminDeleteTask(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        taskService.adminDeleteTask(id);
        redirectAttributes.addFlashAttribute("successMessage", "Задача удалена");
        return "redirect:/tasks/admin/all";
    }

    @GetMapping("/admin/all")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public String getAllTasksPageable(@RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "20") int size,
                                      Model model) {
        Page<TaskResponseDto> tasksPage = taskService.getAllTasksPageable(page, size);
        model.addAttribute("tasksPage", tasksPage);
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", tasksPage.getTotalPages());
        return "tasks/admin-all";
    }

    @PostMapping("/admin/auto-distribute")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public String autoDistributeTasks(RedirectAttributes redirectAttributes) {
        taskService.autoDistributeTasks();
        redirectAttributes.addFlashAttribute("successMessage", "Задачи распределены автоматически");
        return "redirect:/tasks/admin/all";
    }

    @PostMapping("/admin/distribute-selected")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    @ResponseBody
    public ResponseEntity<?> distributeSelectedTasks(@RequestBody List<Long> taskIds) {
        taskService.autoDistributeSelectedTasks(taskIds);
        return ResponseEntity.ok(Map.of("message", "Задачи распределены"));
    }

    @GetMapping("/archive")
    @PreAuthorize("hasAnyRole('ROLE_USER', 'ROLE_EXECUTOR', 'ROLE_ADMIN')")
    public String getArchive(Model model) {
        List<TaskResponseDto> tasks = taskService.getArchiveTasks();
        model.addAttribute("tasks", tasks);
        return "tasks/archive";
    }

    @PostMapping("/{id}/take")
    @PreAuthorize("hasAnyRole('ROLE_EXECUTOR', 'ROLE_ADMIN')")
    public String takeTask(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            taskService.assignToMyself(id);
            redirectAttributes.addFlashAttribute("successMessage", "Задача взята в работу");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/tasks/my/active";
    }

    @GetMapping("/planner")
    @PreAuthorize("hasAnyRole('ROLE_EXECUTOR', 'ROLE_ADMIN')")
    public String getPlanner(Model model) {
        List<WeekPlanDto> weekPlan = taskService.getWeeklyPlan();
        model.addAttribute("weekPlan", weekPlan);

        // Статистика
        User current = taskService.getCurrentUserForStats();
        long totalTasks = taskRepository.countByAssigneeId(current.getId());
        long completedTasks = taskRepository.countByAssigneeIdAndStatus(current.getId(), TaskStatus.COMPLETED);
        long inProgressTasks = taskRepository.countByAssigneeIdAndStatus(current.getId(), TaskStatus.IN_PROGRESS);

        model.addAttribute("totalTasks", totalTasks);
        model.addAttribute("completedTasks", completedTasks);
        model.addAttribute("inProgressTasks", inProgressTasks);

        return "tasks/planner";
    }

    @PutMapping("/{id}/move-deadline")
    @PreAuthorize("hasAnyRole('ROLE_EXECUTOR', 'ROLE_ADMIN')")
    @ResponseBody
    public ResponseEntity<?> moveTaskDeadline(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String dateStr = body.get("deadline");
        // dateStr = "2026-05-15T23:59:00"
        LocalDateTime newDeadline = LocalDateTime.parse(dateStr);
        taskService.updateTaskDeadline(id, newDeadline);
        return ResponseEntity.ok(Map.of("message", "ok"));
    }

    @GetMapping("/estimation")
    @PreAuthorize("hasAnyRole('ROLE_EXECUTOR', 'ROLE_ADMIN')")
    public String getEstimation(Model model) {
        List<TaskResponseDto> tasks = taskService.getUnestimatedTasks();
        model.addAttribute("tasks", tasks);
        return "tasks/estimation";
    }

    @PostMapping("/{id}/estimate")
    @PreAuthorize("hasAnyRole('ROLE_EXECUTOR', 'ROLE_ADMIN')")
    public String setEstimate(@PathVariable Long id, @RequestParam Double hours, RedirectAttributes redirectAttributes) {
        taskService.setEstimatedHours(id, hours);
        redirectAttributes.addFlashAttribute("successMessage", "Оценка сохранена");
        return "redirect:/tasks/estimation";
    }
    @PutMapping("/{id}/reset-schedule")
    @PreAuthorize("hasAnyRole('ROLE_EXECUTOR', 'ROLE_ADMIN')")
    @ResponseBody
    public ResponseEntity<?> resetSchedule(@PathVariable Long id) {
        taskService.resetTaskSchedule(id);
        return ResponseEntity.ok(Map.of("message", "ok"));
    }
}