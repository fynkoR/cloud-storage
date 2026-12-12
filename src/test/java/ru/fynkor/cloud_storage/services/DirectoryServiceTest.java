package ru.fynkor.cloud_storage.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import ru.fynkor.cloud_storage.dto.ResourceResponse;
import ru.fynkor.cloud_storage.entities.User;
import ru.fynkor.cloud_storage.security.CustomUserDetails;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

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

    @BeforeEach
    public void createUserAndAddInContext() {
        User user = new User(
                "test_user",
                "password"
        );
        CustomUserDetails customUserDetails = new CustomUserDetails(user);
        SecurityContext securityContext = SecurityContextHolder.createEmptyContext();

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(customUserDetails, null, customUserDetails.getAuthorities());
        securityContext.setAuthentication(auth);
        SecurityContextHolder.setContext(securityContext);
    }

    private ResourceResponse createDirectory() {
        String path = "";
        String directoryName = "folder";

        return directoryService.create(path + directoryName + "/");
    }

    @Test
    public void createDirectoryResultInBucket() {
        ResourceResponse resourceResponse = createDirectory();

        assertThat(minioService.isResourceExists(resourceResponse.path() + resourceResponse.name() + "/")).isTrue();
    }

    @Test
    public void shouldRenameDirectorySuccess() {
        ResourceResponse responseCreateDirectory = createDirectory();

        String newDirectoryName = "new_folder";

        ResourceResponse resourceResponse = resourceService.move(responseCreateDirectory.name() + "/", newDirectoryName + "/");

        assertThat(minioService.isResourceExists(resourceResponse.name() + "/"));
    }

    @Test
    public void shouldRemoveDirectorySuccess() {
        ResourceResponse responseCreateDirectory = createDirectory();

        resourceService.delete(responseCreateDirectory.name() + "/");

        assertThat(minioService.isResourceExists(responseCreateDirectory.name() + "/")).isFalse();
    }
}
