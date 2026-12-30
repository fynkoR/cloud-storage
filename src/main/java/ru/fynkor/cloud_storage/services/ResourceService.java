package ru.fynkor.cloud_storage.services;

import lombok.SneakyThrows;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import ru.fynkor.cloud_storage.dto.DirectoryResponse;
import ru.fynkor.cloud_storage.dto.FileError;
import ru.fynkor.cloud_storage.dto.FileResponse;
import ru.fynkor.cloud_storage.dto.ResourceResponse;
import ru.fynkor.cloud_storage.enums.ResourceType;
import ru.fynkor.cloud_storage.exceptions.*;
import ru.fynkor.cloud_storage.utils.PathParser;
import ru.fynkor.cloud_storage.utils.Validator;

import java.io.File;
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

    public List<ResourceResponse> search(String query) {
        String queryTrim = trimAndValidate(query);

        List<String> listPaths = minioService.searchForQuery(queryTrim);

        if(listPaths.isEmpty()){
            return null;
        }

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

    // TODO: поправить тесты, т.к. теперь List<ResourceResponse>

    public List<ResourceResponse> upload(String path, List<MultipartFile> files) {
        String trimPath = trimAndValidateFolderPath(path);

        System.out.println("Путь до папки: " + trimPath);

        if(!minioService.isResourceExists(trimPath)){
            throw new ResourceNotFoundException(trimPath);
        }

        List<FileError> errors = new ArrayList<>();

        List<ResourceResponse> resourceResponseList = new ArrayList<>();

        for(MultipartFile file : files){
            performSave(trimPath, file, errors, resourceResponseList);
        }

        throwIfErrors(errors);

        return resourceResponseList;
    }

    private void performSave(
            String trimPath,
            MultipartFile file,
            List<FileError> errors,
            List<ResourceResponse> resourceResponseList
    ){
        try{
            validateFile(file);

            String pathWithFilename = trimPath + file.getOriginalFilename().trim();
            if(minioService.isResourceExists(pathWithFilename)){
                throw new FileYetExistsException(file.getOriginalFilename());
            }

            minioService.saveFile(file, trimPath);
            resourceResponseList.add(
                    new FileResponse(
                            trimPath,
                            file.getOriginalFilename().trim(),
                            file.getSize(),
                            ResourceType.FILE
                    )
            );

        }catch (PathException e){
            errors.add(new FileError(file.getOriginalFilename(), e.getMessage()));
        }
    }

    private void validateFile(MultipartFile file) {
        if(file.getOriginalFilename() == null || file.getOriginalFilename().isBlank()){
            throw new PathException("Filename is empty");
        }

        String filename = file.getOriginalFilename().trim();

        String errors = Validator.validateFilename(filename);
        if(!errors.isBlank()){
            throw new PathException(errors);
        }
    }

    private void throwIfErrors(List<FileError> errors){
        if(!errors.isEmpty()){
            StringBuilder stringBuilder = new StringBuilder();

            for(FileError file : errors){
                if(!stringBuilder.isEmpty()){
                    stringBuilder.append("; ");
                }
                stringBuilder
                        .append("filename: ").append(file.filename())
                        .append(", error: ").append(file.error());
            }

            throw new UploadException("Upload failed: " + stringBuilder);
        }
    }

    private String trimAndValidate(String path) {
        if(path == null){
            return "";
        }

        String result = path.trim();
        if(result.startsWith("/")){
            result = result.substring(1);
        }
        if(result.isEmpty()){
            return "";
        }

        String errors = Validator.validatePath(result);
        if (!errors.isEmpty()) {
            throw new PathException(errors);
        }

        return path.trim();
    }

    private String trimAndValidateFolderPath(String path){
        if(path == null){
            return "";
        }

        String result = path.trim();
        if(result.startsWith("/")){
            result = result.substring(1);
        }
        if(result.isEmpty()){
            return "";
        }

        String errorsPath = Validator.validatePathToDirectory(path);
        if(!errorsPath.isEmpty()){
            throw new PathException(errorsPath);
        }

        return path.trim();
    }
}
