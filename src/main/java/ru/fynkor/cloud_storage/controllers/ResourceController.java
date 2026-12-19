package ru.fynkor.cloud_storage.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import ru.fynkor.cloud_storage.dto.ResourceResponse;
import ru.fynkor.cloud_storage.services.ResourceService;
import ru.fynkor.cloud_storage.utils.PathParser;

import java.util.List;

@RestController
@RequestMapping("/api/resource")
@EnableMethodSecurity
public class ResourceController {
    private final ResourceService resourceService;

    public ResourceController(ResourceService resourceService) {
        this.resourceService = resourceService;
    }

    @Tag(name = "post_resource", description = "POST-методы управления файловой структорой")
    @Operation(summary = "Аплоад", description = "Ответ в случае успеха: 201 Created с JSON: path, name, size, type")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Аплоад успешный"),
            @ApiResponse(responseCode = "400", description = "Невалидное тело запроса"),
            @ApiResponse(responseCode = "401", description = "Пользователь не авторизован"),
            @ApiResponse(responseCode = "409", description = "Файл уже существует"),
            @ApiResponse(responseCode = "500", description = "Неизвестная ошибка")
    })
    @PostMapping()
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ResourceResponse> upload(
            @RequestParam(defaultValue = "") String path,
            @RequestParam("object") List<MultipartFile> files
    ) {
        ResourceResponse resourceResponse = resourceService.upload(path, files);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(resourceResponse);
    }

    @Tag(name = "get_resource", description = "GET-методы управления файловой структорой")
    @Operation(summary = "Получение информации о ресурсе", description = "Ответ в случае успеха: 200 OK с JSON: path, name, type")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Получение информации успешно"),
            @ApiResponse(responseCode = "400", description = "Невалидный или отсутствующий путь"),
            @ApiResponse(responseCode = "401", description = "Пользователь не авторизован"),
            @ApiResponse(responseCode = "404", description = "Ресурс не найден"),
            @ApiResponse(responseCode = "500", description = "Неизвестная ошибка")
    })
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ResourceResponse> getInfo(
            @RequestParam(defaultValue = "") String path
    ) {
        ResourceResponse resourceResponse = resourceService.getInfo(path);
        return ResponseEntity
                .status(HttpStatus.OK)
                .body(resourceResponse);
    }

    @Tag(name = "delete_resource", description = "DELETE-методы управления файловой структорой")
    @Operation(summary = "Удаление ресурса", description = "Ответ в случае успеха: 204 No Content")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Удаление ресурса успешно"),
            @ApiResponse(responseCode = "400", description = "Невалидный или отсутствующий путь"),
            @ApiResponse(responseCode = "401", description = "Пользователь не авторизован"),
            @ApiResponse(responseCode = "404", description = "Ресурс не найден"),
            @ApiResponse(responseCode = "500", description = "Неизвестная ошибка")
    })
    @DeleteMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> delete(
            @RequestParam String path
    ) {
        resourceService.delete(path);
        return ResponseEntity
                .noContent()
                .build();
    }

    // TODO: покрыть тестами (мб для этого нужен тест для контроллера)
    @Tag(name = "get_resource", description = "GET-методы управления файловой структорой")
    @Operation(summary = "Скачивание ресурса",
            description = "Ответ в случае успеха - 200 OK и бинарное содержимое файла с Content-Type: application/octet-stream.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Скачивание ресурса успешно"),
            @ApiResponse(responseCode = "400", description = "Невалидный или отсутствующий путь"),
            @ApiResponse(responseCode = "401", description = "Пользователь не авторизован"),
            @ApiResponse(responseCode = "404", description = "Ресурс не найден"),
            @ApiResponse(responseCode = "500", description = "Неизвестная ошибка")
    })
    @GetMapping("/download")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<StreamingResponseBody> download(
            @RequestParam String path
    ) {
        StreamingResponseBody stream = resourceService.download(path);

        HttpHeaders headers = new HttpHeaders();
        headers.add(
                HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=" + (path.endsWith("/") ? PathParser.getZipNameDirectory(path) : PathParser.getNameResource(path))
        );

        return ResponseEntity
                .status(HttpStatus.OK)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .headers(headers)
                .body(stream);
    }

    @Tag(name = "post_resource", description = "POST-методы управления файловой структорой")
    @Operation(summary = "Переименование/перемещение ресурса",
            description = "Ответ в случае успеха: 200 OK с JSON: path, name, size, type")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Переименование/перемещение ресурса успешно"),
            @ApiResponse(responseCode = "400", description = "Невалидный или отсутствующий путь"),
            @ApiResponse(responseCode = "401", description = "Пользователь не авторизован"),
            @ApiResponse(responseCode = "404", description = "Ресурс не найден"),
            @ApiResponse(responseCode = "409", description = "Ресурс, лежащий по пути to уже существует"),
            @ApiResponse(responseCode = "500", description = "Неизвестная ошибка")
    })
    @PostMapping("/move")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ResourceResponse> move(
            @RequestParam String from,
            @RequestParam String to
    ) {
        ResourceResponse resourceResponse = resourceService.move(from, to);

        return ResponseEntity
                .status(HttpStatus.OK)
                .body(resourceResponse);
    }

    @Tag(name = "get_resource", description = "GET-методы управления файловой структорой")
    @Operation(summary = "Поиск ресурса",
            description = "Ответ в случае успеха: 200 OK с JSON (коллекция найденных ресурсов): path, name, size, type")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Поиск ресурса успешно"),
            @ApiResponse(responseCode = "400", description = "Невалидный или отсутствующий путь"),
            @ApiResponse(responseCode = "401", description = "Пользователь не авторизован"),
            @ApiResponse(responseCode = "500", description = "Неизвестная ошибка")
    })
    @GetMapping("/search")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<ResourceResponse>> search(
            @RequestParam String query
    ){
        List<ResourceResponse> resourceResponseList = resourceService.search(query);

        return ResponseEntity
                .status(HttpStatus.OK)
                .body(resourceResponseList);
    }
}

