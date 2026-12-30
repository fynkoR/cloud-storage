package ru.fynkor.cloud_storage.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.apache.coyote.Response;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.fynkor.cloud_storage.dto.UserRequestDto;
import ru.fynkor.cloud_storage.dto.UserResponseDto;
import ru.fynkor.cloud_storage.services.AuthService;
import ru.fynkor.cloud_storage.services.RegistrationService;

@RestController
@RequestMapping("/api/auth")
@EnableMethodSecurity
public class AuthController {

    private final RegistrationService registrationService;
    private final AuthService authService;
    private final SecurityContextLogoutHandler securityContextLogoutHandler;

    public AuthController(RegistrationService registrationService, AuthService authService, SecurityContextLogoutHandler securityContextLogoutHandler) {
        this.registrationService = registrationService;
        this.authService = authService;
        this.securityContextLogoutHandler = securityContextLogoutHandler;
    }

    @Tag(name = "post_auth", description = "POST-методы для аутентификации")
    @Operation(summary = "Регистрация пользователя", description = "Ответ в случае успеха: 201 Created с JSON: username")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Регистрация успешная"),
            @ApiResponse(responseCode = "400", description = "Ошибки валидации (пример - слишком короткий username)"),
            @ApiResponse(responseCode = "409", description = "Username занят"),
            @ApiResponse(responseCode = "500", description = "Неизвестная ошибка")
    })
    @PostMapping("/sign-up")
    public ResponseEntity<UserResponseDto> registration(@Valid @RequestBody UserRequestDto userRequestDto) {
        String username = registrationService.registration(userRequestDto);
        authService.performAuthentication(userRequestDto);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(new UserResponseDto(username));
    }

    @Tag(name = "post_auth", description = "POST-методы для аутентификации")
    @Operation(summary = "Авторизация пользователя", description = "Ответ в случае успеха: 200 OK с JSON: username")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Авторизация успешна"),
            @ApiResponse(responseCode = "400", description = "Ошибки валидации (пример - слишком короткий username)"),
            @ApiResponse(responseCode = "401", description = "Неверные данные (такого пользователя нет, или пароль неправильный)"),
            @ApiResponse(responseCode = "500", description = "Неизвестная ошибка")
    })
    @PostMapping("/sign-in")
    public ResponseEntity<UserResponseDto> authentication(@Valid @RequestBody UserRequestDto userRequestDto) {
        String username = authService.performAuthentication(userRequestDto);
        return ResponseEntity
                .status(HttpStatus.OK)
                .body(new UserResponseDto(username));
    }

    @Tag(name = "post_auth", description = "POST-методы для аутентификации")
    @Operation(summary = "Logout пользователя", description = "Ответ в случае успеха: 204 No Content")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Логаут успешный"),
            @ApiResponse(responseCode = "401", description = "Запрос исполняется неавторизованным юзером"),
            @ApiResponse(responseCode = "500", description = "Неизвестная ошибка")
    })
    @PostMapping("/sign-out")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> logout(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) {
        securityContextLogoutHandler.logout(request, response, authentication);
        return ResponseEntity.noContent().build();
    }
}
