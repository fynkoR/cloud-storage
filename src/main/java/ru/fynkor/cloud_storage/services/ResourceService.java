package ru.fynkor.cloud_storage.services;

import lombok.SneakyThrows;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import ru.fynkor.cloud_storage.dto.DirectoryResponse;
import ru.fynkor.cloud_storage.dto.FileResponse;
import ru.fynkor.cloud_storage.dto.ResourceResponse;
import ru.fynkor.cloud_storage.enums.ResourceType;
import ru.fynkor.cloud_storage.exceptions.PathException;
import ru.fynkor.cloud_storage.exceptions.ResourceNotFoundException;
import ru.fynkor.cloud_storage.exceptions.ResourceYetExistsException;
import ru.fynkor.cloud_storage.utils.PathParser;
import ru.fynkor.cloud_storage.utils.Validator;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class ResourceService {

    private static final int BUFFER_SIZE = 8192;

    private final MinioService minioService;

    public ResourceService(MinioService minioService) {
        this.minioService = minioService;
    }

    public ResourceResponse getInfo(String path) {
        String trimPath = trimAndValidate(path);

        if (!minioService.isResourceExists(trimPath)) {
            throw new ResourceNotFoundException(trimPath);
        }

        String pathToResource = PathParser.getPathToResource(trimPath);
        String nameResource = PathParser.getNameResource(trimPath);

        if (trimPath.endsWith("/")) {
            return new DirectoryResponse(
                    pathToResource,
                    nameResource,
                    ResourceType.DIRECTORY
            );
        }

        Long size = minioService.getSizeFile(trimPath);
        return new FileResponse(
                pathToResource,
                nameResource,
                size,
                ResourceType.FILE
        );
    }

    public void delete(String path) {
        String trimPath = trimAndValidate(path);

        if (!minioService.isResourceExists(trimPath)) {
            throw new ResourceNotFoundException(trimPath);
        }

        minioService.deleteResource(trimPath);
    }

    public StreamingResponseBody download(String path) {
        String trimPath = trimAndValidate(path);
        if (!minioService.isResourceExists(trimPath)) {
            throw new ResourceNotFoundException(trimPath);
        }

        if (trimPath.endsWith("/")) {

            return outputStream -> {
                try (ZipOutputStream zipOutputStream = new ZipOutputStream(outputStream)) {

                    Map<String, InputStream> mapResource = minioService.downloadDirectory(trimPath);

                    for (Map.Entry<String, InputStream> entry : mapResource.entrySet()) {
                        ZipEntry zipEntry = new ZipEntry(entry.getKey());
                        zipOutputStream.putNextEntry(zipEntry);

                        copyTo(zipOutputStream, entry.getValue());

                        zipOutputStream.closeEntry();
                    }
                }
            };

        }

        return outputStream -> {
            try (InputStream in = minioService.downloadFile(trimPath)) {
                copyTo(outputStream, in);
            }
        };
    }

    @SneakyThrows
    private void copyTo(OutputStream out, InputStream in) {
        byte[] buffer = new byte[BUFFER_SIZE];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
    }

    public ResourceResponse move(String from, String to) {
        String fromTrim = trimAndValidate(from);
        if (!minioService.isResourceExists(fromTrim)) {
            throw new ResourceNotFoundException(fromTrim);
        }

        String toTrim = trimAndValidate(to);
        if (minioService.isResourceExists(toTrim)) {
            throw new ResourceYetExistsException(toTrim);
        }

        minioService.moveResource(fromTrim, toTrim);

        // TODO: проверить , мб тот же самый код - вынести в отдельный private метод
        String pathToMovedResource = PathParser.getPathToResource(toTrim);
        String nameMovedResource = PathParser.getNameResource(toTrim);

        if (from.endsWith("/")) {
            return new DirectoryResponse(
                    pathToMovedResource,
                    nameMovedResource,
                    ResourceType.DIRECTORY
            );
        }

        Long sizeMovedResource = minioService.getSizeFile(toTrim);
        return new FileResponse(
                pathToMovedResource,
                nameMovedResource,
                sizeMovedResource,
                ResourceType.FILE
        );
    }


    // TODO: доделать метод в minio service

    public List<ResourceResponse> search(String query) {
        String queryTrim = trimAndValidate(query);

        List<String> listPaths = minioService.searchForQuery(queryTrim);

        List<ResourceResponse> resourceResponseList = new ArrayList<>();

        for (String path : listPaths) {
            String pathToResource = PathParser.getPathToResource(path);
            String resourceName = PathParser.getNameResource(path);

            if (path.endsWith("/")) {
                DirectoryResponse directoryResponse = new DirectoryResponse(
                        pathToResource,
                        resourceName,
                        ResourceType.DIRECTORY
                );

                resourceResponseList.add(directoryResponse);
            } else {
                System.out.println(path);

                Long size = minioService.getSizeFile(path);

                FileResponse fileResponse = new FileResponse(
                        pathToResource,
                        resourceName,
                        size,
                        ResourceType.FILE
                );

                resourceResponseList.add(fileResponse);
            }
        }

        return resourceResponseList;
    }

    private String trimAndValidate(String path) {
        String errors = Validator.validatePath(path);
        if (!errors.isEmpty()) {
            throw new PathException(errors);
        }

        return path.trim();
    }
}
