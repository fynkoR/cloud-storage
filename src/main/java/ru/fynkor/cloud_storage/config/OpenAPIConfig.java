package ru.fynkor.cloud_storage.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.util.List;

@Configuration
public class OpenAPIConfig {

    private final Environment environment;

    public OpenAPIConfig(Environment environment){
        this.environment = environment;
    }

    @Bean
    public OpenAPI defineOpenAPI(){
        Server server = new Server();
        String serverUrl = environment.getProperty("api.server.url");
        server.setUrl(serverUrl);
        server.setDescription("Development");

        Contact contact = new Contact();
        contact.setName("fynkoR");

        Info info = new Info()
                .title("Облачное хранилище файлов")
                .description("Многопользовательское файловое облако. " +
                        "Пользователи сервиса могут использовать его для загрузки и хранения файлов. " +
                        "Источником вдохновения для проекта является Google Drive.")
                .contact(contact);

        return new OpenAPI().info(info).servers(List.of(server));
    }
}
