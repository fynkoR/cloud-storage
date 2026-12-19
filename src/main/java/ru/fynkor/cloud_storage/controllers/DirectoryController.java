package ru.fynkor.cloud_storage.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.web.bind.annotation.*;
import ru.fynkor.cloud_storage.dto.ResourceResponse;
import ru.fynkor.cloud_storage.services.DirectoryService;

import java.util.List;

@RestController
@RequestMapping("/api/directory")
@EnableMethodSecurity
public class DirectoryController {
    private final DirectoryService directoryService;

    public DirectoryController(DirectoryService directoryService) {
        this.directoryService = directoryService;
    }

    @Tag(name = "post_resource", description = "POST-методы управления файловой структорой")
    @Operation(summary = "Создание пустой папки", description = "Ответ в случае успеха: 201 Created с JSON: path, name, type")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Создание пустой папки успешно"),
            @ApiResponse(responseCode = "400", description = "Невалидный или отсутствующий путь к новой папке"),
            @ApiResponse(responseCode = "401", description = "Пользователь не авторизован"),
            @ApiResponse(responseCode = "404", description = "Родительская папка не существует"),
            @ApiResponse(responseCode = "409", description = "Папка уже существует"),
            @ApiResponse(responseCode = "500", description = "Неизвестная ошибка")
    })
    @PostMapping()
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ResourceResponse> createDirectory(
            @RequestParam String path
    ){
        ResourceResponse resourceResponse = directoryService.create(path);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(resourceResponse);
    }

    @Tag(name = "get_resource", description = "GET-методы управления файловой структорой")
    @Operation(summary = "Получение информации о содержимом папки",
            description = "Ответ в случае успеха: 200 OK с JSON: path, name, size, type")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Получение информации успешно"),
            @ApiResponse(responseCode = "400", description = "Невалидный или отсутствующий путь"),
            @ApiResponse(responseCode = "401", description = "Пользователь не авторизован"),
            @ApiResponse(responseCode = "404", description = "Папка не существует"),
            @ApiResponse(responseCode = "500", description = "Неизвестная ошибка")
    })
    @GetMapping()
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<ResourceResponse>> getInfo(
            @RequestParam String path
    ){
        List<ResourceResponse> resourceResponseList = directoryService.getInfo(path);

        return ResponseEntity
                .status(HttpStatus.OK)
                .body(resourceResponseList);
    }
}
