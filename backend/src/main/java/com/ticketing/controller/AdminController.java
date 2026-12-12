package com.ticketing.controller;

import com.ticketing.dto.AuthDtos.UserView;
import com.ticketing.model.Role;
import com.ticketing.repository.UserRepository;
import com.ticketing.security.RequireRole;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Admin-only endpoints. */
@RestController
@RequestMapping("/api/admin")
@RequireRole(Role.ADMIN)
public class AdminController {

    private final UserRepository userRepository;

    public AdminController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** All registered users (without passwords). */
    @GetMapping("/users")
    public List<UserView> users() {
        return userRepository.findAllByOrderByCreatedAtDesc().stream().map(UserView::from).toList();
    }
}
