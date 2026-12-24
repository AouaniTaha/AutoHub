package tn.esprit.autoloc.user.service;

import tn.esprit.autoloc.user.entity.User;
import java.util.List;
import java.util.Optional;

public interface UserService {
    List<User> getAllUsers();
    User getUserById(Long id);
    Optional<User> getUserByUuid(String uuid);
    User createUser(User user);
    User updateUser(Long id, User user);
    void deleteUser(Long id);
}
