package org.example.zaadachi.controller;

import lombok.RequiredArgsConstructor;
import org.example.zaadachi.enums.UserRole;
import org.example.zaadachi.service.UserService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ROLE_ADMIN')")
public class AdminController {

    private final UserService userService;

    @GetMapping("/users")
    @PreAuthorize("hasRole('ROLE_ADMIN')")
    public String listUsers(Model model) {
        model.addAttribute("users", userService.getUsersWithStats());
        return "admin/users";
    }

    @PostMapping("/users/create")
    public String createUser(@RequestParam String username,
                             @RequestParam UserRole role,
                             RedirectAttributes redirectAttributes) {
        try {
            userService.createUser(username, role);
            redirectAttributes.addFlashAttribute("successMessage", "Пользователь создан");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/users";
    }
}