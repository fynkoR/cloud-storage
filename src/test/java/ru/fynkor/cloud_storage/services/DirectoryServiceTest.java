package ru.fynkor.cloud_storage.services;

import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.RemoveObjectArgs;
import io.minio.Result;
import io.minio.messages.Item;
import lombok.SneakyThrows;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import ru.fynkor.cloud_storage.dto.ResourceResponse;
import ru.fynkor.cloud_storage.entities.User;
import ru.fynkor.cloud_storage.exceptions.*;
import ru.fynkor.cloud_storage.props.MinioProperties;
import ru.fynkor.cloud_storage.security.CustomUserDetails;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

@Testcontainers
@SpringBootTest
@Transactional
public class DirectoryServiceTest {
    @Container
    private static final MinIOContainer minio = new MinIOContainer(DockerImageName.parse("pgsty/silo").asCompatibleSubstituteFor("minio/minio"));

    @DynamicPropertySource
    static void configureProperty(DynamicPropertyRegistry registry) {
        registry.add("minio.url", minio::getS3URL);
        registry.add("minio.accessKey", minio::getUserName);
        registry.add("minio.secretKey", minio::getPassword);
    }

    @Autowired
    private DirectoryService directoryService;

    @Autowired
    private ResourceService resourceService;

    @Autowired
    private MinioService minioService;

    @Autowired
    private MinioClient minioClient;

    @Autowired
    private MinioProperties minioProperties;

    @BeforeEach
    public void createUserAndAddInContextAndCreateBucket() {
        User user = new User(
                "test_user",
                "password"
        );
        CustomUserDetails customUserDetails = new CustomUserDetails(user);
        SecurityContext securityContext = SecurityContextHolder.createEmptyContext();

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(customUserDetails, null, customUserDetails.getAuthorities());
        securityContext.setAuthentication(auth);
        SecurityContextHolder.setContext(securityContext);

        minioService.createBucket();
    }

    private ResourceResponse createDirectory(String path, String directoryName) {
        return directoryService.create(path + directoryName + "/");
    }

    @SneakyThrows
    private MockMultipartFile createMockMultipartFile(String filename, String context) {
        ByteArrayInputStream in = new ByteArrayInputStream(context.getBytes(StandardCharsets.UTF_8));

        return new MockMultipartFile(
                "object",
                filename,
                MediaType.TEXT_EVENT_STREAM_VALUE,
                in
        );
    }

    private ResourceResponse createFile(String path, String filename, String content) {
        MultipartFile file = createMockMultipartFile(filename, content);

        List<MultipartFile> multipartFileList = new ArrayList<>();
        multipartFileList.add(file);

        return resourceService.upload(path, multipartFileList);
    }

    @Test
    public void createDirectoryResultInBucket() {
        ResourceResponse resourceResponse = createDirectory("", "folder");

        assertThat(minioService.isResourceExists(resourceResponse.path() + resourceResponse.name() + "/")).isTrue();
    }

    @Test
    public void shouldFailCreateDirectoryWithNotValidPath() {
        assertThatThrownBy(
                () -> createDirectory("noValidPath*/", "folder")
        ).isInstanceOf(PathException.class);
    }

    @Test
    public void shouldFailCreateDirectoryWithNotValidName() {
        assertThatThrownBy(
                () -> createDirectory("", "fold?r")
        ).isInstanceOf(PathException.class);
    }

    @Test
    public void createYetExitingDirectory() {
        String path = "";
        String directoryName = "folder";

        createDirectory(path, directoryName);

        assertThatThrownBy(
                () -> createDirectory(path, directoryName)
        ).isInstanceOf(FolderYetExistsException.class);
    }

    @Test
    public void shouldFailCreateIfParentDirectoryNotFound() {
        String path = "folder/";
        String directoryName = "new_folder";

        assertThatThrownBy(
                () -> createDirectory(path, directoryName)
        ).isInstanceOf(ParentFolderNotExistsException.class);
    }

    @Test
    public void shouldRenameDirectorySuccess() {
        ResourceResponse responseCreateDirectory = createDirectory("", "folder");

        String newDirectoryName = "new_folder";

        ResourceResponse resourceResponse = resourceService.move(responseCreateDirectory.name() + "/", newDirectoryName + "/");

        assertThat(minioService.isResourceExists(resourceResponse.name() + "/"));
    }

    @Test
    public void shouldFailRenameDirectoryIfNameDirectoryIsNotValid() {
        ResourceResponse responseCreateDirectory = createDirectory("", "folder");

        String newDirectoryName = "new_fo?der";

        assertThatThrownBy(
                () -> resourceService.move(responseCreateDirectory.name() + "/", newDirectoryName + "/")
        ).isInstanceOf(PathException.class);
    }

    @Test
    public void shouldFailRenameNoExitingDirectory() {
        String directoryName = "no_exiting_directory/";
        String newDirectoryName = "folder/";

        assertThatThrownBy(
                () -> resourceService.move(directoryName, newDirectoryName)
        ).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    public void shouldFailRenameYetExitingDirectory() {
        ResourceResponse responseCreateDirectory1 = createDirectory("", "folder");
        ResourceResponse responseCreateDirectory2 = createDirectory("", "angry_folder");

        assertThatThrownBy(
                () -> resourceService.move(responseCreateDirectory1.name() + "/", responseCreateDirectory2.name() + "/")
        ).isInstanceOf(ResourceYetExistsException.class);
    }

    @Test
    public void shouldRemoveDirectorySuccess() {
        ResourceResponse responseCreateDirectory = createDirectory("", "folder");

        resourceService.delete(responseCreateDirectory.name() + "/");

        assertThat(minioService.isResourceExists(responseCreateDirectory.name() + "/")).isFalse();
    }

    @Test
    public void shouldRemoveFilesInDirectoryIfRemoveDirectory() {
        ResourceResponse responseCreateDirectory = createDirectory("", "folder");
        ResourceResponse responseCreateFile = createFile("folder/", "file.txt", "Hello world !");

        resourceService.delete(responseCreateDirectory.name() + "/");

        assertThat(minioService.isResourceExists(responseCreateDirectory.name() + "/")).isFalse();
        assertThat(minioService.isResourceExists(responseCreateFile.path() + responseCreateFile.name())).isFalse();
    }

    @Test
    public void shouldFailRemoveNoExitingDirectory() {
        assertThatThrownBy(
                () -> resourceService.delete("no_exiting_directory/")
        ).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    public void shouldGetInfoAboutNewDirectorySuccess() {
        ResourceResponse responseCreateDirectory = createDirectory("", "folder");

        String pathDirectory = responseCreateDirectory.path() + responseCreateDirectory.name() + "/";

        ResourceResponse resourceResponse = resourceService.getInfo(pathDirectory);

        assertThat(responseCreateDirectory.path()).isEqualTo(resourceResponse.path());
        assertThat(responseCreateDirectory.name()).isEqualTo(resourceResponse.name());
        assertThat(responseCreateDirectory.type()).isEqualTo(resourceResponse.type());
    }

    @Test
    public void shouldFailGetInfoAboutNoExitingDirectory() {
        assertThatThrownBy(
                () -> resourceService.getInfo("no_exiting_directory/")
        ).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    public void shouldSearchFileByQuerySuccess() {
        ResourceResponse responseCreateDirectory = createDirectory("", "folder");

        String query = "fold";

        List<ResourceResponse> resourceResponse = resourceService.search(query);

        assertThat(resourceResponse.contains(responseCreateDirectory)).isTrue();
    }

    @Test
    public void shouldReturnEmptyWhenNoFolderMatchQuery(){
        ResourceResponse responseCreateDirectory = createDirectory("", "folder");

        String query = "no_exiting_directory";

        List<ResourceResponse> resourceResponseList = resourceService.search(query);

        assertThat(resourceResponseList).isNull();
    }

    @AfterEach
    @SneakyThrows
    public void cleanBucket() {
        Iterable<Result<Item>> results = minioClient.listObjects(ListObjectsArgs
                .builder()
                .bucket(minioProperties.getBucket())
                .recursive(true)
                .build()
        );

        for (Result<Item> item : results) {
            minioClient.removeObject(RemoveObjectArgs
                    .builder()
                    .bucket(minioProperties.getBucket())
                    .object(item.get().objectName())
                    .build()
            );
        }
    }
}
