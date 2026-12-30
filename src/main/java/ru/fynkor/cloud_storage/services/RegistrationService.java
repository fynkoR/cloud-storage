package ru.fynkor.cloud_storage.services;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.fynkor.cloud_storage.dto.UserRequestDto;
import ru.fynkor.cloud_storage.entities.User;
import ru.fynkor.cloud_storage.exceptions.UserYetExistsException;
import ru.fynkor.cloud_storage.repositories.UserRepository;

@Service
public class RegistrationService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public RegistrationService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // TODO: разобравшись с аутентификации или регистрации - необходимо, создавать user-id-files/ .
    //  При регистрации должна создаваться сессия и куки, только после этого я смогу обратиться к MinioService

    @Transactional
    public String registration(UserRequestDto userRequestDto){
        String username = userRequestDto.username();

        String encodedPassword = passwordEncoder.encode(userRequestDto.password());
        User user = new User(username, encodedPassword);

        try{
            userRepository.saveAndFlush(user);
        }catch (DataIntegrityViolationException e){
            throw new UserYetExistsException(username);
        }

        return username;
    }
}
