package ru.fynkor.cloud_storage;

import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@Testcontainers
@DirtiesContext
@ActiveProfiles("test")
public class MinioContainerTest extends CloudStorageApplicationTests {
    @Container
    static final MinIOContainer minio = new MinIOContainer(DockerImageName.parse("pgsty/silo").asCompatibleSubstituteFor("minio/minio"));

    @DynamicPropertySource
    static void configureProperty(DynamicPropertyRegistry registry) {
        registry.add("minio.url", minio::getS3URL);
        registry.add("minio.accessKey", minio::getUserName);
        registry.add("minio.secretKey", minio::getPassword);
    }
}
