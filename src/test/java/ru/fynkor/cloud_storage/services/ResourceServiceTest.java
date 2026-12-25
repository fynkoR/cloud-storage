package ru.fynkor.cloud_storage.services;

import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.RemoveObjectArgs;
import io.minio.Result;
import io.minio.messages.Item;
import lombok.SneakyThrows;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import ru.fynkor.cloud_storage.CloudStorageApplicationTests;
import ru.fynkor.cloud_storage.MinioContainerTest;
import ru.fynkor.cloud_storage.dto.FileResponse;
import ru.fynkor.cloud_storage.dto.ResourceResponse;
import ru.fynkor.cloud_storage.entities.User;
import ru.fynkor.cloud_storage.exceptions.*;
import ru.fynkor.cloud_storage.props.MinioProperties;
import ru.fynkor.cloud_storage.security.CustomUserDetails;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

@Testcontainers
@SpringBootTest
@Transactional
@DirtiesContext
@ActiveProfiles("test")
public class ResourceServiceTest extends MinioContainerTest {

    // TODO: необъодимо сделать тесты для этого (пока хз как это придумать):
    //  Проверка прав доступа - пользователь не должен иметь доступа к чужим файлам
    //  Поиск - пользователь может находить свои файлы, но не чужие

    @Autowired
    private ResourceService resourceService;

    @Autowired
    private MinioService minioService;

    @Autowired
    private MinioClient minioClient;

    @Autowired
    private MinioProperties minioProperties;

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

    @Test
    public void uploadFileResultInBucket() {
        ResourceResponse resourceResponse = createFile("", "file.txt", "Hello world !");

        assertThat(minioService.isResourceExists(resourceResponse.path() + resourceResponse.name())).isTrue();
    }

    @Test
    public void uploadFileWithNotValidPath(){
        assertThatThrownBy(
                () -> createFile("folder?/", "file.txt", "Hello world !")
        ).isInstanceOf(PathException.class);
    }

    @Test
    public void uploadFileWithNotValidFilename() {
        assertThatThrownBy(
                () -> createFile("", "fil?.txt", "Hello world !")
        ).isInstanceOf(UploadException.class);
    }

    @Test
    public void uploadFilesWithErrorsValidation(){
        MultipartFile fileCorrect = createMockMultipartFile(
                "file.txt",
                "Hello, world!"
        );

        MultipartFile fileWithNoValidFilename = createMockMultipartFile(
                "fil?.txt",
                "Hello, world!"
        );

        List<MultipartFile> files = List.of(fileCorrect, fileWithNoValidFilename);
        String path = "";

        assertThatThrownBy(
                () -> resourceService.upload(path, files)
        ).isInstanceOf(UploadException.class);
        assertThat(minioService.isResourceExists(path + fileCorrect.getOriginalFilename())).isTrue();
        assertThat(minioService.isResourceExists(path + fileWithNoValidFilename.getOriginalFilename())).isFalse();
    }

    @Test
    public void uploadYetExitingFile(){
        ResourceResponse resourceResponse = createFile("", "file.txt", "Hello world !");

        assertThatThrownBy(
                () -> createFile("", resourceResponse.name(), "Hello world !")
        ).isInstanceOf(FileYetExistsException.class);
    }

    @Test
    public void shouldRenameFileSuccess() {
        ResourceResponse responseCreateFile = createFile("", "file.txt", "Hello world !");

        String newFilename = "text.txt";

        ResourceResponse resourceResponse = resourceService.move(responseCreateFile.name(), newFilename);

        assertThat(minioService.isResourceExists(resourceResponse.name())).isTrue();
    }

    @Test
    public void shouldFailRenameFileWithNotValidFilename(){
        ResourceResponse responseCreateFile = createFile("", "file.txt", "Hello world !");

        String newFilename = "text?.txt";

        assertThatThrownBy(
                () -> resourceService.move(responseCreateFile.name(), newFilename)
        ).isInstanceOf(PathException.class);
    }

    @Test
    public void shouldFailRenameNoExitingFile(){
        String newFilename = "text.txt";

        assertThatThrownBy(
                () -> resourceService.move("no_exiting_file.txt", newFilename)
        ).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    public void shouldFailRenameIfYetExitingFile(){
        ResourceResponse responseCreateFile1 = createFile("", "file.txt", "Hello world !");
        ResourceResponse responseCreateFile2 = createFile("", "angry.txt", "Im angry !");

        assertThatThrownBy(
                () -> resourceService.move(responseCreateFile1.name(), responseCreateFile2.name())
        ).isInstanceOf(ResourceYetExistsException.class);
    }

    @Test
    public void shouldRemoveFileSuccess() {
        ResourceResponse responseCreateFile = createFile("", "file.txt", "Hello world !");

        resourceService.delete(responseCreateFile.path() + responseCreateFile.name());

        assertThat(minioService.isResourceExists(responseCreateFile.name())).isFalse();
    }

    @Test
    public void shouldFailRemoveNoExitingFile() {
        assertThatThrownBy(
                () -> resourceService.delete("no_exiting_file.txt")
        ).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    public void shouldGetInfoAboutNewFileSuccess() {
        ResourceResponse responseCreateFile = createFile("", "file.txt", "Hello world !");

        String pathFile = responseCreateFile.path() + responseCreateFile.name();

        ResourceResponse resourceResponse = resourceService.getInfo(pathFile);

        assertThat(responseCreateFile.path()).isEqualTo(resourceResponse.path());
        assertThat(responseCreateFile.name()).isEqualTo(resourceResponse.name());
        assertThat(responseCreateFile.type()).isEqualTo(resourceResponse.type());
    }

    @Test
    public void shouldFailGetInfoAboutNoExitingFile(){
        assertThatThrownBy(
                () -> resourceService.getInfo("no_exiting_file.txt")
        ).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    public void shouldSearchFileByQuery() {
        ResourceResponse responseCreateFile = createFile("", "file.txt", "Hello world !");

        String query = "file";

        List<ResourceResponse> resourceResponseList = resourceService.search(query);

        assertThat(resourceResponseList.contains(responseCreateFile)).isTrue();
    }

    @Test
    public void shouldReturnEmptyWhenNoFilesMatchQuery(){
        ResourceResponse responseCreateFile = createFile("", "file.txt", "Hello world !");

        String query = "angry";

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
