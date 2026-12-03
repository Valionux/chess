package service;

import dataaccess.AuthDAO;
import exceptions.DataAccessException;
import dataaccess.UserDAO;
import exceptions.AlreadyTakenException;
import exceptions.UnauthorizedException;
import model.Auth;
import model.User;
import org.mindrot.jbcrypt.BCrypt;
import request.LoginRequest;
import request.RegisterRequest;
import response.LoginResult;
import response.RegisterResult;

import java.util.UUID;

public class UserService {

    UserDAO userDAO;
    AuthDAO authDAO;

    public UserService(UserDAO userDAO, AuthDAO authDAO) {
        this.userDAO = userDAO;
        this.authDAO = authDAO;
    }

    public RegisterResult register(RegisterRequest req) throws IllegalArgumentException, DataAccessException, AlreadyTakenException {
        String email = req.email();
        String password = req.password();
        String username = req.username();
        if (email == null
                || password == null
                || username == null
                || email.isBlank()
                || password.isBlank()
                || username.isBlank()) {
            throw new IllegalArgumentException("A username, a password and an email address must be provided");
        }

        if (userDAO.get(username) != null) {
            throw new AlreadyTakenException("This username is already taken");
        }

        String hashedPassword = BCrypt.hashpw(password, BCrypt.gensalt());

        userDAO.add(new User(username, hashedPassword, email));

        String authToken = startSession(username);

        return new RegisterResult(username, authToken);
    }

    public LoginResult login(LoginRequest req) throws DataAccessException, UnauthorizedException {
        String password = req.password();
        String username = req.username();
        if (password == null
                || username == null
                || password.isBlank()
                || username.isBlank()) {
            throw new IllegalArgumentException("A username, a password and an email address must be provided");
        }

        var user = userDAO.get(username);

        if (user == null
                || !verifyUser(user, password)) {
            throw new UnauthorizedException("Username or password incorrect");
        }

        String authToken = startSession(username);

        return new LoginResult(username, authToken);
    }

    public void logout(String authToken) throws DataAccessException, UnauthorizedException {
        if (!authDAO.delete(authToken)) {
            throw new UnauthorizedException("Wrong authentification token");
        }
    }

    private String startSession(String username) throws DataAccessException {
        String authToken = UUID.randomUUID().toString();
        authDAO.add(new Auth(authToken, username));
        return authToken;
    }

    private boolean verifyUser(User user, String providedPassword) {
        var hashedPassword = user.password();

        return BCrypt.checkpw(providedPassword, hashedPassword);
    }

    public Auth getUser(String authToken) throws UnauthorizedException, DataAccessException {
        Auth user = authDAO.get(authToken);

        if (user == null) {
            throw new UnauthorizedException("Wrong authentification token");
        }

        return user;
    }
}
