package ru.fynkor.cloud_storage.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.fynkor.cloud_storage.dto.UserResponseDto;
import ru.fynkor.cloud_storage.services.UserService;

@RestController
@RequestMapping("/api/user")
@EnableMethodSecurity
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @Tag(name = "get_auth", description = "GET-методы для аутентификации")
    @Operation(summary = "Текущий пользователь",
            description = "Ответ в случае успеха: 200 OK с JSON: username")
    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<UserResponseDto> showInfoUser(){
        String username = userService.getUsernameByAuthentication();
        return ResponseEntity
                .status(HttpStatus.OK)
                .body(new UserResponseDto(username));
    }
}
