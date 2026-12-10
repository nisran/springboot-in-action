package com.esmile.auth.support;

/**
 * request attribute key：Filter → EntryPoint 传细分错误码；Filter → logout 传解析后的 AT claims。
 */
public final class AuthErrorAttributes {

    public static final String ERROR_CODE = "auth.errorCode";
    public static final String ACCESS_CLAIMS = "auth.accessClaims";

    private AuthErrorAttributes() {
    }
}
