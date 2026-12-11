package ru.fynkor.cloud_storage.services;

import lombok.SneakyThrows;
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
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import ru.fynkor.cloud_storage.dto.FileResponse;
import ru.fynkor.cloud_storage.dto.ResourceResponse;
import ru.fynkor.cloud_storage.entities.User;
import ru.fynkor.cloud_storage.security.CustomUserDetails;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

@Testcontainers
@SpringBootTest
@Transactional
public class ResourceServiceTest {

    @Container
    private static final MinIOContainer minio = new MinIOContainer(DockerImageName.parse("pgsty/silo").asCompatibleSubstituteFor("minio/minio"));

    @DynamicPropertySource
    static void configureProperty(DynamicPropertyRegistry registry){
        registry.add("minio.url", minio::getS3URL);
        registry.add("minio.accessKey", minio::getUserName);
        registry.add("minio.secretKey", minio::getPassword);
    }

    @Autowired
    private ResourceService resourceService;

    @Autowired
    private MinioService minioService;

    private void createUserAndAddInContext(){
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

    @SneakyThrows
    private MockMultipartFile createMockMultipartFile(String filename, String context){
        ByteArrayInputStream in = new ByteArrayInputStream(context.getBytes(StandardCharsets.UTF_8));

        return new MockMultipartFile(
                "object",
                filename,
                MediaType.TEXT_EVENT_STREAM_VALUE,
                in
        );
    }

    @Test
    public void uploadFileResultInBucket(){
        createUserAndAddInContext();

        String path = "";
        String filename = "file.txt";
        String contentInFile = "Hello World !";

        MultipartFile file = createMockMultipartFile(filename, contentInFile);

        List<MultipartFile> multipartFileList = new ArrayList<>();
        multipartFileList.add(file);

        ResourceResponse resourceResponse = resourceService.upload(path, multipartFileList);

        assertThat(minioService.isResourceExists(resourceResponse.path() + resourceResponse.name())).isTrue();
    }


}
