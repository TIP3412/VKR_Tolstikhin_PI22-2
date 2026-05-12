package org.example.zaadachi.controller;

import lombok.RequiredArgsConstructor;
import org.example.zaadachi.Dto.RegisterRequest;
import org.example.zaadachi.enums.UserRole;
import org.example.zaadachi.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    @GetMapping("/login")
    public String loginPage(@RequestParam(value = "error", required = false) String error,
                            @RequestParam(value = "logout", required = false) String logout,
                            Model model) {
        if (error != null) {
            model.addAttribute("errorMessage", "Неверный логин или пароль");
        }
        if (logout != null) {
            model.addAttribute("successMessage", "Вы успешно вышли из системы");
        }
        return "auth/login";
    }

    @GetMapping("/register")
    public String showRegisterPage() {
        return "auth/register";
    }

    @PostMapping("/register") // Изменено с /api/auth/register
    public String processRegister(@RequestParam String username,
                                  @RequestParam String password,
                                  @RequestParam(defaultValue = "ROLE_USER") UserRole role,
                                  RedirectAttributes redirectAttributes) {
        try {
            userService.register(new RegisterRequest(username, password, role));
            redirectAttributes.addFlashAttribute("successMessage", "Регистрация успешна! Теперь войдите.");
            return "redirect:/login"; // Изменено на redirect
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "register"; // Изменено на redirect
        }
    }
}