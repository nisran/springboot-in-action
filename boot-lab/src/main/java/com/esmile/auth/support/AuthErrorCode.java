package com.esmile.auth.support;

/**
 * 认证错误码（PRD §5 契约）；对外只暴露 name()，message 作缺省文案。
 */
public enum AuthErrorCode {

    UNAUTHORIZED("未认证或访问令牌无效"),
    TOKEN_EXPIRED("访问令牌已过期"),
    TOKEN_INVALID("访问令牌无效"),
    TOKEN_TYPE_MISMATCH("令牌类型不匹配"),
    TOKEN_REVOKED("令牌已失效，请重新登录"),
    BAD_CREDENTIALS("用户名或密码错误"),
    USER_DISABLED("账号已禁用"),
    REFRESH_INVALID("刷新令牌无效或已过期"),
    REFRESH_REUSE_DETECTED("检测到刷新令牌复用，已撤销全部会话"),
    ACCESS_DENIED("权限不足");

    private final String message;

    AuthErrorCode(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }
}
