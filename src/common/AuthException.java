package common;

/** 凭据无效或账户已禁用。 */
public class AuthException extends Exception {
    private static final long serialVersionUID = 1L;

    public AuthException() {
    }

    public AuthException(String message) {
        super(message);
    }
}
