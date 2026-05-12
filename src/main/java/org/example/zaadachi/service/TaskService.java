package org.example.zaadachi.service;

import lombok.extern.slf4j.Slf4j;
import org.example.zaadachi.Dto.TaskCreateDto;
import org.example.zaadachi.Dto.TaskResponseDto;
import org.example.zaadachi.Dto.TaskUpdateDto;
import org.example.zaadachi.Dto.WeekPlanDto;
import org.example.zaadachi.entity.Task;
import org.example.zaadachi.entity.User;
import org.example.zaadachi.enums.TaskPriority;
import org.example.zaadachi.enums.TaskStatus;
import lombok.RequiredArgsConstructor;
import org.example.zaadachi.enums.UserRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.example.zaadachi.repository.TaskRepository;
import org.example.zaadachi.repository.UserRepository;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TaskService {
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;

    private User getCurrentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    public Task createTask(TaskCreateDto dto) {
        User author = getCurrentUser();
        Task task = new Task();
        task.setDescription(dto.getDescription());
        task.setPriority(dto.getPriority());
        task.setType(dto.getType());
        task.setAuthor(author);
        task.setStatus(TaskStatus.ACTIVE);
        LocalDateTime now = LocalDateTime.now();
        switch (dto.getPriority()) {
            case HIGH -> task.setDeadline(now.plusDays(1));
            case MEDIUM -> task.setDeadline(now.plusDays(3));
            case LOW -> task.setDeadline(now.plusDays(7));
            default -> task.setDeadline(now.plusDays(7));
        }
        return taskRepository.save(task);
    }

    public Task updateTask(Long taskId, TaskUpdateDto dto) {
        User current = getCurrentUser();
        Task task = taskRepository.findById(taskId).orElseThrow();

        boolean isOwner = task.getAuthor().getId().equals(current.getId());
        boolean isAssignee = task.getAssignee() != null && task.getAssignee().getId().equals(current.getId());
        boolean isAdmin = current.getRole().equals(UserRole.ROLE_ADMIN);

        if (!isOwner && !isAssignee && !isAdmin) {
            throw new AccessDeniedException("No access to this task");
        }

        if (dto.getDescription() != null) task.setDescription(dto.getDescription());
        if (dto.getDeadline() != null) task.setDeadline(dto.getDeadline());
        if (dto.getStatus() != null && (isAssignee || isAdmin)) task.setStatus(dto.getStatus());

        return taskRepository.save(task);
    }

    public List<TaskResponseDto> getMyTasks() {
        User current = getCurrentUser();
        List<Task> tasks;
        if (current.getRole().equals(UserRole.ROLE_EXECUTOR)) {
            tasks = taskRepository.findByAssigneeId(current.getId());
        } else {
            tasks = taskRepository.findByAuthorId(current.getId());
        }
        return toDTO(tasks);
    }

    public List<TaskResponseDto> getMyActiveTasks() {
        User current = getCurrentUser();
        List<Task> tasks;
        if (current.getRole().equals(UserRole.ROLE_USER)) {
            tasks = taskRepository.findByAuthorIdAndStatusIn(current.getId(),
                    Arrays.asList(TaskStatus.ACTIVE, TaskStatus.IN_PROGRESS));
        } else {
            tasks = taskRepository.findByStatusIn(
                    Arrays.asList(TaskStatus.ACTIVE, TaskStatus.IN_PROGRESS));
        }
        return toDTO(tasks);
    }

    public List<TaskResponseDto> getUnassignedActiveTasks() {
        return toDTO(taskRepository.findByStatusAndAssigneeIsNull(TaskStatus.ACTIVE));
    }

    public List<TaskResponseDto> getMyCompletedTasks() {
        return toDTO(taskRepository.findByAssigneeIdAndStatus(getCurrentUser().getId(), TaskStatus.COMPLETED));
    }

    public Task assignToMyself(Long taskId) {
        User executor = getCurrentUser();
        if (!executor.getRole().equals(UserRole.ROLE_EXECUTOR) && !executor.getRole().equals(UserRole.ROLE_ADMIN)) {
            throw new AccessDeniedException("Только исполнители могут брать задачи");
        }
        Task task = taskRepository.findById(taskId).orElseThrow();
        if (task.getAssignee() != null) throw new IllegalStateException("Задача уже назначена");
        if (task.getStatus() != TaskStatus.ACTIVE) throw new IllegalStateException("Только активные задачи можно брать");
        task.setAssignee(executor);
        task.setStatus(TaskStatus.IN_PROGRESS);
        return taskRepository.save(task);
    }

    public Task adminAssignTask(Long taskId, String assigneeUsername) {
        User assignee = userRepository.findByUsername(assigneeUsername)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + assigneeUsername));
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Task not found: " + taskId));
        task.setAssignee(assignee);
        if (task.getStatus() == TaskStatus.ACTIVE) {
            task.setStatus(TaskStatus.IN_PROGRESS);
        }
        return taskRepository.save(task);
    }

    public void adminDeleteTask(Long taskId) {
        if (!taskRepository.existsById(taskId)) {
            throw new IllegalArgumentException("Task not found: " + taskId);
        }
        taskRepository.deleteById(taskId);
    }

    public Page<TaskResponseDto> getAllTasksPageable(int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<Task> taskPage = taskRepository.findTasksByStatuses(
                Arrays.asList(TaskStatus.ACTIVE), pageable);

        return taskPage.map(t -> {
            String assignee = t.getAssignee() != null ? t.getAssignee().getUsername() : null;
            return new TaskResponseDto(
                    t.getId(), t.getDescription(), t.getStatus(), t.getPriority(), t.getType(),
                    t.getDeadline(), t.getAuthor().getUsername(), assignee,
                    t.getEstimatedHours(), t.getScheduledDate()
            );
        });
    }

    public void autoDistributeTasks() {
        List<Task> unassignedTasks = taskRepository.findByStatusAndAssigneeIsNull(TaskStatus.ACTIVE);
        if (unassignedTasks.isEmpty()) return;
        List<User> executors = userRepository.findByRole(UserRole.ROLE_EXECUTOR);
        if (executors.isEmpty()) throw new RuntimeException("No executors available");
        List<TaskStatus> activeStatuses = Arrays.asList(TaskStatus.ACTIVE, TaskStatus.IN_PROGRESS);
        Map<User, Integer> executorLoad = new HashMap<>();

        for (User executor : executors) {
            long count = taskRepository.countByAssigneeIdAndStatusIn(executor.getId(), activeStatuses);
            executorLoad.put(executor, (int) count);
        }

        List<User> sortedExecutors = executorLoad.entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .toList();

        int executorIndex = 0;
        for (Task task : unassignedTasks) {
            User chosenExecutor = sortedExecutors.get(executorIndex);
            task.setAssignee(chosenExecutor);
            task.setStatus(TaskStatus.IN_PROGRESS);
            taskRepository.save(task);
            executorIndex++;
            if (executorIndex >= sortedExecutors.size()) executorIndex = 0;
        }
    }

    public Task getTaskById(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Task not found: " + id));
    }

    public void autoDistributeSelectedTasks(List<Long> taskIds) {
        List<Task> tasks = taskRepository.findAllById(taskIds);
        List<User> executors = userRepository.findByRole(UserRole.ROLE_EXECUTOR);
        if (executors.isEmpty()) throw new RuntimeException("No executors available");

        List<TaskStatus> activeStatuses = Arrays.asList(TaskStatus.ACTIVE, TaskStatus.IN_PROGRESS);
        Map<User, Integer> executorLoad = new HashMap<>();
        for (User executor : executors) {
            long count = taskRepository.countByAssigneeIdAndStatusIn(executor.getId(), activeStatuses);
            executorLoad.put(executor, (int) count);
        }

        List<User> sortedExecutors = executorLoad.entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .toList();

        int executorIndex = 0;
        for (Task task : tasks) {
            if (task.getAssignee() != null) continue;
            User chosenExecutor = sortedExecutors.get(executorIndex);
            task.setAssignee(chosenExecutor);
            task.setStatus(TaskStatus.IN_PROGRESS);
            taskRepository.save(task);
            executorIndex++;
            if (executorIndex >= sortedExecutors.size()) executorIndex = 0;
        }
    }

    public List<TaskResponseDto> getArchiveTasks() {
        User current = getCurrentUser();
        List<Task> tasks;
        if (current.getRole().equals(UserRole.ROLE_ADMIN)) {
            tasks = taskRepository.findAll();
        } else if (current.getRole().equals(UserRole.ROLE_EXECUTOR)) {
            tasks = taskRepository.findByAssigneeId(current.getId());
        } else {
            tasks = taskRepository.findByAuthorId(current.getId());
        }
        return toDTO(tasks);
    }

    // ==================== ПЛАНИРОВЩИК ====================

    public List<WeekPlanDto> getWeeklyPlan() {
        User current = getCurrentUser();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime weekStart = now.with(DayOfWeek.MONDAY).withHour(0).withMinute(0).withSecond(0);
        LocalDateTime weekEnd = weekStart.plusDays(7);

        List<Task> myTasks = taskRepository.findByAssigneeId(current.getId())
                .stream()
                .filter(t -> t.getDeadline() != null && !t.getDeadline().isBefore(weekStart) && !t.getDeadline().isAfter(weekEnd))
                .collect(Collectors.toList());

        // Разделяем: ручные и авто
        List<Task> manualTasks = myTasks.stream()
                .filter(t -> t.getScheduledDate() != null)
                .collect(Collectors.toList());
        List<Task> autoTasks = myTasks.stream()
                .filter(t -> t.getScheduledDate() == null)
                .collect(Collectors.toList());

        Map<LocalDate, List<Task>> tasksByDay = new LinkedHashMap<>();
        Map<LocalDate, Double> dailyHours = new LinkedHashMap<>();

        for (int i = 0; i < 7; i++) {
            LocalDate day = weekStart.toLocalDate().plusDays(i);
            tasksByDay.put(day, new ArrayList<>());
            dailyHours.put(day, 0.0);
        }

        // 1. Ручные переносы
        for (Task task : manualTasks) {
            LocalDate targetDay = task.getScheduledDate();
            double hours = task.getEstimatedHours() != null ? Math.min(task.getEstimatedHours(), 8.0) : 4.0;
            if (dailyHours.get(targetDay) + hours <= 8.0) {
                tasksByDay.get(targetDay).add(task);
                dailyHours.put(targetDay, dailyHours.get(targetDay) + hours);
            }
        }

        // 2. Авто-планирование
        autoScheduleTasksWithHours(autoTasks, weekStart, tasksByDay, dailyHours);

        List<WeekPlanDto> plan = new ArrayList<>();
        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd.MM");

        for (int i = 0; i < 7; i++) {
            LocalDate day = weekStart.toLocalDate().plusDays(i);
            List<Task> dayTasks = tasksByDay.get(day);
            int count = dayTasks.size();
            double hours = dailyHours.get(day);

            String loadLevel;
            if (hours > 8) loadLevel = "OVERLOAD";
            else if (hours >= 6) loadLevel = "HIGH";
            else if (hours >= 3) loadLevel = "MEDIUM";
            else loadLevel = "LOW";

            plan.add(new WeekPlanDto(
                    day.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("ru")),
                    day.format(dateFormatter),
                    toDTO(dayTasks),
                    count,
                    loadLevel
            ));
        }

        return plan;
    }

    private void autoScheduleTasksWithHours(List<Task> tasks, LocalDateTime weekStart,
                                            Map<LocalDate, List<Task>> tasksByDay,
                                            Map<LocalDate, Double> dailyHours) {
        tasks.sort((a, b) -> {
            int p = b.getPriority().compareTo(a.getPriority());
            if (p != 0) return p;
            double ha = a.getEstimatedHours() != null ? a.getEstimatedHours() : 4.0;
            double hb = b.getEstimatedHours() != null ? b.getEstimatedHours() : 4.0;
            return Double.compare(ha, hb);
        });

        for (Task task : tasks) {
            double hours = task.getEstimatedHours() != null ? task.getEstimatedHours() : 4.0;

            if (hours > 8) {
                double remaining = hours;
                for (int i = 0; i < 7 && remaining > 0; i++) {
                    LocalDate day = weekStart.toLocalDate().plusDays(i);
                    double available = 8.0 - dailyHours.get(day);
                    if (available >= 4.0) {
                        double chunk = Math.min(remaining, available);
                        dailyHours.put(day, dailyHours.get(day) + chunk);
                        tasksByDay.get(day).add(task);
                        remaining -= chunk;
                    }
                }
            } else {
                for (int i = 0; i < 7; i++) {
                    LocalDate day = weekStart.toLocalDate().plusDays(i);
                    if (dailyHours.get(day) + hours <= 8.0) {
                        tasksByDay.get(day).add(task);
                        dailyHours.put(day, dailyHours.get(day) + hours);
                        break;
                    }
                }
            }
        }
    }

    // ==================== ОЦЕНКА И ПЕРЕНОСЫ ====================

    public User getCurrentUserForStats() {
        return getCurrentUser();
    }

    public void updateTaskDeadline(Long taskId, LocalDateTime newDeadline) {
        Task task = taskRepository.findById(taskId).orElseThrow();
        task.setDeadline(newDeadline);
        task.setScheduledDate(newDeadline.toLocalDate());
        taskRepository.save(task);
    }

    public void resetTaskSchedule(Long taskId) {
        Task task = taskRepository.findById(taskId).orElseThrow();
        task.setScheduledDate(null);
        taskRepository.save(task);
    }

    public List<TaskResponseDto> getUnestimatedTasks() {
        User current = getCurrentUser();
        List<Task> tasks = taskRepository.findByAssigneeId(current.getId())
                .stream()
                .filter(t -> t.getEstimatedHours() == null)
                .collect(Collectors.toList());
        return toDTO(tasks);
    }

    public void setEstimatedHours(Long taskId, Double hours) {
        Task task = taskRepository.findById(taskId).orElseThrow();
        task.setEstimatedHours(hours);
        taskRepository.save(task);
    }

    // ==================== DTO ====================

    private List<TaskResponseDto> toDTO(List<Task> tasks) {
        return tasks.stream().map(t -> {
            String assignee = t.getAssignee() != null ? t.getAssignee().getUsername() : null;
            return new TaskResponseDto(
                    t.getId(), t.getDescription(), t.getStatus(), t.getPriority(), t.getType(),
                    t.getDeadline(), t.getAuthor().getUsername(), assignee,
                    t.getEstimatedHours(), t.getScheduledDate()
            );
        }).toList();
    }
}