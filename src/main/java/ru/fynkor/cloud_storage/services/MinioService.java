package ru.fynkor.cloud_storage.services;

import com.google.common.collect.ImmutableList;
import io.minio.*;
import io.minio.errors.ErrorResponseException;
import io.minio.errors.MinioException;
import io.minio.messages.Item;
import lombok.SneakyThrows;
import org.springframework.security.core.parameters.P;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ru.fynkor.cloud_storage.props.MinioProperties;
import ru.fynkor.cloud_storage.utils.PathParser;

import java.io.InputStream;
import java.io.SequenceInputStream;
import java.util.*;
import java.util.stream.StreamSupport;

@Service
public class MinioService {
    private static final Long EMPTY_SIZE = 0L;
    private static final Long AUTO_PART_SIZE = -1L;
    private static final Long MAX_SIZE_FILE = 20L * 1024 * 1024;

    private final MinioClient minioClient;
    private final MinioProperties minioProperties;
    private final UserService userService;

    public MinioService(MinioClient minioClient, MinioProperties minioProperties, UserService userService) {
        this.minioClient = minioClient;
        this.minioProperties = minioProperties;
        this.userService = userService;
    }

    @SneakyThrows
    public void createBucket() {
        boolean found = minioClient.bucketExists(BucketExistsArgs.builder()
                .bucket(minioProperties.getBucket())
                .build()
        );
        if (!found) {
            minioClient.makeBucket(MakeBucketArgs
                    .builder()
                    .bucket(minioProperties.getBucket())
                    .build()
            );
        }
    }

    public boolean isParentFolderExists(String pathToDirectory) {

        String userPathToDirectory = getPathForUser(pathToDirectory);

        int lastIndexOfSlash = userPathToDirectory.lastIndexOf("/");

        if (lastIndexOfSlash <= 0) {
            return true;
        }

        return minioClient.listObjects(ListObjectsArgs
                .builder()
                .bucket(minioProperties.getBucket())
                .prefix(userPathToDirectory)
                .build()
        ).iterator().hasNext();
    }

    @SneakyThrows
    public void saveDirectory(String path) {
        String userPath = getPathForUser(path);

        try (InputStream inputStream = InputStream.nullInputStream()) {
            minioClient.putObject(PutObjectArgs
                    .builder()
                    .bucket(minioProperties.getBucket())
                    .object(userPath)
                    .stream(inputStream, EMPTY_SIZE, AUTO_PART_SIZE)
                    .build());
        }
    }

    @SneakyThrows
    public void saveFile(MultipartFile file, String path) {
        String userPath = getPathForUser(path);
        String userPathWithFileName = userPath + "/" + file.getOriginalFilename();
        minioClient.putObject(PutObjectArgs
                .builder()
                .bucket(minioProperties.getBucket())
                .stream(file.getInputStream(), file.getSize(), MAX_SIZE_FILE)
                .object(userPathWithFileName)
                .build()
        );
    }

    public boolean isResourceExists(String path) {
        String userPath = getPathForUser(path);

        if (!path.endsWith("/")) {
            try {
                minioClient.statObject(StatObjectArgs
                        .builder()
                        .bucket(minioProperties.getBucket())
                        .object(userPath)
                        .build()
                );
                return true;
            } catch (MinioException exception) {
                return false;
            }
        }

        return minioClient.listObjects(ListObjectsArgs
                .builder()
                .bucket(minioProperties.getBucket())
                .prefix(userPath)
                .build()
        ).iterator().hasNext();
    }

    @SneakyThrows
    public Long getSizeFile(String path) {
        String userPath = getPathForUser(path);

        return minioClient.statObject(StatObjectArgs
                .builder()
                .bucket(minioProperties.getBucket())
                .object(userPath)
                .build()
        ).size();
    }

    @SneakyThrows
    public void deleteResource(String path) {
        String userPath = getPathForUser(path);

        if (userPath.endsWith("/")) {
            List<String> listNestedResources = getNestedResources(userPath);
            for (String resourcePath : listNestedResources) {
                remove(resourcePath);
            }
        }

        String parentPath = PathParser.getPathToResource(path);

        List<Result<Item>> listObjects = getListObjects(parentPath);

        remove(userPath);

        if (listObjects.size() <= 1) {
            saveDirectory(parentPath);
        }
    }

    @SneakyThrows
    private void remove(String path) {
        minioClient.removeObject(RemoveObjectArgs
                .builder()
                .bucket(minioProperties.getBucket())
                .object(path)
                .build()
        );
    }

    private List<Result<Item>> getListObjects(String parentPath) {
        Iterable<Result<Item>> listObjects = minioClient.listObjects(ListObjectsArgs
                .builder()
                .bucket(minioProperties.getBucket())
                .prefix(parentPath)
                .build()
        );

        return ImmutableList.copyOf(listObjects);
    }

    @SneakyThrows
    public Map<String, InputStream> downloadDirectory(String path) {
        String userPath = getPathForUser(path);
        String nameDirectory = PathParser.getNameResource(userPath);

        Map<String, InputStream> mapResources = new HashMap<>();

        List<String> listNestedResources = getNestedResources(userPath);
        for (String pathToResource : listNestedResources) {
            if (!pathToResource.equals(userPath)) {
                String normalizePathToResource = PathParser.getPathStartWithNameDirectory(pathToResource, nameDirectory);
                mapResources.put(normalizePathToResource, getObject(pathToResource));
            }
        }

        return mapResources;
    }

    @SneakyThrows
    public InputStream downloadFile(String path) {
        String userPath = getPathForUser(path);

        return getObject(userPath);
    }

    @SneakyThrows
    private List<String> getNestedResources(String path) {
        List<String> listNestedResources = new ArrayList<>();

        Iterable<Result<Item>> listResultItems = minioClient.listObjects(ListObjectsArgs
                .builder()
                .bucket(minioProperties.getBucket())
                .prefix(path)
                .recursive(true)
                .build()
        );

        for (Result<Item> item : listResultItems) {
            String objectName = item.get().objectName();
            listNestedResources.add(objectName);
        }

        return listNestedResources;
    }

    @SneakyThrows
    private InputStream getObject(String path) {
        return minioClient.getObject(GetObjectArgs
                .builder()
                .bucket(minioProperties.getBucket())
                .object(path)
                .build()
        );
    }

    public void moveResource(String from, String to) {
        String fromUserPath = getPathForUser(from);
        String toUserPath = getPathForUser(to);

        if (fromUserPath.endsWith("/")) {
            List<String> listNestedResources = getNestedResources(fromUserPath);

            if(listNestedResources.size() == 1){
                copyObject(fromUserPath, toUserPath);
                deleteResource(from);
            }

            for (String resource : listNestedResources) {
                if(resource.equals(fromUserPath)){
                    continue;
                }
                String newPath = PathParser.getNewPathRelativeRenamed(fromUserPath, toUserPath, resource);
                copyObject(resource, newPath);
            }
            deleteResource(from);
        } else {
            copyObject(fromUserPath, toUserPath);
            deleteResource(from);
        }
    }

    @SneakyThrows
    private void copyObject(String from, String to) {
        SourceObject sourceObject = SourceObject
                .builder()
                .bucket(minioProperties.getBucket())
                .object(from)
                .build();

        minioClient.copyObject(CopyObjectArgs
                .builder()
                .bucket(minioProperties.getBucket())
                .object(to)
                .source(sourceObject)
                .build()
        );
    }

    @SneakyThrows
    public List<String> searchForQuery(String query) {
        String pathForUser = getPathForUser("");

        Iterable<Result<Item>> results = minioClient.listObjects(ListObjectsArgs
                .builder()
                .bucket(minioProperties.getBucket())
                .prefix(pathForUser)
                .recursive(true)
                .build()
        );

        Set<String> listResourcesForQuery = new HashSet<>();

        for (Result<Item> item : results) {
            String path = item.get().objectName();

            if (path.equals(pathForUser)) {
                continue;
            }

            if (PathParser.getNameResource(path.toLowerCase()).contains(query.toLowerCase())) {
                String pathWithoutPrefixUser = PathParser.getPathWithoutPrefixUser(path);

                listResourcesForQuery.add(pathWithoutPrefixUser);
            }
            if (PathParser.getNameDirectory(path.toLowerCase()).contains(query.toLowerCase())) {
                String pathToDirectory = PathParser.getPathToResource(path);
                String pathToDirectoryWithoutPrefixUser = PathParser.getPathWithoutPrefixUser(pathToDirectory);

                listResourcesForQuery.add(pathToDirectoryWithoutPrefixUser);
            }
        }

        return listResourcesForQuery.stream().toList();
    }

    public List<String> getPathsResourcesInDirectory(String path) {
        String userPath = getPathForUser(path);

        List<String> nestedResources = getListObjectsInDirectory(userPath);
        List<String> pathsResourcesInDirectory = new ArrayList<>();

        for (String resourcePath : nestedResources) {
            if(resourcePath.equals(userPath)){
                continue;
            }
            String pathWithoutPrefixUser = PathParser.getPathWithoutPrefixUser(resourcePath);
            pathsResourcesInDirectory.add(pathWithoutPrefixUser);
        }

        return pathsResourcesInDirectory;
    }

    @SneakyThrows
    private List<String> getListObjectsInDirectory(String path) {
        Iterable<Result<Item>> results = minioClient.listObjects(ListObjectsArgs
                .builder()
                .bucket(minioProperties.getBucket())
                .prefix(path)
                .build()
        );

        List<String> paths = new ArrayList<>();

        for(Result<Item> result : results){
            String objectName = result.get().objectName();
            paths.add(objectName);
        }

        return paths;
    }

    private String getPathForUser(String path) {
        Integer id = userService.getIdUserByAuthentication();
        return "user-" + id + "-files" + "/" + path;
    }
}
