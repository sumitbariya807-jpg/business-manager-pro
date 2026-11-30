package com.businessmanager.data.repository;

/**
 * Thrown inside a database transaction to stop it. The transaction is rolled back,
 * nothing is saved, and the message is returned to the UI in a {@link RepoResult}.
 */
public class BusinessException extends RuntimeException {

    public final RepoResult.Code code;

    public BusinessException(RepoResult.Code code, String message) {
        super(message);
        this.code = code;
    }

    public static BusinessException validation(String message) {
        return new BusinessException(RepoResult.Code.VALIDATION, message);
    }

    public static BusinessException notFound(String message) {
        return new BusinessException(RepoResult.Code.NOT_FOUND, message);
    }

    public static BusinessException conflict(String message) {
        return new BusinessException(RepoResult.Code.CONFLICT, message);
    }
}
