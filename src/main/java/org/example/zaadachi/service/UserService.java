package org.example.zaadachi.service;

import org.example.zaadachi.Dto.RegisterRequest;
import org.example.zaadachi.Dto.UserStatsDto;
import org.example.zaadachi.entity.User;
import org.example.zaadachi.enums.TaskStatus;
import org.example.zaadachi.enums.UserRole;
import lombok.RequiredArgsConstructor;
import org.example.zaadachi.repository.TaskRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.example.zaadachi.repository.UserRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService implements UserDetailsService {
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final PasswordEncoder passwordEncoder;

    public User register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new IllegalArgumentException("Username is already taken");
        }

        if (UserRole.ROLE_ADMIN.equals(request.getRole())) {
            throw new AccessDeniedException("Admin registration is restricted. Contact existing administrator.");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(request.getRole());
        return userRepository.save(user);
    }


    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

        return new org.springframework.security.core.userdetails.User(
                user.getUsername(),
                user.getPassword(),
                List.of(new SimpleGrantedAuthority(user.getRole().name()))
        );
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public User createUser(String username, UserRole role) {
        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Пользователь уже существует");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode("password"));
        user.setRole(role);
        return userRepository.save(user);
    }

    public List<UserStatsDto> getUsersWithStats() {
        return userRepository.findAll().stream().map(user -> {
            long completed = taskRepository.countByAssigneeIdAndStatus(user.getId(), TaskStatus.COMPLETED);
            long inProgress = taskRepository.countByAssigneeIdAndStatus(user.getId(), TaskStatus.IN_PROGRESS);
            return new UserStatsDto(
                    user.getId(),
                    user.getUsername(),
                    user.getRole().name(),
                    completed,
                    inProgress
            );
        }).toList();
    }

}
