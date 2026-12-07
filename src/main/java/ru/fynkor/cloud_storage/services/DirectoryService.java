package ru.fynkor.cloud_storage.services;

import io.minio.*;
import org.springframework.stereotype.Service;
import ru.fynkor.cloud_storage.dto.DirectoryResponse;
import ru.fynkor.cloud_storage.dto.FileResponse;
import ru.fynkor.cloud_storage.dto.ResourceResponse;
import ru.fynkor.cloud_storage.enums.ResourceType;
import ru.fynkor.cloud_storage.exceptions.CreateDirectoryException;
import ru.fynkor.cloud_storage.exceptions.FolderYetExistsException;
import ru.fynkor.cloud_storage.exceptions.ParentFolderNotExistsException;
import ru.fynkor.cloud_storage.exceptions.PathException;
import ru.fynkor.cloud_storage.utils.PathParser;
import ru.fynkor.cloud_storage.utils.Validator;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

@Service
public class DirectoryService {

    private final MinioService minioService;

    public DirectoryService(MinioService minioService) {
        this.minioService = minioService;
    }

    public ResourceResponse create(String path) {
        try {
            minioService.createBucket();
        } catch (Exception e) {
            throw new CreateDirectoryException("Create directory failed: " + e.getMessage());
        }

        String trimPath = trimAndValidate(path);

        String pathToDirectory = PathParser.getPathToResource(trimPath);
        String nameDirectory = PathParser.getNameResource(trimPath);

        if (!minioService.isParentFolderExists(pathToDirectory)) {
            throw new ParentFolderNotExistsException(pathToDirectory);
        }

        if (minioService.isResourceExists(trimPath)) {
            throw new FolderYetExistsException(nameDirectory);
        }

        minioService.saveDirectory(trimPath);

        return new DirectoryResponse(
                pathToDirectory,
                nameDirectory,
                ResourceType.DIRECTORY
        );
    }

    // TODO: чекнуть почему так странно возвращает папки , файлы и т.д.

    public List<ResourceResponse> getInfo(String path) {
        String trimPath = trimAndValidate(path);
        List<String> listPaths = minioService.getPathsResourcesInDirectory(trimPath);

        System.out.println("Paths: ");

        System.out.println(listPaths);

        if (listPaths.isEmpty()) {
            return null;
        }

        System.out.println("Paths: " + listPaths);

        List<ResourceResponse> resourceResponseList = new ArrayList<>();

        for (String pathResource : listPaths) {
            String pathToResource = PathParser.getPathToResource(pathResource);
            String nameResource = PathParser.getNameResource(pathResource);

            if (pathResource.endsWith("/")) {
                DirectoryResponse directoryResponse = new DirectoryResponse(
                        pathToResource,
                        nameResource,
                        ResourceType.DIRECTORY
                );

                resourceResponseList.add(directoryResponse);
            } else {
                Long size = minioService.getSizeFile(pathResource);

                FileResponse fileResponse = new FileResponse(
                        pathToResource,
                        nameResource,
                        size,
                        ResourceType.FILE
                );

                resourceResponseList.add(fileResponse);
            }
        }
        return resourceResponseList;
    }

    // TODO : подумать на счет того , чтобы вынести данный метод в какой нибудь класс

    private String trimAndValidate(String path) {
        if(path.isEmpty()){
            System.out.println("Вернул null");
            return "";
        }
        String errors = Validator.validatePathToDirectory(path);
        if (!errors.isEmpty()) {
            throw new PathException(errors);
        }

        return path.trim();
    }
}
